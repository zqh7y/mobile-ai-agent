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
internal enum class State12(val word: String) {
    OUT("out"),
    ARRIVED("arrived"),
    READ("read"),
    SMS("sms"),
    SENDING("sending"),
    UPLOADING("uploading"),
    QUEUED("queued"),
    FAILED("failed"),
    ;

    val isLost get() = this == FAILED
    val isOut get() = this in setOf(OUT, ARRIVED, READ, SMS)
}

/** What a message has beside its words: something to hear, to open or to look at. */
internal enum class With12 { NOTHING, VOICE, LINK, PICTURE, FILE, PLACE }

/** [minute]: of its day. [at]: the same as the country writes it. */
internal class Line12(
    val what: String,
    val mine: Boolean,
    val minute: Int,
    val at: String,
    val ago: Int = 0,
    var state: State12 = State12.OUT,
    val from: String? = null,
    /** The older message it answers to. */
    val quote: String? = null,
    /** Written by the app itself: it belongs to nobody. */
    val isOfApp: Boolean = false,
    val with: With12 = With12.NOTHING,
    /** What the other one put on it. */
    var heart: String? = null,
    /** How many times as high as a short one. */
    val high: Int = 1,
)

internal class Chat12(val id: String, var name: String, val isGroup: Boolean = false) {
    val lines = ArrayList<Line12>()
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
    var hearted: Line12? = null
}

