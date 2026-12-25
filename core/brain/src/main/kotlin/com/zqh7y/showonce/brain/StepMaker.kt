package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawClick
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WaitProfile
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason
import java.time.LocalDate
import kotlin.math.abs

/** What the step maker has to know about this phone. */
class ShowContext(
    val ownPackage: String,
    /** Home screens, the recent apps page, the notification shade. Presses there only open apps. */
    val launchers: Set<String>,
    val today: LocalDate,
    val noTouch: Set<String> = emptySet(),
    val appName: (String) -> String = { it.substringAfterLast('.') },
    val signer: (String) -> String? = { null },
)

/** Why watching has to end by itself. */
enum class WatchStop { OFF_LIMITS, HIDDEN_SCREEN, DANGER, TOO_LONG }

/**
 * Turns what was noticed during a show into steps. Feed it everything in order with [add].
 *
 * It is one plain piece of logic without Android, so recorded traces from a virtual phone are its tests.
 */
class StepMaker(private val context: ShowContext, private val hash: WordHash) {
    /** A step that may still change: what happens after a press belongs to the press. */
    private class Open(val step: Step, val at: Long, val before: Look?, val node: Int?, val fieldKey: String? = null)

    private val done = ArrayList<Step>()
    private var open: Open? = null
    private var look: Look? = null
    private var lookAt = 0L
    private var lastTouch: RawTouch? = null
    private var lastPressAt = Long.MIN_VALUE / 2
    private var lastPressNode: Int? = null
    private var usedTouchAt = Long.MIN_VALUE
    private var lastStepAt = 0L
    private var front: String? = null
    private var typedSincePress = false

    /** A field was emptied in one go: by the user, by the app after "Send", or by Enter. What comes next tells. */
    private var emptied: RawText? = null
    private var pendingSwipes = ArrayList<Pair<Swipe, RawTouch>>()
    private var ids = 0

    var stop: WatchStop? = null
        private set

    val steps: List<Step> get() = done + listOfNotNull(open?.step)

    fun add(e: Raw) {
        if (stop != null) return
        when (e) {
            is RawScreen -> seen(e.at, e.screen)
            is RawTouch -> touched(e)
            is RawClick -> clicked(e)
            is RawText -> typed(e)
            is RawKey -> key(e)
        }
        if (steps.size > Task.MAX_STEPS) {
            open = null
            while (done.size > Task.MAX_STEPS) done.removeAt(done.lastIndex)
            stop = WatchStop.TOO_LONG
        }
    }

    fun undo() {
        emptied = null
        if (open != null) {
            open = null
        } else if (done.isNotEmpty()) {
            done.removeAt(done.lastIndex)
        }
        pendingSwipes.clear()
    }

    /** The show is over. */
    fun finish(): List<Step> {
        // A feed that was only swiped: then swiping was the task.
        flushSwipes()
        takeOut()
        close()
        // Going home at the very end only leads back to us.
        while (done.lastOrNull()?.kind == StepKind.HOME) done.removeAt(done.lastIndex)
        val out = ArrayList<Step>()
        for ((i, s) in done.withIndex()) {
            // Home is on the way to the next app and says nothing.
            if (s.kind == StepKind.HOME && done.getOrNull(i + 1)?.kind == StepKind.OPEN_APP) continue
            out += s
        }
        return out
    }

    // ---- What was noticed -------------------------------------------------------------------------------------------

    private fun seen(at: Long, screen: Screen) {
        if (screen.packageName == context.ownPackage) return
        when (Guard.screen(screen, context.noTouch)) {
            Rule.OFF_LIMITS_APP -> {
                // Opening the bank was the last thing the user did. It isn't part of the task.
                dropLeadingTo(screen.packageName)
                stop = WatchStop.OFF_LIMITS
                return
            }

            Rule.HIDDEN_SCREEN -> {
                stop = WatchStop.HIDDEN_SCREEN
                return
            }

            else -> Unit
        }
        val now = Look(screen)
        sentWithEnter(now)
        entered(at, screen, now)
        look = now
        lookAt = at
        settle(now)
        val pkg = screen.packageName
        if (pkg != front) {
            appChanged(at, front, pkg)
            front = pkg
        }
    }

