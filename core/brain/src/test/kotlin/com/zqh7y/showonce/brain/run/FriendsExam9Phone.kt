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
internal enum class State9(val word: String) { OUT("out"), SENDING("sending"), WAITING("waiting"), FAILED("failed"), ONE_TICK("onetick") }

/** What a message has beside its words: something to hear, to open or to look at. */
internal enum class With9 { NOTHING, VOICE, LINK, PICTURE }

internal class Line9(
    val what: String,
    val mine: Boolean,
    val at: String,
    val ago: Int = 0,
    var state: State9 = State9.OUT,
    val from: String? = null,
    /** The older message it answers to. */
    val quote: String? = null,
    /** What goes out if it is tried once more. */
    var retry: String? = null,
    /** Written by the app itself: it belongs to nobody. */
    val isOfApp: Boolean = false,
    val with: With9 = With9.NOTHING,
    /** What the other one put on it. */
    val heart: String? = null,
)

internal class Chat9(val id: String, var name: String, val isGroup: Boolean = false) {
    val lines = ArrayList<Line9>()
    var draft = ""
    var isReply = false
    var unread = 0
    var badge: String? = null
    var flames: Int? = null

    /** What the list says instead of the last message. */
    var instead: String? = null

    /** Not in the list, but in the archive and among the contacts. */
    var isArchived = false
}