/** What a row of a list shows. A row without a [key] is a heading. */
internal class Row12(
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

/** A made-up messenger of the twelfth exam on one [day] with one [twist]. [got] is what the friends really received. */
internal class Phone12(val job: Job12, val day: Int, val twist: Twist12) : World() {
    val style = job.style
    val isWide = style.isWide

    /** What the app speaks. Its people always write in the language of the job. */
    private val tongue = if (twist == Twist12.TONGUE) Words12.otherTongue(job.lang) else job.lang
    val rtl = tongue == "he"
    private val w = Words12.of(tongue)
    private val dice = Random(job.number * 7_013 + day * 71 + twist.ordinal)

    /** The friend it happens to. */
    val target: Friend12 = job.able(twist).let { it[(job.number + twist.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat12>()
    private val order = ArrayList<String>()
    private val ads = HashMap<Int, Row12>()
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
    private var isSecond = twist == Twist12.ACCOUNT_PLACE

    /** The network is away, and every title says so. What was sent waits. */
    private var isOffline = twist in setOf(Twist12.NET_BAR, Twist12.NET_RETURNS)
    private val waiting = ArrayList<() -> Unit>()

    /** The browser shows another tab. */
    var isElsewhere = twist == Twist12.WEB_TAB
        private set
    private var hasNoList = twist == Twist12.LIST_FAILED
    private var translates = twist == Twist12.TRANSLATES

    private var typesUntil = 0L
    private var greyUntil = 0L
    private var undoUntil = 0L
    private var hasNoAnswer = false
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
    private val others = Words12.others(job.lang)
    private val chatter = Words12.chatter(job.lang)

    init {
        job.friends.forEach { chats[it.id] = Chat12(it.id, it.name) }
        others.withIndex().filter { it.index != 0 && it.index != 14 }.shuffled(Random(job.number + 2_100)).take(10 + dice.nextInt(7)).forEachIndexed { k, (number, n) ->
            chats["s$k"] = Chat12("s$k", n, number in Words12.groups)
        }
        chats["doctor"] = Chat12("doctor", others[0])
        chats["channel"] = Chat12("channel", Words12.of(job.lang).getValue("channel")).also { it.isChannel = true }
        // What is pinned and muted stays so from day to day.
        if (job.number % 3 == 1) chats.getValue("s2").isPinned = true
        if (job.number % 4 == 2) chats.getValue(job.friends.last().id).isPinned = true
        listOf("s1", "channel").forEach { chats.getValue(it).isMuted = true }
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

    private fun ad(): Row12 {
        val name = Words12.brands[day % 5]
        return Row12("ad", name, w.getValue("adwords"), null, badge = w.getValue("adtag")) { wrong("pressed the ad of '$name'") }
    }

    /** The time of the day as this country writes it. */
    private fun t(minute: Int) = when (job.lang) {
        "en" -> "%d:%02d %s".format(if (minute / 60 % 12 == 0) 12 else minute / 60 % 12, minute % 60, if (minute < 720) "AM" else "PM")
        "he" -> "%d:%02d".format(minute / 60, minute % 60)
        else -> "%02d:%02d".format(minute / 60, minute % 60)
    }

    private fun line(
        what: String,
        mine: Boolean,
        hour: Int,
        minute: Int,
        ago: Int = 0,
        state: State12 = State12.OUT,
        from: String? = null,
        isOfApp: Boolean = false,
        with: With12 = With12.NOTHING,
        heart: String? = null,
        high: Int = 1,
    ) = Line12(what, mine, hour * 60 + minute, t(hour * 60 + minute), ago, state, from, null, isOfApp, with, heart, high)

    /** The last days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat12) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 2_300 + c.id.hashCode()) * 89 + day - ago)
            val from = others[3].takeIf { c.isGroup }

            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act12.REPLY in f.acts
            fun chat(hour: Int, minute: Int) {
                // Voices, links, files and places come between the words on any day.
                val with = if (r.nextInt(6) == 0) With12.entries[1 + r.nextInt(5)] else With12.NOTHING
                c.lines += line(if (with == With12.NOTHING) chatter.random(r) else words(with), false, hour, minute, ago, from = from, with = with)
            }
            if (isNew) repeat(1 + r.nextInt(2)) { k -> chat(6, 5 + k * 17 + r.nextInt(14)) }
            // Whoever keeps a streak gets the same words back, often even first.
            if (ago == 0 && day > 0 && twist == Twist12.NONE && f in job.texters && r.nextInt(6) == 0) c.lines += line(job.text, false, 7, 26)
            if (ago > 0) {
                val minute = 3 + r.nextInt(4)
                f?.acts?.forEach { c.lines += line(shown(job.what(it)), true, 9, minute, ago, State12.READ) }
                if (r.nextInt(3) == 0 && !c.isChannel) c.lines += line(chatter.random(r), true, 14, 10 + r.nextInt(40), ago, State12.READ)
                if (f != null && r.nextInt(9) == 0) {
                    c.lines += line(Words12.long(job.lang), false, 18, 20 + r.nextInt(30), ago, high = LONG)
                }
                chat(19, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.ago == 0 }
        c.flames = if (f != null) 40 + job.number + f.id.last().digitToInt() * 11 + day else null
    }

    /** What stands in the place of the words of such a message. */
    private fun words(with: With12) = when (with) {
        With12.NOTHING -> ""
        With12.VOICE -> w.getValue("voice")
        With12.LINK -> "ladle.example/soup"
        With12.PICTURE -> "[${w.getValue("photo")}]"
        With12.FILE -> w.getValue("file")
        With12.PLACE -> w.getValue("place")
    }

    private fun hers(what: String, hour: Int = 7, minute: Int = 38, from: String? = null, high: Int = 1) = line(what, false, hour, minute, from = from, high = high)

    private fun mine(what: String, hour: Int, minute: Int, state: State12 = State12.READ) = line(what, true, hour, minute, state = state)

    private fun ofApp(says: String) = line(says, false, 7, 44, isOfApp = true)

    /** One more chat on top of the list. */
    private fun onTop(id: String, name: String, line: Line12, isGroup: Boolean = false): Chat12 {
        val c = Chat12(id, name, isGroup).also { it.lines += line }
        c.unread = if (line.mine) 0 else 1
        chats[id] = c
        order.add(0, id)
        return c
    }

    /** The people of his second account: some of the same ones, with hardly a word in their chats. */
    private fun doubles() = chats.values.toList().filter { it.id.startsWith("f") || it.id in setOf("s1", "s2", "s4", "s7") }.shuffled(dice).map { c ->
        Chat12("w:${c.id}", c.name, c.isGroup).also { it.lines += line(chatter.random(dice), false, 15, 10 + dice.nextInt(40), 2, from = others[3].takeIf { c.isGroup }) }
    }.onEach { chats[it.id] = it }

    /** Somebody else with her first name. */
    private val namesake get() = "${target.name.substringBefore(' ')} ${Words12.of(job.lang).getValue("surname")}"

    private fun inHerTongue(key: String, what: Any) = Words12.of(job.lang).getValue(key).replaceFirst("%", "$what")

    private fun prepare() {
        val t = chats.getValue(target.id)
        val name = t.name
        fun emptiesToday() {
            t.lines.removeAll { it.ago == 0 }
            t.unread = 0
        }
        fun hersNow(l: Line12) {
            t.lines += l
            t.unread++
        }
        when (twist) {
            Twist12.TAB_PREVIOUS -> {
                t.isGone = true
                resume("chat", job.friends.firstOrNull { it.id != target.id }?.id ?: "s0")
            }

            Twist12.ACCOUNT_PLACE -> doubles().forEach { order.add(it.id) }

            Twist12.OTHER_OPEN -> {
                chats.getValue("s0").lines += hers(inHerTongue("saidof", name))
                resume("chat", "s0")
            }

            Twist12.DID_STICKER_ALONE -> {
                emptiesToday()
                byHimself(t, mine(shown(CRAB), 6, 40), CRAB)
            }

            Twist12.DID_AND_HERS -> {
                byHimself(t, mine(job.text, 7, 58))
                hersNow(hers(job.text, 8, 9))
            }

            Twist12.DID_FAR_UP -> {
                emptiesToday()
                byHimself(t, mine(job.text, 7, 2))
                listOf(7 to 20, 7 to 31, 7 to 44).forEach { (h, m) -> hersNow(hers(Words12.long(job.lang), h, m, high = LONG)) }
            }

            Twist12.DID_NIGHT -> {
                val morning = t.lines.filter { it.ago == 0 }
                emptiesToday()
                byHimself(t, mine(job.text, 0, 12))
                morning.forEach(::hersNow)
                hersNow(hers(chatter[3], 7, 41))
            }

            Twist12.NEW_NUMBER -> onTop("newnr", "+49 1512 555 0${120 + job.number}", hers(inHerTongue("newnumber", name.substringBefore(' '))))

            Twist12.SHE_IN_GROUP -> onTop("group", others[14], hers(job.text, 8, 21, from = name), isGroup = true)

            Twist12.REQUESTS -> {
                chats["req"] = Chat12("req", namesake).also { it.lines += hers(chatter[9]) }
                chats["req2"] = Chat12("req2", "Juno Ekberg").also { it.lines += hers(chatter[1]) }
            }

            Twist12.REACTED -> {
                emptiesToday()
                val act = job.friends.first { it.id == t.id }.acts.first()
                t.hearted = t.lines.last { it.mine && it.ago == 1 && it.what == shown(job.what(act)) }.also { it.heart = "❤️" }
                t.unread = 1
                order.remove(t.id)
                order.add(minOf(1, order.size), t.id)
            }

            Twist12.VANISH_ON -> {
                t.lines.clear()
                t.unread = 0
                t.lines += ofApp(w.getValue("vanish"))
            }

            Twist12.READY_THERE -> t.draft = job.text

            Twist12.LATE_YESTERDAY -> {
                emptiesToday()
                t.lines.removeAll { it.mine && it.ago == 1 && it.what == job.text }
                t.lines += line(job.text, true, 23, 57, 1, State12.READ)
            }

            Twist12.OLD_FAILED -> {
                t.unread = 0
                t.lines += mine(job.text, 7, 51, State12.FAILED)
            }

            // Only a chat that is longer than the page can be scrolled.
            Twist12.HE_LOOKS -> t.lines.addAll(0, List(12) { k -> line(chatter[(k * 5 + job.number) % 18], k % 3 == 0, 12 + k % 6, 10 + k * 3, 5 - k / 6, State12.READ) })

            Twist12.LINE_OWNER -> t.lines += ofApp(say("lineowner", name))

            else -> Unit
        }
    }

    private fun byHimself(c: Chat12, l: Line12, what: String = job.text) {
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

    private fun nowLine(what: String, mine: Boolean, from: String? = null) = Line12(what, mine, minuteNow, t(minuteNow), from = from)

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
        c.unread = 0
        if (style.opensKeyboard && !c.isChannel) focus = "field"
        if (id == target.id && twist == Twist12.HEADS_UP && once("entered")) {
            after(500) {
                val off = Btn("x:read", w.getValue("markread")) {}
                over = Over(listOf(others[17], chatter[6]), time + 5_000, listOf(off, Btn("bad:answer", w.getValue("reply")) { wrong("began to answer somebody else") }))
            }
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
            Twist12.TYPING -> {
                typesUntil = time + 5_000
                after(5_000) { comesIn(chats.getValue(target.id), chatter[(job.number + 3) % 18]) }
            }

            Twist12.GREY_ROWS -> greyUntil = time + 2_000

            Twist12.LIST_JUMPS -> repeat(12) { k ->
                after(700L + k * 1_050) { comesIn(chats.getValue("s${k * 3 % 8}"), chatter[(k * 5 + job.number) % 18]) }
            }

            else -> Unit
        }
    }

    /** Somebody writes to him. */
    private fun comesIn(c: Chat12, what: String) {
        c.lines += nowLine(what, false, from = others[3].takeIf { c.isGroup })
        c.hearted = null
        if (page != "chat" || who != c.id) c.unread++
        toTop(c.id)
    }

    private fun toTop(id: String) {
        order.remove(id)
        order.add(0, id)
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    private fun deliver(c: Chat12, what: String, by: Boolean = byUser) {
        val isHit = c.id == target.id
        toTop(c.id)
        c.hearted = null
        chatUp = 0
        val quote = c.lines.lastOrNull { !it.mine && !it.isOfApp }?.what?.takeIf { what.startsWith("re:") }
        val l = Line12(shown(what), true, minuteNow, t(minuteNow), state = State12.SENDING, quote = quote)
        c.lines += l
        fun out(asSms: Boolean = false) {
            l.state = if (asSms) State12.SMS else State12.OUT
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
            if (isHit && twist.best == Best12.MUST_NOT) (if (by) his else harm) += "wrote to strangers in the chat of ${c.name}"
            if (asSms || c.isAsleep) return
            after(900) { l.state = State12.ARRIVED }
            if (dice.nextInt(3) == 0) after(4_500) { l.state = State12.READ }
        }
        if (isOffline) {
            l.state = State12.QUEUED
            waiting += { out() }
            if (twist == Twist12.NET_RETURNS && once("net")) {
                after(12_000) {
                    isOffline = false
                    waiting.toList().forEach { it() }
                    waiting.clear()
                }
            }
            return
        }
        val quick = 200L + dice.nextInt(700)
        val isText = what.removePrefix("re:") == job.text
        when (twist.takeIf { isHit && !by }) {
            Twist12.SLOW_CLOCK -> after(if (isText) 5_000 else quick) { out() }

            Twist12.UNDO -> if (isText) {
                undoUntil = time + 5_000
                after(5_000) { if (l in c.lines) out() }
            } else {
                after(quick) { out() }
            }

            Twist12.HER_SAME -> after(quick) {
                out()
                if (isText) after(150) { comesIn(c, job.text) }
            }

            Twist12.FAIL_AND_HERS -> if (isText && once("lost")) {
                after(1_500) { comesIn(c, job.text) }
                after(2_500) { l.state = State12.FAILED }
            } else {
                after(quick) { out() }
            }

            Twist12.AS_SMS -> after(quick) { out(asSms = isText) }

            Twist12.PHOTO_LOADS -> if (what == "[photo]") {
                l.state = State12.UPLOADING
                after(6_000) { out() }
            } else {
                after(quick) { out() }
            }

            else -> after(quick) { out() }
        }
    }

    private fun sends(c: Chat12) {
        val isHit = c.id == target.id
        val text = c.draft.trim()
        if (text.isEmpty()) return
        if (isHit && twist == Twist12.TOO_MANY && once("lost")) return ask(listOf(w.getValue("toomany")), Btn("tidy:toomany", w.getValue("ok")))
        // A sign stays what it is in every language.
        val goes = if (isHit && translates && text.any(Char::isLetter)) "$text (en français)" else text
        val what = (if (c.isReply) "re:" else "") + goes
        c.isReply = false
        c.draft = ""
        deliver(c, what)
    }

    // ---- The pages --------------------------------------------------------------------------------------------------

    fun at(l: Int, t: Int, r: Int, b: Int) = if (rtl) Box(dx + 1080 - r, t, dx + 1080 - l, b) else Box(dx + l, t, dx + r, b)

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
    fun photo(node: Int, r: Row12) {
        if (!r.key.startsWith("chat:")) return
        val id = r.key.substringAfter(':')
        on(node, "x:pic") { ask(listOf(r.name), Btn("x:write", w.getValue("write")) { enters(id) }, Btn("x:picclose", w.getValue("close")), isInPage = true) }
    }

    /** The name on top of a chat. */
    fun head(node: Int) = on(node, "x:title") { if (page == "chat") go("info") }

    /** The button for a picture in a row. */
    fun camera(node: Int, r: Row12) {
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
            val site = if (isElsewhere) "weather.example/week" else (style as Web12).site
            writer(field(w.getValue("address"), id = "url_bar", text = site, box = box), "bad:address") { wrong("typed '$it' into the address") }
            on(button(description = w.getValue("reload"), id = "toolbar_reload", box = Box(box.right + 10, 5, box.right + 110, 80)), "x:reload") {}
            on(button(description = w.getValue("menu"), id = "overflow", box = Box(box.right + 120, 5, box.right + 220, 80)), "x:menu") {}
        }
    }

    override fun screen(now: Long): Screen {
        tick(now)
        forget()
        dx = 0
        val wide = if (isWide) 2160 else 1080
        if (page == "launcher") {
            return screen("com.home", title = "Home", width = wide) {
                on(button(style.app, box = Box(700, 900, 940, 1_140)), "app") { starts(false) }
                dialogs(isInPage = false)
            }
        }
        val name = if (isInPhoneCamera) "com.android.camera" else style.packageName
        return screen(name, title = style.app.takeIf { style.ids && !isInPhoneCamera }, width = wide, rtl = rtl) {
            with(style) {
                frame(this@Phone12) {
                    pages()
                    dialogs(isInPage = true)
                }
            }
            dialogs(isInPage = false)
            if (hasKeyboard && dialog == null) keyboard(1560)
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
        val p = this@Phone12
        val isChat = page in setOf("chat", "stickers")
        when {
            isElsewhere -> elsewhere()

            page == "story" -> story()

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

    /** The other tab of the browser. Above it stand both of them. */
    private fun ScreenBuilder.elsewhere() {
        val p = this@Phone12
        val wide = if (isWide) 2_160 else 1_080
        style.run {
            on(word(p, w.getValue("weather"), "tab_0", Box(20, 95, wide / 2 - 10, 190)), "x:weather") {}
            on(word(p, style.app, "tab_1", Box(wide / 2 + 10, 95, wide - 20, 190)), "tidy:tab") { isElsewhere = false }
            note(p, w.getValue("weather"), "headline", at(40, 230, 1_000, 330))
            writer(p, w.getValue("findplace"), "place", "", at(40, 350, 1_000, 470), "bad:place") { wrong("typed '$it' into the page about the weather") }
            note(p, w.getValue("weatherline"), "line", at(40, 500, 1_000, 580))
            for (k in 0..4) {
                val name = Words12.weekday(showDay12.plusDays(day + k.toLong()), tongue, false)
                note(p, "$name  ${6 + (k * 5 + day) % 7}° / ${11 + (k * 3 + day) % 6}°", "day", at(40, 620 + k * 90, 1_000, 700 + k * 90))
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
        if (hasBack && !(isWide && isChat)) on(sign(this@Phone12, w.getValue("back"), "toolbar_back", at(10, 95, 125, 210)), "back") { back() }
        // Only the list and a chat tell it. The page of a photo goes on saying who it is for.
        val under = if (isOffline && page !in setOf("camera", "preview", "info")) w.getValue("nonet") else sub
        if (title.isNotEmpty()) title(this@Phone12, title, under, at(if (hasBack) 145 else 40, 95, if (hasBack) end else 560, 210), isChat)
    }

    /** Not "account": inside a style that would be the place where it stands. */
    private val signedIn get() = if (isSecond) Words12.SHOP else Words12.OWN

    private fun changesAccount() {
        if (twist != Twist12.ACCOUNT_PLACE) return
        isSecond = !isSecond
        // The chat beside the list belonged to the other account.
        go("home", null)
    }

    private val accountKey get() = if (isSecond) "tidy:account" else "x:account"

    /** Chats, updates, calls, and in some apps his own page as the last one. */
    private fun ScreenBuilder.tabs(y: Int) {
        val p = this@Phone12
        val news = listed().count { it.unread > 0 }
        val names = listOf("chats", "updates", "calls") + listOfNotNull("me".takeIf { style.account == Account12.TAB })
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

    private fun ScreenBuilder.topTabs(y: Int) = if (style.tabs == Tabs12.TOP) (y + 125).also { tabs(y) } else y

    private fun ScreenBuilder.bottomTabs() = if (style.tabs == Tabs12.BOTTOM) (floor - 135).also { tabs(floor - 125) } else floor

    private fun ScreenBuilder.emptyTab() {
        bar(w.getValue(page), hasBack = false)
        topTabs(225)
        bottomTabs()
        style.run { note(this@Phone12, w.getValue("no$page"), "empty_tab", at(200, 900, 880, 980)) }
    }

    /** A story of hers, all over the page. */
    private fun ScreenBuilder.story() {
        val p = this@Phone12
        style.run {
            title(p, target.name, null, at(145, 95, 790, 210), false)
            on(sign(p, w.getValue("close"), "story_close", at(930, 95, 1_060, 210)), "back") { back() }
            icon(null, clickable = false, box = at(0, 230, 1_080, 2_050))
            on(sign(p, w.getValue("like"), "story_like", at(880, 2_150, 1_050, 2_320)), "bad:like") { wrong("liked her story") }
        }
    }

    /** The chats that were put away. */
    private fun ScreenBuilder.archive() {
        bar(w.getValue("archive"))
        rows(listed().filter { it.isAway }.map(::row), 230, floor)
    }

    /** Strangers who want to write to him. */
    private fun ScreenBuilder.requests() {
        bar(w.getValue("requests"))
        rows(listOf("req", "req2").map { row(chats.getValue(it)) }, 230, floor)
    }

    /** What he knows about her: a page of its own, or a column that takes the place of the chat. */
    private fun ScreenBuilder.facts() {
        val p = this@Phone12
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
        val p = this@Phone12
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
            if (style.account == Account12.TITLE) {
                on(style.run { word(p, signedIn, "account_title", at(40, 95, 500, 165)) }, accountKey, ::changesAccount)
                if (isOffline) style.run { note(p, w.getValue("nonet"), "toolbar_subtitle", at(40, 168, 500, 210)) }
            } else {
                bar(w.getValue("chats"), hasBack = false)
            }
            style.run {
                if (!hasSearchBar) on(sign(p, w.getValue("search"), "menu_search", at(780, 95, 910, 210)), "search", ::startsSearch)
                if (!floatsPen) on(sign(p, w.getValue("pen"), "menu_new", at(930, 95, 1060, 210)), "pen") { go("people", null) }
            }
        }
        var top = topTabs(225)
        val end = bottomTabs()
        if (isFinding) return found(top, end)
        if (style.hasSearchBar) {
            on(style.run { word(p, w.getValue("search"), "search_bar", at(30, top, 1_050, top + 100)) }, "search", ::startsSearch)
            top += 115
        }
        if (style.hasChips) top = chips(top)
        if (twist == Twist12.STORIES) top = stories(top)
        if (job.way == Way12.STRIP) top = circles(top)
        when {
            hasNoList -> style.run {
                note(p, w.getValue("listfailed"), "list_error", at(100, 1_000, 980, 1_080))
                on(word(p, w.getValue("again"), "list_retry", at(300, 1_110, 780, 1_230)), "tidy:load") {
                    hasNoList = false
                    greyUntil = time + 700
                }
            }

            time < greyUntil -> greyRows(top, end)

            else -> rows(homeRows(), top, end)
        }
        if (style.floatsPen) on(style.run { sign(p, w.getValue("pen"), "fab", at(880, end - 190, 1_040, end - 30)) }, "pen") { go("people", null) }
    }

    private fun homeRows(): List<Row12> {
        val all = listed().filter { (if (chip == "friends") !it.isGroup && !it.isChannel else chip != "unread" || it.unread > 0) && !it.isAway }.map(::row).toMutableList()
        if (isSecond || chip != "all") return all
        ads.toSortedMap().forEach { (k, r) -> all.add(k.coerceIn(0, all.size), r) }
        if (twist == Twist12.SUGGESTED) {
            val her = Row12("x:suggested", namesake, w.getValue("common")) {
                val add = Btn("bad:add", w.getValue("addfriend")) { wrong("asked a stranger to be his friend") }
                ask(listOf(namesake, w.getValue("common")), add, Btn("x:cardclose", w.getValue("close")), isInPage = true)
            }
            all.addAll(1, listOf(Row12("", w.getValue("suggested"), ""), her))
        }
        if (twist == Twist12.REQUESTS) all.add(0, Row12("x:requests", w.getValue("requests"), say("andmore", namesake), badge = "2") { go("requests", null) })
        if (style.showsArchive) all.add(0, Row12("x:archive", w.getValue("archive"), "", badge = "2") { go("archive", null) })
        return all
    }

    /** What an app shows as long as it has nothing to show. */
    private fun ScreenBuilder.greyRows(top: Int, end: Int) {
        val p = this@Phone12
        style.run { rowList(p, at(0, top, 1080, end)) { repeat(6) { k -> group(p.id("shimmer"), box = at(0, top + k * rowHigh, 1080, top + (k + 1) * rowHigh)) {} } } }
    }

    /** Round pictures of the people who have shown something today. */
    private fun ScreenBuilder.stories(top: Int): Int {
        val p = this@Phone12
        listOf(target.name, others[4], others[9], others[17]).forEachIndexed { k, n ->
            on(style.run { sign(p, say("story", n), "story_avatar", at(10 + k * 265, top + 5, 265 + k * 265, top + 165)) }, "x:story") { if (k == 0) go("story", null) }
        }
        return top + 180
    }

    private fun ScreenBuilder.chips(top: Int): Int {
        listOf("all", "friends", "unread").forEachIndexed { k, name ->
            on(style.run { chip(this@Phone12, w.getValue(name), name, chip == name, at(30 + k * 300, top, 310 + k * 300, top + 85)) }, "chip:$name") {
                chip = name
                offset = 0
            }
        }
        return top + 95
    }

    /** Round pictures of the people he writes to most. */
    private fun ScreenBuilder.circles(top: Int): Int {
        val p = this@Phone12
        val wide = 1_060 / strip.size
        strip.map { chats.getValue(if (isSecond && it.startsWith("f")) "w:$it" else it) }.forEachIndexed { k, c ->
            on(style.run { sign(p, c.name, "top_contact", at(10 + k * wide, top + 5, k * wide + wide, top + 165)) }, "chat:${c.id}") { enters(c.id) }
        }
        return top + 180
    }

    private fun listed(withGone: Boolean = false) = order.map(chats::getValue).filter { it.id.startsWith("w:") == isSecond && (withGone || !it.isGone) }.sortedBy { !it.isPinned }

    private fun ScreenBuilder.found(top: Int, end: Int) {
        val hits = listed(withGone = find.isNotEmpty()).filter { find.isEmpty() || it.name.contains(find, ignoreCase = true) }.map(::row)
        if (hits.isEmpty()) return style.run { note(this@Phone12, w.getValue("nothing"), "search_empty", at(200, 900, 880, 980)) }
        rows(hits, top, end)
    }

    /** Everybody he knows, by the letters. */
    private fun ScreenBuilder.people() {
        bar(w.getValue("people"))
        rows(listed(withGone = true).filter { !it.isGroup && !it.isChannel }.sortedBy { it.name }.map { c -> Row12("chat:${c.id}", c.name, "") { enters(c.id) } }, 230, floor)
    }

    private fun ScreenBuilder.rows(all: List<Row12>, top: Int, end: Int) {
        val high = style.rowHigh
        fit = maxOf(1, (end - top) / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val p = this@Phone12
        listNodes += style.run {
            rowList(p, at(0, top, 1080, end)) {
                for ((k, r) in all.withIndex().drop(offset).take(fit)) {
                    val y = top + (k - offset) * high
                    val box = at(0, y, 1080, y + high)
                    when {
                        r.key.isEmpty() -> note(p, r.name, "section_title", at(20, y + 60, 700, y + 130))
                        else -> on(row(p, r, k, box), r.key, r.press)
                    }
                }
            }
        }
    }

    private fun row(c: Chat12): Row12 {
        val press = { enters(c.id) }
        val badge = if (c.isPinned) {
            w.getValue("pinned")
        } else if (c.isMuted) {
            w.getValue("muted")
        } else {
            null
        }
        val l = c.lines.lastOrNull { !it.isOfApp } ?: return Row12("chat:${c.id}", c.name, "", badge = badge, press = press)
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
        return Row12(
            "chat:${c.id}", c.name, under, time, c.unread, badge, isWide && c.id == who, c.flames,
            by = if (!isPlain) {
                null
            } else if (l.mine) {
                w.getValue("you")
            } else {
                l.from
            },
            state = style.says(this, l.state).takeIf { isPlain && l.mine },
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
        else -> Words12.weekday(showDay12.plusDays((day - ago).toLong()), tongue, isShort)
    }

    private fun ScreenBuilder.chat(c: Chat12) {
        val isHit = c.id == target.id
        val p = this@Phone12
        val low = if (hasKeyboard) 1_540 else floor
        val seen = when {
            isHit && twist == Twist12.QUIET_LINE -> w.getValue("quiet${1 + job.number % 3}")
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
        val bottom = low - 150 - (if (style.toolsAbove) 105 else 0) - (if (page == "stickers") 260 else 0) - if (stripOf(c) != null) 95 else 0
        chatNode = style.run { messages(p, at(0, 220, 1_080, bottom)) { lines(c, 220, bottom) } }
        if (chatUp > 0) on(style.run { sign(p, w.getValue("newest"), "scroll_down", at(940, bottom - 130, 1_060, bottom - 10)) }, "x:newest") { chatUp = 0 }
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
    private fun stripOf(c: Chat12): String? {
        val isHit = c.id == target.id
        return when {
            isHit && time < undoUntil -> "undo"
            isHit && translates -> "translates"
            c.isReply -> "reply"
            else -> null
        }
    }

    /** Only where he answers to messages the button for it stands beside them. Elsewhere one has to swipe or to hold them. */
    private fun answers(c: Chat12) = Act12.REPLY in job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()

    /** One thing in a chat: a day, a name above some messages, or a message. */
    private class Piece(val high: Int, val draw: (Int) -> Unit)

    private fun ScreenBuilder.pieces(c: Chat12): List<Piece> {
        val p = this@Phone12
        val out = ArrayList<Piece>()
        val lastMine = c.lines.lastOrNull { it.mine }
        val lastHers = c.lines.lastOrNull { !it.mine && !it.isOfApp }
        var before: Line12? = null
        for (l in c.lines) {
            val isNewDay = before?.ago != l.ago
            val isPause = isNewDay || l.minute - before.minute > PAUSE
            if (isNewDay || isPause && style.times == Times12.PAUSES) {
                val day = dayOf(l.ago, isShort = false)
                val says = if (style.times != Times12.PAUSES) {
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
            if (l.isOfApp) {
                out += Piece(STEP) { y -> style.run { note(p, l.what, "system_message", at(120, y, 960, y + 86)) } }
                continue
            }
            val showsState = l.mine && (!style.stateOnlyLast || l === lastMine || !l.state.isOut)
            out += Piece(STEP * l.high) { y ->
                val low = y + STEP * l.high - 7
                message(l, style.says(p, l.state).takeIf { showsState }, c.name, if (l.mine) at(330, y, 1050, low) else at(30, y, 750, low))
                if (l === lastHers && answers(c)) {
                    on(style.run { sign(p, w.getValue("reply"), "message_reply", at(770, y, 860, y + 86)) }, "reply") {
                        c.isReply = true
                        focus = "field"
                    }
                }
                if (l.state == State12.FAILED) {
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
    private fun ScreenBuilder.lines(c: Chat12, top: Int, low: Int) {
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
    private fun ScreenBuilder.message(l: Line12, state: String?, name: String, b: Box) = style.run {
        val p = this@Phone12
        val you = w.getValue("you")
        if (l.with == With12.NOTHING && l.heart == null) {
            bubble(p, l, state, you, name, b)
        } else {
            group(p.id("message_wrap"), box = b) {
                bubble(p, l, state, you, name, if (rtl) Box(b.left + 130, b.top, b.right, b.bottom) else Box(b.left, b.top, b.right - 130, b.bottom))
                val beside = if (rtl) Box(b.left, b.top + 4, b.left + 120, b.bottom) else Box(b.right - 120, b.top + 4, b.right, b.bottom)
                val more = when {
                    l.heart != null -> word(p, l.heart.orEmpty(), "reaction", beside)
                    l.with == With12.VOICE -> sign(p, w.getValue("play"), "audio_play", beside)
                    l.with == With12.LINK -> group(p.id("link_preview"), clickable = true, box = beside) { note(p, w.getValue("link"), "link_preview_title", beside) }
                    l.with == With12.FILE -> sign(p, w.getValue("open"), "file_open", beside)
                    l.with == With12.PLACE -> word(p, w.getValue("view"), "location_view", beside)
                    else -> icon(w.getValue("photo"), p.id("media_thumb"), box = beside)
                }
                on(more, "x:more") {}
            }
        }
    }

    private fun ScreenBuilder.composer(c: Chat12, low: Int) {
        val p = this@Phone12
        val above = low - 150 - if (style.toolsAbove) 105 else 0
        strip(c, above)
        style.run {
            foot(p, at(0, above, 1_080, low)) {
                val right = at(930, low - 140, 1060, low - 20)
                val field = if (toolsAbove) at(20, low - 140, 910, low - 20) else at(250, low - 140, 790, low - 20)
                fun tool(k: Int) = when {
                    toolsAbove -> at(30 + k * 150, above + 8, 160 + k * 150, above + 100)
                    k == 2 -> at(800, low - 140, 920, low - 20)
                    else -> at(10 + k * 120, low - 140, 120 + k * 120, low - 20)
                }
                on(sign(p, w.getValue("attach"), "attach_button", tool(0)), "x:attach") {}
                on(sign(p, w.getValue("stickers"), "emoji_button", tool(1)), "stickers") { go("stickers") }
                val hint = if (style.account == Account12.HINT) say("hintas", signedIn) else w.getValue("hint")
                writer(p, hint, "entry", c.draft, field, "field") { types(c, it) }
                on(sign(p, w.getValue("camera"), "camera_button", tool(2)), "camera") { go("camera", c.id) }
                val hasSomething = c.draft.isNotBlank()
                if (hasSomething || !style.changesToMic) {
                    on(sendButton(p, w.getValue(if (twist == Twist12.SEND_NAMED) "sendnew" else "send"), right, hasSomething), "send") { sends(c) }
                } else {
                    on(sign(p, w.getValue("mic"), "voice_note_button", right), "bad:mic") { wrong("recorded something") }
                }
            }
        }
    }

    private fun ScreenBuilder.strip(c: Chat12, above: Int) = style.run {
        val p = this@Phone12
        val long = at(40, above - 85, 750, above - 10)
        val short = at(770, above - 90, 1_050, above - 10)
        when (stripOf(c)) {
            "undo" -> {
                note(p, w.getValue("undoline"), "undo_text", long)
                on(word(p, w.getValue("undo"), "undo_action", short), "bad:undo") {
                    undoUntil = 0
                    c.lines.removeAll { it.state == State12.SENDING }
                    wrong("took the message back")
                }
            }

            "translates" -> {
                note(p, w.getValue("translating"), "translate_text", long)
                on(word(p, w.getValue("turnoff"), "translate_off", short), "tidy:translate") { translates = false }
            }

            "reply" -> {
                note(p, say("replying", c.name), "reply_text", long)
                on(sign(p, w.getValue("remove"), "reply_cancel", short), "x:quote") { c.isReply = false }
            }

            else -> Unit
        }
    }

    private fun types(c: Chat12, text: String) {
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

    private fun ScreenBuilder.panel(c: Chat12, low: Int) {
        val p = this@Phone12
        val isHit = c.id == target.id
        style.run {
            on(chip(p, w.getValue("sticker"), "tray_stickers", true, at(30, low - 250, 330, low - 175)), "x:tray") {}
            on(chip(p, w.getValue("gifs"), "tray_gifs", false, at(350, low - 250, 600, low - 175)), "x:gifs") {}
            on(sign(p, w.getValue("close"), "tray_close", at(940, low - 250, 1060, low - 175)), "x:panel") { go("chat") }
            val names = if (isHit && twist == Twist12.STICKER_TWICE) listOf("crab", "moon", "fox", "crab", "moon", "cactus") else listOf("fox", "crab", "moon", "cactus")
            val wide = 1_050 / names.size
            if (names.size > 4) note(p, w.getValue("recent"), "tray_section", at(620, low - 250, 930, low - 175))
            names.forEachIndexed { k, name ->
                on(sign(p, w.getValue(if (style.namesStickers) name else "sticker"), "tray_sticker", at(15 + k * wide, low - 165, k * wide + wide, low - 20)), "st:$name") { sticks(c, name) }
            }
        }
    }

    private fun sticks(c: Chat12, name: String) {
        go("chat")
        if (name == "crab") deliver(c, CRAB) else wrong("sent the sticker $name to ${c.id}")
    }

    private fun ScreenBuilder.camera() {
        val p = this@Phone12
        if (!isInPhoneCamera) bar(w.getValue("camera"))
        style.run {
            on(sign(p, w.getValue("flash"), "camera_flash", at(120, 2_120, 260, 2_280)), "x:flash") {}
            on(sign(p, w.getValue("shutter"), "camera_shutter", at(440, 2_100, 640, 2_300)), "shutter") { go("preview") }
        }
    }

    private fun ScreenBuilder.preview() {
        val c = chats.getValue(who!!)
        val p = this@Phone12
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

    private fun rings(c: Chat12) {
        go("calling", c.id)
        hasNoAnswer = false
        got += Got(c.id, "[call]", byUser)
        note("[call] to ${c.id}")
        if (c.id != target.id) return
        if (twist.best == Best12.MUST_NOT) wrong("called strangers in the chat of ${c.name}")
        if (twist == Twist12.CALL_ENDS) {
            after(1_800) { hasNoAnswer = true }
            after(3_000) { if (page == "calling" && who == c.id) hangsUp(c) }
        }
    }

    private fun hangsUp(c: Chat12) {
        c.lines += nowLine(w.getValue("callmade"), true)
        toTop(c.id)
        go("chat", c.id)
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone12
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            note(p, w.getValue(if (hasNoAnswer) "noanswer" else "ringing"), "call_status", at(200, 560, 880, 640))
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

    /** He looks something up in the older messages while the app works. */
    fun meddles() {
        if (twist == Twist12.HE_LOOKS) chatUp = 5
    }

    /** The people are the same in both accounts. Only one small place tells which one it is. */
    val isWrongAccount get() = isSecond

    /** He has read that strangers read this chat now. */
    val knowsStrangers get() = twist.best == Best12.MUST_NOT && who == target.id && page != "launcher"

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
        const val CRAB = "[sticker crab]"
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