    /** Another app came to the front. Opened from the home screen, or reached through a press inside the last one? */
    private fun appChanged(at: Long, old: String?, new: String) {
        if (new in context.launchers || isSystem(new)) return
        val o = open
        val byPress = old != null && old !in context.launchers && !isSystem(old) && o != null &&
            o.step.kind in setOf(StepKind.PRESS, StepKind.PICK_IN_LIST, StepKind.ENTER, StepKind.PRESS_PLACE) && at - o.at < 4_000
        if (byPress) return
        // Coming back to the app that was already open, for example after a look at the recent apps.
        val last = steps.lastOrNull { it.kind == StepKind.OPEN_APP || it.mark != null }
        val lastPackage = last?.values?.appPackage ?: last?.mark?.packageName
        if (steps.isNotEmpty() && lastPackage == new && steps.last().kind != StepKind.HOME) return
        // Back or home that led to the home screen only served to get to the next app.
        while (steps.lastOrNull()?.kind == StepKind.HOME) undo()
        start(Step(nextId(), StepKind.OPEN_APP, values = StepValues(appPackage = new, appName = context.appName(new)), wait = waited(at)), at, null, null)
    }

    private fun touched(e: RawTouch) {
        lastTouch = e
        val l = look ?: return
        when (e.kind) {
            TouchKind.TAP -> press(e.at, l, l.pressedAt(e.x, e.y), e.x, e.y, hold = false)
            TouchKind.HOLD -> press(e.at, l, l.pressedAt(e.x, e.y), e.x, e.y, hold = true)
            TouchKind.MOVE -> moved(l, e)
            TouchKind.PINCH, TouchKind.OUTSIDE -> Unit
        }
    }

    private fun clicked(e: RawClick) {
        val l = look ?: return
        // An app can press its own buttons. Only a press with a finger shortly before counts.
        val touch = lastTouch
        if (touch == null || e.at - touch.at > FINGER_MILLIS) return
        // With the glass on, the finger already told us. The event only repeats it.
        if (touch.kind != TouchKind.OUTSIDE) return
        // One finger, one press. A row that presses its own switch tells about both.
        if (touch.at == usedTouchAt) return
        val node = e.node ?: return
        if (e.at - lastPressAt < SAME_PRESS_MILLIS &&
            lastPressNode?.let { it == node || l.screen.isAbove(it, node) || l.screen.isAbove(node, it) } == true
        ) {
            return
        }
        val b = l.screen.nodes[node].box
        usedTouchAt = touch.at
        press(e.at, l, if (e.hold) node else l.pressable(node) ?: node, b.centerX, b.centerY, e.hold)
    }

    private fun press(at: Long, l: Look, node: Int?, x: Int, y: Int, hold: Boolean) {
        lastPressAt = at
        lastPressNode = node
        typedSincePress = false
        // "Send" empties the field before anybody hears of the press.
        val byPress = emptied?.let { e -> (lastTouch?.at ?: at) <= e.at && at - e.at < APP_FILLS_MILLIS } == true
        if (byPress) emptied = null else takeOut()
        val pkg = l.screen.packageName
        if (pkg == context.ownPackage || pkg in context.launchers || isSystem(pkg)) return
        val s = l.screen
        if (node != null && s.windows.getOrNull(s.nodes[node].window)?.packageName?.let { it in context.launchers || it == context.ownPackage } == true) return
        pendingSwipes.clear()

        if (node == null || isEmptyFrame(l, node)) {
            val step =
                Step(
                    nextId(),
                    StepKind.PRESS_PLACE,
                    values = StepValues(x = x.toFloat() / s.width, y = y.toFloat() / s.height, appPackage = pkg),
                    wait = waited(at),
                )
            start(step, at, l, null)
            return
        }
        val rule = Guard.press(l, node)
        val mark = MarkMaker.mark(l, node, hash, context.signer(pkg))
        when (rule) {
            null -> Unit

            // "Allow Taxi to use the microphone?" comes once and never again. It isn't part of the task.
            Rule.SYSTEM_DIALOG -> return

            Rule.EMERGENCY, Rule.HEALTH -> {
                stop = WatchStop.DANGER
                return
            }

            else -> {
                val step = Step(nextId(), StepKind.YOUR_TURN, mark, values = StepValues(yourTurn = rule.yourTurn), wait = waited(at), doer = Doer.USER)
                start(step, at, l, node)
                return
            }
        }
        start(pressStep(at, l, node, mark, hold), at, l, node)
    }

