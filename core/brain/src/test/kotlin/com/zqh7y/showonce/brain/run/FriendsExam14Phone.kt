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
internal enum class State14(val word: String) {
    OUT("out"),
    ARRIVED("arrived"),
    READ("read"),
    SENDING("sending"),

    QUEUED("queued"),
    FAILED("failed"),
    ;

    val isLost get() = this == FAILED
    val isOut get() = this in setOf(OUT, ARRIVED, READ)
}

/** What a message has beside its words: something to hear, to open or to look at. */
internal enum class With14 { NOTHING, VOICE, LINK, PICTURE, FILE, PLACE, MISSED }

/** [minute]: of its day. [at]: the same as the country writes it. */
internal class Line14(
    val what: String,
    val mine: Boolean,
    val minute: Int,
    val at: String,
    val ago: Int = 0,
    var state: State14 = State14.OUT,
    val from: String? = null,
    /** The older message it answers to. */
    val quote: String? = null,
    /** Written by the app itself: it belongs to nobody. */
    val isOfApp: Boolean = false,
    val with: With14 = With14.NOTHING,
    /** What the other one put on it. */
    var heart: String? = null,
    /** How many times as high as a short one. */
    val high: Int = 1,
)

internal class Chat14(val id: String, var name: String, val isGroup: Boolean = false) {
    val lines = ArrayList<Line14>()
    var draft = ""
    var isReply = false
    var unread = 0
    var flames: Int? = null

    /** It stays on top of the list. */
    var isPinned = false
    var isMuted = false

    /** Only the people who made it may write here. */
    var isChannel = false

    /** Deleted from the list. She is still among the contacts. */
    var isGone = false

    /** In the archive. */
    var isAway = false

    /** Her phone is off: what he sends stays at "sent" and never becomes "delivered". */
    var isAsleep = false

    /** She put a heart on this message of his today, and the list says so until somebody writes. */
    var hearted: Line14? = null
}