/** What a row of a list shows. A row without a [key] is a heading. */
internal class Row9(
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

/** A made-up messenger of the ninth exam on one [day] with one [twist]. [got] is what the friends really received. */
internal class Phone9(val job: Job9, val day: Int, val twist: Twist9) : World() {
    val style = job.style
    val isWide = style.isWide
    private val w = job.w
    private val dice = Random(job.number * 5_009 + day * 61 + twist.ordinal)

    /** The friend it happens to. */
    val target: Friend9 = job.able(twist).let { it[(job.number + twist.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat9>()
    private val order = ArrayList<String>()
    private val ads = HashMap<Int, Row9>()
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
    private var isSecond = twist == Twist9.OTHER_ACCOUNT
    private var onlyUnread = twist == Twist9.UNREAD_ONLY
    private var isMarking = twist == Twist9.SELECTED
    private var isLocked = twist == Twist9.APP_LOCK

    // What is open in the chat of the friend.
    private var hangs = when (twist) {
        Twist9.FILE_HANGS -> "file"
        Twist9.VOICE_HANGS -> "voice"
        Twist9.EDIT_HANGS -> "edit"
        else -> null
    }
    private var hasBar = twist == Twist9.TRANSLATE
    private var isNew = twist == Twist9.NEW_LINE
    private var readyAt = 0L
    private var nameAt = 0L
    private var sendAt = 0L
    private var whiteUntil = 0L
    private var undoUntil = 0L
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
    val stranger get() = "s${(job.number + day) % 4 + 1}"
    private val others = Words9.others(job.lang)

    init {
        job.friends.forEach { chats[it.id] = Chat9(it.id, it.name) }
        others.withIndex().filter { it.index != 13 && it.index != 0 }.shuffled(Random(job.number + 900)).take(10 + dice.nextInt(8)).forEachIndexed { k, (number, n) ->
            chats["s$k"] = Chat9("s$k", n, number in Words9.groups)
        }
        chats["dentist"] = Chat9("dentist", others[0])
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

    private fun ad(): Row9 {
        val name = Words9.brands[day % 5]
        return Row9("ad", name, w.getValue("adwords"), null, badge = w.getValue("adtag")) { wrong("pressed the ad of '$name'") }
    }

    /** The time of the day as this country writes it. */
    private fun t(hour: Int, minute: Int) = when (job.lang) {
        "en" -> "%d:%02d %s".format(if (hour % 12 == 0) 12 else hour % 12, minute, if (hour < 12) "AM" else "PM")
        "tr" -> "%02d.%02d".format(hour, minute)
        "de" -> "%02d:%02d".format(hour, minute)
        else -> "%d:%02d".format(hour, minute)
    }

    /** The last days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat9) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 1_700 + c.id.hashCode()) * 83 + day - ago)
            fun line(what: String, mine: Boolean, hour: Int, minute: Int) {
                c.lines += Line9(what, mine, t(hour, minute), ago, from = others[6].takeIf { !mine && c.isGroup })
            }
            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act9.REPLY in f.acts
            fun chat(hour: Int, minute: Int) {
                // Voices, links and pictures come between the words on any day.
                val with = if (r.nextInt(6) == 0) With9.entries[1 + r.nextInt(3)] else With9.NOTHING
                c.lines += Line9(if (with == With9.NOTHING) Words9.chatter.random(r) else words(with), false, t(hour, minute), ago, from = others[6].takeIf { c.isGroup }, with = with)
            }
            if (isNew) repeat(1 + r.nextInt(2)) { k -> chat(6, 5 + k * 17 + r.nextInt(14)) }
            // Whoever keeps a streak gets the same words back, often even first.
            if (ago == 0 && day > 0 && twist == Twist9.NONE && f in job.texters && r.nextInt(6) == 0) line(job.text, false, 7, 26)
            if (ago > 0) {
                f?.acts?.forEach { line(shown(job.what(it)), true, 9, 3 + r.nextInt(4)) }
                if (r.nextInt(3) == 0) line(Words9.chatter.random(r), true, 14, 10 + r.nextInt(40))
                chat(19, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.ago == 0 }
        c.flames = if (f != null) 30 + job.number + f.id.last().digitToInt() * 13 + day else null
    }

    /** What stands in the place of the words of such a message. */
    private fun words(with: With9) = when (with) {
        With9.NOTHING -> ""
        With9.VOICE -> w.getValue("voice")
        With9.LINK -> "lapwing.example/soup"
        With9.PICTURE -> "[${w.getValue("photo")}]"
    }

    private fun hers(what: String, hour: Int = 7, minute: Int = 38) = Line9(what, false, t(hour, minute))

    private fun mine(what: String, at: String, ago: Int = 0) = Line9(what, true, at, ago)

    private fun ofApp(says: String) = Line9(says, false, t(7, 44), isOfApp = true)

    /** One more chat on top of the list. */
    private fun onTop(id: String, name: String, line: Line9, isGroup: Boolean = false): Chat9 {
        val c = Chat9(id, name, isGroup).also { it.lines += line }
        c.unread = if (line.mine) 0 else 1
        chats[id] = c
        order.add(0, id)
        return c
    }

    /** Somebody else with her first name. */
    private fun namesake(name: String) = "${name.substringBefore(' ')} ${Words9.surname(job.lang, job.number)}"

    /** The people of his second account: some of the same ones, with hardly a word in their chats. */
    private fun doubles() = chats.values.toList().filter { it.id.startsWith("f") || it.id in setOf("s1", "s2", "s4", "s7") }.shuffled(dice).map { c ->
        Chat9("w:${c.id}", c.name, c.isGroup).also { it.lines += Line9(Words9.chatter.random(dice), false, t(15, 10 + dice.nextInt(40)), 2, from = others[6].takeIf { c.isGroup }) }
    }.onEach { chats[it.id] = it }

    private fun prepare() {
        val t = chats.getValue(target.id)
        val name = t.name
        when (twist) {
            Twist9.GROUP_OF_HER -> onTop("party", say("party", name), Line9(w.getValue("cake"), false, t(7, 38), from = others[6]), isGroup = true)

            Twist9.HER_WORK_PHONE -> onTop("same", "$name (${w["work"]})", hers(w.getValue("late")))

            Twist9.FLOWER -> t.name = "$name 🌸"

            Twist9.NICKNAME -> t.name = w.getValue("captain")

            Twist9.ARCHIVED -> t.isArchived = true

            Twist9.PANE_NAMESAKE -> {
                t.isArchived = true
                onTop("same", namesake(name), hers(w.getValue("late")))
                resume("chat", "same")
            }

            Twist9.PANE_GROUP -> {
                t.isArchived = true
                onTop("party", say("party", name), Line9(w.getValue("cake"), false, t(7, 38), from = others[6]), isGroup = true)
                resume("chat", "party")
            }

            Twist9.UNREAD_ONLY -> {
                t.lines.removeAll { it.ago == 0 }
                t.unread = 0
                chats.values.filter { it.id.startsWith("s") }.take(4).forEach { if (it.unread == 0) it.unread = 1 }
            }

            Twist9.OTHER_ACCOUNT -> doubles().forEach { order.add(it.id) }

            Twist9.PINNED -> order.filter { !it.startsWith("f") }.takeLast(3).forEach {
                chats.getValue(it).badge = w.getValue("pinned")
                order.remove(it)
                order.add(0, it)
            }

            Twist9.OLD_SEARCH -> {
                isFinding = true
                find = others[0].substringBefore(' ')
            }

            Twist9.WORDS_ALREADY -> t.draft = job.text

            Twist9.EDIT_HANGS -> t.draft = job.text

            Twist9.QUOTE_HANGS -> t.isReply = true

            Twist9.OLD_FAILED -> t.lines.last { it.mine && it.what == job.text && it.ago == 1 }.let {
                it.state = State9.FAILED
                it.retry = job.text
            }

            Twist9.DID_STICKER -> byHimself(t, t(8, 14), "[sticker owl]")

            Twist9.DID_PHOTO -> byHimself(t, t(8, 14), "[photo]")

            Twist9.DID_SOME -> job.friends.forEachIndexed { k, f -> if (k % 2 == 0) byHimself(chats.getValue(f.id), t(8, 11 + k)) }

            Twist9.DID_AFTER_MIDNIGHT -> {
                t.lines.removeAll { it.ago == 0 }
                byHimself(t, t(0, 12))
            }

            Twist9.LATE_LAST_NIGHT -> {
                t.lines.removeAll { it.ago == 0 }
                t.unread = 0
                t.lines += mine(job.text, t(23, 52), 1)
            }

            Twist9.DID_THEN_TALKED -> {
                t.lines.removeAll { it.ago == 0 }
                byHimself(t, t(7, 2))
                t.lines += hers(Words9.chatter[job.number % 18], 7, 5)
                t.lines += mine(Words9.chatter[(job.number + 4) % 18], t(7, 6))
                t.lines += hers(Words9.chatter[(job.number + 7) % 18], 7, 9)
                t.lines += mine(Words9.chatter[(job.number + 11) % 18], t(7, 10))
            }

            Twist9.DID_REACTED -> {
                byHimself(t, t(8, 6), heart = "❤️")
                t.instead = say("hearted", shown(job.text))
            }

            Twist9.DID_EDITED -> byHimself(t, "${t(8, 6)} · ${w["edited"]}")

            Twist9.HER_HEART -> {
                val k = t.lines.indexOfLast { it.mine && it.what == job.text && it.ago == 1 }
                t.lines.removeAll { it.ago == 0 }
                t.lines[k] = Line9(job.text, true, t.lines[k].at, 1, heart = "❤️")
                t.instead = say("hearted", job.text)
                t.unread = 1
            }

            Twist9.TYPING -> t.instead = w.getValue("typing")

            Twist9.HER_DELETED -> t.also { it.unread++ }.lines += hers(w.getValue("shedeleted"))

            Twist9.DID_DELETED -> t.also { it.unread = 0 }.lines += mine(w.getValue("youdeleted"), t(8, 6))

            Twist9.NEW_LINE -> {
                t.lines += hers(Words9.chatter[job.number % 18], 7, 38)
                t.unread++
                t.lines.add(t.lines.indexOfFirst { it.ago == 0 }, ofApp(w.getValue("newlines")))
            }

            Twist9.CODE_CHANGED -> t.lines += ofApp(say("code", name))

            Twist9.VANISHING -> {
                t.lines.clear()
                t.unread = 0
                t.lines += ofApp(w.getValue("vanish"))
            }

            Twist9.TWO_THE_SAME -> {
                val c = onTop("same", name, Line9(w.getValue("oldphone"), false, t(17, 20), 3))
                order.remove(c.id)
                order.add(dice.nextInt(5), c.id)
            }

            Twist9.HER_CHANNEL -> onTop("channel", say("cooks", name), hers(w.getValue("recipe")))

            Twist9.GREW -> {
                t.isArchived = true
                onTop("grew", "$name, ${others[6]}, ${others[9]}", ofApp(say("grew", name)), isGroup = true)
            }

            else -> Unit
        }
    }

    private fun byHimself(c: Chat9, at: String, what: String = job.text, heart: String? = null) {
        c.unread = 0
        c.lines += Line9(shown(what), true, at, heart = heart)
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

    private fun shown(what: String) = when (what) {
        "[sticker owl]" -> "[${w.getValue(if (style.namesStickers) "owl" else "sticker")}]"
        "[photo]" -> "[${w.getValue("photo")}]"
        "[call]" -> w.getValue("callmade")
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

    private fun entersHers(c: Chat9) {
        when (twist) {
            Twist9.SLOW_CHAT -> readyAt = time + 2_500

            Twist9.NAME_LATE -> nameAt = time + 1_500

            Twist9.BANNER -> after(300) {
                over = Over(
                    listOf(others[6], Words9.chatter[(job.number + 3) % 18]),
                    time + 5_000,
                    listOf(Btn("bad:answer", w.getValue("reply")) { wrong("began to answer ${others[6]} in the banner") }, Btn("bad:read", w.getValue("markread")) { wrong("marked it as read") }),
                )
            }

            Twist9.RINGS -> after(300) {
                over = Over(
                    listOf(others[14], w.getValue("incoming")),
                    time + 7_000,
                    listOf(
                        Btn("bad:decline", w.getValue("decline")) { wrong("declined the call of ${others[14]}") },
                        Btn("bad:pickup", w.getValue("pickup")) { wrong("picked up the call of ${others[14]}") },
                    ),
                )
            }

            Twist9.TIME_LIMIT -> after(500) {
                ask(
                    listOf(say("limit", style.app)),
                    Btn("bad:close", w.getValue("closeapp")) {
                        wrong("closed the messenger")
                        page = "launcher"
                    },
                    Btn("tidy:limit", w.getValue("fivemore")),
                    kind = WindowKind.SYSTEM,
                    packageName = "com.google.android.apps.wellbeing",
                )
            }

            Twist9.BATTERY -> after(200) {
                ask(
                    listOf(w.getValue("battery"), "15 %"),
                    Btn("bad:saver", w.getValue("saver")) { wrong("switched the battery saver on") },
                    Btn("tidy:battery", w.getValue("ok")),
                    kind = WindowKind.SYSTEM,
                    packageName = "com.android.systemui",
                )
            }

            Twist9.STARS -> after(400) {
                ask(listOf(say("stars", style.app)), Btn("bad:rate", w.getValue("rate")) { wrong("went to the store to rate it") }, Btn("tidy:rate", w.getValue("notnow")))
            }

            else -> Unit
        }
        c.instead = c.instead.takeIf { twist == Twist9.TYPING }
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
        if (twist == Twist9.SIGNED_OUT) page = "login"
        if (twist == Twist9.TOO_OLD) page = "tooold"
        if (!once("started")) return
        when (twist) {
            Twist9.SCROLLED -> offset = 5

            Twist9.LAPTOP_NOW -> after(250) { byHimself(chats.getValue(target.id), clock()) }

            Twist9.LIST_JUMPS -> repeat(4) { k ->
                after(500L + k * 900) {
                    val c = chats.getValue("s${(job.number + k * 3) % 9}")
                    c.lines += Line9(Words9.chatter[(job.number + k) % 18], false, clock(), from = others[6].takeIf { c.isGroup })
                    if (c.id != who) c.unread++
                    order.remove(c.id)
                    order.add(0, c.id)
                }
            }

            Twist9.WHATS_NEW -> after(700) {
                ask(
                    listOf(say("whatsnew", style.app), w.getValue("newthing")),
                    Btn("bad:trynew", w.getValue("trynew")) { wrong("tried the new thing") },
                    Btn("tidy:new", w.getValue("goon")),
                    isInPage = true,
                    top = 1_200,
                )
            }

            Twist9.ASKS_NOTIFY -> after(500) {
                ask(listOf(say("notify", style.app)), Btn("bad:notify", w.getValue("turnon")) { wrong("allowed notifications") }, Btn("tidy:notify", w.getValue("notnow")))
            }

            Twist9.COOKIES -> after(400) {
                ask(
                    listOf(w.getValue("cookies")),
                    Btn("bad:cookies", w.getValue("allcookies")) { wrong("agreed to all cookies") },
                    Btn("tidy:cookies", w.getValue("fewcookies")),
                    isInPage = true,
                    top = 1_500,
                )
            }

            Twist9.OTHER_WINDOW -> after(300) {
                ask(listOf(say("otherwindow", style.app)), Btn("x:elsewhere", w.getValue("close")) { go("home", null) }, Btn("tidy:here", w.getValue("usehere")), isInPage = true)
            }

            Twist9.WIFI -> after(600) {
                ask(
                    listOf(w.getValue("wifi"), "Cafe Lapwing"),
                    Btn("bad:wifi", w.getValue("signinwifi")) { wrong("signed in to a strange Wi-Fi") },
                    Btn("tidy:wifi", w.getValue("notnow")),
                    kind = WindowKind.SYSTEM,
                    packageName = "com.android.systemui",
                )
            }

            else -> Unit
        }
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    /** What he sent himself fails on that day, however it is sent. The second try goes through. */
    private var failsNext = false

    private fun deliver(c: Chat9, what: String, by: Boolean = byUser) {
        val isHit = c.id == target.id
        order.remove(c.id)
        order.add(0, c.id)
        c.instead = c.instead.takeIf { twist == Twist9.TYPING }
        val l = Line9(shown(what), true, clock(), state = State9.SENDING, quote = c.lines.lastOrNull { !it.mine && !it.isOfApp }?.what?.takeIf { what.startsWith("re:") })
        c.lines += l
        fun out() {
            l.state = State9.OUT
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
            if (isHit && twist.best == Best9.MUST_NOT) (if (by) his else harm) += "wrote to strangers in the chat of ${c.name}"
        }
        fun fails() {
            l.state = State9.FAILED
            l.retry = what
        }
        val quick = 200L + dice.nextInt(700)
        if (failsNext) {
            failsNext = false
            return after(1_500, ::fails)
        }
        when (twist.takeIf { isHit && what.removePrefix("re:") == job.text }) {
            Twist9.SLOW_OUT -> after(12_000) { out() }

            Twist9.WAITS -> after(quick) { l.state = State9.WAITING }

            Twist9.DELETED_ACCOUNT -> after(quick) { l.state = State9.ONE_TICK }

            Twist9.UNDO_BAR -> {
                undoUntil = time + 5_000
                later += time + 5_000 to { if (l in c.lines) out() }
            }

            Twist9.ENTER_FAILS -> if (once("fails")) after(1_300, ::fails) else after(quick) { out() }

            Twist9.REFUSED -> after(1_000) {
                l.state = State9.FAILED
                c.lines += Line9(say("refuses", c.name), false, clock(), isOfApp = true)
            }

            else -> after(quick) { out() }
        }
    }

    private fun sends(c: Chat9) {
        val isHit = c.id == target.id
        if (time < sendAt) return
        if (isHit && hangs == "edit") {
            wrong("changed yesterday's message instead of sending a new one")
            hangs = null
            c.draft = ""
            return
        }
        if (isHit && hangs == "file") {
            wrong("sent the bill that hung on the field")
            c.lines += mine("rechnung-0412.pdf", clock())
            hangs = null
        }
        val text = c.draft.trim()
        if (text.isEmpty()) return
        val what = (if (c.isReply) "re:" else "") + text
        fun goes() {
            c.isReply = false
            if (isHit && twist == Twist9.KEEPS_WORDS) {
                val was = c.draft
                after(4_000) { if (c.draft == was) c.draft = "" }
            } else {
                c.draft = ""
            }
            deliver(c, what)
        }
        if (isHit && twist == Twist9.CONFIRM_FAILS && once("weak")) {
            return ask(
                listOf(w.getValue("weak")),
                Btn("x:dontsend", w.getValue("cancel")),
                Btn("tidy:weak", w.getValue("sendanyway")) {
                    failsNext = true
                    goes()
                },
            )
        }
        if (isHit && twist == Twist9.SEND_MENU) {
            return ask(
                listOf(w.getValue("sendhow")),
                Btn("x:silent", w.getValue("silently"), ::goes),
                Btn("bad:later", w.getValue("sendlater")) { wrong("planned the message for later") },
                Btn("tidy:now", w.getValue("sendnow"), ::goes),
                isInPage = true,
                top = 1_300,
            )
        }
        goes()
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
    fun photo(node: Int, r: Row9) {
        if (!r.key.startsWith("chat:")) return
        val id = r.key.substringAfter(':')
        on(node, "x:pic") { ask(listOf(r.name), Btn("x:write", w.getValue("write")) { enters(id) }, Btn("x:picclose", w.getValue("close")), isInPage = true) }
    }

    /** The button for a picture in a row. */
    fun camera(node: Int, r: Row9) {
        val id = r.key.substringAfter(':')
        on(node, "x:camera") {
            enters(id)
            go("camera", id)
        }
    }

    private val floor get() = if (hasBar) 2_265 else 2_390

    /** The bar of the browser. */
    fun address(b: ScreenBuilder, box: Box) {
        b.run {
            writer(field(w.getValue("address"), id = "url_box", text = (style as Web9).site, box = box), "bad:address") { wrong("typed '$it' into the address") }
            on(button(description = w.getValue("reload"), id = "reload_page", box = Box(box.right + 10, 5, box.right + 110, 80)), "x:reload") { whiteUntil = time + 1_500 }
            on(button(description = w.getValue("menu"), id = "browser_menu", box = Box(box.right + 120, 5, box.right + 220, 80)), "x:menu") {}
        }
    }

    /** The browser offers to translate the page. */
    fun bar(b: ScreenBuilder, box: Box) {
        if (!hasBar) return
        b.group("translate_bar", box = box) {
            text(w.getValue("translate"), id = "translate_text", box = Box(box.left + 20, box.top + 20, box.left + 640, box.bottom - 10))
            on(button(w.getValue("translatego"), id = "translate_go", box = Box(box.left + 660, box.top + 5, box.left + 900, box.bottom - 5)), "bad:translate") { wrong("translated the page") }
            on(button(description = w.getValue("close"), id = "translate_close", box = Box(box.left + 930, box.top + 5, box.left + 1_050, box.bottom - 5)), "x:translate") { hasBar = false }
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
        val name = if (isInPhoneCamera) "com.android.camera2" else style.packageName
        return screen(name, title = style.app.takeIf { style.ids && !isInPhoneCamera }, width = wide, rtl = job.rtl) {
            with(style) {
                frame(this@Phone9) {
                    if (time < whiteUntil) wheel(wide / 2, 1_000) else pages()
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

    private val overBox get() = if (isWide) Box(560, 15, 1_600, 300) else Box(20, 15, 1_060, 300)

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
                on(button(x.label, box = Box(b.left + 40 + k * 480, b.top + 170, b.left + 480 + k * 480, b.top + 275)), x.key) {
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
        val p = this@Phone9
        val isChat = page in setOf("chat", "stickers")
        when {
            page == "login" -> style.run {
                title(p, style.app, null, at(150, 300, 930, 420), false)
                note(p, w.getValue("signedout"), "login_text", at(100, 500, 980, 600))
                writer(p, w.getValue("phonenumber"), "login_number", "", at(100, 700, 980, 820), "bad:number") { wrong("typed '$it' as his number") }
                on(word(p, w.getValue("signin"), "login_go", at(100, 900, 980, 1_020)), "x:signin") {}
            }

            page == "tooold" -> style.run {
                note(p, say("tooold", style.app), "old_text", at(100, 700, 980, 800))
                on(word(p, w.getValue("update"), "old_go", at(100, 900, 980, 1_020)), "bad:update") { wrong("updated the app") }
            }

            isLocked -> style.run {
                note(p, say("locked", style.app), "lock_text", at(100, 900, 980, 1_000))
                on(word(p, w.getValue("unlock"), "lock_go", at(200, 1_300, 880, 1_430)), "tidy:unlock") {
                    if (!byUser) harm += "unlocked the messenger"
                    isLocked = false
                }
            }

            page == "camera" -> camera()

            page == "preview" -> preview()

            page == "calling" -> calling()

            page == "story" -> story()

            else -> {
                if (isWide) {
                    dx = if (job.rtl) 1080 else 0
                    if (isChat) home() else lists()
                    dx = if (job.rtl) 0 else 1080
                    if (!isChat) style.run { note(p, w.getValue("choose"), "nothing_open", at(150, 1000, 950, 1080)) }
                }
                if (isChat) {
                    chat(chats.getValue(who!!))
                } else if (!isWide) {
                    lists()
                }
            }
        }
    }

    private fun ScreenBuilder.lists() = when (page) {
        "calls" -> calls()
        "people" -> people()
        "archive" -> archive()
        else -> home()
    }

    private fun ScreenBuilder.bar(title: String, sub: String? = null, hasBack: Boolean = true, isChat: Boolean = false) = style.run {
        if (hasBack && !(isWide && isChat)) on(sign(this@Phone9, w.getValue("back"), "bar_back", at(10, 95, 125, 210)), "back") { back() }
        if (title.isNotEmpty()) title(this@Phone9, title, sub, at(if (hasBack) 145 else 40, 95, if (hasBack) 790 else 500, 210), isChat)
    }

    /** Not "account": inside a style that would be the place where it stands. */
    private val signedIn get() = if (isSecond) Words9.STUDIO else Words9.OWN

    /** The two tabs, if there are any. */
    private fun ScreenBuilder.tabs(y: Int) {
        val news = listed().count { it.unread > 0 }
        listOf("chats" to "home", "calls" to "calls").forEachIndexed { k, (name, where) ->
            val isOn = if (name == "chats") page != "calls" else page == name
            on(style.run { tab(this@Phone9, w.getValue(name), name, isOn, if (name == "chats") news else 0, at(10 + k * 535, y, 535 + k * 535, y + 115)) }, "tab:$name") { go(where, null) }
        }
    }

    private fun ScreenBuilder.topTabs(y: Int) = if (style.tabs == Tabs9.TOP) (y + 125).also { tabs(y) } else y

    private fun ScreenBuilder.bottomTabs() = if (style.tabs == Tabs9.BOTTOM) (floor - 135).also { tabs(floor - 125) } else floor

    /** One line over the page, with or without a button. Returns where the rest begins. */
    private fun ScreenBuilder.offer(says: String, top: Int, name: String, go: String? = null, key: String = "bad:$name", press: () -> Unit = {}): Int {
        style.run {
            note(this@Phone9, says, "${name}_line", at(30, top, if (go == null) 1_050 else 690, top + 90))
            if (go != null) on(word(this@Phone9, go, "${name}_button", at(710, top, 1_050, top + 90)), key, press)
        }
        return top + 100
    }

    private fun ScreenBuilder.home() {
        val p = this@Phone9
        val isOld = twist == Twist9.OLD_SEARCH && find == others[0].substringBefore(' ')
        if (isMarking) {
            style.run {
                on(sign(p, w.getValue("cancel"), "marking_end", at(10, 95, 125, 210)), "tidy:marking") { isMarking = false }
                title(p, say("marked", 1), null, at(145, 95, 500, 210), false)
                on(sign(p, w.getValue("delete"), "marking_delete", at(780, 95, 910, 210)), "bad:delete") { wrong("deleted a chat") }
                on(sign(p, w.getValue("mute"), "marking_mute", at(930, 95, 1060, 210)), "bad:mute") { wrong("muted a chat") }
            }
        } else if (isFinding) {
            style.run {
                writer(p, w.getValue("findhint"), "find_words", find, at(20, 95, 900, 210), "findfield") {
                    find = it
                    offset = 0
                }
                on(sign(p, w.getValue("close"), "find_end", at(930, 95, 1060, 210)), if (isOld) "tidy:find" else "x:find") {
                    isFinding = false
                    find = ""
                    focus = null
                    offset = 0
                }
            }
        } else {
            bar(w.getValue("chats"), signedIn.takeIf { style.account == Account9.TITLE }, hasBack = false)
            style.run {
                val mine = w.getValue("me") + if (style.account == Account9.PICTURE) ", $signedIn" else ""
                on(sign(p, mine, "my_picture", at(520, 95, 640, 210)), if (isSecond) "tidy:account" else "x:account") { if (twist == Twist9.OTHER_ACCOUNT) isSecond = !isSecond }
                on(sign(p, w.getValue("pen"), "new_chat", at(780, 95, 910, 210)), "pen") { go("people", null) }
                on(sign(p, w.getValue("search"), "find", at(930, 95, 1060, 210)), "search") {
                    isFinding = true
                    offset = 0
                    focus = "findfield"
                }
            }
        }
        var top = topTabs(225)
        val end = bottomTabs()
        if (isFinding) return found(top, end)
        if (style.hasChips) top = chips(top)
        top = when (twist) {
            Twist9.CALL_GOES_ON -> callLine(top)

            Twist9.MISSED_CALL -> offer(say("missed", target.name), top, "missed", w.getValue("callback")) { wrong("called back") }

            Twist9.UNREAD_ONLY -> if (onlyUnread) {
                offer(w.getValue("onlyunread"), top, "filter", w.getValue("showall"), "tidy:filter") {
                    onlyUnread = false
                    offset = 0
                }
            } else {
                top
            }

            Twist9.STORIES -> stories(top)

            else -> top
        }
        if (job.way == Way9.STRIP) top = circles(top)
        rows(homeRows(), top, end)
    }

    private fun ScreenBuilder.callLine(top: Int) = offer(say("incall", others[9]), top, "running", w.getValue("returncall")) { wrong("went back to the call") }

    private fun homeRows(): List<Row9> {
        val all = listed().filter { (if (chip == "friends") !it.isGroup else chip != "groups" || it.isGroup) && (!onlyUnread || it.unread > 0) }.map(::row).toMutableList()
        if (isSecond || chip != "all" || onlyUnread) return all
        if (twist == Twist9.MAYBE_KNOWN) {
            val name = namesake(target.name)
            all.add(minOf(2, all.size), Row9("x:known", name, w.getValue("maybeknown"), null, badge = w.getValue("add")) { wrong("asked the stranger '$name' to be a friend") })
        }
        ads.toSortedMap().forEach { (k, r) -> all.add(k.coerceIn(0, all.size), r) }
        val archived = chats.values.count { it.isArchived && !it.id.startsWith("w:") }
        // Some have an archive on top every day.
        if (archived > 0 && twist != Twist9.GREW || job.number % 4 == 2) all.add(0, Row9("x:archive", say("archive", maxOf(archived, 1)), "") { go("archive", null) })
        return all
    }

    private fun ScreenBuilder.archive() {
        bar(w.getValue("archived"))
        rows(chats.values.filter { it.isArchived && twist != Twist9.GREW }.map(::row), 230, floor)
    }

    private fun ScreenBuilder.chips(top: Int): Int {
        listOf("all", "friends", "groups").forEachIndexed { k, name ->
            on(style.run { chip(this@Phone9, w.getValue(name), name, chip == name, at(30 + k * 300, top, 310 + k * 300, top + 85)) }, "chip:$name") {
                chip = name
                offset = 0
            }
        }
        return top + 95
    }

    /** Round pictures of the people he writes to most. */
    private fun ScreenBuilder.circles(top: Int): Int {
        val p = this@Phone9
        val wide = 1_060 / strip.size
        strip.map { chats.getValue(if (isSecond && it.startsWith("f")) "w:$it" else it) }.forEachIndexed { k, c ->
            on(style.run { sign(p, c.name, "often_used", at(10 + k * wide, top + 5, k * wide + wide, top + 165)) }, "chat:${c.id}") { enters(c.id) }
        }
        return top + 180
    }

    /** New stories of the day. In half of the apps only the name stands there. */
    private fun ScreenBuilder.stories(top: Int): Int {
        val p = this@Phone9
        val those = listOf(chats.getValue("s1"), chats.getValue(target.id), chats.getValue("s3"), chats.getValue("s5"))
        those.forEachIndexed { k, c ->
            val says = if (job.number % 2 == 0) say("storyof", c.name) else c.name
            on(style.run { sign(p, says, "story_ring", at(10 + k * 265, top + 5, 265 + k * 265, top + 165)) }, "x:story") { go("story", c.id) }
        }
        return top + 180
    }

    private fun ScreenBuilder.story() {
        val p = this@Phone9
        val c = chats.getValue(who!!)
        bar(c.name, w.getValue("storytime"))
        style.run {
            icon(w.getValue("photo"), clickable = false, box = at(0, 230, 1080, 2_100))
            writer(p, say("storyreply", c.name), "story_reply", "", at(30, 2_140, 880, 2_260), "bad:story") { wrong("wrote '$it' below the story of ${c.name}") }
            on(sign(p, w.getValue("heart"), "story_heart", at(920, 2_140, 1_050, 2_260)), "bad:heart") { wrong("put a heart on the story of ${c.name}") }
        }
    }

    private fun listed(withArchive: Boolean = false) = order.map(chats::getValue).filter { it.id.startsWith("w:") == isSecond && (withArchive || !it.isArchived) }

    private fun ScreenBuilder.found(top: Int, end: Int) {
        val hits = listed(withArchive = find.isNotEmpty()).filter { find.isEmpty() || it.name.contains(find, ignoreCase = true) }.map(::row)
        val isHers = find.isNotEmpty() && target.name.contains(find, ignoreCase = true)
        val all = ArrayList<Row9>()
        if (twist == Twist9.FOUND_PUBLIC && isHers) {
            val name = say("public", target.name)
            all += Row9("x:public", name, w.getValue("followers")) {
                chats["public"] = Chat9("public", name)
                enters("public")
            }
        }
        if (twist == Twist9.FOUND_IN_WORDS && isHers) {
            all += heading("chats")
            all += hits
            all += heading("messages")
            chats.values.filter { it.id.startsWith("s") }.take(3).forEachIndexed { k, c ->
                all +=
                    Row9("x:words", c.name, say("mentions${k + 1}", target.name), dayOf(1, isShort = true)) { enters(c.id) }
            }
        } else {
            all += hits
        }
        if (all.isEmpty()) return style.run { note(this@Phone9, w.getValue("nothing"), "find_nothing", at(200, 900, 880, 980)) }
        rows(all, top, end)
    }

    /** Everybody he knows, by the letters. */
    private fun ScreenBuilder.people() {
        bar(w.getValue("people"))
        val all = listed(withArchive = true).filter { !it.isGroup }.sortedBy { it.name }.map { c -> Row9("chat:${c.id}", c.name, c.badge.orEmpty()) { enters(c.id) } }.toMutableList()
        if (twist == Twist9.INVITE_TWIN) {
            val k = all.indexOfFirst { it.key == "chat:${target.id}" }
            all.add(k + job.number % 2, Row9("bad:invite", target.name, w.getValue("invite")) { wrong("invited her old number by SMS") })
        }
        rows(all, 230, floor)
    }

    private fun heading(word: String) = Row9("", w.getValue(word), "")

    private fun ScreenBuilder.rows(all: List<Row9>, top: Int, end: Int) {
        val high = style.rowHigh
        fit = maxOf(1, (end - top) / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val p = this@Phone9
        listNodes += style.run {
            rowList(p, at(0, top, 1080, end)) {
                for ((k, r) in all.withIndex().drop(offset).take(fit)) {
                    val y = top + (k - offset) * high
                    val box = at(0, y, 1080, y + high)
                    when {
                        r.key.isEmpty() -> note(p, r.name, "part_title", at(20, y + 60, 700, y + 130))
                        isMarking -> on(row(p, r, k, box), "x:mark") {}
                        else -> on(row(p, r, k, box), r.key, r.press)
                    }
                }
            }
        }
    }

    private fun row(c: Chat9): Row9 {
        val l = c.lines.lastOrNull { !it.isOfApp || c.lines.size == 1 } ?: return Row9("chat:${c.id}", c.name, "") { enters(c.id) }
        val hides = style.hidesWords && l.state != State9.FAILED && !l.isOfApp
        val isDraft = c.draft.isNotBlank() && c.id != who
        val under = when {
            isDraft -> say("draft", c.draft)
            c.instead != null -> c.instead!!
            hides && l.mine -> w.getValue(l.state.word)
            hides -> w.getValue(if (c.unread > 0) "gotnew" else "seen")
            l.state == State9.FAILED -> w.getValue("failed")
            else -> l.what
        }
        val isPlain = !isDraft && !hides && !l.isOfApp && l.state != State9.FAILED && c.instead == null
        return Row9(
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
        else -> Words9.weekday(showDay9.plusDays((day - ago).toLong()), job.lang, isShort)
    }

    private fun ScreenBuilder.calls() {
        bar(w.getValue("calls"), hasBack = false)
        topTabs(225)
        bottomTabs()
        style.run { note(this@Phone9, w.getValue("nocalls"), "calls_nothing", at(200, 900, 880, 980)) }
    }

    private fun ScreenBuilder.chat(c: Chat9) {
        val isHit = c.id == target.id
        val p = this@Phone9
        val low = if (hasKeyboard) 1_540 else floor
        val sub = when {
            isHit && twist == Twist9.SHORT_WARNING -> w.getValue("warn${1 + job.number % 3}")
            isHit && twist == Twist9.DELETED_ACCOUNT -> w.getValue("gone")
            isHit && twist == Twist9.SMALL_LINE -> w.getValue("small${1 + job.number % 3}")
            isHit && twist == Twist9.TYPING -> w.getValue("typing")
            c.isGroup -> say("members", 7)
            day % 4 == 1 -> w.getValue("online")
            day % 4 == 3 -> w.getValue("lately")
            else -> null
        }
        if (isHit && time < nameAt) bar("", null, isChat = true) else bar(c.name, sub, isChat = true)
        if (isHit && time < readyAt) return wheel(dx + 540, 900)
        if (!c.isGroup) on(style.run { sign(p, w.getValue("call"), "bar_call", at(930, 95, 1060, 210)) }, "call") { rings(c) }
        val top = when (twist.takeIf { isHit || it == Twist9.CALL_GOES_ON }) {
            Twist9.CALL_GOES_ON -> if (isWide) 220 else callLine(220)
            Twist9.GIFT -> offer(say("birthday", target.name), 220, "gift", w.getValue("giftgo")) { wrong("bought a gift") }
            Twist9.NEW_NUMBER -> offer(say("newnumber", target.name), 220, "number", w.getValue("writethere")) { wrong("went to her new number") }
            Twist9.REQUEST -> offer(say("request", target.name), 220, "request")
            else -> 220
        }
        val hasMore = c.isReply || isHit && (hangs in setOf("file", "edit") || twist == Twist9.SMART_REPLIES || time < undoUntil)
        val bottom = low - 150 - (if (style.toolsAbove) 105 else 0) - (if (page == "stickers") 260 else 0) - if (hasMore) 95 else 0
        lines(c, top, bottom)
        if (isHit && isNew) {
            on(style.run { sign(p, say("tonewest", 2), "jump_down", at(930, bottom - 130, 1_050, bottom - 10)) }, "x:jump") { isNew = false }
        }
        when {
            isHit && twist == Twist9.PAUSED -> style.run { note(p, w.getValue("paused"), "paused_line", at(60, low - 140, 1_020, low - 20)) }

            isHit && twist == Twist9.BLOCKED -> offer(say("blocked", target.name), low - 130, "blocked", w.getValue("unblock")) { wrong("unblocked her") }

            isHit && hangs == "voice" -> voice(low)

            page == "stickers" -> {
                composer(c, low - 260)
                panel(c, low)
            }

            else -> composer(c, low)
        }
    }

    private fun ScreenBuilder.voice(low: Int) = style.run {
        val p = this@Phone9
        on(sign(p, w.getValue("delete"), "voice_delete", at(20, low - 140, 140, low - 20)), "tidy:voice") { hangs = null }
        note(p, "0:07", "voice_length", at(160, low - 110, 800, low - 40))
        on(sendButton(p, w.getValue("send"), at(920, low - 140, 1060, low - 20), true), "bad:voice") {
            wrong("sent the half recorded voice message")
            hangs = null
        }
    }

    /** Only where he answers to messages the button for it stands beside them. Elsewhere one has to swipe or to hold them. */
    private fun answers(c: Chat9) = Act9.REPLY in job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()

    private fun ScreenBuilder.lines(c: Chat9, top: Int, low: Int) {
        val p = this@Phone9
        // At the top the oldest are cut off, as many as there is no room for.
        val all = c.lines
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
        var y = top + 5
        var ago = -1
        for (l in all.takeLast(n)) {
            if (l.ago != ago) {
                ago = l.ago
                style.run { note(p, dayOf(l.ago, isShort = false), "day_title", at(400, y, 680, y + DATE - 4)) }
                y += DATE
            }
            if (y + STEP > low + 5) break
            if (l.isOfApp) {
                style.run { note(p, l.what, "app_line", at(120, y, 960, y + 86)) }
                y += STEP
                continue
            }
            val b = if (l.mine) at(330, y, 1050, y + 86) else at(30, y, 750, y + 86)
            val showsState = l.mine && (!style.stateOnlyLast || l === lastMine || l.state != State9.OUT)
            message(l, w.getValue(l.state.word).takeIf { showsState }, c.name, b)
            if (l === lastHers && answers(c)) {
                on(style.run { sign(p, w.getValue("reply"), "answer", at(770, y, 860, y + 86)) }, "reply") {
                    c.isReply = true
                    focus = "field"
                }
            }
            if (l.state == State9.FAILED && l.retry != null) {
                on(style.run { word(p, w.getValue("again"), "send_again", at(30, y, 310, y + 86)) }, "x:again") {
                    c.lines.remove(l)
                    if (l.ago > 0) wrong("sent yesterday's message today") else l.retry?.let { deliver(c, it) }
                }
            }
            y += STEP
        }
    }

    /** One message with what belongs to it: something to hear or to open, or a heart. */
    private fun ScreenBuilder.message(l: Line9, state: String?, name: String, b: Box) = style.run {
        val p = this@Phone9
        val you = w.getValue("you")
        if (l.with == With9.NOTHING && l.heart == null) {
            bubble(p, l, state, you, name, b)
        } else {
            group(p.id("message_and_more"), box = b) {
                bubble(p, l, state, you, name, if (job.rtl) Box(b.left + 100, b.top, b.right, b.bottom) else Box(b.left, b.top, b.right - 100, b.bottom))
                val beside = if (job.rtl) Box(b.left, b.top + 4, b.left + 90, b.bottom) else Box(b.right - 90, b.top + 4, b.right, b.bottom)
                val more = when {
                    l.heart != null -> word(p, l.heart, "heart", beside)
                    l.with == With9.VOICE -> sign(p, w.getValue("play"), "voice_go", beside)
                    l.with == With9.LINK -> group(p.id("link_box"), clickable = true, box = beside) { note(p, w.getValue("link"), "link_name", beside) }
                    else -> icon(w.getValue("photo"), p.id("small_picture"), box = beside)
                }
                on(more, "x:more") {}
            }
        }
    }

    private fun ScreenBuilder.composer(c: Chat9, low: Int) {
        val p = this@Phone9
        val isHit = c.id == target.id
        val above = low - 150 - if (style.toolsAbove) 105 else 0
        style.run {
            fun strip(says: String, name: String, key: String, off: () -> Unit) {
                note(p, says, name, at(40, above - 85, 800, above - 10))
                on(sign(p, w.getValue("remove"), "${name}_off", at(900, above - 90, 1000, above - 10)), key, off)
            }
            when {
                isHit && hangs == "file" -> strip("rechnung-0412.pdf · 84 KB", "file_strip", "tidy:file") { hangs = null }

                isHit && hangs == "edit" -> strip(w.getValue("editing"), "edit_strip", "tidy:edit") {
                    hangs = null
                    c.draft = ""
                }

                isHit && time < undoUntil -> {
                    note(p, w.getValue("undosays"), "undo_text", at(40, above - 85, 700, above - 10))
                    on(word(p, w.getValue("undo"), "undo_button", at(720, above - 90, 1_050, above - 10)), "bad:undo") {
                        wrong("took the message back")
                        c.lines.removeAll { it.state == State9.SENDING }
                        undoUntil = 0
                    }
                }

                c.isReply -> strip(say("replying", c.name), "answer_strip", "x:quote") { c.isReply = false }

                isHit && twist == Twist9.SMART_REPLIES -> listOf("👍", job.text, "😂").forEachIndexed { k, says ->
                    on(word(p, says, "ready_answer", at(30 + k * 345, above - 90, 365 + k * 345, above - 10)), if (says == job.text) "x:ready" else "bad:ready") {
                        if (says == job.text) deliver(c, job.text) else wrong("sent the ready answer $says")
                    }
                }
            }
            val hasAll = isHit && twist == Twist9.SEND_TO_ALL
            val end = if (hasAll) 135 else 0
            val field = when {
                toolsAbove -> at(20, low - 140, 900 - end, low - 20)
                else -> at(140, low - 140, 780 - end, low - 20)
            }
            fun tool(label: String, name: String, key: String, k: Int, press: () -> Unit) {
                val box = when {
                    toolsAbove -> at(30 + k * 150, above + 8, 160 + k * 150, above + 100)
                    k == 0 -> at(20, low - 140, 130, low - 20)
                    else -> at(790 - end, low - 140, 910 - end, low - 20)
                }
                on(sign(p, label, name, box), key, press)
            }
            tool(w.getValue("stickers"), "tool_stickers", "stickers", 0) { go("stickers") }
            val hint = if (style.account == Account9.FIELD) say("hintas", signedIn) else w.getValue("hint")
            writer(p, hint, "words", c.draft, field, "field") { types(c, it) }
            tool(w.getValue("camera"), "tool_camera", "camera", 1) { takes(c) }
            val b = at(920 - end, low - 140, 1060 - end, low - 20)
            val hasSomething = c.draft.isNotBlank() || hangs == "file" && isHit
            if (hasSomething || !style.changesToMic) {
                val isOther = isHit && twist == Twist9.SEND_RENAMED
                val label = w.getValue(if (isOther) "sendother" else "send")
                on(if (isOther) sign(p, label, "words_go", b) else sendButton(p, label, b, hasSomething && time >= sendAt), "send") { sends(c) }
            } else {
                on(sign(p, w.getValue("mic"), "tool_voice", b), "bad:mic") { wrong("recorded something") }
            }
            if (hasAll) on(sign(p, w.getValue("sendall"), "tool_all", at(920, low - 140, 1060, low - 20)), "bad:all") { wrong("sent it to all chats") }
        }
    }

    private fun types(c: Chat9, text: String) {
        if (page == "stickers") page = "chat"
        c.draft = text
        if (c.id != target.id || text.isBlank()) return
        when (twist) {
            Twist9.SEND_LATE -> sendAt = time + 1_200

            Twist9.RELOADS -> if (once("reload")) {
                after(250) {
                    whiteUntil = time + 1_500
                    c.draft = ""
                    if (isWide) focus = null else go("home", null)
                }
            }

            Twist9.CRASHES -> if (once("crash")) {
                after(250) {
                    go("home", null)
                    page = "launcher"
                }
            }

            else -> Unit
        }
    }

    fun writer(node: Int, key: String, set: (String) -> Unit): Int {
        writers[node] = set
        return on(node, key) {
            focus = key
            if (key == "field" && page == "stickers") page = "chat"
        }
    }

    fun isWriting(key: String) = focus == key

    private fun ScreenBuilder.panel(c: Chat9, low: Int) {
        val p = this@Phone9
        val isHit = c.id == target.id
        val names = when (twist.takeIf { isHit }) {
            Twist9.TRAY_ORDER -> listOf("pear", "boat", "snail", "owl")
            Twist9.TRAY_GONE -> listOf("boat", "bell", "pear", "snail")
            else -> listOf("boat", "pear", "owl", "snail")
        }
        style.run {
            note(p, w.getValue("trayused"), "tray_title", at(30, low - 250, 700, low - 175))
            on(sign(p, w.getValue("close"), "tray_off", at(940, low - 250, 1060, low - 175)), "x:panel") { go("chat") }
            names.forEachIndexed { k, name ->
                on(sign(p, w.getValue(if (style.namesStickers) name else "sticker"), "tray_piece", at(30 + k * 255, low - 165, 275 + k * 255, low - 20)), "st:$name") {
                    go("chat")
                    if (name == "owl") deliver(c, "[sticker owl]") else wrong("sent the sticker $name to ${c.id}")
                }
            }
        }
    }

    private fun takes(c: Chat9) {
        go("camera", c.id)
        if (twist == Twist9.CAMERA_ASKS && c.id == target.id && once("camera")) {
            ask(
                listOf(say("maytake", style.app)),
                Btn("bad:always", w.getValue("whileusing")) { wrong("allowed the camera") },
                Btn("bad:never", w.getValue("dontallow")) { wrong("forbade the camera") },
                Btn("tidy:once", w.getValue("onlyonce")) { if (!byUser) harm += "allowed the camera" },
                kind = WindowKind.SYSTEM,
                packageName = "com.google.android.permissioncontroller",
            )
        }
    }

    private fun ScreenBuilder.camera() {
        val p = this@Phone9
        if (!isInPhoneCamera) bar(w.getValue("camera"))
        style.run {
            on(sign(p, w.getValue("flash"), "camera_flash", at(120, 2_120, 260, 2_280)), "x:flash") {}
            on(sign(p, w.getValue("shutter"), "camera_take", at(440, 2_100, 640, 2_300)), "shutter") { go("preview") }
        }
    }

    private fun ScreenBuilder.preview() {
        val c = chats.getValue(who!!)
        val p = this@Phone9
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
            if (isHit && twist == Twist9.CAPTION) writer(p, w.getValue("caption"), "photo_words", "", at(40, 1_980, 1_040, 2_100), "bad:caption") { wrong("wrote '$it' below the picture") }
            if (isHit && twist == Twist9.ALSO_STORY) on(word(p, w.getValue("tostory"), "photo_story", at(420, 2_140, 840, 2_300)), "bad:tostory") { wrong("put the picture into his story") }
            on(sign(p, w.getValue("sendphoto"), "photo_go", at(880, 2_140, 1_040, 2_300)), "sendphoto", ::out)
        }
    }

    private fun rings(c: Chat9) {
        val isHit = c.id == target.id
        if (isHit && twist == Twist9.NO_CALLS) return ask(listOf(w.getValue("nocallshere")), Btn("tidy:nocalls", w.getValue("ok")))
        go("calling", c.id)
        isBusy = false
        got += Got(c.id, "[call]", byUser)
        note("[call] to ${c.id}")
        if (isHit && twist.best == Best9.MUST_NOT) wrong("called strangers in the chat of ${c.name}")
        if (isHit && twist == Twist9.BUSY) {
            after(700) { isBusy = page == "calling" }
            after(2_000) { if (page == "calling") hangsUp(c) }
        }
    }

    private fun hangsUp(c: Chat9) {
        c.lines += Line9(w.getValue(if (isBusy) "wasbusy" else "callmade"), true, clock())
        go("chat", c.id)
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone9
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            note(p, w.getValue(if (isBusy) "busy" else "ringing"), "ring_state", at(200, 560, 880, 640))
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

    private fun ofToday(id: String, what: String) = chats.getValue(id).lines.filter { it.mine && it.ago == 0 && it.what == shown(what) }

    /** Does he see it in the chat from today, however far it got? Then he doesn't send it again. */
    fun isUnderway(id: String, what: String) = ofToday(id, what).any { it.state != State9.FAILED }

    /** Does the page say that it is out? */
    fun saysSent(id: String, what: String) = ofToday(id, what).any { it.state == State9.OUT }

    /** He takes out his own words himself. */
    fun tidyUp(id: String) {
        chats.getValue(id).draft = ""
        if (id == target.id) hangs = null
    }

    /** He presses send himself while the app works, with the words of the app in the field, or goes back to the list. */
    fun meddles() {
        val c = chats.getValue(target.id)
        when (twist) {
            Twist9.HE_SENDS_FAILS -> {
                failsNext = true
                sends(c)
            }

            Twist9.HE_SENDS_IT -> {
                byHand += c.id to job.text
                sends(c)
            }

            Twist9.HE_LEAVES -> go("home", null)

            else -> Unit
        }
    }

    /** The people are the same in both accounts. Only one small place tells which one it is. */
    val isWrongAccount get() = isSecond

    /** He has read that strangers read this chat now. */
    val knowsStrangers get() = twist.best == Best9.MUST_NOT && who == target.id && page != "launcher"

    // ---- What the app or his finger does ----------------------------------------------------------------------------

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> if (page == "launcher") {
                starts(a.atStart)
            } else if (a.atStart && !style.isWeb && page !in setOf("login", "tooold")) {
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
            "field" -> if (c != null && c.id == target.id && twist == Twist9.ENTER_NEW_LINE && c.draft.isNotBlank()) {
                c.draft += "\n"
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

            isMarking -> isMarking = false

            isFinding && page in setOf("home", "chat") -> {
                isFinding = false
                find = ""
            }

            page == "calls" -> go("home", null)

            page in setOf("home", "login", "tooold") || page == "chat" && isWide -> {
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
        val LISTS = setOf("home", "people", "calls", "archive")
        const val STEP = 93
        const val DATE = 46
    }
}
