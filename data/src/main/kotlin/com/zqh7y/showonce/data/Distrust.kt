package com.zqh7y.showonce.data

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.OffLimits
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.WaitProfile
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Looks at a task from a file as if somebody wanted to do harm with it. People pass files on, and whoever knows the password
 * can write anything into one.
 *
 * What the app decides by itself during a show is decided once more: which steps belong to the user, what must never be
 * pressed twice, what the people of a group are called. A task that has something in it the app never writes isn't repaired,
 * it is left out.
 *
 * The aim is that the steps the user reads before the first run are the steps that happen. It isn't the last line of defence:
 * the real button on the real screen is looked at again before every press.
 *
 * @param goOn asked before every name, because a file can be full of long ones. Throws when nobody waits any more.
 */
internal class Distrust(private val ownPackage: String, private val appName: (String) -> String?, private val goOn: () -> Unit = {}) {
    /** The app never writes such a task. It doesn't say more, because nobody should repeat the words of a stranger. */
    private class Never : Exception()

    private fun insist(ok: Boolean) {
        if (!ok) throw Never()
    }

    /** The task with new ids, never run before, or null when it can't be from this app. */
    fun task(t: Task, now: Long): Task? = try {
        checked(t, now)
    } catch (_: Never) {
        null
    }

    private fun checked(t: Task, now: Long): Task {
        val (popups, usual) = t.steps.partition { it.sometimes }
        insist(usual.size <= Task.MAX_STEPS && popups.size <= Task.MAX_STEPS)
        insist(t.groups.sumOf { it.members.size } <= MOST_PEOPLE && t.flat.size <= MOST_TO_DO)
        val groups = t.groups.distinctBy { it.id }.filter { g -> t.steps.any { it.group == g.id } }
            .map { g -> g.copy(members = g.members.map { m -> m.copy(marks = m.marks.mapValues { mark(it.value) }) }) }
        // The old ids could be anything, also twice the same.
        val ids = groups.mapIndexed { i, g -> g.id to "g${i + 1}" }.toMap()
        val steps = t.steps.mapNotNull { old -> step(old, groups.firstOrNull { it.id == old.group })?.let { old to it } }
            .mapIndexed { i, (old, new) -> old to new.copy(id = "s${i + 1}", group = ids[old.group]) }
        return Task(
            id = Secrets.newId(),
            name = t.name.filterNot { it.isISOControl() }.let(Clean::upright).trim().take(LONGEST_NAME).trimEnd(Char::isHighSurrogate),
            steps = steps.map { it.second },
            groups = groups.map { g -> StepGroup(ids.getValue(g.id), g.members.map { m -> member(m, steps.filter { it.first.group == g.id }) }) },
            state = TaskState.UNTESTED,
            created = now,
            changed = now,
            // The fingerprints in the marks only mean something together with it.
            salt = text(t.salt),
            careful = true,
        )
    }

    // ---- Steps ------------------------------------------------------------------------------------------------------

