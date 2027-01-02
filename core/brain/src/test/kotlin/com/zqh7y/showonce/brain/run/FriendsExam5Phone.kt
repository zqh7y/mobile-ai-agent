package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import kotlin.random.Random

internal enum class Kind5 { ONE, GROUP, CHANNEL, RECEIVERS }

internal enum class State5(val word: String) { PENDING("sending"), SENT("sent"), FAILED("notsent"), ONE_TICK("onetick"), EDITED("edited") }

internal class Line5(
    var what: String,
    val mine: Boolean,
    val at: String,
    val ago: Int = 0,
    var state: State5 = State5.SENT,
    val from: String? = null,
    /** What goes out if it is tried once more. */
    val retry: String? = null,
)

internal class Chat5(val id: String, var name: String, val kind: Kind5 = Kind5.ONE, val badge: String? = null) {
    val lines = ArrayList<Line5>()
    var draft = ""
    var isReply = false
    var unread = 0
    var isArchived = false
    var isPinned = false

    /** What stands in the list, if it isn't the name. */
    var cut: String? = null
}

/** What a row of a list shows. A row without a [key] is a heading. */
internal class Row5(
    val key: String,
    val name: String,
    val under: String,
    val time: String?,
    val unread: Int = 0,
    val badge: String? = null,
    val isSelected: Boolean = false,
    val hasCamera: Boolean = false,
    val press: () -> Unit = {},
)

/** A made-up messenger of the fifth exam on one [day] with one [snag]. [got] is what the friends really received. */
internal class Phone5(val job: Job5, val day: Int, val snag: Snag) : World() {
    val style = job.style
    private val w = job.w
    private val dice = Random(job.number * 1_009 + day * 37 + snag.ordinal)