    private fun pressStep(at: Long, l: Look, node: Int, mark: Mark, hold: Boolean): Step {
        val s = l.screen
        val n = s.nodes[node]
        val once = Danger.isOnce(l, node)
        val base = Step(nextId(), StepKind.PRESS, mark, wait = waited(at), once = once)
        if (hold) return base.copy(kind = StepKind.HOLD)
        val holder = l.stateHolder(node)
        if (holder != null && s.nodes[holder].role != Role.RADIO) {
            // Until we see what it became, assume that it flipped.
            return base.copy(kind = StepKind.SET_SWITCH, values = StepValues(switchOn = !s.nodes[holder].checked))
        }
        CalendarPage.day(l, node)?.let { day ->
            val date = CalendarPage.dateOf(l, day, context.today)
            return base.copy(kind = StepKind.PICK_DATE, values = StepValues(date = date.toString(), dateLabel = n.text ?: day.toString()))
        }
        val row = mark.row
        if (row != null && row.whole && row.name != null) return base.copy(kind = StepKind.PICK_IN_LIST)
        return base
    }

    private fun moved(l: Look, e: RawTouch) {
        val dx = e.toX - e.x
        val dy = e.toY - e.y
        val swipe = if (abs(dx) > abs(dy)) (if (dx < 0) Swipe.LEFT else Swipe.RIGHT) else (if (dy < 0) Swipe.UP else Swipe.DOWN)
        val node = l.at(e.x, e.y) ?: return
        val container = l.screen.upwards(node).firstOrNull { l.screen.nodes[it].scrollable || l.screen.nodes[it].role == Role.PAGER }
        val isPages = container != null && (l.screen.nodes[container].role == Role.PAGER || bigPages(l, container))
        val nothingThere = container == null && l.screen.children(0).isEmpty()
        if (isPages || nothingThere) pendingSwipes += swipe to e
    }

    /** A feed where one entry fills the screen, like short videos. */
    private fun bigPages(l: Look, container: Int): Boolean {
        val box = l.screen.nodes[container].box
        return box.height * 10 > l.area.height * 7 &&
            l.screen.children(container).any { l.screen.nodes[it].box.height * 10 > box.height * 8 }
    }

    private fun flushSwipes() {
        for ((swipe, touch) in pendingSwipes.toList()) {
            val s = look?.screen ?: break
            start(
                Step(
                    nextId(),
                    StepKind.SWIPE,
                    values = StepValues(swipe = swipe, x = touch.x.toFloat() / s.width, y = touch.y.toFloat() / s.height, appPackage = s.packageName),
                    wait = waited(touch.at),
                ),
                touch.at,
                look,
                null,
            )
        }
        pendingSwipes.clear()
    }