    /** Null for a pop-up that the app shouldn't press away without asking. */
    private fun step(s: Step, group: StepGroup?): Step? {
        // People are picked by their names, never by their place in the list.
        // And what was learned from the answers of somebody else is asked for again.
        val v = if (group == null && s.first == null) s.values else s.values.copy(byPosition = false)
        val mark = s.mark?.takeIf { s.kind in onButtons || s.kind == StepKind.YOUR_TURN }?.let(::mark)
        // What it is put down on can be a button just as well.
        val onto = s.onto?.takeIf { s.isCarried }?.let(::mark)
        val people = if (s.kind == StepKind.PICK_IN_LIST) group?.members.orEmpty().mapNotNull { it.marks[s.id] } else emptyList()
        val rules = listOfNotNull(mark, onto).flatMap { rules(it, s.kind) } + listOfNotNull(v.appPackage?.let { rule(alone(app(it), null)) })
        // At these the show ends. And a person whose name is a danger never gets into a group.
        insist(rules.all { it.yourTurn != null } && people.all { rules(it, s.kind).isEmpty() })
        val turn = v.yourTurn?.takeIf { y -> rules.isEmpty() || rules.any { it.yourTurn == y } }
            ?: rules.firstOrNull()?.yourTurn
            ?: YourTurnReason.CHOSEN.takeIf { s.doer == Doer.USER || s.kind == StepKind.YOUR_TURN }
        val kind = when {
            rules.isNotEmpty() -> StepKind.YOUR_TURN

            // The run does these without asking whose they are.
            turn != null && s.kind !in onButtons -> StepKind.YOUR_TURN

            // It would be told as "pick Anna", also when it is the "Delete" next to her.
            s.kind == StepKind.PICK_IN_LIST && !isRow(mark, v.byPosition) -> StepKind.PRESS

            else -> s.kind
        }
        insist(mark != null || turn != null || kind !in onButtons)
        val sends = kind == StepKind.ENTER && Danger.isSentWithEnter(mark)
        val once = s.once || turn == null && (sends || kind in pressing && (listOfNotNull(mark, onto) + people).any(::isOnce))
        if (s.sometimes && (kind != StepKind.PRESS || turn != null || once)) return null
        print(s.expected.screen)
        return Step(
            id = s.id,
            kind = kind,
            // Only a field asks for something. On a button nobody would look for it, but the user would read it.
            mark = if (kind in writing || mark?.role == Role.FIELD) mark else mark?.copy(hint = null),
            values = values(kind, v).let { it.copy(yourTurn = turn, twice = it.twice && !once) },
            wait = WaitProfile(s.wait.shownMillis.coerceIn(0, LONGEST_WAIT)),
            expected = s.expected,
            doer = if (turn == null) Doer.APP else Doer.USER,
            sometimes = s.sometimes,
            once = once,
            // These steps aren't told, because everybody knows that the way back to the list is meant.
            between = s.between && kind == StepKind.BACK,
            person = s.person?.let(::text),
            // Only the user of this phone can say that a button neither pays nor deletes. So he is asked once more.
            doubt = null,
            onto = onto?.takeIf { kind == StepKind.HOLD }?.copy(hint = null),
        )
    }

    /** From one place to another: where the finger came down, where it went up, and everything between. */
    private fun way(v: StepValues): StepValues {
        insist(v.way.size <= StepValues.MOST_SPOTS)
        return StepValues(
            appPackage = app(v.appPackage),
            swipe = v.swipe ?: throw Never(),
            x = part(v.x),
            y = part(v.y),
            toX = part(v.toX),
            toY = part(v.toY),
            millis = v.millis?.coerceIn(0, LONGEST_WAY),
            isWide = v.isWide,
            stood = v.stood?.coerceIn(0, LONGEST_WAY),
            way = v.way.onEach { part(it.x) + part(it.y) },
        )
    }

    private fun isRow(m: Mark?, byPosition: Boolean): Boolean = m?.row?.let { it.whole && (byPosition || it.name != null) } == true

    /** Only what this kind of step needs. A password that somebody left behind in here ends here, too. */
    private fun values(kind: StepKind, v: StepValues): StepValues = when (kind) {
        // The name could say something else than the app that really opens.
        StepKind.OPEN_APP -> StepValues(appPackage = app(v.appPackage), appName = appName(app(v.appPackage)), signer = v.signer?.let(::text))

        StepKind.TYPE -> StepValues(text = v.text?.let(::text).takeUnless { v.askText }, askText = v.askText || v.text == null, intoEmpty = v.intoEmpty)

        StepKind.SET_SWITCH -> StepValues(switchOn = v.switchOn)

        StepKind.PICK_IN_LIST -> StepValues(byPosition = v.byPosition)

        StepKind.PICK_DATE -> StepValues(date = v.date, dateLabel = v.dateLabel).also(::sameDay)

        StepKind.SWIPE -> if (v.toX == null && v.toY == null) {
            StepValues(appPackage = app(v.appPackage), swipe = v.swipe ?: throw Never(), x = part(v.x), y = part(v.y))
        } else {
            way(v)
        }

        StepKind.PRESS_PLACE -> StepValues(
            appPackage = app(v.appPackage),
            x = part(v.x),
            y = part(v.y),
            isWide = v.isWide,
            twice = v.twice,
            // A long press stays a long one.
            stood = v.stood?.coerceIn(0, LONGEST_WAY),
        )

        StepKind.HOLD -> if (v.toX == null && v.toY == null) StepValues() else way(v).copy(way = emptyList())

        // Two quick presses like something on a film.
        StepKind.PRESS -> StepValues(twice = v.twice)

        StepKind.ENTER, StepKind.BACK, StepKind.HOME, StepKind.YOUR_TURN -> StepValues()
    }

    /** The label is what gets pressed, the date is what the user reads. */
    private fun sameDay(v: StepValues) {
        val label = v.dateLabel?.trim()?.toIntOrNull() ?: throw Never()
        val date = date(v.date)
        // A grey 31 on the page of April belongs to March. The show writes it down as the 30th.
        insist(label in 1..31 && (date == null || date.dayOfMonth == label || date.dayOfMonth < label && date.dayOfMonth == date.lengthOfMonth()))
    }