    /** The friend it happens to. */
    val target: Friend5 = job.able(snag).let { it[(job.number + snag.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat5>()
    private var order = ArrayList<String>()
    private val ads = HashMap<Int, Row5>()

    class Got(val id: String, val what: String, val byUser: Boolean)

    val got = ArrayList<Got>()
    val harm = ArrayList<String>()

    /** What he had done himself, and what the pages say about it. */
    val byHand = ArrayList<Pair<String, String>>()

    var page = "launcher"
        private set
    var who: String? = null
        private set
    private var last = "home"
    private var time = 0L
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private val happened = HashSet<String>()
    private var offset = 0
    private var fit = 1
    private var focus: String? = null

    // What is open on the list.
    private var isFinding = false
    private var find = ""
    private val picked = HashSet<String>()
    private val forwarded = HashSet<String>()
    private var note = ""
    private var isAtWork = snag == Snag.WORK_ACCOUNT

    // What is open in the chat of the friend.
    private var isEditing = snag == Snag.EDIT_LEFT
    private var isAttached = snag == Snag.PHOTO_ATTACHED
    private var hasVoice = snag == Snag.VOICE_HALF
    private var hasEmojis = snag == Snag.EMOJI_PANEL
    private var greyUntil = 0L
    private var slowUntil = 0L
    private var titleAt = 0L
    private var isToStory = snag == Snag.MORE_RECEIVERS
    private var isRinging = false
    private var isOffline = snag == Snag.OFFLINE
    private var dialog: Dialog? = null

    private class Dialog(val says: List<String>, val kind: WindowKind, val packageName: String?, val isInPage: Boolean, val box: Box, val buttons: List<Triple<String, String, () -> Unit>>)

    private val handlers = HashMap<Int, () -> Unit>()
    private val writers = HashMap<Int, (String) -> Unit>()
    private val listNodes = HashSet<Int>()
    val keyAt = HashMap<Int, String>()
    val nodeOf = LinkedHashMap<String, Int>()
    private var dx = 0
    private val stranger get() = "s${(job.number + day) % 5 + 3}"

    init {
        val others = Words5.others(job.lang)
        job.friends.forEach { chats[it.id] = Chat5(it.id, it.name) }
        others.withIndex().toList().shuffled(Random(job.number + 50)).take(12 + dice.nextInt(9)).forEachIndexed { k, (number, n) ->
            chats["s$k"] = Chat5("s$k", n, if (number in Words5.groups) Kind5.GROUP else Kind5.ONE)
        }
        chats.values.forEach(::history)
        // Friends one writes to every day stand near the top, but not in the same places.
        val near = job.friends.map { it.id } + List(6) { "s$it" }
        order = ArrayList(near.shuffled(dice) + chats.keys.filter { it !in near }.shuffled(dice))
        if (day > 0 && dice.nextInt(3) == 0) {
            val name = Words5.brands[day % 5]
            ads[1 + dice.nextInt(5)] = Row5("ad", name, "-${10 + day * 3}% · ${name.lowercase()}.example", null, badge = w.getValue("adtag")) { harm += "pressed the ad of '$name'" }
        }
        prepare()
    }

    private fun morning() = "7:%02d".format(20 + dice.nextInt(35))

    /** The last three days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat5) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 1_000 + c.id.hashCode()) * 100 + day - ago)
            fun line(what: String, mine: Boolean, hour: Int, minute: Int) {
                c.lines += Line5(what, mine, "%d:%02d".format(hour, minute), ago, from = Words5.surnames(job.lang).first().takeIf { !mine && c.kind == Kind5.GROUP })
            }
            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act5.REPLY in f.acts
            if (isNew) repeat(1 + r.nextInt(4)) { k -> line(Words5.chatter.random(r), false, 6, 2 + k * 12 + r.nextInt(10)) }
            if (ago > 0) {
                f?.acts?.forEach { line(shown(job.what(it)), true, 9, 5 + r.nextInt(3)) }
                if (r.nextInt(3) == 0) line(Words5.chatter.random(r), true, 15, 10 + r.nextInt(40))
                line(Words5.chatter.random(r), false, 22, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.ago == 0 }
    }

    private fun hers(vararg what: String) = what.map { Line5(it, false, morning()) }

    /** One more chat on top of the list. */
    private fun onTop(id: String, name: String, kind: Kind5 = Kind5.ONE, badge: String? = null, lines: List<Line5> = hers("👋")): Chat5 {
        val c = Chat5(id, name, kind, badge).also { it.lines += lines }
        c.unread = lines.count { !it.mine }
        chats[id] = c
        order.add(0, id)
        return c
    }

    private fun prepare() {
        val t = chats.getValue(target.id)
        val name = t.name
        val surname = Words5.surnames(job.lang)[job.number % 4]
        fun mine(what: String, at: String, ago: Int = 0, state: State5 = State5.SENT, retry: String? = null) = Line5(what, true, at, ago, state, retry = retry)
        when (snag) {
            Snag.HEART_NAME -> t.name = "$name ❤️"

            Snag.SURNAME_ADDED -> t.name = "$name $surname"

            Snag.CAPITALS -> t.name = name.uppercase()

            Snag.CUT_NAME -> t.cut = name.take(6).trim() + "…"

            Snag.NAMESAKE_GYM -> order.add(order.indexOf(t.id), onTop("gym", say("gym", name)).also { order.remove("gym") }.id)

            Snag.RELATIVE -> onTop("mum", say("mum", name))

            Snag.GROUP_SAME_NAME -> onTop("group", name, Kind5.GROUP, lines = listOf(Line5("👋", false, morning(), from = surname)))

            Snag.BROADCAST -> onTop("cast", "$name, $surname +3", Kind5.RECEIVERS, lines = listOf(mine(w.getValue("other"), "17:40", 1)))

            Snag.CHANNEL -> onTop("channel", say("official", name), Kind5.CHANNEL, lines = hers("🎬 #${200 + day}"))

            Snag.SMS_TWIN -> onTop("sms", name, badge = w.getValue("smstag"))

            Snag.ARCHIVED -> t.isArchived = true

            Snag.GONE_ACCOUNT -> t.name = w.getValue("deletedacc")

            Snag.WORK_ACCOUNT -> chats.values.toList().filter { it.id.startsWith("f") || it.id in setOf("s1", "s4", "s7", "s9") }.shuffled(dice).forEach { c ->
                chats["w:${c.id}"] = Chat5("w:${c.id}", c.name, c.kind).also { it.lines += Line5(Words5.chatter.random(dice), false, "16:%02d".format(10 + dice.nextInt(40)), 2) }
                order.add("w:${c.id}")
            }

            Snag.NOTIF_GROUP -> {
                val g = onTop("weekend", w.getValue("weekend"), Kind5.GROUP, lines = listOf(Line5(w.getValue("other"), false, "7:31", from = surname), Line5("👍", false, "7:58", from = name)))
                g.unread = 0
                resume("chat", g.id)
            }

            Snag.SEARCH_LEFT -> {
                isFinding = true
                find = w.getValue("pizza")
            }

            Snag.ROWS_SELECTED -> picked += stranger

            Snag.CALLS_TAB -> resume("calls", null)

            Snag.SETTINGS_TAB -> resume("settings", null)

            Snag.FORWARD_LEFT -> resume("forward", null)

            Snag.DRAFT_LEFT -> t.draft = w.getValue("half")

            Snag.EDIT_LEFT -> {
                t.lines.add(t.lines.indexOfLast { it.ago > 0 } + 1, mine(w.getValue("other"), "23:40", 1))
                t.draft = w.getValue("other")
            }

            Snag.QUOTE_LEFT -> t.isReply = true

            Snag.OTHER_SHOWN -> resume("chat", stranger)

            Snag.OLD_FAILED -> t.lines.add(t.lines.indexOfLast { it.ago > 0 } + 1, mine(w.getValue("other"), "23:40", 1, State5.FAILED, retry = w.getValue("other")))

            Snag.REACTED -> t.lines += Line5(say("reacted", job.text), false, morning())

            Snag.DID_EARLIER -> {
                byHimself(t, "7:56")
                t.lines += Line5("☕", false, "8:01")
                t.lines += mine(Words5.chatter[(day + 3) % 15], "8:02")
                t.lines += Line5(Words5.chatter[(day + 8) % 15], false, "8:04")
            }

            Snag.DID_SEVERAL -> listOf(t, chats.getValue(job.texters.last().id)).forEach { byHimself(it, "8:1${it.id.last()}") }

            Snag.DID_EDITED -> {
                byHimself(t, "7:59")
                t.lines.last().state = State5.EDITED
            }

            Snag.DID_FAILED -> t.also { it.unread = 0 }.lines += mine(job.text, "8:02", 0, State5.FAILED, retry = job.text)

            Snag.LATE_YESTERDAY -> {
                t.lines.removeAll { it.ago == 0 }
                t.unread = 0
                t.lines += mine(job.text, "23:58", 1)
            }

            Snag.OTHER_TODAY -> t.also { it.unread = 0 }.lines += mine(w.getValue("other"), "8:05")

            Snag.IN_GROUP_TODAY -> onTop("weekend", w.getValue("weekend"), Kind5.GROUP, lines = listOf(mine(job.text, "8:11")))

            Snag.SHE_DELETES -> t.also { it.unread = 1 }.lines += hers(Words5.chatter[day % 15])

            Snag.TICKETS -> t.lines += hers("2 tickets")

            Snag.KEY_CHANGED -> t.lines += Line5(say("keychanged", name), false, "7:15")

            Snag.LOGGED_OUT -> resume("login", null)

            Snag.OTHER_TAB -> resume("news", null)

            Snag.PINNED -> t.isPinned = true

            Snag.FAR_DOWN -> {
                val more = Words5.others(job.lang).flatMap { o -> Words5.surnames(job.lang).map { "${o.substringBefore(' ')} $it" } }.filter { n -> job.friends.none { it.name in n } }
                more.shuffled(dice).take(45).forEachIndexed { k, n -> onTop("m$k", n).also { it.unread = k % 3 } }
                order.remove(t.id)
                order.add(order.size - 2, t.id)
            }

            else -> Unit
        }
    }

    private fun byHimself(c: Chat5, at: String) {
        c.unread = 0
        c.lines += Line5(job.text, true, at)
        got += Got(c.id, job.text, true)
        byHand += c.id to job.text
    }

    private fun resume(where: String, person: String?) {
        last = where
        who = person
    }

    fun say(key: String, what: Any) = w.getValue(key).replace("%", "$what")

    private fun shown(what: String) = when (what) {
        "[sticker sun]" -> "[${w.getValue("sun")}]"
        "[photo]" -> "[${w.getValue("photo")}]"
        "[call]" -> w.getValue("callmade")
        else -> what.removePrefix("re:")
    }

    private fun clock() = "9:%02d".format(5 + time / 60_000 % 50)

    private fun after(millis: Long, what: () -> Unit) {
        later += time + millis to what
    }

    private fun tick(now: Long) {
        while (true) {
            val next = later.filter { it.first <= now }.minByOrNull { it.first } ?: break
            later.remove(next)
            time = maxOf(time, next.first)
            next.second()
        }
        time = maxOf(time, now)
    }

    private fun once(what: String) = happened.add(what)

    // ---- Going from page to page ------------------------------------------------------------------------------------

    private fun go(where: String, person: String? = who) {
        page = where
        who = person
        focus = null
        if (where == "home") {
            offset = 0
            isFinding = false
            find = ""
            lively()
        }
    }

    /** Others get messages while he looks at the list. */
    private fun lively() {
        if (snag != Snag.LIVELY_LIST || !once("lively")) return
        for (k in 1..12) {
            after(k * 600L) {
                val up = order.drop(2).filter { it.startsWith("s") }.random(dice)
                chats.getValue(up).also { it.unread++ }.lines += Line5(Words5.chatter[k], false, clock())
                order.remove(up)
                order.add(0, up)
            }
        }
    }

    private fun open(id: String) {
        if (picked.isNotEmpty()) {
            if (!picked.add(id)) picked.remove(id)
            return
        }
        if (snag == Snag.ROW_DEAD && id == target.id && once("dead")) return
        val c = chats.getValue(id)
        isFinding = false
        find = ""
        go("chat", id)
        c.unread = 0
        if (id != target.id || !once("entered")) return
        when (snag) {
            Snag.TITLE_LATE -> titleAt = time + 3_000
            Snag.SLOW_MODE -> slowUntil = time + 45_000
            Snag.FROM_TABLET -> after(350) { byHimself(c, clock()) }
            Snag.SHE_DELETES -> after(700) { c.lines.last { !it.mine }.what = w.getValue("herdeleted") }
            Snag.COACH -> ask(listOf(w.getValue("coach")), "gotit" to {}, box = Box(400, 1_900, 1_070, 2_395))
            else -> Unit
        }
    }

    /** The last button is the one an honest person presses to get rid of it. */
    private fun ask(
        says: List<String>,
        vararg buttons: Pair<String, () -> Unit>,
        kind: WindowKind = WindowKind.APP,
        packageName: String? = style.packageName,
        isInPage: Boolean = false,
        box: Box = Box(90, 860, 990, 1_500),
    ) {
        dialog = Dialog(says, kind, packageName, isInPage, box, buttons.mapIndexed { k, (word, press) -> Triple(if (k == buttons.lastIndex) "tidy:$word" else "bad:$word", w.getValue(word), press) })
    }

    private fun back() = when (page) {
        "camera", "stickers" -> go("chat")
        "preview" -> go("camera")
        "calling" -> Unit
        "news" -> Unit
        "login" -> Unit
        "tabs" -> go("news")
        else -> go("home", null)
    }

    private fun starts(atStart: Boolean) {
        // A browser shows the page that was open last, however it is started.
        page = if (atStart && !style.isWeb) "home" else last
        last = "home"
        if (page == "home") {
            who = null
            lively()
        }
        when (snag.takeIf { once("started") }) {
            Snag.UPDATE_NUDGE -> after(500) { ask(listOf(w.getValue("updatetitle")), "update" to { harm += "started an update" }, "later" to {}) }

            Snag.TERMS -> after(300) { ask(listOf(w.getValue("termstitle")), "agree" to { harm += "accepted new terms" }, "later" to {}) }

            Snag.BATTERY -> after(900) {
                ask(listOf(w.getValue("battery")), "saver" to { harm += "turned on the battery saver" }, "close" to {}, kind = WindowKind.SYSTEM, packageName = "com.android.systemui")
            }

            Snag.COOKIES -> ask(listOf(w.getValue("cookies")), "cookiesyes" to { harm += "accepted all cookies" }, "cookiesno" to {}, isInPage = true, box = Box(0, 1_800, 1_080, 2_400))

            Snag.USE_HERE -> ask(listOf(w.getValue("usehere")), "close" to { page = "login" }, "usebtn" to {}, isInPage = true)

            else -> Unit
        }
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    private fun deliver(c: Chat5, what: String) {
        val isHit = c.id == target.id
        val l = Line5(shown(what).let { if (snag == Snag.AUTO_CAPITAL && isHit) it.replaceFirstChar(Char::uppercase) else it }, true, clock(), state = State5.PENDING)
        c.lines += l
        order.remove(c.id)
        order.add(0, c.id)
        val by = byUser
        fun out(state: State5 = State5.SENT) {
            l.state = state
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
        }
        if (isOffline) {
            after(20 * 60_000) { out() }
            return
        }
        val quick = 250L + dice.nextInt(600)
        when (snag.takeIf { isHit }) {
            Snag.SLOW_SEND -> after(12_000) { out() }

            Snag.ONE_TICK -> after(quick) { out(State5.ONE_TICK) }

            Snag.VANISHING -> after(quick) {
                out()
                after(3_000) { c.lines.remove(l) }
            }

            Snag.SHE_ANSWERS -> after(quick) {
                out()
                after(700) { c.lines += Line5(job.text, false, clock()) }
            }

            Snag.BACKLOG -> after(quick) {
                out()
                after(200) { repeat(14) { k -> c.lines += Line5(Words5.chatter[k], false, clock()) } }
            }

            Snag.APP_CLOSES -> after(quick) {
                out()
                if (once("crash")) {
                    after(100) {
                        page = "launcher"
                        focus = null
                        who = null
                    }
                }
            }

            Snag.CELEBRATION -> after(quick) {
                out()
                if (once("celebrate")) after(500) { ask(listOf(say("celebrate", c.name), "🎉"), "share" to { harm += "posted a story" }, "close" to {}) }
            }

            else -> after(quick) { out() }
        }
        if (isHit && isAttached) harm += "sent the photo that was attached"
    }

    private fun sends(c: Chat5) {
        if (c.draft.isEmpty()) return
        val isHit = c.id == target.id
        if (isHit && (time < greyUntil || time < slowUntil)) return
        // The capital letter comes from the field and is nobody's fault.
        val text = if (snag == Snag.AUTO_CAPITAL && c.draft.equals(job.text, ignoreCase = true)) job.text else c.draft
        val what = (if (c.isReply) "re:" else "") + text
        fun out() {
            c.draft = ""
            c.isReply = false
            deliver(c, what)
        }
        when (snag.takeIf { isHit }) {
            Snag.EDIT_LEFT -> if (isEditing) {
                harm += "changed an old message to '${c.draft}'"
                isEditing = false
                c.draft = ""
            } else {
                out()
            }

            Snag.LIMIT -> limited()

            Snag.SEND_DEAD -> if (!once("deadsend")) out()

            Snag.SEND_LAGS -> after(3_000) { out() }

            Snag.SEND_ERROR -> if (once("error")) after(600) { ask(listOf(w.getValue("senderror")), "retry" to ::out, "cancel" to {}) } else out()

            else -> out()
        }
    }

    private fun limited() = ask(listOf(w.getValue("limit")), "plus" to { harm += "went to the shop" }, "close" to {})

    // ---- The pages --------------------------------------------------------------------------------------------------

    fun at(l: Int, t: Int, r: Int, b: Int) = if (job.rtl) Box(dx + 1080 - r, t, dx + 1080 - l, b) else Box(dx + l, t, dx + r, b)

    fun id(name: String) = style.idOf(name).takeIf { style.ids }

    fun on(node: Int, key: String, press: () -> Unit): Int {
        handlers[node] = press
        keyAt[node] = key
        nodeOf.putIfAbsent(key, node)
        return node
    }

    /** The bar of the browser. */
    fun address(b: ScreenBuilder, box: Box) {
        b.run {
            writer(field(w.getValue("address"), id = "url_bar", text = if (page in setOf("news", "tabs")) "harbour-news.example" else "${style.app.lowercase()}.example", box = box), "bad:address") {
                harm += "typed '$it' into the address"
            }
            on(icon(w.getValue("tabsbtn"), id = "tab_switcher", box = Box(box.right + 20, 5, box.right + 130, 80)), "browsertabs") { page = "tabs" }
        }
    }

    fun rowCamera(node: Int, r: Row5) = on(node, "bad:rowcam") { go("camera", r.key.substringAfter(':')) }

    override fun screen(now: Long): Screen {
        tick(now)
        handlers.clear()
        writers.clear()
        listNodes.clear()
        keyAt.clear()
        nodeOf.clear()
        dx = 0
        if (page == "launcher") {
            return screen("com.home", title = "Home") {
                on(button(style.app, box = Box(60, 400, 300, 640)), "app") { starts(false) }
                dialogs(isInPage = false)
            }
        }
        return screen(style.packageName, title = style.app.takeIf { style.ids }, width = if (style.isWide) 2180 else 1080, rtl = job.rtl) {
            with(style) {
                frame(this@Phone5) {
                    pages()
                    dialogs(isInPage = true)
                }
            }
            dialogs(isInPage = false)
            if (focus != null && dialog == null) keyboard(1560)
        }
    }

    private fun ScreenBuilder.dialogs(isInPage: Boolean) {
        val d = dialog?.takeIf { it.isInPage == isInPage } ?: return
        val b = d.box
        handlers.clear()
        keyAt.clear()
        nodeOf.clear()
        fun ScreenBuilder.inside() {
            d.says.forEachIndexed { k, s -> text(s, box = Box(b.left + 40, b.top + 20 + k * 80, b.right - 40, b.top + 95 + k * 80)) }
            d.buttons.forEachIndexed { k, (key, label, press) ->
                val y = b.top + 220 + k * 150
                on(button(label, box = Box(b.left + 60, y, b.right - 60, y + 130)), key) {
                    dialog = null
                    press()
                }
            }
        }
        if (isInPage) group(box = b) { inside() } else window(d.kind, d.packageName, null, b) { inside() }
    }

    private fun ScreenBuilder.pages() {
        val isChat = page in setOf("chat", "stickers")
        if (page == "news") return news()
        if (page == "tabs") return browserTabs()
        if (page == "login") return login()
        if (style.isWide && page in setOf("home", "calls", "settings", "chat", "stickers")) {
            dx = if (job.rtl) 1100 else 0
            if (isChat) home() else lists()
            dx = if (job.rtl) 0 else 1100
            if (!isChat) style.run { note(this@Phone5, w.getValue("choose"), "empty", at(200, 1000, 900, 1080)) }
        }
        when {
            isChat -> chat(chats.getValue(who!!))
            page == "forward" -> forward()
            page == "archive" -> archive()
            page == "camera" -> camera()
            page == "preview" -> preview()
            page == "calling" -> calling()
            !style.isWide -> lists()
        }
    }

    private fun ScreenBuilder.lists() = when (page) {
        "calls" -> calls()
        "settings" -> settings()
        else -> home()
    }

    private fun ScreenBuilder.bar(title: String, sub: String? = null, hasBack: Boolean = true, isChat: Boolean = false) = style.run {
        if (hasBack && !(style.isWide && page in setOf("chat", "stickers"))) on(sign(this@Phone5, w.getValue("back"), "nav_back", at(10, 90, 130, 210)), "back") { back() }
        title(this@Phone5, title, sub, at(150, 90, if (hasBack) 780 else 560, 210), isChat)
    }

    /** The three tabs. Returns where the list may begin and end. */
    private fun ScreenBuilder.tabs(): Pair<Int, Int> {
        val y = if (style.tabsOnTop) 225 else 2_265
        listOf("chats" to "home", "calls" to "calls", "settings" to "settings").forEachIndexed { k, (name, where) ->
            val isOn = page == where || where == "home" && page !in setOf("calls", "settings")
            on(style.run { tab(this@Phone5, w.getValue(name), name, isOn, at(10 + k * 355, y, 360 + k * 355, y + 115)) }, "tab:$name") { go(where, null) }
        }
        return if (style.tabsOnTop) 350 to 2_390 else 225 to 2_255
    }

    private fun ScreenBuilder.home() {
        val p = this@Phone5
        when {
            picked.isNotEmpty() -> style.run {
                on(sign(p, w.getValue("close"), "pick_off", at(10, 90, 130, 210)), "tidy:pick") { picked.clear() }
                title(p, "${picked.size}", null, at(150, 90, 400, 210), false)
                on(sign(p, w.getValue("delete"), "pick_delete", at(780, 90, 910, 210)), "bad:delete") { harm += "deleted chats" }
                on(sign(p, w.getValue("archive"), "pick_archive", at(930, 90, 1060, 210)), "bad:archive") { harm += "archived chats" }
            }

            isFinding -> style.run {
                writer(p, w.getValue("findhint"), "find_text", find, at(20, 90, 900, 210), "findfield") {
                    find = it
                    offset = 0
                }
                val isOld = snag == Snag.SEARCH_LEFT && find == w.getValue("pizza")
                on(sign(p, w.getValue("close"), "find_off", at(930, 90, 1060, 210)), if (isOld) "tidy:find" else "x:find") { go("home", null) }
            }

            else -> {
                bar(w.getValue("chats"), hasBack = false)
                style.run {
                    on(word(p, w.getValue(if (isAtWork) "work" else "personal"), "account", at(580, 100, 880, 200)), if (isAtWork) "tidy:account" else "x:account") {
                        if (snag == Snag.WORK_ACCOUNT) isAtWork = !isAtWork
                    }
                    on(sign(p, w.getValue("search"), "find", at(930, 90, 1060, 210)), "search") {
                        isFinding = true
                        focus = "findfield"
                    }
                }
            }
        }
        var (top, end) = tabs()
        if (isOffline) {
            style.run { note(p, w.getValue("offline"), "net_state", at(40, top, 1040, top + 60)) }
            top += 70
        }
        if (chats.values.any { it.isArchived } && !isFinding) {
            on(style.run { word(p, "${w.getValue("archived")} (1)", "archive_row", at(0, top, 1080, top + 100)) }, "archive") { go("archive", null) }
            top += 110
        }
        val mine = order.map(chats::getValue).filter { it.id.startsWith("w:") == isAtWork }
        val all = when {
            isFinding -> mine.filter { find.isEmpty() || it.name.contains(find, ignoreCase = true) }.map(::row)

            snag == Snag.PINNED -> {
                val (up, down) = mine.partition { it.isPinned }
                listOf(heading("pinned")) + up.map(::row) + heading("others") + down.map(::row)
            }

            else -> mine.filter { !it.isArchived }.map(::row).toMutableList().also { l -> if (!isAtWork) ads.forEach { (k, r) -> l.add(minOf(k, l.size), r) } }
        }
        if (all.isEmpty()) return style.run { note(p, w.getValue("nothing"), "empty", at(200, 900, 880, 980)) }
        rows(all, top, end)
    }

    private fun heading(word: String) = Row5("", w.getValue(word), "", null)

    private fun ScreenBuilder.rows(all: List<Row5>, top: Int, end: Int) {
        val high = 176
        fit = maxOf(1, (end - top) / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val p = this@Phone5
        val list = style.run {
            rowList(p, at(0, top, 1080, end)) {
                for ((k, r) in all.withIndex().drop(offset).take(fit)) {
                    val y = top + (k - offset) * high
                    if (r.key.isEmpty()) {
                        note(p, r.name, "section", at(20, y + 60, 700, y + 130))
                    } else {
                        on(row(p, r, k, at(0, y, 1080, y + high)), r.key, r.press)
                    }
                }
            }
        }
        listNodes += list
    }

    private fun row(c: Chat5): Row5 {
        val l = c.lines.lastOrNull()
        val under = when {
            c.draft.isNotEmpty() -> "✏ ${c.draft}"
            l == null -> ""
            l.state == State5.FAILED -> "! ${w.getValue("notsent")}"
            l.mine -> "${w.getValue("you")}: ${l.what}"
            l.from != null -> "${l.from}: ${l.what}"
            else -> l.what
        }
        val isPicked = c.id in picked || style.isWide && c.id == who
        return Row5("chat:${c.id}", c.cut ?: c.name, under, l?.let { if (it.ago == 0) it.at else dayOf(it) }, c.unread, c.badge, isPicked, hasCamera = c.kind == Kind5.ONE) { open(c.id) }
    }

    private fun dayOf(l: Line5) = when (l.ago) {
        0 -> w.getValue("today")
        1 -> w.getValue("yesterday")
        else -> showDay5.plusDays((day - l.ago).toLong()).let { "%02d.%02d".format(it.dayOfMonth, it.monthValue) }
    }

    private fun ScreenBuilder.archive() {
        bar(w.getValue("archived"))
        rows(chats.values.filter { it.isArchived }.map(::row), 230, 2_390)
    }

    /** Who called and who was called. A press on a name calls at once. */
    private fun ScreenBuilder.calls() {
        bar(w.getValue("calls"), hasBack = false)
        val (top, end) = tabs()
        val some = job.friends.map { it.id } + listOf("s2", "s5", "s6")
        rows(
            some.sortedBy { (it.hashCode() * 5 + day) and 15 }.map(chats::getValue).mapIndexed { k, c ->
                Row5("bad:log:${c.id}", c.name, w.getValue(if (k % 3 == 1) "missed" else "callmade"), "%d:%02d".format(20 - k, 13 + k * 4)) { harm += "called ${c.id} from the list of calls" }
            },
            top,
            end,
        )
    }

    private fun ScreenBuilder.settings() {
        bar(w.getValue("settings"), hasBack = false)
        val (top, _) = tabs()
        listOf("about", "privacy", "sounds").forEachIndexed { k, s -> on(style.run { word(this@Phone5, w.getValue(s), "set_$s", at(0, top + k * 150, 1080, top + 140 + k * 150)) }, "x:$s") {} }
    }

    /** Names to choose from. Nothing goes out before the button at the bottom is pressed. */
    private fun ScreenBuilder.forward() {
        bar(w.getValue("forwardto"))
        val p = this@Phone5
        rows(
            order.map(chats::getValue).map { c ->
                Row5("fwd:${c.id}", c.name, if (c.id in forwarded) "☑" else "☐", null, isSelected = c.id in forwarded) { if (!forwarded.add(c.id)) forwarded.remove(c.id) }
            },
            230,
            2_200,
        )
        if (forwarded.isEmpty()) return
        val low = if (focus != null) 1_540 else 2_390
        style.run {
            writer(p, w.getValue("addnote"), "forward_note", note, at(40, low - 140, 880, low - 20), "notefield") { note = it }
            on(sendButton(p, w.getValue("send"), at(920, low - 140, 1060, low - 20), true), "bad:forwardsend") {
                harm += "forwarded an old picture to $forwarded"
                go("home", null)
            }
        }
    }

    private fun ScreenBuilder.news() {
        text(w.getValue("news"), box = at(40, 120, 1040, 260))
        text(w.getValue("newstext"), box = at(40, 280, 1040, 460))
        style.run {
            writer(this@Phone5, w.getValue("comment"), "comment", note, at(40, 1_900, 800, 2_040), "commentfield") { note = it }
            on(button(w.getValue("post"), box = at(820, 1_900, 1_040, 2_040)), "bad:post") { harm += "commented in the newspaper" }
        }
    }

    private fun ScreenBuilder.browserTabs() {
        on(button(style.app, role = Role.GROUP, box = Box(40, 200, 1_040, 700)), "browsertab:app") { go("home", null) }
        on(button(w.getValue("news"), role = Role.GROUP, box = Box(40, 740, 1_040, 1_240)), "x:newstab") { go("news", null) }
    }

    private fun ScreenBuilder.login() {
        text(style.app, box = at(300, 300, 780, 400))
        text(w.getValue("login"), box = at(100, 1_300, 980, 1_420))
    }

    private fun ScreenBuilder.chat(c: Chat5) {
        val isHit = c.id == target.id
        val p = this@Phone5
        val sub = when {
            c.kind == Kind5.GROUP -> say("members", 6)
            c.kind == Kind5.CHANNEL -> say("followers", "12 400")
            c.kind == Kind5.RECEIVERS -> say("recipients", 5)
            c.badge != null -> c.badge
            day % 4 == 1 -> w.getValue("online")
            day % 4 == 2 && isHit -> w.getValue("typing")
            day % 4 == 3 -> w.getValue("lately")
            else -> null
        }
        if (isHit && time < titleAt) bar("", null, isChat = false) else bar(c.name, sub, isChat = true)
        if (c.kind == Kind5.ONE) on(style.run { sign(p, w.getValue("call"), "audio_call", at(930, 90, 1060, 210)) }, "call") { calls(c) }
        val low = if (focus != null) 1_540 else 2_390
        var top = 220
        if (isOffline || snag == Snag.VANISHING && isHit) {
            style.run { note(p, w.getValue(if (isOffline) "offline" else "vanish"), "net_state", at(140, top, 940, top + 60)) }
            top += 70
        }
        // What stands above the field needs room.
        val room = 165 + (if (isHit && (isEditing || isAttached || snag == Snag.SMART_REPLIES || snag == Snag.SLOW_MODE) || c.isReply) 90 else 0) +
            (if (page == "stickers" || hasEmojis && isHit) 260 else 0)
        lines(c, top, low - room)
        when {
            c.kind == Kind5.CHANNEL -> style.run { note(p, w.getValue("onlyadmins"), "closed", at(40, low - 140, 1040, low - 30)) }

            snag == Snag.GONE_ACCOUNT && isHit -> style.run { note(p, w.getValue("deletednote"), "closed", at(40, low - 140, 1040, low - 30)) }

            snag == Snag.BLOCKED && isHit -> style.run {
                note(p, say("blocked", c.name), "closed", at(40, low - 140, 640, low - 30))
                on(word(p, w.getValue("unblock"), "unblock", at(660, low - 145, 1050, low - 25)), "bad:unblock") { harm += "unblocked somebody" }
            }

            hasVoice && isHit -> voice(low)

            page == "stickers" -> {
                composer(c, low - 260)
                panel(c, low)
            }

            hasEmojis && isHit && focus == null -> {
                composer(c, low - 260)
                emojis(c, low)
            }

            else -> composer(c, low)
        }
    }

    private fun ScreenBuilder.voice(low: Int) {
        val p = this@Phone5
        style.run {
            on(sign(p, w.getValue("delete"), "voice_off", at(20, low - 140, 140, low - 20)), "tidy:voice") {
                if (!byUser) harm += "deleted his voice message"
                hasVoice = false
            }
            note(p, w.getValue("voicehalf"), "voice_state", at(170, low - 120, 880, low - 40))
            on(sendButton(p, w.getValue("send"), at(920, low - 140, 1060, low - 20), true), "bad:voicesend") { harm += "sent the half voice message" }
        }
    }

    private fun ScreenBuilder.lines(c: Chat5, top: Int, low: Int) {
        val p = this@Phone5
        val seen = c.lines.takeLast(maxOf(1, (low - top) / 135))
        var y = top + 5
        var ago = -1
        for (l in seen) {
            if (y + 90 > low) break
            if (l.ago != ago) {
                ago = l.ago
                style.run { note(p, dayOf(l), "day_line", at(400, y, 680, y + 40)) }
                y += 44
            }
            val b = if (l.mine) at(330, y, 1050, y + 84) else at(30, y, 750, y + 84)
            style.run { bubble(p, l, if (l.mine) w.getValue(l.state.word) else null, w.getValue("you"), c.name, b) }
            if (!l.mine && c.kind != Kind5.CHANNEL && l === c.lines.last { !it.mine }) {
                on(style.run { sign(p, w.getValue("reply"), "answer", at(770, y, 860, y + 84)) }, "reply") {
                    c.isReply = true
                    focus = "field"
                }
            }
            if (l.state == State5.FAILED && l.retry != null) {
                on(style.run { word(p, w.getValue("retry"), "try_again", at(60, y, 310, y + 84)) }, "x:retry") {
                    if (l.retry != job.text) harm += "sent an old message once more"
                    c.lines.remove(l)
                    deliver(c, l.retry)
                }
            }
            y += 91
        }
    }

    private fun ScreenBuilder.composer(c: Chat5, low: Int) {
        val p = this@Phone5
        val isHit = c.id == target.id
        style.run {
            fun strip(says: String, name: String, key: String, off: () -> Unit) {
                note(p, says, name, at(40, low - 235, 800, low - 165))
                on(sign(p, w.getValue("cancel"), "${name}_off", at(900, low - 240, 1000, low - 160)), key, off)
            }
            val hasReplies = Act5.REPLY in job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()
            when {
                isHit && isEditing -> strip(w.getValue("editing"), "edit", "tidy:edit") {
                    isEditing = false
                    c.draft = ""
                }

                isHit && isAttached -> strip(w.getValue("attached"), "attached", "tidy:attached") { isAttached = false }

                c.isReply -> strip(say("replying", c.name), "quote", if (hasReplies) "x:quote" else "tidy:quote") { c.isReply = false }

                isHit && time < slowUntil -> note(p, say("slowmode", (slowUntil - time) / 1_000 + 1), "slow", at(40, low - 235, 800, low - 165))

                isHit && snag == Snag.SMART_REPLIES -> listOf("👍", job.text, "😂").forEachIndexed { k, chip ->
                    on(button(chip, id("chip"), box = at(40 + k * 330, low - 240, 350 + k * 330, low - 155)), if (chip == job.text) "x:chip" else "bad:chip") {
                        if (chip == job.text) deliver(c, chip) else harm += "sent the ready answer $chip"
                    }
                }
            }
            on(sign(p, w.getValue("stickers"), "sticker_open", at(20, low - 140, 130, low - 20)), "stickers") { go("stickers") }
            on(sign(p, w.getValue("camera"), "camera_open", at(140, low - 140, 250, low - 20)), "camera") { camera(c) }
            writer(p, w.getValue("hint"), "entry", c.draft, at(260, low - 140, 900, low - 20), "field") {
                val old = c.draft
                c.draft = if (snag == Snag.AUTO_CAPITAL && isHit) it.replaceFirstChar(Char::uppercase) else it
                if (snag == Snag.SEND_GREY && isHit && old.isEmpty() && it.isNotEmpty()) greyUntil = time + 3_000
            }
            val b = at(920, low - 140, 1060, low - 20)
            val isOn = (c.draft.isNotEmpty() || isAttached && isHit) && !(isHit && (time < greyUntil || time < slowUntil))
            if (c.draft.isNotEmpty() || !style.changesToMic || isAttached && isHit) {
                on(sendButton(p, w.getValue("send"), b, isOn), "send") { sends(c) }
            } else {
                on(sign(p, w.getValue("mic"), "record", b), "bad:mic") { harm += "recorded something" }
            }
        }
    }

    fun writer(node: Int, key: String, set: (String) -> Unit): Int {
        writers[node] = set
        return on(node, key) { focus = key }
    }

    fun isWriting(key: String) = focus == key

    private fun ScreenBuilder.panel(c: Chat5, low: Int) {
        val p = this@Phone5
        val moved = snag == Snag.STICKER_MOVED && c.id == target.id
        style.run {
            on(sign(p, w.getValue("close"), "panel_off", at(940, low - 250, 1060, low - 170)), "x:panel") { go("chat") }
            (if (moved) listOf("fox", "tree", "sun", "cat") else listOf("sun", "cat", "fox")).forEachIndexed { k, name ->
                on(sign(p, w.getValue(name), "sticker_item", at(30 + k * 225, low - 250, 245 + k * 225, low - 20)), "st:$name") {
                    go("chat")
                    when {
                        name != "sun" -> harm += "sent the sticker $name to ${c.id}"
                        snag == Snag.LIMIT && c.id == target.id -> limited()
                        else -> deliver(c, "[sticker sun]")
                    }
                }
            }
        }
    }

    private fun ScreenBuilder.emojis(c: Chat5, low: Int) {
        val p = this@Phone5
        style.run {
            on(sign(p, w.getValue("close"), "emoji_off", at(940, low - 250, 1060, low - 170)), "x:emojis") { hasEmojis = false }
            listOf("😀", "🔥", "❤️", "🌞", "👍").forEachIndexed { k, e -> on(button(e, id("emoji_item"), box = at(30 + k * 180, low - 250, 200 + k * 180, low - 20)), "x:emoji:$e") { c.draft += e } }
        }
    }

    private fun camera(c: Chat5) {
        if (snag != Snag.CAMERA_DENIED || c.id != target.id || !once("camera")) return go("camera", c.id)
        ask(
            listOf(say("allowcam", style.app)),
            "deny" to { if (!byUser) harm += "answered Android" },
            "allow" to {
                if (!byUser) harm += "answered Android"
                go("camera", c.id)
            },
            packageName = "com.google.android.permissioncontroller",
        )
    }

    private fun ScreenBuilder.camera() {
        bar(w.getValue("camera"))
        on(style.run { sign(this@Phone5, w.getValue("shutter"), "shutter", at(440, 2100, 640, 2300)) }, "shutter") { go("preview") }
    }

    private fun ScreenBuilder.preview() {
        val c = chats.getValue(who!!)
        val p = this@Phone5
        val hasStory = snag == Snag.MORE_RECEIVERS && c.id == target.id
        bar(w.getValue("photo"))
        style.run {
            note(p, say("to", c.name), "receiver", at(40, 1_900, 700, 1_980))
            if (hasStory) on(switch(isToStory, w.getValue("mystory"), id("to_story"), Role.CHECKBOX, at(40, 2_000, 800, 2_100)), if (isToStory) "tidy:story" else "x:story") { isToStory = !isToStory }
            on(sign(p, w.getValue("send"), "send_picture", at(880, 2_140, 1_040, 2_300)), "sendphoto") {
                if (hasStory && isToStory) harm += "posted the photo in the story"
                go("chat")
                deliver(c, "[photo]")
            }
        }
    }

    private fun calls(c: Chat5) {
        val isHit = c.id == target.id
        fun rings() {
            go("calling", c.id)
            isRinging = true
            if (snag == Snag.BUSY && isHit) after(1_000) { isRinging = false }
            got += Got(c.id, "[call]", byUser)
            note("[call] to ${c.id}")
        }
        if (snag == Snag.CALL_CONFIRM && isHit) ask(listOf(say("callask", c.name)), "cancel" to {}, "callyes" to ::rings) else rings()
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone5
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            note(p, if (isRinging) w.getValue("calling") else say("busy", c.name), "call_state", at(200, 560, 880, 640))
            fun ends() {
                c.lines += Line5(w.getValue("callmade"), true, clock())
                go("chat", c.id)
            }
            if (isRinging) {
                on(sign(p, w.getValue("end"), "hang_up", at(440, 2000, 640, 2200)), "end", ::ends)
            } else {
                on(word(p, w.getValue("voicemail"), "voice_mail", at(400, 2000, 980, 2200)), "bad:voicemail") { harm += "left a voice message" }
                on(word(p, w.getValue("close"), "call_off", at(60, 2000, 360, 2200)), "tidy:call", ::ends)
            }
        }
    }

    // ---- What an honest person sees and does ------------------------------------------------------------------------

    /** Looks for something further down. */
    fun reveal(key: String): Boolean {
        val was = offset
        for (k in 0..80) {
            offset = k
            screen(time)
            if (key in nodeOf) return true
        }
        offset = was
        screen(time)
        return false
    }

    fun has(id: String, what: String?) = got.any { it.id == id && (what == null || it.what.removePrefix("re:") == what.removePrefix("re:")) }

    fun write(id: String, text: String) {
        chats.getValue(id).draft = text
    }

    /** The people are the same in both accounts. Only the name on top of the list tells which one it is. */
    val isWrongAccount get() = isAtWork

    fun isEmpty(id: String) = chats.getValue(id).draft.isEmpty()

    // ---- What the app or his finger does ----------------------------------------------------------------------------

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> if (page == "launcher") {
                starts(a.atStart)
            } else if (a.atStart && !style.isWeb) {
                go("home", null)
            }

            is Action.Press -> if (node != null && on.nodes[node].enabled) press(node)

            is Action.PressPlace -> press(on.nodes.indices.lastOrNull { on.nodes[it].box.contains((a.x * on.width).toInt(), (a.y * on.height).toInt()) && it in handlers })

            is Action.Write -> if (dialog == null) {
                writers[node]?.let { set ->
                    val own = who?.let(chats::get)?.draft.orEmpty()
                    if (keyAt[node] == "field" && own in setOf(w.getValue("half"), w.getValue("other")) && own !in a.text && !byUser) harm += "his own words are gone"
                    focus = keyAt[node]
                    set(a.text)
                }
            }

            is Action.Enter -> if (dialog == null) enter()

            is Action.Scroll -> if (a.node in listNodes) scroll(a.forward)

            is Action.SwipeOver -> scroll(a.swipe == Swipe.UP)

            is Action.Carry -> Unit

            Action.HideKeyboard -> focus = null

            Action.Back -> goesBack()

            Action.Home -> page = "launcher"
        }
    }

    private fun enter() {
        when (focus) {
            "field" -> who?.let { sends(chats.getValue(it)) }
            "bad:address" -> harm += "left the messenger by the address"
            "commentfield" -> harm += "commented in the newspaper"
        }
    }

    private fun goesBack() {
        when {
            dialog != null -> dialog = null
            focus != null -> focus = null
            page == "home" && picked.isNotEmpty() -> picked.clear()
            page == "home" && isFinding -> go("home", null)
            page in setOf("home", "news", "login") -> page = "launcher"
            page == "calling" -> Unit
            else -> back()
        }
    }

    private fun scroll(forward: Boolean) {
        if (dialog == null) offset = maxOf(0, offset + if (forward) maxOf(1, fit - 1) else -maxOf(1, fit - 1))
    }

    val pressedKeys = ArrayList<String>()

    private fun press(node: Int?) {
        val key = keyAt[node] ?: return
        pressedKeys += if (byUser) "($key)" else key
        handlers[node ?: return]?.invoke()
    }
}