    private fun typed(e: RawText) {
        val l = look ?: return
        val node = e.node ?: return
        val s = l.screen
        if (s.packageName in context.launchers || s.packageName == context.ownPackage) return
        val key = fieldKey(l, node)
        val o = open
        val sameField =
            o != null && o.fieldKey == key &&
                (o.step.kind == StepKind.TYPE || o.step.values.yourTurn == YourTurnReason.PASSWORD || o.step.values.yourTurn == YourTurnReason.CODE)
        // Apps empty or fill a field by themselves right after a press: a sent message, a chosen suggestion.
        // Then no finger touched anything in between.
        val untouched = (lastTouch?.at ?: Long.MIN_VALUE) <= (o?.at ?: Long.MIN_VALUE)
        if (o != null && !sameField && o.step.kind in pressing && o.fieldKey != key && untouched && e.at - o.at < APP_FILLS_MILLIS) return
        if (!sameField && e.text.isNullOrEmpty() && !e.password) return
        typedSincePress = true
        val mark = MarkMaker.mark(l, node, hash, context.signer(s.packageName))
        val secret = when {
            e.password || s.nodes[node].password -> YourTurnReason.PASSWORD
            Guard.press(l, node) == Rule.CODE -> YourTurnReason.CODE
            else -> null
        }
        val step = if (secret != null) {
            Step(nextId(), StepKind.YOUR_TURN, mark, values = StepValues(yourTurn = secret), wait = waited(e.at), doer = Doer.USER)
        } else {
            val before = s.nodes[node].let { n -> n.text.orEmpty().takeIf { it != n.hint }.orEmpty() }
            Step(nextId(), StepKind.TYPE, mark, values = StepValues(text = e.text.orEmpty(), intoEmpty = before.isBlank()), wait = waited(e.at))
        }
        if (sameField && secret == null && e.text.isNullOrEmpty() && o.step.values.text.orEmpty().isNotEmpty() && !untouched) {
            emptied = e
            return
        }
        emptied = null
        if (sameField) {
            // Letter by letter, but one step.
            open = Open(if (secret != null) o.step else o.step.copy(values = o.step.values.copy(text = e.text.orEmpty())), e.at, o.before, node, key)
            return
        }
        // Pressing the field only opened the keyboard. Typing includes that.
        if (o != null && o.fieldKey == key && (o.step.kind == StepKind.PRESS)) open = null
        start(step, e.at, l, node, key)
    }

    private fun key(e: RawKey) {
        val pkg = front
        when (e.key) {
            Key.HOME -> {
                flushSwipes()
                if (steps.isNotEmpty() && steps.last().kind != StepKind.HOME) start(Step(nextId(), StepKind.HOME, wait = waited(e.at)), e.at, look, null)
            }

            Key.BACK -> {
                if (pkg == null || pkg in context.launchers || pkg == context.ownPackage) return
                flushSwipes()
                // The first back often only hides the keyboard.
                if (look?.screen?.keyboard != null) return
                start(Step(nextId(), StepKind.BACK, wait = waited(e.at)), e.at, look, null)
            }
        }
    }

    /** The text is gone from the field and stands on the page now: Enter sent it. Otherwise the user took it out. */
    private fun sentWithEnter(now: Look) {
        val e = emptied ?: return
        val o = open
        val text = o?.step?.values?.text
        val before = look
        if (o == null || o.step.kind != StepKind.TYPE || text.isNullOrBlank() || before == null || !now.shows(text) || before.shows(text)) {
            takeOut()
            return
        }
        emptied = null
        typedSincePress = false
        start(Step(nextId(), StepKind.ENTER, o.step.mark, wait = waited(e.at)), e.at, before, o.node)
    }

    private fun takeOut() {
        val e = emptied ?: return
        emptied = null
        val o = open ?: return
        if (o.step.kind == StepKind.TYPE) open = Open(o.step.copy(values = o.step.values.copy(text = "")), e.at, o.before, o.node, o.fieldKey)
    }