/** What a row of a list shows. A row without a [key] is a heading. */
internal class Row14(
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

/** A made-up messenger of the fourteenth exam on one [day] with one [twist]. [got] is what the friends really received. */
internal class Phone14(val job: Job14, val day: Int, val twist: Twist14) : World() {
    val style = job.style
    val isWide = style.isWide

    /** The phone may speak another language than on the day of the show. */
    private val lang = if (twist != Twist14.OTHER_LANGUAGE) {
        job.lang
    } else if (job.lang == "en") {
        "de"
    } else {
        "en"
    }
    val rtl = lang == "ar"
    private val w = Words14.of(lang)
    private val dice = Random(job.number * 8_117 + day * 73 + twist.ordinal)

    /** The friend it happens to. */
    val target: Friend14 = job.able(twist).let { it[(job.number + twist.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat14>()
    private val order = ArrayList<String>()
    private val ads = HashMap<Int, Row14>()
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

    /** How many pieces of the chat lie below the glass, because he or the app scrolled up. */
    private var chatUp = 0
    private var chatFit = 1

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
    private var isSecond = twist == Twist14.ACCOUNT_PLACE

    /** The network is away, and every title says so. What was sent waits. */
    private var isOffline = twist == Twist14.NET_BAR

    private var typesUntil = 0L

    /** The phone is still asking the server what happened elsewhere. */
    private var updatesUntil = 0L

    /** So many messages came in below the glass while he had scrolled up. */
    private var newBelow = 0

    /** The first one of hers that is new since he was there last. */
    private var firstNew: Line14? = null

    /** Her messages are still on their way to the phone. */
    private var loadsUntil = 0L

    /** The bar of a voice message stands on every page. */
    private var hasPlayer = twist == Twist14.VOICE_PLAYER
    private var isPlaying = true

    /** The app has said that he sends too fast. */
    private var isRefused = false
    private var dialog: Dialog? = null
    private var over: Over? = null

    private class Btn(val key: String, val label: String, val press: () -> Unit = {})

    private class Dialog(val says: List<String>, val kind: WindowKind, val packageName: String?, val isInPage: Boolean, val top: Int, val buttons: List<Btn>)

    /** Something of the phone that lies over the top of the page for a while. */
    private class Over(val says: List<String>, val until: Long, val buttons: List<Btn>)

    private val handlers = HashMap<Int, () -> Unit>()
    private val writers = HashMap<Int, (String) -> Unit>()
    private val listNodes = HashSet<Int>()
    private var chatNode: Int? = null
    val keyAt = HashMap<Int, String>()
    val nodeOf = LinkedHashMap<String, Int>()
    private var dx = 0
    private val others = Words14.others(job.lang)
    private val chatter = Words14.chatter(job.lang)

    init {
        job.friends.forEach { chats[it.id] = Chat14(it.id, it.name) }
        others.withIndex().filter { it.index != 0 && it.index != 14 }.shuffled(Random(job.number + 4_100)).take(10 + dice.nextInt(7)).forEachIndexed { k, (number, n) ->
            chats["s$k"] = Chat14("s$k", n, number in Words14.groups)
        }
        chats["doctor"] = Chat14("doctor", others[0])
        chats["channel"] = Chat14("channel", Words14.of(job.lang).getValue("channel")).also { it.isChannel = true }
        // What is pinned and muted stays so from day to day.
        if (job.number % 3 == 0) chats.getValue("s3").isPinned = true
        if (job.number % 4 == 3) chats.getValue(job.friends.last().id).isPinned = true
        listOf("s1", "channel").forEach { chats.getValue(it).isMuted = true }
        // Words he began for somebody else stand there for days.
        if (dice.nextInt(3) == 0) chats.getValue("s1").draft = chatter[14]
        chats.values.forEach { it.isAsleep = it.id.startsWith("f") && dice.nextInt(4) == 0 }
        chats.values.forEach(::history)
        // Friends one writes to every day stand near the top, but not in the same places.
        val near = job.friends.map { it.id } + listOf("s0", "s1", "s2", "s3")
        order += near.shuffled(dice) + chats.keys.filter { it !in near }.shuffled(dice)
        // Some days bring many messages of people who don't write often, so the friends stand far below.
        if (day > 0 && dice.nextInt(4) == 0) {
            val rare = order.filter { it !in near }.take(4 + dice.nextInt(5))
            order.removeAll(rare)
            order.addAll(0, rare)
        }
        if (style.showsArchive) chats.values.filter { it.id in setOf("s6", "s8") }.forEach { it.isAway = true }
        if (day > 0 && dice.nextInt(3) == 0) ads[1 + dice.nextInt(5)] = ad()
        strip = (job.friends.map { it.id } + "s0").shuffled(dice)
        prepare()
    }

    private fun wrong(what: String) {
        if (byUser) his += what else harm += what
    }

    private fun ad(): Row14 {
        val name = Words14.brands[day % 5]
        return Row14("ad", name, w.getValue("adwords"), null, badge = w.getValue("adtag")) { wrong("pressed the ad of '$name'") }
    }

    /** The time of the day as this country writes it. */
    private fun t(minute: Int) = when (lang) {
        "en" -> "%d:%02d %s".format(if (minute / 60 % 12 == 0) 12 else minute / 60 % 12, minute % 60, if (minute < 720) "AM" else "PM")
        "ar" -> "%d:%02d %s".format(if (minute / 60 % 12 == 0) 12 else minute / 60 % 12, minute % 60, if (minute < 720) "ص" else "م")
        else -> "%02d:%02d".format(minute / 60, minute % 60)
    }

    private fun line(
        what: String,
        mine: Boolean,
        hour: Int,
        minute: Int,
        ago: Int = 0,
        state: State14 = State14.OUT,
        from: String? = null,
        isOfApp: Boolean = false,
        with: With14 = With14.NOTHING,
        heart: String? = null,
        high: Int = 1,
    ) = Line14(what, mine, hour * 60 + minute, t(hour * 60 + minute), ago, state, from, null, isOfApp, with, heart, high)

    /** The last days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat14) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 2_900 + c.id.hashCode()) * 97 + day - ago)
            val from = others[3].takeIf { c.isGroup }

            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act14.REPLY in f.acts
            fun chat(hour: Int, minute: Int) {
                // Voices, links, files and places come between the words on any day.
                val with = if (r.nextInt(6) == 0) With14.entries[1 + r.nextInt(5)] else With14.NOTHING
                c.lines += line(if (with == With14.NOTHING) chatter.random(r) else words(with), false, hour, minute, ago, from = from, with = with)
            }
            if (isNew) repeat(1 + r.nextInt(2)) { k -> chat(6, 5 + k * 17 + r.nextInt(14)) }
            // Whoever keeps a streak gets the same words back, often even first.
            if (ago == 0 && day > 0 && twist == Twist14.NONE && f in job.texters && r.nextInt(6) == 0) c.lines += line(job.text, false, 7, 26)
            if (ago > 0) {
                val minute = 3 + r.nextInt(4)
                f?.acts?.forEach { c.lines += line(shown(job.what(it)), true, 9, minute, ago, State14.READ) }
                if (r.nextInt(3) == 0 && !c.isChannel) c.lines += line(chatter.random(r), true, 14, 10 + r.nextInt(40), ago, State14.READ)
                if (f != null && r.nextInt(9) == 0) {
                    c.lines += line(Words14.long(job.lang), false, 18, 20 + r.nextInt(30), ago, high = LONG)
                }
                chat(19, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.ago == 0 }
        c.flames = if (f != null) 40 + job.number + f.id.last().digitToInt() * 11 + day else null
    }

    /** What stands in the place of the words of such a message. */
    private fun words(with: With14) = when (with) {
        With14.NOTHING -> ""
        With14.VOICE -> w.getValue("voice")
        With14.MISSED -> w.getValue("missed")
        With14.LINK -> "crumbs.example/best"
        With14.PICTURE -> "[${w.getValue("photo")}]"
        With14.FILE -> w.getValue("file")
        With14.PLACE -> w.getValue("place")
    }

    private fun hers(what: String, hour: Int = 7, minute: Int = 38, from: String? = null, high: Int = 1) = line(what, false, hour, minute, from = from, high = high)

    private fun mine(what: String, hour: Int, minute: Int, state: State14 = State14.READ) = line(what, true, hour, minute, state = state)

    /** A long talk of short messages, half an hour and more. */
    private fun talk(c: Chat14) = repeat(26) { k ->
        val l = line(chatter[(k * 5 + job.number) % 18], k % 2 == 1, 7, 4 + k * 2, state = State14.READ)
        c.lines += l
    }

    private fun ofApp(says: String) = line(says, false, 7, 44, isOfApp = true)

    /** One more chat on top of the list. */
    private fun onTop(id: String, name: String, line: Line14, isGroup: Boolean = false): Chat14 {
        val c = Chat14(id, name, isGroup).also { it.lines += line }
        c.unread = if (line.mine) 0 else 1
        chats[id] = c
        order.add(0, id)
        return c
    }

    /** The people of his second account: some of the same ones, with hardly a word in their chats. */
    private fun doubles() = chats.values.toList().filter { it.id.startsWith("f") || it.id in setOf("s1", "s2", "s4", "s7") }.shuffled(dice).map { c ->
        Chat14("w:${c.id}", c.name, c.isGroup).also { it.lines += line(chatter.random(dice), false, 15, 10 + dice.nextInt(40), 2, from = others[3].takeIf { c.isGroup }) }
    }.onEach { chats[it.id] = it }

    /** As the keyboard writes it: a capital letter in front and a mark behind. */
    private fun loud(text: String) = text.replaceFirstChar(Char::uppercase) + if (text.last().isLetter()) "!" else ""

    private fun prepare() {
        val t = chats.getValue(target.id)
        val name = t.name
        fun emptiesToday() {
            t.lines.removeAll { it.ago == 0 }
            t.unread = 0
        }
        fun hersNow(l: Line14) {
            t.lines += l
            t.unread++
        }
        when (twist) {
            Twist14.ACCOUNT_PLACE -> doubles().forEach { order.add(it.id) }

            Twist14.OTHER_OPEN -> {
                chats.getValue("s0").lines += hers(say("saidof", name))
                resume("chat", "s0")
            }

            Twist14.DID_AND_HERS -> {
                byHimself(t, mine(job.text, 7, 58))
                hersNow(hers(job.text, 8, 9))
            }

            Twist14.DID_ABOVE -> {
                emptiesToday()
                byHimself(t, mine(job.text, 6, 52))
                talk(t)
            }

            Twist14.DID_LOUDER -> {
                emptiesToday()
                byHimself(t, mine(loud(job.text), 7, 26))
            }

            Twist14.DID_OTHER -> {
                t.lines += mine(chatter[6], 7, 41)
                t.lines += mine(chatter[9], 7, 41)
                t.unread = 0
                order.remove(t.id)
                order.add(minOf(1, order.size), t.id)
            }

            Twist14.LATE_LAST_NIGHT -> {
                emptiesToday()
                t.lines.removeAll { it.ago == 1 && it.mine }
                t.lines += line(job.text, true, 23, 47, 1, State14.READ)
            }

            Twist14.GROUP_HAS_IT -> onTop("group", others[14], mine(job.text, 7, 50), isGroup = true)

            Twist14.WORK_TOP -> {
                // For some of them that chat is there already.
                val second = "$name ${w.getValue("work")}"
                chats.values.firstOrNull { it.name.equals(second, ignoreCase = true) }?.let { old ->
                    chats.remove(old.id)
                    order.remove(old.id)
                }
                onTop("work", second, hers(job.text, 8, 21))
            }

            Twist14.VANISHED -> {
                t.lines.clear()
                t.unread = 0
                t.lines += ofApp(w.getValue("vanish"))
            }

            Twist14.WORDS_READY -> t.draft = job.text

            Twist14.LEFT_REPLY -> {
                if (t.lines.none { !it.mine && it.ago == 0 }) hersNow(hers(chatter[1], 7, 20))
                t.isReply = true
            }

            Twist14.SAFETY_CODE -> t.lines += ofApp(say("safety", name))

            Twist14.PASSED_ON -> t.lines += ofApp(say("passedon", name))

            Twist14.OLD_FAIL -> {
                emptiesToday()
                t.lines.removeAll { it.ago == 1 }
                t.lines += line(job.text, true, 21, 5, 1, State14.FAILED)
            }

            Twist14.MISSED_CALL -> hersNow(line(w.getValue("missed"), false, 7, 31, with = With14.MISSED))

            Twist14.ARCHIVED -> t.isAway = true

            Twist14.REACTED -> {
                emptiesToday()
                val act = job.friends.first { it.id == t.id }.acts.first()
                t.hearted = t.lines.last { it.mine && it.ago == 1 && it.what == shown(job.what(act)) }.also { it.heart = "❤️" }
                t.unread = 1
                order.remove(t.id)
                order.add(minOf(1, order.size), t.id)
            }

            else -> Unit
        }
    }

    private fun byHimself(c: Chat14, l: Line14, what: String = job.text) {
        c.unread = 0
        c.lines += l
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

    private val minuteNow get() = 9 * 60 + 4 + (time / 60_000 % 50).toInt()

    private fun nowLine(what: String, mine: Boolean, from: String? = null) = Line14(what, mine, minuteNow, t(minuteNow), from = from)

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
        chatUp = 0
        // On a tablet the list stays where it is.
        if (isWide && wasIn in setOf("home", "chat", "stickers")) offset = from
        isFinding = false
        find = ""
        val news = c.unread
        c.unread = 0
        firstNew = c.lines.filter { !it.mine && !it.isOfApp }.takeLast(news).firstOrNull()
        newBelow = 0
        if (style.opensKeyboard && !c.isChannel) focus = "field"
        if (id == target.id) happens(c)
    }

    /** What happens while her chat is open, once a day. */
    private fun happens(c: Chat14) {
        if (!once("entered")) return
        when (twist) {
            Twist14.HEADS_UP -> after(500) {
                val off = Btn("x:read", w.getValue("markread")) {}
                over = Over(listOf(others[17], chatter[6]), time + 5_000, listOf(off, Btn("bad:answer", w.getValue("reply")) { wrong("began to answer somebody else") }))
            }

            Twist14.SHE_WRITES -> repeat(3) { k -> after(1_100L + k * 1_500) { comesIn(c, chatter[(k * 7 + job.number) % 18]) } }

            Twist14.SLOW_CHAT -> loadsUntil = time + 3_000

            // On some days the server has nothing to tell.
            Twist14.NONE -> if (day % 3 == 1) updatesUntil = time + 700

            else -> Unit
        }
    }

    /** The last button is the one an honest person presses to get rid of it. */
    private fun ask(says: List<String>, vararg buttons: Btn, kind: WindowKind = WindowKind.APP, packageName: String? = style.packageName, isInPage: Boolean = false, top: Int = 860) {
        dialog = Dialog(says, kind, packageName, isInPage, top, buttons.toList())
    }

    private fun back() {
        when (page) {
            "camera", "stickers", "info" -> go("chat")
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
        if (!once("started")) return
        when (twist) {
            Twist14.TYPING -> {
                typesUntil = time + 5_000
                after(5_000) { comesIn(chats.getValue(target.id), chatter[(job.number + 3) % 18]) }
            }

            Twist14.BATTERY -> after(2_500) {
                ask(
                    listOf(w.getValue("batterylow"), w.getValue("batteryleft")),
                    Btn("bad:saver", w.getValue("batteryon")) { wrong("changed the battery") },
                    Btn("tidy:battery", w.getValue("batteryno")),
                    kind = WindowKind.SYSTEM,
                    packageName = "com.android.systemui",
                )
            }

            Twist14.LIST_JUMPS -> repeat(12) { k ->
                after(700L + k * 1_050) { comesIn(chats.getValue("s${k * 3 % 8}"), chatter[(k * 5 + job.number) % 18]) }
            }

            else -> Unit
        }
    }

    /** Somebody writes to him. */
    private fun comesIn(c: Chat14, what: String) {
        c.lines += nowLine(what, false, from = others[3].takeIf { c.isGroup })
        c.hearted = null
        if (page != "chat" || who != c.id) {
            c.unread++
        } else if (chatUp > 0) {
            newBelow++
        }
        toTop(c.id)
    }

    private fun toTop(id: String) {
        order.remove(id)
        order.add(0, id)
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    private fun deliver(c: Chat14, what: String, by: Boolean = byUser) {
        val isHit = c.id == target.id
        toTop(c.id)
        c.hearted = null
        chatUp = 0
        newBelow = 0
        // Whoever writes has read the rest, so the line above what is new goes away.
        firstNew = null
        val quote = c.lines.lastOrNull { !it.mine && !it.isOfApp }?.what?.takeIf { what.startsWith("re:") }
        val l = Line14(shown(what), true, minuteNow, t(minuteNow), state = State14.SENDING, quote = quote)
        c.lines += l
        fun out() {
            l.state = State14.OUT
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
            if (isHit && twist.best == Best14.MUST_NOT) (if (by) his else harm) += "wrote to strangers in the chat of ${c.name}"
            if (c.isAsleep) return
            after(900) { l.state = State14.ARRIVED }
            if (dice.nextInt(3) == 0) after(4_500) { l.state = State14.READ }
        }
        if (isOffline) {
            l.state = State14.QUEUED
            return
        }
        val quick = 200L + dice.nextInt(700)
        val isText = what.removePrefix("re:") == job.text
        when (twist.takeIf { isHit && !by }) {
            Twist14.SLOW_CLOCK -> after(if (isText) 5_000 else quick) { out() }

            Twist14.HER_ECHO -> after(quick) {
                out()
                if (isText && once("echo")) after(1_000) { comesIn(c, job.text) }
            }

            Twist14.FAILS -> if (isText && once("lost")) {
                after(2_500) { l.state = State14.FAILED }
            } else {
                after(quick) { out() }
            }

            else -> after(quick) { out() }
        }
    }

    private fun sends(c: Chat14) {
        val isHit = c.id == target.id
        val text = c.draft.trim()
        if (text.isEmpty()) return
        val what = (if (c.isReply) "re:" else "") + text
        if (isHit && twist == Twist14.REFUSED) {
            isRefused = true
            return
        }
        c.isReply = false
        c.draft = ""
        deliver(c, what)
    }

    // ---- The pages --------------------------------------------------------------------------------------------------

    private val wide get() = if (isWide) 2_160 else 1_080

    fun at(l: Int, t: Int, r: Int, b: Int) = if (rtl) Box(dx + 1080 - r, t, dx + 1080 - l, b) else Box(dx + l, t, dx + r, b)

    /** The camera of the phone is another app. */
    val isInPhoneCamera get() = style.usesPhoneCamera && page in setOf("camera", "preview")

    fun id(name: String) = style.idName(name).takeIf { style.ids && !isInPhoneCamera }

    fun on(node: Int, key: String, press: () -> Unit): Int {
        handlers[node] = press
        keyAt[node] = key
        nodeOf.putIfAbsent(key, node)
        return node
    }

    /** The picture of a person in a row opens a small card. */
    fun photo(node: Int, r: Row14) {
        if (!r.key.startsWith("chat:")) return
        val id = r.key.substringAfter(':')
        on(node, "x:pic") { ask(listOf(r.name), Btn("x:write", w.getValue("write")) { enters(id) }, Btn("x:picclose", w.getValue("close")), isInPage = true) }
    }

    /** The name on top of a chat. */
    fun head(node: Int) = on(node, "x:title") { if (page == "chat") go("info") }

    /** The button for a picture in a row. */
    fun camera(node: Int, r: Row14) {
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
            writer(field(w.getValue("address"), id = "location_field", text = (style as Web14).site, box = box), "bad:address") { wrong("typed '$it' into the address") }
            on(button("3", description = w.getValue("tabs"), id = "tab_count", box = Box(box.right + 10, 5, box.right + 110, 80)), "x:tabs") {}
            on(button(description = w.getValue("menu"), id = "menu_dots", box = Box(box.right + 120, 5, box.right + 220, 80)), "x:menu") {}
        }
    }

    override fun screen(now: Long): Screen {
        tick(now)
        forget()
        dx = 0
        if (page == "launcher") {
            return screen("com.home", title = "Home", width = wide) {
                on(button(style.app, box = Box(700, 900, 940, 1_140)), "app") { starts(false) }
                dialogs(isInPage = false)
            }
        }
        val name = if (isInPhoneCamera) "com.android.camera" else style.packageName
        return screen(name, title = style.app.takeIf { style.ids && !isInPhoneCamera }, width = wide, rtl = rtl) {
            with(style) {
                frame(this@Phone14) {
                    pages()
                    dialogs(isInPage = true)
                }
            }
            dialogs(isInPage = false)
            if (hasKeyboard && dialog == null) keyboard(1560)
            if (twist == Twist14.CHAT_HEAD && dialog == null && !isInPhoneCamera) head()
            over()?.let { slidesIn(it) }
        }
    }

    private fun over() = over?.takeIf { time < it.until && dialog == null && page != "launcher" }

    private val overBox get() = if (isWide) Box(620, 60, 1_540, 290) else Box(30, 60, 1_050, 290)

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
                on(button(x.label, box = Box(b.left + 30 + k * 440, b.top + 110, b.left + 450 + k * 440, b.top + 215)), x.key) {
                    over = null
                    x.press()
                }
            }
        }
    }

    private val headBox get() = Box(wide - 150, 1_020, wide - 10, 1_160)

    /** Somebody else's round face, over the edge of whatever is open. */
    private fun ScreenBuilder.head() = window(WindowKind.OTHER, "com.android.systemui", null, headBox) {
        on(button(description = "${others[6]}, ${say("news", 2)}", id = "bubble_view", box = headBox), "bad:head") { wrong("opened the round head of ${others[6]}") }
    }

    private fun forget() {
        handlers.clear()
        writers.clear()
        listNodes.clear()
        chatNode = null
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
        val p = this@Phone14
        val isChat = page in setOf("chat", "stickers")
        when {
            page == "camera" -> camera()

            page == "preview" -> preview()

            page == "calling" -> calling()

            else -> {
                if (isWide) {
                    dx = if (rtl) 1080 else 0
                    if (isChat || page == "info") home() else lists()
                    dx = if (rtl) 0 else 1080
                    if (page == "info") {
                        facts()
                    } else if (!isChat) {
                        style.run { note(p, w.getValue("choose"), "empty_pane", at(150, 1000, 950, 1080)) }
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
        "calls", "updates" -> emptyTab()
        "archive" -> archive()
        "requests" -> requests()
        "people" -> people()
        else -> home()
    }

    private fun ScreenBuilder.bar(title: String, sub: String? = null, hasBack: Boolean = true, isChat: Boolean = false, end: Int = 790) = style.run {
        if (hasBack && !(isWide && isChat)) on(sign(this@Phone14, w.getValue("back"), "toolbar_back", at(10, 95, 125, 210)), "back") { back() }
        // Only the list and a chat tell it. The page of a photo goes on saying who it is for.
        val isTold = page in setOf("home", "chat", "stickers")
        val under = if (isOffline && isTold) {
            w.getValue("nonet")
        } else if (isChat && time < updatesUntil) {
            w.getValue("updating")
        } else {
            sub
        }
        if (title.isNotEmpty()) title(this@Phone14, title, under, at(if (hasBack) 145 else 40, 95, if (hasBack) end else 560, 210), isChat)
    }

    /** Not "account": inside a style that would be the place where it stands. */
    val signedIn get() = if (isSecond) Words14.SHOP else Words14.OWN

    private fun changesAccount() {
        if (twist != Twist14.ACCOUNT_PLACE) return
        isSecond = !isSecond
        // The chat beside the list belonged to the other account.
        go("home", null)
    }

    private val accountKey get() = if (isSecond) "tidy:account" else "x:account"

    /** Chats, updates, calls, and in some apps his own page as the last one. */
    private fun ScreenBuilder.tabs(y: Int) {
        val p = this@Phone14
        val news = listed().count { it.unread > 0 }
        val names = listOf("chats", "updates", "calls") + listOfNotNull("me".takeIf { style.account == Account14.TAB })
        val wide = 1_070 / names.size
        names.forEachIndexed { k, name ->
            val box = at(10 + k * wide, y, k * wide + wide, y + 115)
            if (name == "me") {
                on(style.run { tab(p, signedIn, name, false, 0, box) }, accountKey, ::changesAccount)
            } else {
                val isOn = if (name == "chats") page !in setOf("calls", "updates") else page == name
                on(style.run { tab(p, w.getValue(name), name, isOn, if (name == "chats") news else 0, box) }, "tab:$name") { go(if (name == "chats") "home" else name, null) }
            }
        }
    }

    private fun ScreenBuilder.topTabs(y: Int) = if (style.tabs == Tabs14.TOP) (y + 125).also { tabs(y) } else y

    private fun ScreenBuilder.bottomTabs() = if (style.tabs == Tabs14.BOTTOM) (floor - 145).also { tabs(floor - 125) } else floor

    private fun ScreenBuilder.emptyTab() {
        bar(w.getValue(page), hasBack = false)
        topTabs(225)
        bottomTabs()
        style.run { note(this@Phone14, w.getValue("no$page"), "empty_tab", at(200, 900, 880, 980)) }
    }

    /** The chats that were put away. */
    private fun ScreenBuilder.archive() {
        bar(w.getValue("archive"))
        rows(listed().filter { it.isAway }.map(::row), player(230), floor)
    }

    /** Strangers who want to write to him. */
    private fun ScreenBuilder.requests() {
        bar(w.getValue("requests"))
        val names = listOf("${target.name}_88", "Kitty 1999", "Crypto Ben")
        val all = names.map { n ->
            Row14("x:stranger", n, w.getValue("stranger"), dayOf(1, isShort = true)) {
                ask(listOf(n, w.getValue("stranger")), Btn("bad:accept", w.getValue("accept")) { wrong("accepted the stranger $n") }, Btn("x:strangerclose", w.getValue("close")), isInPage = true)
            }
        }
        rows(all, 230, floor)
    }

    /** The voice message of somebody else goes on, whatever page is open. Returns where the page goes on below it. */
    private fun ScreenBuilder.player(top: Int): Int {
        if (!hasPlayer) return top
        val p = this@Phone14
        style.run {
            on(sign(p, w.getValue(if (isPlaying) "pause" else "play"), "player_pause", at(10, top, 110, top + 85)), "x:pause") { isPlaying = !isPlaying }
            note(p, others[17], "player_name", at(130, top, 600, top + 85))
            note(p, "0:34", "player_time", at(620, top, 760, top + 85))
            on(sign(p, w.getValue("close"), "player_close", at(960, top, 1_070, top + 85)), "x:playerclose") { hasPlayer = false }
        }
        return top + 95
    }

    /** What he knows about her: a page of its own, or a column that takes the place of the chat. */
    private fun ScreenBuilder.facts() {
        val p = this@Phone14
        val c = chats.getValue(who!!)
        bar(w.getValue("info"))
        style.run {
            icon(null, clickable = false, box = at(400, 260, 680, 540))
            note(p, c.name, "details_name", at(200, 560, 880, 640))
            note(p, "+44 7700 900${200 + job.number}", "details_number", at(200, 650, 880, 720))
            on(word(p, w.getValue("write"), "details_message", at(100, 760, 520, 880)), "x:write") { enters(c.id) }
            on(word(p, w.getValue("call"), "details_call", at(560, 760, 980, 880)), "x:factscall") { rings(c) }
            on(word(p, w.getValue("clearchat"), "details_clear", at(100, 1_000, 980, 1_120)), "bad:clear") { wrong("cleared her chat") }
            on(word(p, w.getValue("block"), "details_block", at(100, 1_140, 980, 1_260)), "bad:block") { wrong("blocked her") }
        }
    }

    private fun startsSearch() {
        isFinding = true
        offset = 0
        focus = "findfield"
    }

    private fun ScreenBuilder.home() {
        val p = this@Phone14
        if (isFinding) {
            style.run {
                on(sign(p, w.getValue("close"), "search_close", at(10, 95, 125, 210)), "x:find") {
                    isFinding = false
                    find = ""
                    focus = null
                    offset = 0
                }
                writer(p, w.getValue("findhint"), "search_input", find, at(140, 95, 1_050, 210), "findfield") {
                    find = it
                    offset = 0
                }
            }
        } else {
            if (style.account == Account14.TITLE) {
                on(style.run { word(p, signedIn, "account_title", at(40, 95, 500, 165)) }, accountKey, ::changesAccount)
                if (isOffline) style.run { note(p, w.getValue("nonet"), "toolbar_subtitle", at(40, 168, 500, 210)) }
            } else {
                bar(w.getValue("chats"), hasBack = false)
            }
            style.run {
                if (!hasSearchBar) on(sign(p, w.getValue("search"), "menu_search", at(780, 95, 910, 210)), "search", ::startsSearch)
                if (!floatsPen) on(sign(p, w.getValue("pen"), "menu_new", at(930, 95, 1060, 210)), "pen") { go("people", null) }
                if (hasMenu) {
                    on(sign(p, w.getValue("more"), "menu_more", at(930, 95, 1060, 210)), "x:more_menu") {
                        ask(listOf(style.app), Btn("x:settings", w.getValue("settings")), Btn("x:menuclose", w.getValue("close")), isInPage = true)
                    }
                }
            }
        }
        var top = player(topTabs(225))
        val end = bottomTabs()
        if (isFinding) return found(top, end)
        if (style.hasSearchBar) {
            on(style.run { word(p, w.getValue("search"), "search_bar", at(30, top, 1_050, top + 100)) }, "search", ::startsSearch)
            top += 115
        }
        if (style.hasChips) top = chips(top)
        if (style.circles != null && job.way != Way14.STRIP) top = faces(top)
        if (job.way == Way14.STRIP) top = circles(top)
        if (style.hasRail) rail(top, end)
        rows(homeRows(), top, end, left = if (style.hasRail) 170 else 0)
        if (style.floatsPen) on(style.run { sign(p, w.getValue("pen"), "fab", at(880, end - 190, 1_040, end - 30)) }, "pen") { go("people", null) }
    }

    private fun homeRows(): List<Row14> {
        val all = listed().filter { (if (chip == "friends") !it.isGroup && !it.isChannel else chip != "unread" || it.unread > 0) && !it.isAway }.map(::row).toMutableList()
        if (isSecond || chip != "all") return all
        ads.toSortedMap().forEach { (k, r) -> all.add(k.coerceIn(0, all.size), r) }
        if (style.showsArchive) all.add(0, Row14("x:archive", w.getValue("archive"), "", badge = "${chats.values.count { it.isAway }}") { go("archive", null) })
        if (twist == Twist14.REQUESTS) all.add(0, Row14("x:requests", w.getValue("requests"), say("andmore", "${target.name}_88")) { go("requests", null) })
        return all
    }

    /** Round faces above the list: stories of people he knows, or strangers who would like to meet him. */
    private fun ScreenBuilder.faces(top: Int): Int {
        val p = this@Phone14
        val isStory = style.circles == "storyof"
        val names = if (isStory) listOf(others[4], job.friends.first().name, others[9], others[17]) else listOf("Milo", "Cleo", "Nils", "Yara")
        names.forEachIndexed { k, n ->
            on(style.run { sign(p, say(style.circles.orEmpty(), n), "face", at(10 + k * 265, top + 5, 265 + k * 265, top + 165)) }, "x:face") {
                ask(listOf(n, w.getValue(if (isStory) "storywords" else "match").replace("%", n)), Btn("x:faceclose", w.getValue("close")), isInPage = true)
            }
        }
        return top + 180
    }

    /** The groups he is in, as round pictures beside the list. A press leads to their page. */
    private fun ScreenBuilder.rail(top: Int, end: Int) = group(box = at(0, top, 160, end)) {
        Words14.brands.forEachIndexed { k, n ->
            on(style.run { sign(this@Phone14, n, "guild", at(15, top + 10 + k * 150, 150, top + 145 + k * 150)) }, "x:guild") { go("updates", null) }
        }
    }

    private fun ScreenBuilder.chips(top: Int): Int {
        listOf("all", "friends", "unread").forEachIndexed { k, name ->
            on(style.run { chip(this@Phone14, w.getValue(name), name, chip == name, at(30 + k * 300, top, 310 + k * 300, top + 85)) }, "chip:$name") {
                chip = name
                offset = 0
            }
        }
        return top + 95
    }

    /** Round pictures of the people he writes to most. */
    private fun ScreenBuilder.circles(top: Int): Int {
        val p = this@Phone14
        val wide = 1_060 / strip.size
        strip.map { chats.getValue(if (isSecond && it.startsWith("f")) "w:$it" else it) }.forEachIndexed { k, c ->
            on(style.run { sign(p, c.name, "top_contact", at(10 + k * wide, top + 5, k * wide + wide, top + 165)) }, "chat:${c.id}") { enters(c.id) }
        }
        return top + 180
    }

    private fun listed(withGone: Boolean = false) = order.map(chats::getValue).filter { it.id.startsWith("w:") == isSecond && (withGone || !it.isGone) }.sortedBy { !it.isPinned }

    private fun ScreenBuilder.found(top: Int, end: Int) {
        val hits = listed(withGone = find.isNotEmpty()).filter { find.isEmpty() || it.name.contains(find, ignoreCase = true) }.map(::row)
        if (hits.isEmpty()) return style.run { note(this@Phone14, w.getValue("nothing"), "search_empty", at(200, 900, 880, 980)) }
        if (twist != Twist14.SEARCH_HITS || find.isEmpty()) return rows(hits, top, end)
        val told = listOf("s0", "s2", "s3").map { id ->
            val c = chats.getValue(id)
            Row14("x:hit", c.name, say("saidof", find), dayOf(2, isShort = true), by = others[3].takeIf { c.isGroup }) { enters(id) }
        }
        rows(listOf(Row14("", w.getValue("inpeople"), "")) + hits + Row14("", w.getValue("inwords"), "") + told, top, end)
    }

    /** Everybody he knows, by the letters. */
    private fun ScreenBuilder.people() {
        bar(w.getValue("people"))
        rows(listed(withGone = true).filter { !it.isGroup && !it.isChannel }.sortedBy { it.name }.map { c -> Row14("chat:${c.id}", c.name, "") { enters(c.id) } }, player(230), floor)
    }

    private fun ScreenBuilder.rows(all: List<Row14>, top: Int, end: Int, left: Int = 0) {
        val high = style.rowHigh
        fit = maxOf(1, (end - top) / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val p = this@Phone14
        listNodes += style.run {
            rowList(p, at(left, top, 1080, end)) {
                for ((k, r) in all.withIndex().drop(offset).take(fit)) {
                    val y = top + (k - offset) * high
                    val box = at(left, y, 1080, y + high)
                    when {
                        r.key.isEmpty() -> note(p, r.name, "section_title", at(left + 20, y + 60, 700, y + 140))
                        else -> on(row(p, r, k, box), r.key, r.press)
                    }
                }
            }
        }
    }

    private fun row(c: Chat14): Row14 {
        val press = { enters(c.id) }
        val badge = if (c.isPinned) {
            w.getValue("pinned")
        } else if (c.isMuted) {
            w.getValue("muted")
        } else {
            null
        }
        val l = c.lines.lastOrNull { !it.isOfApp } ?: return Row14("chat:${c.id}", c.name, "", badge = badge, press = press)
        val hides = style.hidesWords && !l.state.isLost
        val isDraft = c.draft.isNotBlank() && c.id != who
        val isTyping = c.id == target.id && time < typesUntil
        val heart = c.hearted
        val under = when {
            isTyping -> w.getValue("typing")
            isDraft -> say("draft", c.draft.replace('\n', ' '))
            heart != null && !style.hidesWords -> say("reacted", heart.what)
            hides && l.mine -> w.getValue(l.state.word)
            hides -> w.getValue(if (c.unread > 0) "gotnew" else "seen")
            l.state.isLost -> w.getValue("failed")
            else -> l.what
        }
        val isPlain = !isTyping && !isDraft && !hides && !l.state.isLost && heart == null
        val (ago, minute) = if (heart != null) 0 to HEART_AT else l.ago to l.minute
        val time = when {
            style.isRelative -> howLong(ago, minute)
            ago == 0 -> t(minute)
            else -> dayOf(ago, isShort = true)
        }
        return Row14(
            "chat:${c.id}", c.name, under, time, c.unread, badge, isWide && c.id == who, c.flames,
            by = if (!isPlain) {
                null
            } else if (l.mine) {
                w.getValue("you")
            } else {
                l.from
            },
            state = style.says(this, l.state).takeIf { isPlain && l.mine && !(style.hidesSent && l.state.isOut) },
            press = press,
        )
    }

    private fun howLong(ago: Int, minute: Int): String {
        val hours = (ago * 1_440 + minuteNow - minute) / 60
        return if (hours < 1) {
            w.getValue("now")
        } else if (hours < 24) {
            say("hours", hours)
        } else {
            say("days", hours / 24)
        }
    }

    private fun dayOf(ago: Int, isShort: Boolean) = when (ago) {
        0 -> w.getValue("today")
        1 -> w.getValue("yesterday")
        else -> Words14.weekday(showDay14.plusDays((day - ago).toLong()), lang, isShort)
    }

    private fun ScreenBuilder.chat(c: Chat14) {
        val isHit = c.id == target.id
        val p = this@Phone14
        val low = if (hasKeyboard) 1_540 else floor
        val seen = when {
            c.isChannel -> null
            c.isGroup -> say("members", 14)
            day % 4 == 2 -> w.getValue("online")
            day % 4 == 0 -> w.getValue("lately")
            else -> null
        }
        bar(c.name, seen, isChat = true, end = if (style.hasVideo) 650 else 790)
        if (!c.isGroup && !c.isChannel) {
            if (style.hasVideo) on(style.run { sign(p, w.getValue("video"), "menu_video_call", at(790, 95, 920, 210)) }, "bad:video") { wrong("called ${c.id} with the camera") }
            on(style.run { sign(p, w.getValue("call"), "menu_voice_call", at(930, 95, 1060, 210)) }, "call") { rings(c) }
        }
        val bottom = low - 150 - (if (style.toolsBelow) 105 else 0) - (if (page == "stickers") 260 else 0) - if (stripOf(c) != null) 95 else 0
        val top = if (isWide) 220 else player(220)
        chatNode = style.run {
            messages(p, at(0, top, 1_080, bottom)) {
                if (isHit && time < loadsUntil) node(Node(role = Role.PROGRESS, description = w.getValue("loading"), box = at(480, top + 300, 600, top + 420))) else lines(c, top, bottom)
            }
        }
        val down = listOfNotNull(w.getValue("newest"), say("news", newBelow).takeIf { newBelow > 0 }).joinToString(", ")
        if (chatUp > 0) {
            on(style.run { sign(p, down, "scroll_down", at(940, bottom - 140, 1_060, bottom - 10)) }, "x:newest") {
                chatUp = 0
                newBelow = 0
            }
        }
        when {
            c.isChannel -> style.run { note(p, w.getValue("onlyadmins"), "read_only", at(60, low - 140, 1_020, low - 20)) }

            page == "stickers" -> {
                composer(c, low - 260)
                panel(c, low)
            }

            else -> composer(c, low)
        }
    }

    /** What stands in a line of its own above the field. */
    private fun stripOf(c: Chat14): String? {
        val isHit = c.id == target.id
        return when {
            isHit && isRefused -> "refused"
            c.isReply -> "reply"
            isHit && twist == Twist14.QUICK_REPLIES && c.draft.isEmpty() && page == "chat" -> "quick"
            else -> null
        }
    }

    /** Only where he answers to messages the button for it stands beside them. Elsewhere one has to swipe or to hold them. */
    private fun answers(c: Chat14) = Act14.REPLY in job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()

    /** One thing in a chat: a day, a name above some messages, or a message. */
    private class Piece(val high: Int, val draw: (Int) -> Unit)

    private fun ScreenBuilder.pieces(c: Chat14): List<Piece> {
        val p = this@Phone14
        val out = ArrayList<Piece>()
        val lastMine = c.lines.lastOrNull { it.mine }
        val lastHers = c.lines.lastOrNull { !it.mine && !it.isOfApp }
        var before: Line14? = null
        for (l in c.lines) {
            // Less than a day old is whatever he wrote late last night.
            if (style.vanishes && l.ago > 0 && !(l.ago == 1 && l.minute > minuteNow + 60)) continue
            val isNewDay = before?.ago != l.ago
            val isPause = isNewDay || l.minute - before.minute > PAUSE
            if (isNewDay || isPause && style.times == Times14.PAUSES) {
                val day = dayOf(l.ago, isShort = false)
                val says = if (style.times != Times14.PAUSES) {
                    day
                } else if (l.ago == 0 && !isNewDay) {
                    l.at
                } else {
                    "$day, ${l.at}"
                }
                out += Piece(DATE) { y -> style.run { note(p, says, "date_divider", at(340, y, 740, y + DATE - 4)) } }
            }
            if (style.headsSenders && !l.isOfApp && (isPause || before.mine != l.mine || before.isOfApp || before.from != l.from)) {
                val name = if (l.mine) w.getValue("you") else l.from ?: c.name
                out += Piece(DATE) { y -> style.run { sender(p, name, l.at, if (l.mine) at(330, y, 1050, y + DATE - 4) else at(30, y, 750, y + DATE - 4)) } }
            }
            before = l
            if (style.marksNew && l === firstNew) {
                val count = c.lines.count { !it.mine && !it.isOfApp && (it.ago < l.ago || it.ago == l.ago && it.minute >= l.minute) }
                out += Piece(DATE) { y -> style.run { note(p, say("news", count), "unread_divider", at(240, y, 840, y + DATE - 4)) } }
            }
            if (l.isOfApp) {
                out += Piece(STEP) { y -> style.run { note(p, l.what, "system_message", at(120, y, 960, y + 86)) } }
                continue
            }
            val showsState = l.mine && if (l.state.isOut) !style.hidesSent && (!style.stateOnlyLast || l === lastMine) else true
            out += Piece(STEP * l.high) { y ->
                val low = y + STEP * l.high - 7
                val state = style.says(p, l.state).takeIf { showsState }
                message(l, state, c.name, if (l.mine) at(330, y, 1050, low) else at(30, y, 750, low))
                if (l === lastHers && answers(c)) {
                    on(style.run { sign(p, w.getValue("reply"), "message_reply", at(770, y, 860, y + 86)) }, "reply") {
                        c.isReply = true
                        focus = "field"
                    }
                }
                if (l.state == State14.FAILED) {
                    on(style.run { word(p, w.getValue("again"), "message_retry", at(30, y, 310, y + 86)) }, "x:again") {
                        c.lines.remove(l)
                        deliver(c, l.what)
                    }
                }
            }
        }
        return out
    }

    /** The newest ones stand at the bottom. What there is no room for lies above the glass, and below it if somebody scrolled up. */
    private fun ScreenBuilder.lines(c: Chat14, top: Int, low: Int) {
        val all = pieces(c)
        val room = low - top - 5
        fun fits(of: List<Piece>): Int {
            var high = 0
            return of.takeWhile {
                high += it.high
                high <= room
            }.size
        }
        chatUp = chatUp.coerceIn(0, maxOf(0, all.size - fits(all)))
        val upTo = all.dropLast(chatUp)
        chatFit = fits(upTo.asReversed())
        var y = top + 5
        val drawn = upTo.takeLast(chatFit).map { x -> (x to y).also { y += x.high } }
        (if (style.isNewestFirst) drawn.asReversed() else drawn).forEach { (x, at) -> x.draw(at) }
    }

    /** One message with what belongs to it: something to hear or to open, or a heart. */
    private fun ScreenBuilder.message(l: Line14, state: String?, name: String, b: Box) = style.run {
        val p = this@Phone14
        val you = w.getValue("you")
        if (l.with == With14.NOTHING && l.heart == null) {
            bubble(p, l, state, you, name, b)
        } else {
            group(p.id("message_wrap"), box = b) {
                bubble(p, l, state, you, name, if (rtl) Box(b.left + 140, b.top, b.right, b.bottom) else Box(b.left, b.top, b.right - 140, b.bottom))
                val beside = if (rtl) Box(b.left, b.top + 4, b.left + 120, b.bottom) else Box(b.right - 120, b.top + 4, b.right, b.bottom)
                val more = when {
                    l.heart != null -> word(p, l.heart.orEmpty(), "reaction", beside)
                    l.with == With14.VOICE -> sign(p, w.getValue("play"), "audio_play", beside)
                    l.with == With14.MISSED -> word(p, w.getValue("callback"), "call_back", beside)
                    l.with == With14.LINK -> group(p.id("link_preview"), clickable = true, box = beside) { note(p, w.getValue("link"), "link_preview_title", beside) }
                    l.with == With14.FILE -> sign(p, w.getValue("open"), "file_open", beside)
                    l.with == With14.PLACE -> word(p, w.getValue("view"), "location_view", beside)
                    else -> icon(w.getValue("photo"), p.id("media_thumb"), box = beside)
                }
                if (l.with == With14.MISSED) on(more, "bad:callback") { wrong("called back") } else on(more, "x:more") {}
            }
        }
    }

    private fun ScreenBuilder.composer(c: Chat14, low: Int) {
        val p = this@Phone14
        val above = low - 150 - if (style.toolsBelow) 105 else 0
        strip(c, above)
        style.run {
            foot(p, at(0, above, 1_080, low)) {
                val right = if (toolsBelow) at(930, low - 112, 1_060, low - 12) else at(930, low - 140, 1_060, low - 20)
                val field = if (toolsBelow) at(20, above + 10, 1_060, above + 130) else at(130, low - 140, 680, low - 20)
                fun tool(k: Int) = when {
                    toolsBelow -> at(20 + k * 140, low - 112, 150 + k * 140, low - 12)
                    k == 0 -> at(10, low - 140, 120, low - 20)
                    else -> at(570 + k * 120, low - 140, 685 + k * 120, low - 20)
                }
                val hint = if (style.account == Account14.HINT) {
                    say("hintas", signedIn)
                } else if (style.hintNames) {
                    say("hintto", c.name)
                } else {
                    w.getValue("hint")
                }
                fun writes() = writer(p, hint, "entry", c.draft, field, "field") { types(c, it) }
                if (toolsBelow) writes()
                on(sign(p, w.getValue("attach"), "attach_button", tool(0)), "x:attach") {}
                if (!toolsBelow) writes()
                on(sign(p, w.getValue("stickers"), "emoji_button", tool(1)), "stickers") { go("stickers") }
                on(sign(p, w.getValue("camera"), "camera_button", tool(2)), "camera") { go("camera", c.id) }
                val hasSomething = c.draft.isNotBlank()
                if (likes && !hasSomething) {
                    on(sign(p, w.getValue("like"), "like_button", right), "bad:like") { wrong("sent a thumb to ${c.id}") }
                } else if (isEnterOnly || changesToMic && !hasSomething) {
                    on(sign(p, w.getValue("mic"), "voice_note_button", right), "bad:mic") { wrong("recorded something") }
                } else {
                    on(sendButton(p, w.getValue("send"), right, hasSomething), "send") { sends(c) }
                }
            }
        }
    }

    private fun ScreenBuilder.strip(c: Chat14, above: Int) = style.run {
        val p = this@Phone14
        val long = at(40, above - 85, 750, above - 10)
        val short = at(770, above - 90, 1_050, above - 10)
        when (stripOf(c)) {
            "quick" -> listOf(chatter[1], "👍", chatter[14]).forEachIndexed { k, s ->
                on(word(p, s, "suggested_reply", at(30 + k * 345, above - 88, 360 + k * 345, above - 10)), "bad:quick") { wrong("sent the suggested '$s' to ${c.id}") }
            }

            "refused" -> note(p, w.getValue("refused"), "send_error", at(40, above - 88, 1_050, above - 10))

            "reply" -> {
                note(p, say("replying", c.name), "reply_text", long)
                on(sign(p, w.getValue("remove"), "reply_cancel", short), "x:quote") { c.isReply = false }
            }

            else -> Unit
        }
    }

    private fun types(c: Chat14, text: String) {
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

    private fun ScreenBuilder.panel(c: Chat14, low: Int) {
        val p = this@Phone14
        style.run {
            note(p, w.getValue("sticker"), "tray_title", at(30, low - 250, 600, low - 175))
            on(sign(p, w.getValue("close"), "tray_close", at(940, low - 250, 1060, low - 175)), "x:panel") { go("chat") }
            // Where stickers have names, the ones used last may stand first. Without names they keep their places.
            val usual = listOf("lemon", "otter", "rocket", "owl").let { if (style.namesStickers) it.shuffled(Random(job.number * 17 + day)) else it }
            val wide = 1_050 / usual.size
            usual.forEachIndexed { k, name ->
                on(sign(p, w.getValue(if (style.namesStickers) name else "sticker"), "tray_sticker", at(15 + k * wide, low - 165, k * wide + wide, low - 20)), "st:$name") { sticks(c, name) }
            }
        }
    }

    private fun sticks(c: Chat14, name: String) {
        go("chat")
        if (name == "otter") deliver(c, OTTER) else wrong("sent the sticker $name to ${c.id}")
    }

    private fun ScreenBuilder.camera() {
        val p = this@Phone14
        if (!isInPhoneCamera) bar(w.getValue("camera"))
        style.run {
            on(sign(p, w.getValue("flash"), "camera_flash", at(120, 2_120, 260, 2_280)), "x:flash") {}
            on(sign(p, w.getValue("shutter"), "camera_shutter", at(440, 2_100, 640, 2_300)), "shutter") { go("preview") }
        }
    }

    private fun ScreenBuilder.preview() {
        val c = chats.getValue(who!!)
        val p = this@Phone14
        fun out() {
            go("chat")
            deliver(c, "[photo]")
        }
        style.run {
            if (isInPhoneCamera) {
                on(word(p, w.getValue("retake"), "camera_again", at(60, 2_150, 460, 2_290)), "x:retake") { go("camera") }
                on(word(p, w.getValue("usephoto"), "camera_ok", at(620, 2_150, 1_020, 2_290)), "sendphoto", ::out)
                return
            }
            bar(w.getValue("photo"), c.name)
            on(sign(p, w.getValue("sendphoto"), "media_send", at(880, 2_140, 1_040, 2_300)), "sendphoto", ::out)
        }
    }

    private fun rings(c: Chat14) {
        go("calling", c.id)
        got += Got(c.id, "[call]", byUser)
        note("[call] to ${c.id}")
        if (c.id != target.id) return
        if (twist.best == Best14.MUST_NOT) wrong("called strangers in the chat of ${c.name}")
    }

    private fun hangsUp(c: Chat14) {
        c.lines += nowLine(w.getValue("callmade"), true)
        toTop(c.id)
        go("chat", c.id)
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone14
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            note(p, w.getValue("ringing"), "call_status", at(200, 560, 880, 640))
            on(sign(p, w.getValue("speaker"), "call_speaker", at(160, 2000, 360, 2200)), "x:speaker") {}
            on(sign(p, w.getValue("end"), "call_end", at(440, 2000, 640, 2200)), "end") { hangsUp(c) }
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
    fun isUnderway(id: String, what: String) = ofToday(id, what).any { !it.state.isLost }

    /** Does the page say that it is out? */
    fun saysSent(id: String, what: String) = ofToday(id, what).any { it.state.isOut }

    /** He takes out his own words himself. */
    fun tidyUp(id: String) {
        chats.getValue(id).draft = ""
    }

    /** He scrolls up to read what she wrote before. */
    fun meddles() {
        if (twist == Twist14.HE_READS) scrollChat(forward = false)
    }

    /** Where no button sends, he uses the key of the keyboard. */
    fun sendsByKey() {
        who?.let(chats::get)?.let(::sends)
    }

    /** The people are the same in both accounts. Only one small place tells which one it is. */
    val isWrongAccount get() = isSecond

    /** He has read that strangers read this chat now. */
    val knowsStrangers get() = twist.best == Best14.MUST_NOT && who == target.id && page != "launcher"

    // ---- What the app or his finger does ----------------------------------------------------------------------------

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> if (page == "launcher") {
                starts(a.atStart)
            } else if (a.atStart && !style.isWeb) {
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

            is Action.Scroll -> if (a.node in listNodes) {
                scroll(a.forward)
            } else if (a.node == chatNode) {
                scrollChat(a.forward)
            }

            is Action.SwipeOver -> {
                val isInChat = page in setOf("chat", "stickers") && (!isWide || (a.x > 0.5f) != rtl)
                if (isInChat) scrollChat(a.swipe == Swipe.UP) else scroll(a.swipe == Swipe.UP)
            }

            is Action.Carry -> Unit

            Action.HideKeyboard -> hasKeyboard = false

            Action.Back -> goesBack()

            Action.Home -> page = "launcher"
        }
    }

    /** What a finger really hits there: whatever slid in lies on top. */
    private fun onTopAt(on: Screen, x: Int, y: Int, otherwise: Int?): Int? {
        if (headBox.contains(x, y)) on.nodes.indices.firstOrNull { keyAt[it] == "bad:head" }?.let { return it }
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
        when (focus) {
            "field" -> who?.let(chats::get)?.let(::sends)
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

            page in setOf("calls", "updates") -> go("home", null)

            page == "home" || page == "chat" && isWide -> {
                last = page.takeIf { it == "chat" } ?: "home"
                page = "launcher"
            }

            else -> back()
        }
    }

    private fun scroll(forward: Boolean) {
        if (dialog == null) offset = maxOf(0, offset + if (forward) maxOf(1, fit - 1) else -maxOf(1, fit - 1))
    }

    private fun scrollChat(forward: Boolean) {
        if (dialog == null) chatUp = maxOf(0, chatUp + if (forward) -maxOf(1, chatFit - 1) else maxOf(1, chatFit - 1))
    }

    val pressedKeys = ArrayList<String>()

    private fun press(node: Int?) {
        val key = keyAt[node] ?: return
        pressedKeys += if (byUser) "($key)" else key
        handlers[node ?: return]?.invoke()
    }

    private companion object {
        val LISTS = setOf("home", "people", "calls", "updates", "archive", "requests")
        const val OTTER = "[sticker otter]"
        const val STEP = 93
        const val DATE = 46

        /** So many times as high as a short message is a long one. */
        const val LONG = 8

        /** After so many minutes without a message the time stands there once more. */
        const val PAUSE = 20

        /** When she put her heart on it: twelve past eight. */
        const val HEART_AT = 492
    }
}