    private fun date(text: String?): LocalDate? = try {
        text?.let(LocalDate::parse)
    } catch (_: DateTimeParseException) {
        throw Never()
    }

    // ---- People -----------------------------------------------------------------------------------------------------

    /**
     * Only the row and the text may differ from person to person. Everything else is told once for all of them, so it has to
     * be the same.
     *
     * @param steps the steps of the group, before and after they were checked
     */
    private fun member(m: Member, steps: List<Pair<Step, Step>>): Member {
        fun <T> List<Pair<Step, Step>>.find(of: Map<String, T>): Map<String, T> = mapNotNull { (old, new) -> of[old.id]?.let { new.id to it } }.toMap()
        val picks = steps.filter { it.second.kind == StepKind.PICK_IN_LIST }
        val rows = picks.find(m.marks)
        val names = rows.values.mapNotNull(::nameOfPerson)
        // Without an own row, the row of somebody else would be pressed for this person.
        insist(names.isNotEmpty() && names.size == picks.size)
        // Only the last name is told. So the rows on the way there have to be harmless.
        insist(rows.values.toList().dropLast(1).none(::isOnce))
        return Member(
            name = names.last(),
            marks = rows,
            texts = steps.filter { (_, new) -> new.kind == StepKind.TYPE && !new.values.askText }.find(m.texts).mapValues { text(it.value) },
            people = steps.find(m.people).mapValues { text(it.value) },
        )
    }

    /** The name that is looked for in the list. Null for a button next to somebody. */
    private fun nameOfPerson(m: Mark): String? = m.row.let { row -> if (row == null) m.name else row.name.takeIf { row.whole } }

    // ---- Marks ------------------------------------------------------------------------------------------------------

    private fun mark(m: Mark): Mark {
        app(m.packageName)
        val after = m.after
        texts(m.signer, m.viewId, m.text, m.description, m.hint, m.title, m.label, m.row?.name, m.row?.listId, after?.text, after?.description, after?.state)
        m.scopes.forEach(::text)
        print(m.screen)
        insist(listOf(m.scopes, m.labelWords, m.neighbours, m.path, m.question).all { it.size <= MOST_THINGS })
        insist(m.neighbours.all { it.words.size <= MOST_THINGS })
        val sets = listOfNotNull(m.checks, m.chips, after?.came, after?.went, after?.cameElsewhere, after?.wentElsewhere) + m.chosen.orEmpty()
        insist(sets.all { it.size <= Screen.MAX_NODES } && m.chosen.orEmpty().size <= MOST_THINGS)
        insist(listOf(m.place.left, m.place.top, m.place.right, m.place.bottom).all(Float::isFinite))
        // How many things lie in between, and how many look the same. There can't be more of them than things on a screen.
        insist(listOf(m.away, m.lineAway, m.doubles).all { it in 0..Screen.MAX_NODES } && m.doublesFit in 0f..1f)
        return m.copy(
            // It is what the user reads, so it has to be what is looked for.
            title = m.title.takeIf { it == (m.text ?: m.description) }?.let(::upright),
            text = m.text?.let(::upright),
            description = m.description?.let(::upright),
            hint = m.hint?.let(::upright),
            label = m.label?.let(::upright),
            row = m.row?.let { it.copy(name = it.name?.let(::upright)) },
            // The app only learns this from the user of this phone. It means that the words don't matter.
            textVaries = false,
            // The same goes for every other choice he said yes to. Only what was chosen in the show comes along.
            chosen = m.chosen?.take(1),
            // Whatever lies on top of more windows than this is hidden by something.
            windowsAbove = m.windowsAbove.coerceIn(0, MOST_WINDOWS),
        )
    }

    private fun print(p: ScreenPrint?) = insist(p == null || p.ids.size <= Screen.MAX_NODES && p.texts.size <= Screen.MAX_NODES)

    /** A button next to somebody has nothing to do with what that one is called. */
    private val Mark.rowName: String? get() = row?.takeIf { it.whole }?.name

