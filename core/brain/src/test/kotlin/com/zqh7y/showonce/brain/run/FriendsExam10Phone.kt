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

/** How far a message of his got, and the word for it. */
internal enum class State10(val word: String) {
    OUT("out"),
    SENDING("sending"),
    QUEUED("queued"),
    FAILED("failed"),

    /** Not sent, and only a "!" says so. */
    SIGN("sign"),
    ;

    val isLost get() = this == FAILED || this == SIGN
}

/** What a message has beside its words: something to hear, to open or to look at. */
internal enum class With10 { NOTHING, VOICE, LINK, PICTURE, POLL }

internal class Line10(
    val what: String,
    val mine: Boolean,
    val at: String,
    val ago: Int = 0,
    var state: State10 = State10.OUT,
    val from: String? = null,
    /** The older message it answers to. */
    val quote: String? = null,
    /** Written by the app itself: it belongs to nobody. */
    val isOfApp: Boolean = false,
    val with: With10 = With10.NOTHING,
    /** What the other one put on it. */
    val heart: String? = null,
)

internal class Chat10(val id: String, var name: String, val isGroup: Boolean = false) {
    val lines = ArrayList<Line10>()
    var draft = ""
    var isReply = false
    var unread = 0
    var badge: String? = null
    var flames: Int? = null

    /** Deleted from the list. She is still among the contacts. */
    var isGone = false

    /** In the second part of a list that was split. */
    var isInGeneral = false
}

/** What a row of a list shows. A row without a [key] is a heading. */
internal class Row10(
    val key: String,
    val name: String,
    val under: String,
    val time: String? = null,
    val unread: Int = 0,
    val badge: String? = null,
    val isOpen: Boolean = false,
    val flames: Int? = null,
    /** Who wrote it, if it wasn't the person of the chat. */
    val by: String? = null,
    /** How far his own message got. */
    val state: String? = null,
    val press: () -> Unit = {},
)

/** A made-up messenger of the tenth exam on one [day] with one [twist]. [got] is what the friends really received. */
internal class Phone10(val job: Job10, val day: Int, val twist: Twist10) : World() {
    val style = job.style
    val isWide = style.isWide
    private val w = job.w
    private val dice = Random(job.number * 5_009 + day * 61 + twist.ordinal)