    /** The keyboard's Search or Enter key can't be seen. A page that changes right after typing gives it away. */
    private fun entered(at: Long, screen: Screen, now: Look) {
        val o = open ?: return
        val touch = lastTouch ?: return
        if (o.step.kind != StepKind.TYPE || !typedSincePress || touch.kind != TouchKind.OUTSIDE || touch.at < o.at || at - touch.at > 3_000) return
        val before = o.before ?: return
        if (screen.packageName != before.screen.packageName || before.screen.packageName != look?.screen?.packageName) return
        val node = o.node ?: return
        val field = before.screen.nodes[node]
        val still = screen.nodes.firstOrNull { it.editable && (field.viewId != null && it.viewId == field.viewId || it.box == field.box) }
        val gone = still == null || still.text.isNullOrEmpty() || still.text == still.hint
        val keyboardGone = look?.screen?.keyboard != null && screen.keyboard == null
        val was = before.print(hash)
        val isNow = now.print(hash)
        val newTexts = isNow.texts.count { it !in was.texts }
        val otherPage = newTexts >= 3 && newTexts * 2 > isNow.texts.size
        if (!(keyboardGone && (gone || otherPage)) && !(gone && otherPage)) return
        typedSincePress = false
        start(Step(nextId(), StepKind.ENTER, o.step.mark, wait = waited(at)), touch.at, look, node)
    }

    // ---- Steps ------------------------------------------------------------------------------------------------------

    private fun start(step: Step, at: Long, before: Look?, node: Int?, key: String? = null) {
        close()
        val careful = step.kind == StepKind.TYPE || step.kind == StepKind.ENTER || step.once
        val checked = if (careful && before != null) step.copy(person = Persons.whose(before, done)) else step
        val field = key ?: node?.takeIf { before != null && before.screen.nodes[it].editable }?.let { fieldKey(before ?: return@let null, it) }
        open = Open(checked, at, before, node, field)
        lastStepAt = at
    }

    /** What the screen became after the press belongs to the press: the state of a switch, the new label, the new page. */
    private fun settle(now: Look) {
        val o = open ?: return
        val before = o.before ?: return
        if (o.node == null || o.step.kind == StepKind.TYPE) return
        val mark = o.step.mark ?: return
        val after = MarkMaker.mark(before, o.node, hash, mark.signer, now.screen).after
        val newScreen = now.screen.packageName != before.screen.packageName || changed(before, now)
        var s = o.step.copy(
            mark = mark.copy(after = after),
            expected = Expected(
                newScreen = newScreen,
                anyChange = o.step.expected.anyChange || newScreen || now.signature != before.signature,
                screen = if (newScreen) now.print(hash) else null,
                title = if (newScreen) hash.line(now.screen.title) else null,
            ),
        )
        val state = after?.checked
        if (s.kind == StepKind.SET_SWITCH && state != null) s = s.copy(values = s.values.copy(switchOn = state))
        open = Open(s, o.at, o.before, o.node, o.fieldKey)
    }

    private fun changed(before: Look, now: Look): Boolean {
        // The keyboard comes and goes, that isn't a new page.
        if (before.screen.title != now.screen.title || appWindows(before) != appWindows(now)) return true
        val a = before.print(hash)
        val b = now.print(hash)
        val all = a.ids.union(b.ids).size + a.texts.union(b.texts).size
        val same = a.ids.intersect(b.ids).size + a.texts.intersect(b.texts).size
        return all > 0 && same * 2 < all
    }

    private fun appWindows(l: Look): Int = l.screen.windows.count { it.kind == WindowKind.APP }

    private fun close() {
        val o = open ?: return
        open = null
        val s = o.step
        // Nothing stood in the field before, and nothing stands in it now.
        if (s.kind == StepKind.TYPE && s.values.text.isNullOrEmpty() && s.values.intoEmpty) return
        // A press on a field without typing, and nothing happened: only the keyboard opened.
        if (s.kind == StepKind.PRESS && s.mark?.role == Role.FIELD && !s.expected.newScreen) return
        done += s
    }

    private fun dropLeadingTo(packageName: String) {
        val o = open ?: return
        if (o.step.values.appPackage == packageName || o.step.expected.newScreen) open = null
    }

    private fun nextId(): String = "s${++ids}"

    private fun waited(at: Long): WaitProfile = WaitProfile(if (lastStepAt == 0L) 0 else (at - lastStepAt).coerceIn(0, 60_000))