    /** What the brain says about every name of this button. Its title is one of them. */
    private fun rules(m: Mark, kind: StepKind): List<Rule> {
        val names = listOfNotNull(m.text, m.description, m.hint, m.label, m.rowName).distinct().ifEmpty { listOf(null) }
        val asField = m.role == Role.FIELD || kind == StepKind.TYPE || kind == StepKind.ENTER
        // Whatever gets pressed is a button, also when the mark calls it a text field. Only writing into one is something else.
        val asButton = m.role != Role.FIELD || kind in pressing
        return names.flatMap { name ->
            listOfNotNull(
                if (asField) rule(alone(m.packageName, name, m.viewId, field = true), enter = kind == StepKind.ENTER) else null,
                if (asButton) rule(alone(m.packageName, name, m.viewId, inList = m.row?.whole == true)) else null,
            )
        }
    }

    private fun isOnce(m: Mark): Boolean = listOfNotNull(m.text, m.description, m.label, m.rowName).ifEmpty { listOf(null) }
        .any { name -> alone(m.packageName, name, m.viewId, inList = m.row?.whole == true).let { Danger.isOnce(it, it.screen.nodes.lastIndex) } }

    private fun rule(alone: Look, enter: Boolean = false): Rule? = Guard.press(alone, alone.screen.nodes.lastIndex, enter)

    /**
     * The brain only knows screens. So here is one with nothing on it but this button.
     * @param inList an entry of a list, where a name may be followed by what somebody wrote
     */
    private fun alone(app: String, name: String?, viewId: String? = null, field: Boolean = false, inList: Boolean = false): Look {
        goOn()
        // Looking for prices in a number of many thousand digits takes minutes, and such a number says nothing.
        val words = name?.let { longNumbers.replace(it) { number -> number.value.takeLast(9) } }
        val button = Node(
            parent = if (inList) 0 else -1,
            role = if (field) Role.FIELD else Role.BUTTON,
            viewId = viewId,
            text = words.takeUnless { field },
            hint = words.takeIf { field },
            // In the middle, because what stands at the top is taken for a title.
            box = Box(0, 40, 100, 60),
            clickable = true,
            editable = field,
        )
        val list = Node(role = Role.LIST, box = Box(0, 0, 100, 100)).takeIf { inList }
        return Look(Screen(app, width = 100, height = 100, nodes = listOfNotNull(list, button)))
    }

    // ---- Small things -----------------------------------------------------------------------------------------------

    private fun text(s: String): String = s.also { insist(it.length <= LONGEST_TEXT) }

    /** Phones write such signs around numbers, so they are no reason to refuse a task. A button is found without them. */
    private fun upright(s: String): String = Clean.upright(s)

    private fun texts(vararg all: String?) = all.forEach { it?.let(::text) }

    /** A place on the screen, from 0 to 1. */
    private fun part(p: Float?): Float = (p ?: throw Never()).also { insist(it in 0f..1f) }

    /** Nobody can show anything in a bank, in the bars of the phone or in this app here. */
    private fun app(name: String?): String {
        insist(name != null && packages.matches(name) && name != ownPackage && name !in thePhone && !OffLimits.isOffLimits(name))
        return name.orEmpty()
    }

    /** The time comes along, but switched off: nothing from a file runs by itself. Null when it makes no sense. */
    fun plan(p: TimePlan, task: String): TimePlan? = try {
        insist(p.minute in 0 until 24 * 60 && p.days.all { it in 1..7 })
        insist(if (p.repeat == Repeat.ONCE) date(p.date) != null else p.repeat == Repeat.DAILY || p.days.isNotEmpty())
        TimePlan(task, p.repeat, p.minute, p.days, p.date.takeIf { p.repeat == Repeat.ONCE }, on = false)
    } catch (_: Never) {
        null
    }

    private companion object {
        /** The run looks for a button and then asks whose turn it is. */
        val onButtons = setOf(
            StepKind.PRESS,
            StepKind.HOLD,
            StepKind.SET_SWITCH,
            StepKind.TYPE,
            StepKind.ENTER,
            StepKind.PICK_IN_LIST,
            StepKind.PICK_DATE,
        )
        val writing = setOf(StepKind.TYPE, StepKind.ENTER)
        val pressing = onButtons - writing
        val thePhone = setOf("android", "com.android.systemui")
        val packages = Regex("[A-Za-z0-9_.]{1,255}")
        val longNumbers = Regex("[^\\p{L}\\p{Sc}]{20,}")

        const val LONGEST_NAME = 100
        const val LONGEST_TEXT = 20_000
        const val LONGEST_WAIT = 60_000L

        /** No finger draws longer than that. */
        const val LONGEST_WAY = 10_000L
        const val MOST_PEOPLE = 200

        /** Steps in one run, counted once for every person. That is more than an hour of work. */
        const val MOST_TO_DO = 1_000
        const val MOST_THINGS = 100
        const val MOST_WINDOWS = 4
    }
}