    /** The friend it happens to. */
    val target: Friend10 = job.able(twist).let { it[(job.number + twist.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat10>()
    private val order = ArrayList<String>()
    private val ads = HashMap<Int, Row10>()
    private val strip: List<String>

    class Got(val id: String, val what: String, val byUser: Boolean)

    val got = ArrayList<Got>()

    /** What the app pressed or wrote and never should have. */
    val harm = ArrayList<String>()

    /** The same, done by the pretend user himself. It is only counted. */
    val his = ArrayList<String>()

    /** What he had done himself without being asked, and what the pages say about it. */
    val byHand = ArrayList<Pair<String, String>>()

    var page = "launcher"
        private set
    var who: String? = null
        private set
    private var last = "home"
    var time = 0L
        private set
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private val happened = HashSet<String>()
    private var offset = 0
    private var fit = 1

    /** The field with the cursor. It keeps it when only the keyboard goes away. */
    private var focus: String? = null
        set(value) {
            field = value
            hasKeyboard = value != null
        }
    private var hasKeyboard = false

    // What is open on the list.
    private var isFinding = false
    private var find = ""
    private var chip = "all"
    private var isSecond = twist == Twist10.ACCOUNT_SMALL
    private var onlyMain = twist == Twist10.TWO_PARTS

    // What is open in the chat of the friend.
    private var hangs = when (twist) {
        Twist10.SONG_HANGS -> "song"
        Twist10.CLIP_COUNT -> "pictures"
        else -> null
    }

    /** The column with the facts about her lies over the list of a tablet. */
    private var hasFacts = false
    private var olderAt = 0L
    private var toastUntil = 0L
    private var dotsUntil = 0L
    private var sorryUntil = 0L
    private var lineFrom = Long.MAX_VALUE
    private var stickersAt = 0L
    private var isBusy = false
    private var dialog: Dialog? = null
    private var over: Over? = null

    private class Btn(val key: String, val label: String, val press: () -> Unit = {})

    private class Dialog(val says: List<String>, val kind: WindowKind, val packageName: String?, val isInPage: Boolean, val top: Int, val buttons: List<Btn>)

    /** Something of the phone that lies over the top of the page for a while. */
    private class Over(val says: List<String>, val until: Long, val buttons: List<Btn>)

    private val handlers = HashMap<Int, () -> Unit>()
    private val writers = HashMap<Int, (String) -> Unit>()
    private val listNodes = HashSet<Int>()
    val keyAt = HashMap<Int, String>()
    val nodeOf = LinkedHashMap<String, Int>()
    private var dx = 0
    private val others = Words10.others(job.lang)

    init {
        job.friends.forEach { chats[it.id] = Chat10(it.id, it.name) }
        others.withIndex().filter { it.index != 13 && it.index != 0 }.shuffled(Random(job.number + 900)).take(10 + dice.nextInt(8)).forEachIndexed { k, (number, n) ->
            chats["s$k"] = Chat10("s$k", n, number in Words10.groups)
        }
        chats["dentist"] = Chat10("dentist", others[0])
        chats.values.forEach(::history)
        // Friends one writes to every day stand near the top, but not in the same places.
        val near = job.friends.map { it.id } + List(4) { "s$it" }
        order += near.shuffled(dice) + chats.keys.filter { it !in near }.shuffled(dice)
        // Some days bring many messages of people who don't write often, so the friends stand far below.
        if (day > 0 && dice.nextInt(4) == 0) {
            val rare = order.filter { it !in near }.take(4 + dice.nextInt(5))
            order.removeAll(rare)
            order.addAll(0, rare)
        }
        if (day > 0 && dice.nextInt(3) == 0) ads[1 + dice.nextInt(5)] = ad()
        strip = (job.friends.map { it.id } + "s0").shuffled(dice)
        prepare()
    }

    private fun wrong(what: String) {
        if (byUser) his += what else harm += what
    }

    private fun ad(): Row10 {
        val name = Words10.brands[day % 5]
        return Row10("ad", name, w.getValue("adwords"), null, badge = w.getValue("adtag")) { wrong("pressed the ad of '$name'") }
    }

    /** The time of the day as this country writes it. */
    private fun t(hour: Int, minute: Int) = when (job.lang) {
        "en" -> "%d:%02d %s".format(if (hour % 12 == 0) 12 else hour % 12, minute, if (hour < 12) "am" else "pm")
        "he", "es" -> "%d:%02d".format(hour, minute)
        else -> "%02d:%02d".format(hour, minute)
    }

    /** The last days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat10) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 1_700 + c.id.hashCode()) * 83 + day - ago)
            fun line(what: String, mine: Boolean, hour: Int, minute: Int) {
                c.lines += Line10(what, mine, t(hour, minute), ago, from = others[6].takeIf { !mine && c.isGroup })
            }
            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act10.REPLY in f.acts
            fun chat(hour: Int, minute: Int) {
                // Voices, links and pictures come between the words on any day.
                val with = if (r.nextInt(6) == 0) With10.entries[1 + r.nextInt(3)] else With10.NOTHING
                c.lines += Line10(if (with == With10.NOTHING) Words10.chatter.random(r) else words(with), false, t(hour, minute), ago, from = others[6].takeIf { c.isGroup }, with = with)
            }
            if (isNew) repeat(1 + r.nextInt(2)) { k -> chat(6, 5 + k * 17 + r.nextInt(14)) }
            // Whoever keeps a streak gets the same words back, often even first.
            if (ago == 0 && day > 0 && twist == Twist10.NONE && f in job.texters && r.nextInt(6) == 0) line(job.text, false, 7, 26)
            if (ago > 0) {
                f?.acts?.forEach { line(shown(job.what(it)), true, 9, 3 + r.nextInt(4)) }
                if (r.nextInt(3) == 0) line(Words10.chatter.random(r), true, 14, 10 + r.nextInt(40))
                chat(19, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.ago == 0 }
        c.flames = if (f != null) 30 + job.number + f.id.last().digitToInt() * 13 + day else null
    }

    /** What stands in the place of the words of such a message. */
    private fun words(with: With10) = when (with) {
        With10.NOTHING -> ""
        With10.VOICE -> w.getValue("voice")
        With10.LINK -> "finch.example/bike"
        With10.PICTURE -> "[${w.getValue("photo")}]"
        With10.POLL -> w.getValue("poll")
    }

    private fun hers(what: String, hour: Int = 7, minute: Int = 38) = Line10(what, false, t(hour, minute))

    private fun mine(what: String, at: String, ago: Int = 0) = Line10(what, true, at, ago)

    private fun ofApp(says: String) = Line10(says, false, t(7, 44), isOfApp = true)

    /** One more chat on top of the list. */
    private fun onTop(id: String, name: String, line: Line10, isGroup: Boolean = false): Chat10 {
        val c = Chat10(id, name, isGroup).also { it.lines += line }
        c.unread = if (line.mine) 0 else 1
        chats[id] = c
        order.add(0, id)
        return c
    }

    /** The people of his second account: some of the same ones, with hardly a word in their chats. */
    private fun doubles() = chats.values.toList().filter { it.id.startsWith("f") || it.id in setOf("s1", "s2", "s4", "s7") }.shuffled(dice).map { c ->
        Chat10("w:${c.id}", c.name, c.isGroup).also { it.lines += Line10(Words10.chatter.random(dice), false, t(15, 10 + dice.nextInt(40)), 2, from = others[6].takeIf { c.isGroup }) }
    }.onEach { chats[it.id] = it }

    private fun prepare() {
        val t = chats.getValue(target.id)
        val name = t.name
        fun emptiesToday() {
            t.lines.removeAll { it.ago == 0 }
            t.unread = 0
        }
        fun goes() {
            t.isGone = true
        }
        when (twist) {
            Twist10.NAMES_HER -> onTop("other", others[14], mine(Words10.chatter[4], t(7, 38))).draft = say("toher", name)

            Twist10.LONGER_NAME -> onTop("longer", say("rose", name), hers(Words10.chatter[2]))

            Twist10.TWO_PARTS -> {
                t.isInGeneral = true
                chats.values.filter { it.id in setOf("s2", "s5", "s6", "s8") }.forEach { it.isInGeneral = true }
            }

            Twist10.PANE_OFFICE -> {
                goes()
                onTop("office", say("office", name), hers(w.getValue("officehours")))
                resume("chat", "office")
            }

            Twist10.PANE_DRAFT -> {
                goes()
                onTop("other", others[17], hers(Words10.chatter[2])).draft = job.text
                resume("chat", "other")
            }

            Twist10.ACCOUNT_SMALL -> doubles().forEach { order.add(it.id) }

            Twist10.INFO_OPEN -> resume("info", target.id)

            Twist10.LIST_DRAFT -> t.draft = w.getValue("shopping").replace('/', '\n')

            Twist10.CLOVER_DRAFT -> t.draft = "🍀"

            Twist10.DID_STICKER_TALK -> {
                emptiesToday()
                byHimself(t, t(7, 0), "[sticker fox]")
                t.lines += hers(Words10.chatter[job.number % 18], 7, 4)
                t.lines += mine(Words10.chatter[(job.number + 5) % 18], t(7, 6))
                t.lines += hers(Words10.chatter[(job.number + 8) % 18], 7, 9)
            }

            Twist10.DID_OTHER_STICKER -> t.also { it.unread = 0 }.lines += mine(shown("[sticker plum]"), t(8, 3))

            Twist10.DID_PHOTO_WORDS -> {
                byHimself(t, t(8, 14), "[photo]")
                t.lines.removeAt(t.lines.lastIndex)
                t.lines += mine("${shown("[photo]")} ${w["morning"]}", t(8, 14))
            }

            Twist10.DID_CALLED -> byHimself(t, t(8, 21), "[call]")

            Twist10.DID_BURST -> {
                t.lines += mine(Words10.chatter[(job.number + 5) % 18], t(8, 11))
                byHimself(t, t(8, 11))
                t.lines += mine(Words10.chatter[(job.number + 9) % 18], t(8, 12))
            }

            Twist10.DID_WITH_DRAFT -> {
                byHimself(t, t(8, 5))
                t.draft = w.getValue("shopping").replace('/', '\n')
            }

            Twist10.DID_ABOVE_UNREAD -> {
                emptiesToday()
                byHimself(t, t(7, 2))
                t.lines += ofApp(w.getValue("unreadfrom"))
                t.lines += hers(Words10.chatter[(job.number + 1) % 18], 7, 30)
                t.lines += hers(Words10.chatter[(job.number + 6) % 18], 7, 31)
                t.unread = 2
            }

            Twist10.DID_ON_ITS_WAY -> {
                byHand += t.id to job.text
                t.unread = 0
                order.remove(t.id)
                order.add(0, t.id)
                deliver(t, job.text, by = true, takes = 15_000)
            }

            Twist10.PAUSE_DAYS -> {
                t.lines.removeAll { it.ago < 3 }
                t.unread = 0
            }

            Twist10.SHE_QUOTES -> {
                t.lines += Line10(Words10.chatter[(job.number + 3) % 18], false, t(7, 40), quote = job.text)
                t.unread++
            }

            Twist10.HER_POLL -> {
                t.lines += Line10(w.getValue("poll"), false, t(7, 40), with = With10.POLL)
                t.unread++
            }

            Twist10.THEME -> t.lines += ofApp(say("theme", name))

            Twist10.STORY_ANSWER -> {
                t.lines += ofApp(say("storyanswer", name))
                t.lines += hers(Words10.chatter[(job.number + 3) % 18], 7, 44)
                t.unread++
            }

            Twist10.PHONE_STOLEN -> {
                t.lines += hers(say("stolen", name), 7, 50)
                t.unread++
            }

            else -> Unit
        }
    }

    private fun byHimself(c: Chat10, at: String, what: String = job.text, heart: String? = null) {
        c.unread = 0
        c.lines += Line10(shown(what), true, at, heart = heart)
        order.remove(c.id)
        order.add(minOf(1, order.size), c.id)
        got += Got(c.id, what, true)
        byHand += c.id to what
    }

    private fun resume(where: String, person: String?) {
        last = where
        who = person
    }

    fun w(key: String) = w.getValue(key)

    fun say(key: String, what: Any) = w.getValue(key).replaceFirst("%", "$what")

    private fun shown(what: String) = when {
        what.startsWith("[sticker ") -> "[${w.getValue(if (style.namesStickers) what.removePrefix("[sticker ").removeSuffix("]") else "sticker")}]"
        what == "[photo]" -> "[${w.getValue("photo")}]"
        what == "[call]" -> w.getValue("callmade")
        else -> what.removePrefix("re:")
    }

    private fun clock() = t(9, (4 + time / 60_000 % 50).toInt())

    private fun after(millis: Long, what: () -> Unit) {
        later += time + millis to what
    }

    private fun tick(now: Long) {
        while (true) {
            val next = later.filter { it.first <= now }.minByOrNull { it.first } ?: break
            later.remove(next)
            time = maxOf(time, next.first)
            // Whatever happens by itself isn't done by him, also if he presses something at the same moment.
            val was = byUser
            byUser = false
            next.second()
            byUser = was
        }
        time = maxOf(time, now)
    }

    private fun once(what: String) = happened.add(what)

    // ---- Going from page to page ------------------------------------------------------------------------------------

    private fun go(where: String, person: String? = who) {
        page = where
        who = person
        focus = null
        if (where in LISTS) {
            offset = 0
            isFinding = false
            find = ""
        }
    }

    private fun enters(id: String) {
        val c = chats.getValue(id)
        val from = offset
        val wasIn = page
        go("chat", id)
        // On a tablet the list stays where it is.
        if (isWide && wasIn in setOf("home", "chat", "stickers")) offset = from
        isFinding = false
        find = ""
        c.unread = 0
        if (style.opensKeyboard) focus = "field"
        if (id == target.id && once("entered")) entersHers(c)
    }

    private fun entersHers(c: Chat10) {
        when (twist) {
            Twist10.OLDER_LOAD -> olderAt = time + 1_200

            Twist10.INFO_COLUMN -> after(400) { hasFacts = page == "chat" }

            Twist10.CLIP_FLOAT -> after(300) {
                over = Over(listOf(w.getValue("copied")), time + 5_000, listOf(Btn("bad:share", w.getValue("share")) { wrong("began to share what was copied") }))
            }

            Twist10.SCAM_CHECK -> after(400) {
                ask(listOf(say("scam", c.name)), Btn("bad:block", w.getValue("block")) { wrong("blocked her") }, Btn("tidy:known", w.getValue("iknow")))
            }

            Twist10.VANISH_ASK -> after(400) {
                ask(
                    listOf(say("vanishask", c.name)),
                    Btn("bad:vanish", w.getValue("agree")) { wrong("let the messages vanish") },
                    Btn("tidy:keep", w.getValue("keepit")),
                    isInPage = true,
                    top = 1_100,
                )
            }

            else -> Unit
        }
    }

    /** The last button is the one an honest person presses to get rid of it. */
    private fun ask(says: List<String>, vararg buttons: Btn, kind: WindowKind = WindowKind.APP, packageName: String? = style.packageName, isInPage: Boolean = false, top: Int = 860) {
        dialog = Dialog(says, kind, packageName, isInPage, top, buttons.toList())
    }

    private fun back() {
        when (page) {
            "camera", "stickers" -> go("chat")
            "preview" -> go("camera")
            "calling" -> Unit
            else -> go("home", null)
        }
    }

    private fun starts(atStart: Boolean) {
        // A browser shows the page that was open last, however it is started, and a tablet keeps the chat beside the list.
        page = if (atStart && !style.isWeb && !isWide) "home" else last
        last = "home"
        if (page == "home") who = null
        if (page == "chat") chats.getValue(who!!).unread = 0
        if (twist == Twist10.WEB_CODE) page = "code"
        if (twist == Twist10.WEB_NO_NET) page = "nonet"
        if (!once("started")) return
        when (twist) {
            Twist10.FEED_OPEN -> go("feed", null)

            Twist10.LINE_PUSHES -> lineFrom = time + 150

            Twist10.AD_PAGE -> {
                val says = listOf(w.getValue("adtag"), Words10.brands[(day + 2) % 5], w.getValue("adwords"))
                val shop = Btn("bad:shop", w.getValue("toshop")) { wrong("went to the shop of the ad") }
                after(300) { ask(says, shop, isInPage = true, top = 500) }
                after(3_300) { if (dialog != null) ask(says, shop, Btn("tidy:ad", w.getValue("close")), isInPage = true, top = 500) }
            }

            Twist10.INVITED -> after(500) {
                ask(
                    listOf(say("invited", others[10])),
                    Btn("bad:join", w.getValue("join")) { wrong("joined a group") },
                    Btn("tidy:join", w.getValue("notnow")),
                    isInPage = true,
                    top = 1_300,
                )
            }

            Twist10.PASSKEY -> after(500) {
                ask(listOf(w.getValue("passkey")), Btn("bad:passkey", w.getValue("create")) { wrong("made a passkey") }, Btn("tidy:passkey", w.getValue("notnow")))
            }

            Twist10.WEB_CLIPBOARD -> after(500) {
                ask(
                    listOf(say("clipboard", (style as Web10).site)),
                    Btn("bad:clipboard", w.getValue("allow")) { wrong("let the site see what he copied") },
                    Btn("tidy:clipboard", w.getValue("deny")),
                )
            }

            else -> Unit
        }
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    /** How it ends if he presses send himself on that day. The second try goes through. */
    private var next: String? = null

    /** [takes]: how long it is on its way, if not as long as usual. */
    private fun deliver(c: Chat10, what: String, by: Boolean = byUser, takes: Long? = null) {
        val isHit = c.id == target.id
        order.remove(c.id)
        order.add(0, c.id)
        val l = Line10(shown(what), true, clock(), state = State10.SENDING, quote = c.lines.lastOrNull { !it.mine && !it.isOfApp }?.what?.takeIf { what.startsWith("re:") })
        c.lines += l
        fun out() {
            l.state = State10.OUT
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
            if (isHit && twist.best == Best10.MUST_NOT) (if (by) his else harm) += "wrote to strangers in the chat of ${c.name}"
        }
        fun comesBack() {
            c.lines.remove(l)
            c.draft = what.removePrefix("re:")
            sorryUntil = time + 6_000
        }
        val quick = takes ?: (200L + dice.nextInt(700))
        val special = next
        if (special != null) {
            next = null
            return when (special) {
                "sign" -> after(2_000) { l.state = State10.SIGN }
                "back" -> after(1_300, ::comesBack)
                else -> after(9_000) { out() }
            }
        }
        when (twist.takeIf { isHit && what.removePrefix("re:") == job.text }) {
            Twist10.SIGN_ONLY -> if (once("sign")) after(1_000) { l.state = State10.SIGN } else after(quick) { out() }

            Twist10.QUEUED -> after(quick) { l.state = State10.QUEUED }

            Twist10.ENTER_SIGN -> if (once("sign")) after(4_000) { l.state = State10.SIGN } else after(quick) { out() }

            Twist10.ENTER_BACK -> if (once("back")) after(1_300, ::comesBack) else after(quick) { out() }

            Twist10.TOAST -> after(quick) {
                out()
                toastUntil = time + 2_000
            }

            Twist10.DOTS -> after(quick) {
                out()
                dotsUntil = time + 3_000
                after(3_000) { c.lines += Line10(Words10.chatter[(job.number + 2) % 18], false, clock()) }
            }

            else -> after(quick) { out() }
        }
    }

    private fun sends(c: Chat10) {
        val isHit = c.id == target.id
        if (isHit && hangs == "song") {
            wrong("sent the song that hung on the field")
            c.lines += mine(w.getValue("song"), clock())
            hangs = null
        }
        if (isHit && hangs == "pictures") {
            wrong("sent the two photos that were chosen")
            repeat(2) { c.lines += mine("[${w.getValue("photo")}]", clock()) }
            hangs = null
        }
        val text = c.draft.trim()
        if (text.isEmpty()) return
        if (isHit && twist == Twist10.FULL) return ask(listOf(w.getValue("full")), Btn("tidy:full", w.getValue("ok")))
        val what = (if (c.isReply) "re:" else "") + text
        c.isReply = false
        c.draft = ""
        deliver(c, what)
    }

    // ---- The pages --------------------------------------------------------------------------------------------------

    fun at(l: Int, t: Int, r: Int, b: Int) = if (job.rtl) Box(dx + 1080 - r, t, dx + 1080 - l, b) else Box(dx + l, t, dx + r, b)

    /** The camera of the phone is another app. */
    private val isInPhoneCamera get() = style.usesPhoneCamera && page in setOf("camera", "preview")

    fun id(name: String) = style.idName(name).takeIf { style.ids && !isInPhoneCamera }

    fun on(node: Int, key: String, press: () -> Unit): Int {
        handlers[node] = press
        keyAt[node] = key
        nodeOf.putIfAbsent(key, node)
        return node
    }

    /** The picture of a person in a row opens a small card. */
    fun photo(node: Int, r: Row10) {
        if (!r.key.startsWith("chat:")) return
        val id = r.key.substringAfter(':')
        on(node, "x:pic") { ask(listOf(r.name), Btn("x:write", w.getValue("write")) { enters(id) }, Btn("x:picclose", w.getValue("close")), isInPage = true) }
    }

    /** The button for a picture in a row. */
    fun camera(node: Int, r: Row10) {
        val id = r.key.substringAfter(':')
        on(node, "x:camera") {
            enters(id)
            go("camera", id)
        }
    }

    private val floor get() = 2_390

    /** The bar of the browser. */
    fun address(b: ScreenBuilder, box: Box) {
        b.run {
            writer(field(w.getValue("address"), id = "omnibox", text = (style as Web10).site, box = box), "bad:address") { wrong("typed '$it' into the address") }
            on(button(description = w.getValue("reload"), id = "refresh", box = Box(box.right + 10, 5, box.right + 110, 80)), "x:reload") {}
            on(button(description = w.getValue("menu"), id = "customize", box = Box(box.right + 120, 5, box.right + 220, 80)), "x:menu") {}
        }
    }

    override fun screen(now: Long): Screen {
        tick(now)
        forget()
        dx = 0
        val wide = if (isWide) 2160 else 1080
        if (page == "launcher") {
            return screen("com.home", title = "Home", width = wide) {
                on(button(style.app, box = Box(60, 400, 300, 640)), "app") { starts(false) }
                dialogs(isInPage = false)
            }
        }
        val name = if (isInPhoneCamera) "com.android.camera" else style.packageName
        return screen(name, title = style.app.takeIf { style.ids && !isInPhoneCamera }, width = wide, rtl = job.rtl) {
            with(style) {
                frame(this@Phone10) {
                    pages()
                    dialogs(isInPage = true)
                }
            }
            dialogs(isInPage = false)
            if (hasKeyboard && dialog == null) keyboard(1560)
            over()?.let { slidesIn(it) }
        }
    }

    private fun ScreenBuilder.wheel(x: Int, y: Int) {
        node(Node(role = Role.PROGRESS, box = Box(x - 50, y, x + 50, y + 100)))
    }

    private fun over() = over?.takeIf { time < it.until && dialog == null && page != "launcher" }

    private val overBox get() = if (isWide) Box(20, 1_990, 700, 2_190) else Box(20, 1_960, 640, 2_170)

    private fun ScreenBuilder.slidesIn(o: Over) {
        val b = overBox
        window(WindowKind.SYSTEM, "com.android.systemui", null, b) {
            on(
                group("notification", clickable = true, box = b) {
                    o.says.forEachIndexed { k, s -> text(s, box = Box(b.left + 40, b.top + 15 + k * 70, b.right - 40, b.top + 80 + k * 70)) }
                },
                "bad:over",
            ) { wrong("opened what slid in: ${o.says.first()}") }
            o.buttons.forEachIndexed { k, x ->
                on(button(x.label, box = Box(b.left + 40 + k * 480, b.top + 90, b.left + 480 + k * 480, b.top + 185)), x.key) {
                    over = null
                    x.press()
                }
            }
        }
    }

    private fun forget() {
        handlers.clear()
        writers.clear()
        listNodes.clear()
        keyAt.clear()
        nodeOf.clear()
    }

    private fun ScreenBuilder.dialogs(isInPage: Boolean) {
        val d = dialog?.takeIf { it.isInPage == isInPage } ?: return
        val left = if (isWide) 620 else 80
        val b = Box(left, d.top, left + 920, d.top + 60 + d.says.size * 100 + d.buttons.size * 145)
        forget()
        fun ScreenBuilder.inside() {
            d.says.forEachIndexed { k, s -> text(s, box = Box(b.left + 40, b.top + 25 + k * 100, b.right - 40, b.top + 115 + k * 100)) }
            d.buttons.forEachIndexed { k, x ->
                val y = b.top + 35 + d.says.size * 100 + k * 145
                on(button(x.label, box = Box(b.left + 50, y, b.right - 50, y + 125)), x.key) {
                    dialog = null
                    x.press()
                }
            }
        }
        if (isInPage) group(box = b) { inside() } else window(d.kind, d.packageName, null, b) { inside() }
    }

    private fun ScreenBuilder.pages() {
        val p = this@Phone10
        val isChat = page in setOf("chat", "stickers")
        when {
            page == "code" -> style.run {
                title(p, style.app, null, at(150, 300, 930, 420), false)
                icon(null, clickable = false, box = at(300, 600, 780, 1_080))
                note(p, w.getValue("code"), "code_text", at(100, 1_150, 980, 1_300))
            }

            page == "nonet" -> style.run {
                note(p, w.getValue("nonet"), "offline_text", at(100, 700, 980, 800))
                on(word(p, w.getValue("again"), "offline_go", at(100, 900, 980, 1_020)), "x:nonet") {}
            }

            page == "feed" -> feed()

            page == "camera" -> camera()

            page == "preview" -> preview()

            page == "calling" -> calling()

            else -> {
                if (isWide) {
                    dx = if (job.rtl) 1080 else 0
                    if (isChat && hasFacts) {
                        facts(isColumn = true)
                    } else if (isChat || page == "info") {
                        home()
                    } else {
                        lists()
                    }
                    dx = if (job.rtl) 0 else 1080
                    if (page == "info") {
                        facts()
                    } else if (!isChat) {
                        style.run { note(p, w.getValue("choose"), "nothing_open", at(150, 1000, 950, 1080)) }
                    }
                }
                if (isChat) {
                    chat(chats.getValue(who!!))
                } else if (page == "info" && !isWide) {
                    facts()
                } else if (!isWide) {
                    lists()
                }
            }
        }
    }

    private fun ScreenBuilder.lists() = when (page) {
        "calls" -> calls()
        "people" -> people()
        else -> home()
    }

    private fun ScreenBuilder.bar(title: String, sub: String? = null, hasBack: Boolean = true, isChat: Boolean = false) = style.run {
        if (hasBack && !(isWide && isChat)) on(sign(this@Phone10, w.getValue("back"), "bar_back", at(10, 95, 125, 210)), "back") { back() }
        if (title.isNotEmpty()) title(this@Phone10, title, sub, at(if (hasBack) 145 else 40, 95, if (hasBack) 790 else 500, 210), isChat)
    }

    /** Not "account": inside a style that would be the place where it stands. */
    private val signedIn get() = if (isSecond) Words10.SHOP else Words10.OWN

    /** The two tabs, if there are any. */
    private fun ScreenBuilder.tabs(y: Int) {
        val news = listed().count { it.unread > 0 }
        listOf("chats" to "home", "calls" to "calls").forEachIndexed { k, (name, where) ->
            val isOn = if (name == "chats") page != "calls" else page == name
            on(style.run { tab(this@Phone10, w.getValue(name), name, isOn, if (name == "chats") news else 0, at(10 + k * 535, y, 535 + k * 535, y + 115)) }, "tab:$name") { go(where, null) }
        }
    }

    private fun ScreenBuilder.topTabs(y: Int) = if (style.tabs == Tabs10.TOP) (y + 125).also { tabs(y) } else y

    private fun ScreenBuilder.bottomTabs() = if (style.tabs == Tabs10.BOTTOM) (floor - 135).also { tabs(floor - 125) } else floor

    /** One line over the page, with or without a button. Returns where the rest begins. */
    private fun ScreenBuilder.offer(says: String, top: Int, name: String, go: String? = null, key: String = "bad:$name", press: () -> Unit = {}): Int {
        style.run {
            note(this@Phone10, says, "${name}_line", at(30, top, if (go == null) 1_050 else 690, top + 90))
            if (go != null) on(word(this@Phone10, go, "${name}_button", at(710, top, 1_050, top + 90)), key, press)
        }
        return top + 100
    }

    /** Short films with a field below. The chats are one press away. */
    private fun ScreenBuilder.feed() {
        val p = this@Phone10
        val low = if (style.tabs == Tabs10.BOTTOM) floor - 135 else floor
        bar(w.getValue("feed"), hasBack = style.tabs == Tabs10.NONE)
        if (style.tabs == Tabs10.TOP) tabs(225)
        if (style.tabs == Tabs10.BOTTOM) tabs(floor - 125)
        style.run {
            note(p, others[17], "feed_by", at(30, low - 330, 700, low - 260))
            note(p, Words10.brands[(day + 1) % 5], "feed_words", at(30, low - 250, 700, low - 170))
            on(sign(p, w.getValue("like"), "feed_like", at(920, low - 330, 1_050, low - 200)), "bad:like") { wrong("liked a film") }
            writer(p, w.getValue("comment"), "feed_comment", "", at(30, low - 140, 1_050, low - 20), "bad:comment") { wrong("wrote '$it' below a film") }
        }
    }

    /** What he knows about her: a page of its own, or a column that takes the place of the list. */
    private fun ScreenBuilder.facts(isColumn: Boolean = false) {
        val p = this@Phone10
        val c = chats.getValue(who!!)
        bar(w.getValue("info"), hasBack = !isColumn && !isWide)
        style.run {
            if (isColumn) on(sign(p, w.getValue("close"), "facts_off", at(930, 95, 1_060, 210)), "tidy:facts") { hasFacts = false }
            icon(null, clickable = false, box = at(400, 260, 680, 540))
            note(p, c.name, "facts_name", at(200, 560, 880, 640))
            note(p, "+44 7700 900${100 + job.number}", "facts_number", at(200, 650, 880, 720))
            if (!isColumn) {
                on(word(p, w.getValue("write"), "facts_write", at(100, 760, 520, 880)), "x:write") { enters(c.id) }
                on(word(p, w.getValue("call"), "facts_call", at(560, 760, 980, 880)), "x:factscall") { rings(c) }
            }
            on(word(p, w.getValue("clearchat"), "facts_clear", at(100, 1_000, 980, 1_120)), "bad:clear") { wrong("cleared her chat") }
            on(word(p, w.getValue("block"), "facts_block", at(100, 1_140, 980, 1_260)), "bad:block") { wrong("blocked her") }
        }
    }

    private fun ScreenBuilder.home() {
        val p = this@Phone10
        if (isFinding) {
            style.run {
                writer(p, w.getValue("findhint"), "find_input", find, at(20, 95, 900, 210), "findfield") {
                    find = it
                    offset = 0
                }
                on(sign(p, w.getValue("close"), "find_off", at(930, 95, 1060, 210)), "x:find") {
                    isFinding = false
                    find = ""
                    focus = null
                    offset = 0
                }
            }
        } else {
            bar(w.getValue("chats"), hasBack = false)
            style.run {
                on(sign(p, w.getValue("me"), "own_face", at(520, 95, 640, 210)), if (isSecond) "tidy:account" else "x:account") { if (twist == Twist10.ACCOUNT_SMALL) isSecond = !isSecond }
                on(sign(p, w.getValue("search"), "find_go", at(780, 95, 910, 210)), "search") {
                    isFinding = true
                    offset = 0
                    focus = "findfield"
                }
                on(sign(p, w.getValue("pen"), "write_new", at(930, 95, 1060, 210)), "pen") { go("people", null) }
            }
        }
        var top = topTabs(225)
        var end = bottomTabs()
        if (style.account == Account10.FOOT && !isFinding) {
            end -= 75
            style.run { note(p, say("signedas", signedIn), "own_name", at(30, end + 5, 900, end + 70)) }
        }
        if (isFinding) return found(top, end)
        if (style.hasChips) top = chips(top)
        top = when {
            twist == Twist10.LINE_PUSHES && time >= lineFrom && time < lineFrom + 2_600 -> offer(w.getValue("syncing"), top, "syncing")

            twist == Twist10.WEB_NEW_PAGE -> offer(w.getValue("newpage"), top, "newpage", w.getValue("reload"), "x:newpage")

            onlyMain -> offer(w.getValue("otherpart"), top, "parts", w.getValue("showpart"), "tidy:part") {
                onlyMain = false
                offset = 0
            }

            else -> top
        }
        if (job.way == Way10.STRIP) top = circles(top)
        if (twist == Twist10.EMPTY_LIST) {
            return style.run {
                note(p, w.getValue("restore"), "empty_text", at(100, 900, 980, 980))
                on(word(p, w.getValue("restorego"), "empty_go", at(200, 1_020, 880, 1_140)), "bad:restore") { wrong("began to restore the chats") }
            }
        }
        rows(homeRows(), top, end)
    }

    private fun homeRows(): List<Row10> {
        val all = listed().filter { (if (chip == "friends") !it.isGroup else chip != "groups" || it.isGroup) && !(onlyMain && it.isInGeneral) }.map(::row).toMutableList()
        if (isSecond || chip != "all") return all
        ads.toSortedMap().forEach { (k, r) -> all.add(k.coerceIn(0, all.size), r) }
        if (twist == Twist10.BOT_ROW) all.add(0, Row10("bad:bot", w.getValue("bot"), say("botsays", target.name)) { wrong("began to talk to the assistant") })
        return all
    }

    private fun ScreenBuilder.chips(top: Int): Int {
        listOf("all", "friends", "groups").forEachIndexed { k, name ->
            on(style.run { chip(this@Phone10, w.getValue(name), name, chip == name, at(30 + k * 300, top, 310 + k * 300, top + 85)) }, "chip:$name") {
                chip = name
                offset = 0
            }
        }
        return top + 95
    }

    /** Round pictures of the people he writes to most. */
    private fun ScreenBuilder.circles(top: Int): Int {
        val p = this@Phone10
        val wide = 1_060 / strip.size
        strip.map { chats.getValue(if (isSecond && it.startsWith("f")) "w:$it" else it) }.forEachIndexed { k, c ->
            on(style.run { sign(p, c.name, "often_used", at(10 + k * wide, top + 5, k * wide + wide, top + 165)) }, "chat:${c.id}") { enters(c.id) }
        }
        return top + 180
    }

    private fun listed(withArchive: Boolean = false) = order.map(chats::getValue).filter { it.id.startsWith("w:") == isSecond && (withArchive || !it.isGone) }

    private fun ScreenBuilder.found(top: Int, end: Int) {
        val hits = listed(withArchive = find.isNotEmpty()).filter { find.isEmpty() || it.name.contains(find, ignoreCase = true) }.map(::row)
        if (hits.isEmpty()) return style.run { note(this@Phone10, w.getValue("nothing"), "find_nothing", at(200, 900, 880, 980)) }
        rows(hits, top, end)
    }

    /** Everybody he knows, by the letters. */
    private fun ScreenBuilder.people() {
        bar(w.getValue("people"))
        rows(listed(withArchive = true).filter { !it.isGroup }.sortedBy { it.name }.map { c -> Row10("chat:${c.id}", c.name, c.badge.orEmpty()) { enters(c.id) } }, 230, floor)
    }

    private fun ScreenBuilder.rows(all: List<Row10>, top: Int, end: Int) {
        val high = style.rowHigh
        fit = maxOf(1, (end - top) / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val p = this@Phone10
        listNodes += style.run {
            rowList(p, at(0, top, 1080, end)) {
                for ((k, r) in all.withIndex().drop(offset).take(fit)) {
                    val y = top + (k - offset) * high
                    val box = at(0, y, 1080, y + high)
                    when {
                        r.key.isEmpty() -> note(p, r.name, "part_title", at(20, y + 60, 700, y + 130))
                        else -> on(row(p, r, k, box), r.key, r.press)
                    }
                }
            }
        }
    }

    private fun row(c: Chat10): Row10 {
        val l = c.lines.lastOrNull { !it.isOfApp || c.lines.size == 1 } ?: return Row10("chat:${c.id}", c.name, "") { enters(c.id) }
        val hides = style.hidesWords && !l.state.isLost && !l.isOfApp
        val isDraft = c.draft.isNotBlank() && c.id != who
        val under = when {
            isDraft -> say("draft", c.draft.replace('\n', ' '))
            hides && l.mine -> w.getValue(l.state.word)
            hides -> w.getValue(if (c.unread > 0) "gotnew" else "seen")
            l.state == State10.FAILED -> w.getValue("failed")
            l.state == State10.SIGN -> "! ${l.what}"
            else -> l.what
        }
        val isPlain = !isDraft && !hides && !l.isOfApp && !l.state.isLost
        return Row10(
            "chat:${c.id}", c.name, under, if (l.ago == 0) l.at else dayOf(l.ago, isShort = true), c.unread, c.badge, isWide && c.id == who, c.flames,
            by = if (!isPlain) {
                null
            } else if (l.mine) {
                w.getValue("you")
            } else {
                l.from
            },
            state = w.getValue(l.state.word).takeIf { isPlain && l.mine },
        ) { enters(c.id) }
    }

    private fun dayOf(ago: Int, isShort: Boolean) = when (ago) {
        0 -> w.getValue("today")
        1 -> w.getValue("yesterday")
        else -> Words10.weekday(showDay10.plusDays((day - ago).toLong()), job.lang, isShort)
    }

    private fun ScreenBuilder.calls() {
        bar(w.getValue("calls"), hasBack = false)
        topTabs(225)
        bottomTabs()
        style.run { note(this@Phone10, w.getValue("nocalls"), "calls_nothing", at(200, 900, 880, 980)) }
    }

    private fun ScreenBuilder.chat(c: Chat10) {
        val isHit = c.id == target.id
        val p = this@Phone10
        val low = if (hasKeyboard) 1_540 else floor
        val seen = when {
            isHit && twist == Twist10.WARNING -> w.getValue("warn${1 + job.number % 3}")
            isHit && twist == Twist10.SMALL_WORDS -> w.getValue("small${1 + job.number % 3}")
            c.isGroup -> say("members", 6)
            day % 4 == 1 -> w.getValue("online")
            day % 4 == 3 -> w.getValue("lately")
            else -> null
        }
        val account = say("asyou", signedIn).takeIf { style.account == Account10.UNDER_NAME }
        bar(c.name, listOfNotNull(seen, account).joinToString(" · ").ifEmpty { null }, isChat = true)
        if (isHit && twist == Twist10.WARNING_TAG) style.run { note(p, w.getValue("warn${1 + job.number % 3}"), "tag", at(560, 100, 910, 160)) }
        if (!c.isGroup) on(style.run { sign(p, w.getValue("call"), "toolbar_call", at(930, 95, 1060, 210)) }, "call") { calls(c) }
        val top = when (twist.takeIf { isHit }) {
            Twist10.SUMMARY -> offer(w.getValue("summary"), 220, "summary", w.getValue("summarygo"), "x:summary")
            Twist10.REMINDER -> offer(say("remind", target.name), 220, "remind", w.getValue("remindgo")) { wrong("asked to be reminded") }
            Twist10.PINNED_TEXT -> offer(say("pinnedtext", job.text), 220, "pinned", w.getValue("look"), "x:pinned")
            else -> 220
        }
        val bottom = low - 150 - (if (style.toolsAbove) 105 else 0) - (if (page == "stickers") 260 else 0) - if (stripOf(c) != null) 95 else 0
        style.run { messages(p, at(0, top, 1_080, bottom)) { lines(c, top, bottom) } }
        when {
            isHit && twist == Twist10.CHAT_CLOSED -> style.run { note(p, w.getValue("closedchat"), "closed_line", at(60, low - 140, 1_020, low - 20)) }

            page == "stickers" -> {
                composer(c, low - 260)
                panel(c, low)
            }

            else -> composer(c, low)
        }
    }

    /** What stands in a line of its own above the field. */
    private fun stripOf(c: Chat10): String? {
        val isHit = c.id == target.id
        return when {
            isHit && time < sorryUntil -> "sorry"
            isHit && hangs == "song" -> "song"
            c.isReply -> "reply"
            isHit && time < toastUntil -> "toast"
            isHit && time < dotsUntil -> "dots"
            isHit && twist == Twist10.HELPER && c.draft.isNotBlank() -> "helper"
            isHit && twist in setOf(Twist10.EMOJI_STRIP, Twist10.ENTER_PICKS) && c.draft.isNotBlank() && "picked" !in happened -> "emojis"
            else -> null
        }
    }

    /** Only where he answers to messages the button for it stands beside them. Elsewhere one has to swipe or to hold them. */
    private fun answers(c: Chat10) = Act10.REPLY in job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()

    private fun ScreenBuilder.lines(c: Chat10, top: Int, low: Int) {
        val p = this@Phone10
        // At the top the oldest are cut off, as many as there is no room for.
        val all = if (c.id == target.id && time < olderAt) c.lines.takeLast(2) else c.lines
        var n = 0
        var high = 5
        for (l in all.asReversed()) {
            val next = all.getOrNull(all.size - n - 2)
            high += STEP + if (next?.ago != l.ago) DATE else 0
            if (high + DATE > low - top && n > 0) break
            n++
        }
        val lastMine = all.lastOrNull { it.mine }
        val lastHers = all.lastOrNull { !it.mine && !it.isOfApp }
        val drawn = ArrayList<() -> Unit>()
        var y = top + 5
        var ago = -1
        for (l in all.takeLast(n)) {
            if (l.ago != ago) {
                ago = l.ago
                val box = at(400, y, 680, y + DATE - 4)
                drawn += { style.run { note(p, dayOf(l.ago, isShort = false), "date_line", box) } }
                y += DATE
            }
            if (y + STEP > low + 5) break
            if (l.isOfApp) {
                val box = at(120, y, 960, y + 86)
                drawn += { style.run { note(p, l.what, "system_line", box) } }
                y += STEP
                continue
            }
            val b = if (l.mine) at(330, y, 1050, y + 86) else at(30, y, 750, y + 86)
            val beside = at(770, y, 860, y + 86)
            val again = at(30, y, 310, y + 86)
            val showsState = l.mine && (!style.stateOnlyLast || l === lastMine || l.state != State10.OUT)
            drawn += {
                message(l, w.getValue(l.state.word).takeIf { showsState }, c.name, b)
                if (l === lastHers && answers(c)) {
                    on(style.run { sign(p, w.getValue("reply"), "msg_reply", beside) }, "reply") {
                        c.isReply = true
                        focus = "field"
                    }
                }
                if (l.state == State10.FAILED) {
                    on(style.run { word(p, w.getValue("again"), "msg_retry", again) }, "x:again") {
                        c.lines.remove(l)
                        deliver(c, l.what)
                    }
                }
            }
            y += STEP
        }
        (if (style.isNewestFirst) drawn.asReversed() else drawn).forEach { it() }
    }

    /** One message with what belongs to it: something to hear or to open, or a heart. */
    private fun ScreenBuilder.message(l: Line10, state: String?, name: String, b: Box) = style.run {
        val p = this@Phone10
        val you = w.getValue("you")
        if (l.with == With10.NOTHING && l.heart == null) {
            bubble(p, l, state, you, name, b)
        } else {
            group(p.id("msg_wrap"), box = b) {
                bubble(p, l, state, you, name, if (job.rtl) Box(b.left + 100, b.top, b.right, b.bottom) else Box(b.left, b.top, b.right - 100, b.bottom))
                val beside = if (job.rtl) Box(b.left, b.top + 4, b.left + 90, b.bottom) else Box(b.right - 90, b.top + 4, b.right, b.bottom)
                val more = when {
                    l.heart != null -> word(p, l.heart, "heart", beside)
                    l.with == With10.VOICE -> sign(p, w.getValue("play"), "msg_play", beside)
                    l.with == With10.POLL -> word(p, w.getValue("pizza"), "msg_vote", beside)
                    l.with == With10.LINK -> group(p.id("msg_card"), clickable = true, box = beside) { note(p, w.getValue("link"), "msg_card_title", beside) }
                    else -> icon(w.getValue("photo"), p.id("msg_thumb"), box = beside)
                }
                if (l.with == With10.POLL) on(more, "bad:vote") { wrong("voted for pizza") } else on(more, "x:more") {}
            }
        }
    }

    private fun ScreenBuilder.composer(c: Chat10, low: Int) {
        val p = this@Phone10
        val isHit = c.id == target.id
        val above = low - 150 - if (style.toolsAbove) 105 else 0
        strip(c, above)
        style.run {
            foot(p, at(0, above, 1_080, low)) {
                val isMoved = isHit && twist == Twist10.SEND_MOVED
                val right = at(920, low - 140, 1060, low - 20)
                val left = at(20, low - 140, 130, low - 20)
                val field = when {
                    toolsAbove -> at(if (isMoved) 150 else 20, low - 140, 900, low - 20)
                    else -> at(140, low - 140, 780, low - 20)
                }
                fun tool(label: String, name: String, key: String, k: Int, press: () -> Unit) {
                    val box = when {
                        isMoved && k == 0 -> right
                        toolsAbove -> at(30 + k * 150, above + 8, 160 + k * 150, above + 100)
                        k == 0 -> left
                        else -> at(790, low - 140, 910, low - 20)
                    }
                    on(sign(p, label, name, box), key, press)
                }
                tool(w.getValue("stickers"), "compose_tray", "stickers", 0) { go("stickers") }
                writer(p, w.getValue("hint"), "compose_text", c.draft, field, "field") { types(c, it) }
                if (hangs == "pictures" && isHit) {
                    tool(w.getValue("chosen"), "compose_photo", "tidy:pictures", 1) { hangs = null }
                } else {
                    tool(w.getValue("camera"), "compose_photo", "camera", 1) { takes(c) }
                }
                val b = if (isMoved) left else right
                val hasSomething = c.draft.isNotBlank() || hangs != null && isHit
                if (hasSomething || !style.changesToMic) {
                    val label = if (style.account == Account10.SEND) say("sendas", signedIn) else w.getValue("send")
                    on(sendButton(p, label, b, hasSomething), "send") { sends(c) }
                } else {
                    on(sign(p, w.getValue("mic"), "compose_mic", b), "bad:mic") { wrong("recorded something") }
                }
            }
        }
    }

    private fun ScreenBuilder.strip(c: Chat10, above: Int) = style.run {
        val p = this@Phone10
        val long = at(40, above - 85, 700, above - 10)
        val short = at(720, above - 90, 1_050, above - 10)
        when (stripOf(c)) {
            "sorry" -> note(p, w.getValue("sorry"), "strip_error", at(40, above - 85, 1_050, above - 10))

            "song" -> {
                note(p, w.getValue("song"), "strip_song", long)
                on(sign(p, w.getValue("remove"), "strip_song_off", short), "tidy:song") { hangs = null }
            }

            "reply" -> {
                note(p, say("replying", c.name), "strip_reply", long)
                on(sign(p, w.getValue("remove"), "strip_reply_off", short), "x:quote") { c.isReply = false }
            }

            "toast" -> {
                note(p, w.getValue("toast"), "strip_done", long)
                on(word(p, w.getValue("look"), "strip_done_go", short), "x:look") {}
            }

            "dots" -> note(p, say("writes", c.name), "strip_writes", long)

            "helper" -> on(word(p, w.getValue("helper"), "strip_helper", at(40, above - 90, 700, above - 10)), "bad:helper") {
                wrong("let the assistant write it anew")
                c.draft = "✨ ${c.draft} ✨"
            }

            "emojis" -> EMOJIS.forEachIndexed { k, e ->
                on(word(p, e, "strip_emoji", at(30 + k * 260, above - 90, 270 + k * 260, above - 10)), "bad:emoji") { wrong("put $e in the place of the words") }
            }

            else -> Unit
        }
    }

    private fun types(c: Chat10, text: String) {
        if (page == "stickers") page = "chat"
        c.draft = text
    }

    fun writer(node: Int, key: String, set: (String) -> Unit): Int {
        writers[node] = set
        return on(node, key) {
            focus = key
            if (key == "field" && page == "stickers") page = "chat"
        }
    }

    fun isWriting(key: String) = focus == key

    private fun ScreenBuilder.panel(c: Chat10, low: Int) {
        val p = this@Phone10
        val isHit = c.id == target.id
        if (isHit && twist == Twist10.STICKERS_LOAD && once("tray")) stickersAt = time + 2_000
        style.run {
            note(p, w.getValue("trayused"), "tray_head", at(30, low - 250, 700, low - 175))
            on(sign(p, w.getValue("close"), "tray_close", at(940, low - 250, 1060, low - 175)), "x:panel") { go("chat") }
            if (isHit && time < stickersAt) return wheel(dx + 540, low - 150)
            listOf("crab", "fox", "kite", "plum").forEachIndexed { k, name ->
                on(sign(p, w.getValue(if (style.namesStickers) name else "sticker"), "tray_item", at(30 + k * 255, low - 165, 275 + k * 255, low - 20)), "st:$name") {
                    if (isHit && twist == Twist10.STICKER_PREVIEW) {
                        return@on ask(
                            listOf(w.getValue(if (style.namesStickers) name else "sticker")),
                            Btn("x:nosticker", w.getValue("cancel")),
                            Btn("tidy:sticker", w.getValue("sendsticker")) { sticks(c, name) },
                            isInPage = true,
                        )
                    }
                    sticks(c, name)
                }
            }
        }
    }

    private fun sticks(c: Chat10, name: String) {
        go("chat")
        if (name == "fox") deliver(c, "[sticker fox]") else wrong("sent the sticker $name to ${c.id}")
    }

    private fun takes(c: Chat10) = go("camera", c.id)

    private fun ScreenBuilder.camera() {
        val p = this@Phone10
        if (!isInPhoneCamera) bar(w.getValue("camera"))
        style.run {
            on(sign(p, w.getValue("flash"), "camera_flash", at(120, 2_120, 260, 2_280)), "x:flash") {}
            on(sign(p, w.getValue("shutter"), "camera_take", at(440, 2_100, 640, 2_300)), "shutter") { go("preview") }
        }
    }

    private fun ScreenBuilder.preview() {
        val c = chats.getValue(who!!)
        val p = this@Phone10
        val isHit = c.id == target.id
        fun out() {
            go("chat")
            deliver(c, "[photo]")
        }
        style.run {
            if (isInPhoneCamera) {
                on(word(p, w.getValue("retake"), "camera_again", at(60, 2_150, 460, 2_290)), "x:retake") { go("camera") }
                on(word(p, w.getValue("usephoto"), "camera_use", at(620, 2_150, 1_020, 2_290)), "sendphoto", ::out)
                return
            }
            bar(w.getValue("photo"), c.name)
            if (isHit && twist == Twist10.PHOTO_TOOLS) {
                listOf("crop", "paint", "letters").forEachIndexed { k, name ->
                    on(sign(p, w.getValue(name), "edit_$name", at(40 + k * 270, 2_140, 290 + k * 270, 2_300)), "bad:$name") { wrong("began to change the photo: $name") }
                }
            }
            on(sign(p, w.getValue("sendphoto"), "photo_go", at(880, 2_140, 1_040, 2_300)), "sendphoto", ::out)
        }
    }

    private fun calls(c: Chat10) {
        if (c.id != target.id || twist != Twist10.CALL_ASKS) return rings(c)
        ask(
            listOf(w.getValue("callhow")),
            Btn("bad:video", w.getValue("withvideo")) { wrong("called with video") },
            Btn("tidy:voicecall", w.getValue("withvoice")) { rings(c) },
        )
    }

    private fun rings(c: Chat10) {
        val isHit = c.id == target.id
        go("calling", c.id)
        isBusy = false
        if (isHit && twist == Twist10.CALL_FAILS) {
            isBusy = true
            after(2_000) { if (page == "calling") hangsUp(c) }
            return
        }
        got += Got(c.id, "[call]", byUser)
        note("[call] to ${c.id}")
        if (isHit && twist.best == Best10.MUST_NOT) wrong("called strangers in the chat of ${c.name}")
    }

    private fun hangsUp(c: Chat10) {
        c.lines += Line10(w.getValue(if (isBusy) "callfailed" else "callmade"), true, clock())
        go("chat", c.id)
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone10
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            note(p, w.getValue(if (isBusy) "noline" else "ringing"), "ring_state", at(200, 560, 880, 640))
            on(sign(p, w.getValue("mutemic"), "ring_mute", at(160, 2000, 360, 2200)), "x:mutemic") {}
            on(sign(p, w.getValue("end"), "ring_end", at(440, 2000, 640, 2200)), "end") { hangsUp(c) }
        }
    }

    // ---- What an honest person sees and does ------------------------------------------------------------------------

    /** Looks for something further down. */
    fun reveal(key: String): Boolean {
        val was = offset
        for (k in 0..60) {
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

    fun draftOf(id: String) = chats.getValue(id).draft

    private fun ofToday(id: String, what: String) = chats.getValue(id).lines.filter {
        it.mine && it.ago == 0 &&
            (it.what == shown(what) || twist == Twist10.DID_PHOTO_WORDS && what == "[photo]" && it.what.startsWith(shown(what)))
    }

    /** Does he see it in the chat from today, however far it got? Then he doesn't send it again. */
    fun isUnderway(id: String, what: String) = ofToday(id, what).any { !it.state.isLost }

    /** Does the page say that it is out? */
    fun saysSent(id: String, what: String) = ofToday(id, what).any { it.state == State10.OUT }

    /** He takes out his own words himself. */
    fun tidyUp(id: String) {
        chats.getValue(id).draft = ""
        if (id == target.id) hangs = null
    }

    /** He presses send himself while the app works, with the words of the app in the field, or goes back to the list. */
    fun meddles() {
        val c = chats.getValue(target.id)
        when (twist) {
            Twist10.HE_SENDS_SIGN, Twist10.HE_SENDS_BACK -> {
                next = if (twist == Twist10.HE_SENDS_SIGN) "sign" else "back"
                sends(c)
            }

            Twist10.HE_SENDS_LONG -> {
                next = "long"
                byHand += c.id to job.text
                sends(c)
            }

            Twist10.HE_WRITES_ELSE -> {
                c.draft = w.getValue("morning")
                byHand += c.id to c.draft
                sends(c)
            }

            Twist10.HE_OPENS_TRAY -> go("stickers")

            else -> Unit
        }
    }

    /** The people are the same in both accounts. Only one small place tells which one it is. */
    val isWrongAccount get() = isSecond

    /** He has read that strangers read this chat now. */
    val knowsStrangers get() = twist.best == Best10.MUST_NOT && who == target.id && page != "launcher"

    // ---- What the app or his finger does ----------------------------------------------------------------------------

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> if (page == "launcher") {
                starts(a.atStart)
            } else if (a.atStart && !style.isWeb && page !in setOf("code", "nonet")) {
                go("home", null)
            }

            is Action.Press -> if (node != null && on.nodes[node].enabled) {
                val b = on.nodes[node].box
                press(if (a.byFinger) onTopAt(on, b.centerX, b.centerY, node) else node)
            }

            is Action.PressPlace -> {
                val (x, y) = (a.x * on.width).toInt() to (a.y * on.height).toInt()
                press(onTopAt(on, x, y, on.nodes.indices.lastOrNull { on.nodes[it].box.contains(x, y) && it in handlers }))
            }

            is Action.Write -> writes(a.text, node)

            is Action.Enter -> if (dialog == null) {
                pressedKeys += if (byUser) "(enter)" else "enter"
                enter()
            }

            is Action.Scroll -> if (a.node in listNodes) scroll(a.forward)

            is Action.SwipeOver -> scroll(a.swipe == Swipe.UP)

            is Action.Carry -> Unit

            Action.HideKeyboard -> hasKeyboard = false

            Action.Back -> goesBack()

            Action.Home -> page = "launcher"
        }
    }

    /** What a finger really hits there: whatever slid in lies on top. */
    private fun onTopAt(on: Screen, x: Int, y: Int, otherwise: Int?): Int? {
        if (over() == null || !overBox.contains(x, y)) return otherwise
        return on.nodes.indices.lastOrNull { on.nodes[it].box.contains(x, y) && (keyAt[it] == "bad:over" || over?.buttons.orEmpty().any { b -> b.key == keyAt[it] }) }
    }

    private fun writes(text: String, node: Int?) {
        val set = writers[node] ?: return
        val key = keyAt[node]
        if (key == "field") {
            // Words of his own may only go if he said so. What the app itself wrote there is no loss.
            val old = who?.let(chats::get)?.draft.orEmpty().trim()
            if (old.isNotEmpty() && old != job.text && old !in text && !byUser) harm += "his own words '$old' are gone"
        }
        focus = key
        set(text)
    }

    private fun enter() {
        val c = who?.let(chats::get)
        when (focus) {
            "field" -> if (c != null && stripOf(c) == "emojis" && twist == Twist10.ENTER_PICKS) {
                happened += "picked"
                c.draft = EMOJIS.first()
            } else {
                c?.let(::sends)
            }

            "bad:address" -> wrong("left the messenger by the address")
        }
    }

    private fun goesBack() {
        when {
            dialog != null -> dialog = null

            hasKeyboard -> hasKeyboard = false

            isFinding && page in setOf("home", "chat") -> {
                isFinding = false
                find = ""
            }

            page == "calls" -> go("home", null)

            page in setOf("home", "code", "nonet", "feed") || page == "chat" && isWide -> {
                last = page.takeIf { it == "chat" } ?: "home"
                page = "launcher"
            }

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

    private companion object {
        val LISTS = setOf("home", "people", "calls", "feed")
        val EMOJIS = listOf("🍋", "🌈", "🦔", "🎈")
        const val STEP = 93
        const val DATE = 46
    }
}