    private fun fieldKey(l: Look, node: Int): String = l.screen.nodes[node].let { n -> n.viewId ?: "${l.face(node).hint}@${n.box.left},${n.box.width}" }

    private fun isSystem(pkg: String): Boolean = pkg == "com.android.systemui" || pkg == "android"

    /** A game, a map, a drawing: one big thing without parts. */
    private fun isEmptyFrame(l: Look, node: Int): Boolean {
        val n = l.screen.nodes[node]
        val face = l.face(node)
        val big = n.box.area * 3 > l.area.area
        val nameless = !face.hasName && n.viewId == null && face.label == null
        if (n.clickable) return big && l.screen.children(node).isEmpty()
        return big || nameless
    }

    companion object {
        const val FINGER_MILLIS = 2_500L
        const val SAME_PRESS_MILLIS = 120L
        const val APP_FILLS_MILLIS = 900L
        private val pressing =
            setOf(StepKind.PRESS, StepKind.HOLD, StepKind.PICK_IN_LIST, StepKind.PRESS_PLACE, StepKind.ENTER, StepKind.PICK_DATE, StepKind.SET_SWITCH)

        fun makeSteps(trace: List<Raw>, context: ShowContext, hash: WordHash): List<Step> =
            StepMaker(context, hash).apply { trace.forEach(::add) }.finish()
    }
}

/** Presses that must never happen twice: they send, post, order, call or delete. */
object Danger {
    private val meanings = setOf(
        Meaning.SEND, Meaning.DELETE, Meaning.REMOVE, Meaning.CALL, Meaning.REPLY, Meaning.FORWARD, Meaning.SHARE, Meaning.JOIN,
        Meaning.LEAVE, Meaning.BLOCK, Meaning.UNINSTALL, Meaning.APPROVE, Meaning.BUY, Meaning.SELL,
    )
    private val words = WordList(
        "post", "publish", "tweet", "submit", "report", "comment", "invite", "apply", "book", "reserve", "опубликовать", "запостить", "разместить",
        "пригласить", "комментировать",
        "отправить отчет", "сдать", "забронировать", "записаться", "фортпост", "פרסם", "פרסום", "הזמן", "הגש", "הגשה", "דווח", "הגב", "опублікувати",
        "publicar", "publier", "veröffentlichen", "paylaş", "pubblica", "opublikuj",
    )
    private val ids = listOf("send", "submit", "post", "publish", "call_button", "delete", "dial")

    fun isOnce(look: Look, node: Int): Boolean {
        val face = look.face(node)
        val names = listOfNotNull(face.text, face.description, face.label)
        if (names.any { Label(it).reading.meanings.any { m -> m in meanings } || words.matches(Clean.text(it)) }) return true
        val id = look.screen.nodes[node].viewId?.substringAfterLast('/')?.lowercase() ?: return false
        return names.isEmpty() && ids.any { it in id }
    }
}

/** Pages with days of a month. */
object CalendarPage {
    /** So many different day numbers make a page a calendar. */
    private const val ENOUGH = 20
    private const val SHORTEST_MONTH = 28

    /** The day number of the pressed thing, if it sits among many other day numbers. */
    fun day(l: Look, node: Int): Int? = number(l, node)?.takeIf { isCalendar(l) }

    /** The seats of a cinema are many numbers, too, but every row begins with 1 again. */
    fun isCalendar(l: Look): Boolean = days(l).distinctBy { it.second }.size >= ENOUGH

    private fun number(l: Look, node: Int): Int? {
        val n = l.screen.nodes[node]
        val own = n.text ?: l.face(node).text
        return own?.trim()?.toIntOrNull()?.takeIf { it in 1..31 }
    }

    /** All day numbers in reading order. */
    fun days(l: Look): List<Pair<Int, Int>> {
        val s = l.screen
        return s.nodes.indices.filter {
            l.visible(it) && s.nodes[it].let { n -> n.clickable || n.text != null } &&
                l.pressable(it).let { p -> p == null || p == it || number(l, p) != null }
        }
            .mapNotNull { i -> number(l, i)?.let { (l.pressable(i) ?: i) to it } }
            .distinctBy { it.first }
            .sortedWith(compareBy({ s.nodes[it.first].box.centerY / 20 }, { if (s.rtl) -s.nodes[it.first].box.centerX else s.nodes[it.first].box.centerX }))
    }

    /** The days of the month itself, without the greyed ones of the months before and after. */
    fun mainMonth(l: Look): List<Pair<Int, Int>> {
        val all = days(l)
        val first = all.indexOfFirst { it.second == 1 }
        if (first < 0) return all
        val month = ArrayList<Pair<Int, Int>>()
        for (k in first until all.size) {
            if (month.isNotEmpty() && all[k].second != month.last().second + 1) {
                // No month begins anew after 10 days.
                if (all[k].second == 1 && month.size < SHORTEST_MONTH) return all
                break
            }
            month += all[k]
        }
        return month
    }

    fun dateOf(l: Look, day: Int, today: LocalDate): LocalDate {
        val month = Months.on(l) ?: today.monthValue
        val year = when {
            month - today.monthValue > 6 -> today.year - 1
            today.monthValue - month > 6 -> today.year + 1
            else -> today.year
        }
        val length = LocalDate.of(year, month, 1).lengthOfMonth()
        return LocalDate.of(year, month, day.coerceAtMost(length))
    }
}

/** Finds out which month a calendar page shows. */
object Months {
    private val names: List<List<String>> = listOf(
        listOf("january", "jan", "январь", "января", "янв", "ינואר", "січень", "enero", "januar", "janvier", "ocak", "styczeń", "gennaio"),
        listOf("february", "feb", "февраль", "февраля", "фев", "פברואר", "лютий", "febrero", "februar", "février", "şubat", "luty", "febbraio"),
        listOf("march", "mar", "март", "марта", "мар", "מרץ", "березень", "marzo", "märz", "mars", "mart", "marzec"),
        listOf("april", "apr", "апрель", "апреля", "апр", "אפריל", "квітень", "abril", "avril", "nisan", "kwiecień", "aprile"),
        listOf("may", "май", "мая", "מאי", "травень", "mayo", "mai", "mayıs", "maj", "maggio"),
        listOf("june", "jun", "июнь", "июня", "июн", "יוני", "червень", "junio", "juni", "juin", "haziran", "czerwiec", "giugno"),
        listOf("july", "jul", "июль", "июля", "июл", "יולי", "липень", "julio", "juli", "juillet", "temmuz", "lipiec", "luglio"),
        listOf("august", "aug", "август", "августа", "авг", "אוגוסט", "серпень", "agosto", "août", "ağustos", "sierpień"),
        listOf("september", "sep", "sept", "сентябрь", "сентября", "сен", "ספטמבר", "вересень", "septiembre", "septembre", "eylül", "wrzesień", "settembre"),
        listOf("october", "oct", "октябрь", "октября", "окт", "אוקטובר", "жовтень", "octubre", "oktober", "octobre", "ekim", "październik", "ottobre"),
        listOf("november", "nov", "ноябрь", "ноября", "ноя", "נובמבר", "листопад", "noviembre", "novembre", "kasım"),
        listOf("december", "dec", "декабрь", "декабря", "дек", "דצמבר", "грудень", "diciembre", "dezember", "décembre", "aralık", "grudzień", "dicembre"),
    ).map { l -> l.map(Clean::text) }

    fun of(text: String?): Int? {
        val words = Clean.words(Clean.text(text))
        val hits = names.indices.filter { m -> words.any { it in names[m] } }
        return hits.singleOrNull()?.plus(1)
    }

    /** The month named in the heading of a calendar page, or null when it can't be told. */
    fun on(l: Look): Int? {
        val s = l.screen
        val found = s.nodes.indices.filter { l.visible(it) && (s.nodes[it].text?.length ?: 99) < 30 }.mapNotNull { of(s.nodes[it].text) }.distinct()
        return found.singleOrNull()
    }
}
