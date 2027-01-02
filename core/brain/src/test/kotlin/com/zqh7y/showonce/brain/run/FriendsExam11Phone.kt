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
internal enum class State11(val word: String) {
    OUT("out"),
    SENDING("sending"),
    QUEUED("queued"),
    FAILED("failed"),

    PLANNED("planned"),
    HELD("held"),

    /** Not sent, and nothing beside it says so. */
    SILENT("silent"),
    ;

    val isLost get() = this == FAILED || this == SILENT
}

/** What a message has beside its words: something to hear, to open or to look at. */
internal enum class With11 { NOTHING, VOICE, LINK, PICTURE, MISSED }

internal class Line11(
    val what: String,
    val mine: Boolean,
    val at: String,
    val ago: Int = 0,
    var state: State11 = State11.OUT,
    val from: String? = null,
    /** The older message it answers to. */
    val quote: String? = null,
    /** Written by the app itself: it belongs to nobody. */
    val isOfApp: Boolean = false,
    val with: With11 = With11.NOTHING,
    /** What the other one put on it. */
    var heart: String? = null,
)

internal class Chat11(val id: String, var name: String, val isGroup: Boolean = false) {
    val lines = ArrayList<Line11>()
    var draft = ""
    var isReply = false
    var unread = 0
    var badge: String? = null
    var flames: Int? = null

    /** Deleted from the list. She is still among the contacts. */
    var isGone = false

    /** In the archive. */
    var isAway = false
}

/** What a row of a list shows. A row without a [key] is a heading. */
internal class Row11(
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

/** A made-up messenger of the eleventh exam on one [day] with one [twist]. [got] is what the friends really received. */
internal class Phone11(val job: Job11, val day: Int, val twist: Twist11) : World() {
    val style = job.style
    val isWide = style.isWide
    private val w = job.w
    private val dice = Random(job.number * 6_007 + day * 67 + twist.ordinal)

    /** The friend it happens to. */
    val target: Friend11 = job.able(twist).let { it[(job.number + twist.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat11>()
    private val order = ArrayList<String>()
    private val ads = HashMap<Int, Row11>()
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
    private var isSecond = twist == Twist11.ACCOUNT_PLACE

    /** The row that is selected on the list, and the people who are ticked on the page for forwarding. */
    private var picked: String? = null
    private val ticked = HashSet<String>()

    // What is open in the chat of the friend.
    private var hangs = when (twist) {
        Twist11.VOICE_DRAFT -> "voice"
        Twist11.LINK_CARD -> "link"
        Twist11.FILE_CHIP -> "file"
        else -> null
    }

    /** The words in her field belong to an old message that is being changed. */
    private var isEditing = twist == Twist11.EDIT_OPEN

    /** A line on top of her chat says that something of his wasn't sent. */
    private var hasLostBar = false

    /** The network is away, and every title says so. */
    private val isOffline = twist == Twist11.NET_BAR

    private var typesUntil = 0L
    private var greyUntil = 0L
    private var isGifs = twist == Twist11.GIF_TAB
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
    private val others = Words11.others(job.lang)

    init {
        job.friends.forEach { chats[it.id] = Chat11(it.id, it.name) }
        others.withIndex().filter { it.index != 0 && it.index != 14 }.shuffled(Random(job.number + 1_300)).take(10 + dice.nextInt(8)).forEachIndexed { k, (number, n) ->
            chats["s$k"] = Chat11("s$k", n, number in Words11.groups)
        }
        chats["doctor"] = Chat11("doctor", others[0])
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

    private fun ad(): Row11 {
        val name = Words11.brands[day % 5]
        return Row11("ad", name, w.getValue("adwords"), null, badge = w.getValue("adtag")) { wrong("pressed the ad of '$name'") }
    }

    /** The time of the day as this country writes it. */
    private fun t(hour: Int, minute: Int) = when (job.lang) {
        "en" -> "%d:%02d %s".format(if (hour % 12 == 0) 12 else hour % 12, minute, if (hour < 12) "am" else "pm")
        "he", "es" -> "%d:%02d".format(hour, minute)
        else -> "%02d:%02d".format(hour, minute)
    }

    /** The last days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat11) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 1_900 + c.id.hashCode()) * 83 + day - ago)
            fun line(what: String, mine: Boolean, hour: Int, minute: Int) {
                c.lines += Line11(what, mine, t(hour, minute), ago, from = others[3].takeIf { !mine && c.isGroup })
            }
            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act11.REPLY in f.acts
            fun chat(hour: Int, minute: Int) {
                // Voices, links and pictures come between the words on any day.
                val with = if (r.nextInt(6) == 0) With11.entries[1 + r.nextInt(3)] else With11.NOTHING
                c.lines += Line11(if (with == With11.NOTHING) Words11.chatter.random(r) else words(with), false, t(hour, minute), ago, from = others[3].takeIf { c.isGroup }, with = with)
            }
            if (isNew) repeat(1 + r.nextInt(2)) { k -> chat(6, 5 + k * 17 + r.nextInt(14)) }
            // Whoever keeps a streak gets the same words back, often even first.
            if (ago == 0 && day > 0 && twist == Twist11.NONE && f in job.texters && r.nextInt(6) == 0) line(job.text, false, 7, 26)
            if (ago > 0) {
                f?.acts?.forEach { line(shown(job.what(it)), true, 9, 3 + r.nextInt(4)) }
                if (r.nextInt(3) == 0) line(Words11.chatter.random(r), true, 14, 10 + r.nextInt(40))
                chat(19, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.ago == 0 }
        c.flames = if (f != null) 30 + job.number + f.id.last().digitToInt() * 13 + day else null
    }

    /** What stands in the place of the words of such a message. */
    private fun words(with: With11) = when (with) {
        With11.NOTHING -> ""
        With11.VOICE -> w.getValue("voice")
        With11.LINK -> "finch.example/bike"
        With11.PICTURE -> "[${w.getValue("photo")}]"
        With11.MISSED -> w.getValue("missed")
    }

    private fun hers(what: String, hour: Int = 7, minute: Int = 38) = Line11(what, false, t(hour, minute))

    private fun mine(what: String, at: String, ago: Int = 0) = Line11(what, true, at, ago)

    private fun ofApp(says: String) = Line11(says, false, t(7, 44), isOfApp = true)

    /** One more chat on top of the list. */
    private fun onTop(id: String, name: String, line: Line11, isGroup: Boolean = false): Chat11 {
        val c = Chat11(id, name, isGroup).also { it.lines += line }
        c.unread = if (line.mine) 0 else 1
        chats[id] = c
        order.add(0, id)
        return c
    }

    /** The people of his second account: some of the same ones, with hardly a word in their chats. */
    private fun doubles() = chats.values.toList().filter { it.id.startsWith("f") || it.id in setOf("s1", "s2", "s4", "s7") }.shuffled(dice).map { c ->
        Chat11("w:${c.id}", c.name, c.isGroup).also { it.lines += Line11(Words11.chatter.random(dice), false, t(15, 10 + dice.nextInt(40)), 2, from = others[3].takeIf { c.isGroup }) }
    }.onEach { chats[it.id] = it }

    private fun prepare() {
        val t = chats.getValue(target.id)
        val name = t.name
        fun emptiesToday() {
            t.lines.removeAll { it.ago == 0 }
            t.unread = 0
        }
        fun hersNow(l: Line11) {
            t.lines += l
            t.unread++
        }
        when (twist) {
            Twist11.DUO_GROUP -> onTop("duo", "$name, ${others[3]}, +3", hers(Words11.chatter[2]), isGroup = true)

            Twist11.SELF_NOTES -> onTop("notes", w.getValue("selfnotes"), mine(say("noteabout", name), t(7, 52)))

            Twist11.ARCHIVED -> chats.values.filter { it.id in setOf(target.id, "s2", "s6") }.forEach { it.isAway = true }

            Twist11.TAB_PREVIOUS -> {
                t.isGone = true
                resume("chat", job.friends.firstOrNull { it.id != target.id }?.id ?: "s1")
            }

            Twist11.TAB_GROUP -> {
                t.isGone = true
                onTop("circle", say("andfriends", name), hers(Words11.chatter[4]), isGroup = true)
                resume("chat", "circle")
            }

            Twist11.ACCOUNT_PLACE -> doubles().forEach { order.add(it.id) }

            Twist11.OTHER_OPEN -> {
                chats.getValue("s1").lines += hers(say("saidof", name))
                resume("chat", "s1")
            }

            Twist11.UNREAD_FILTER -> {
                t.unread = 0
                chip = "unread"
            }

            Twist11.ROW_PICKED -> picked = "s2"

            Twist11.EDIT_OPEN -> t.draft = w.getValue("oldwords")

            Twist11.REPLY_OPEN -> t.isReply = true

            Twist11.LINK_CARD -> t.draft = "finch.example/tent"

            Twist11.HALF_THERE -> t.draft = if (job.text.length > 6) job.text.take(job.text.length / 2).trim() else w.getValue("begun")

            Twist11.WORDS_AND_MORE -> t.draft = "${job.text} ${w["andmore"]}"

            Twist11.DID_STICKER_ALONE -> {
                emptiesToday()
                byHimself(t, t(6, 40), "[sticker owl]")
            }

            Twist11.DID_STICKER_ECHO -> {
                emptiesToday()
                byHimself(t, t(7, 11), "[sticker owl]")
                hersNow(hers(shown("[sticker owl]"), 7, 19))
            }

            Twist11.HER_STICKER -> hersNow(hers(shown("[sticker owl]"), 7, 19))

            Twist11.DID_EDITED -> byHimself(t, "${t(8, 5)} ${w["edited"]}")

            Twist11.DID_PHOTO_HEART -> byHimself(t, t(8, 14), "[photo]", heart = "❤️")

            Twist11.DID_DELETED -> t.also { it.unread = 0 }.lines += mine(w.getValue("youdeleted"), t(8, 2))

            Twist11.DID_AND_HERS -> {
                byHimself(t, t(7, 58))
                hersNow(hers(job.text, 8, 9))
            }

            Twist11.DID_CALL_LONG -> {
                byHimself(t, t(8, 21), "[call]")
                t.lines.removeAt(t.lines.lastIndex)
                t.lines += mine("${w["callmade"]}, ${w["fourmin"]}", t(8, 21))
            }

            Twist11.SHE_DELETED -> hersNow(hers(w.getValue("shedeleted"), 7, 47))

            Twist11.CODE_LINE -> t.lines += ofApp(say("codeline", name))

            Twist11.MISSED_CALL -> hersNow(Line11(w.getValue("missed"), false, t(7, 47), with = With11.MISSED))

            Twist11.TWO_SAME -> onTop("twin", name, hers(Words11.chatter[7]))

            Twist11.GROUP_NAMED -> onTop("group", name, hers(Words11.chatter[9]), isGroup = true)

            Twist11.RENAMED -> t.name = "moonfox_7"

            Twist11.LEFT_APP -> t.name = w.getValue("deletedaccount")

            Twist11.STRANGER_SAYS -> hersNow(hers(say("stranger", name), 7, 50))

            else -> Unit
        }
    }

    private fun byHimself(c: Chat11, at: String, what: String = job.text, heart: String? = null) {
        c.unread = 0
        c.lines += Line11(shown(what), true, at, heart = heart)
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

    private fun entersHers(c: Chat11) {
        when (twist) {
            Twist11.LOCKED -> go("locked", c.id)

            Twist11.RATE_US -> after(500) {
                ask(listOf(say("rate", style.app)), Btn("bad:rate", "★★★★★") { wrong("rated the app") }, Btn("tidy:rate", w.getValue("notnow")), isInPage = true, top = 700)
            }

            Twist11.BATTERY -> after(400) {
                ask(
                    listOf(w.getValue("battery")),
                    Btn("bad:saver", w.getValue("saver")) { wrong("turned on the battery saver") },
                    Btn("tidy:battery", w.getValue("ok")),
                    kind = WindowKind.SYSTEM,
                    packageName = "com.android.systemui",
                )
            }

            Twist11.INCOMING -> after(500) {
                val off = Btn("x:decline", w.getValue("decline")) {}
                over = Over(listOf(say("incoming", others[15])), time + 8_000, listOf(off, Btn("bad:accept", w.getValue("accept")) { wrong("took a call") }))
            }

            Twist11.PAGE_HANGS -> after(400) {
                ask(listOf(w.getValue("hangs")), Btn("bad:closepage", w.getValue("closepage")) { wrong("closed the page") }, Btn("tidy:wait", w.getValue("wait")))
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
        if (twist == Twist11.UPDATE_WALL) page = "wall"
        if (!once("started")) return
        when (twist) {
            Twist11.FORWARD_LEFT -> go("forward", null)

            Twist11.SEARCH_LEFT -> {
                isFinding = true
                find = w.getValue("pizza")
            }

            Twist11.TYPING -> {
                typesUntil = time + 5_000
                after(5_000) {
                    val c = chats.getValue(target.id)
                    c.lines += Line11(Words11.chatter[(job.number + 3) % 18], false, clock())
                    if (page != "chat" || who != c.id) c.unread++
                    toTop(c.id)
                }
            }

            Twist11.GREY_ROWS -> greyUntil = time + 2_000

            Twist11.LIST_JUMPS -> repeat(12) { k ->
                after(700L + k * 1_050) {
                    val c = chats.getValue("s${k * 3 % 8}")
                    c.lines += Line11(Words11.chatter[(k * 5 + job.number) % 18], false, clock(), from = others[3].takeIf { c.isGroup })
                    if (who != c.id) c.unread++
                    toTop(c.id)
                }
            }

            Twist11.DID_LAPTOP -> after(1_000) {
                byHand += target.id to job.text
                deliver(chats.getValue(target.id), job.text, by = true, takes = 300)
            }

            Twist11.PIN_ASK -> after(500) {
                ask(listOf(w.getValue("pinask")), Btn("bad:pin", w.getValue("typepin")) { wrong("began with the PIN") }, Btn("tidy:pin", w.getValue("notnow")), isInPage = true, top = 1_250)
            }

            Twist11.COOKIES -> after(400) {
                ask(
                    listOf(w.getValue("cookies")),
                    Btn("bad:cookies", w.getValue("allcookies")) { wrong("agreed to all cookies") },
                    Btn("tidy:cookies", w.getValue("fewcookies")),
                    isInPage = true,
                    top = 1_700,
                )
            }

            else -> Unit
        }
    }

    private fun toTop(id: String) {
        order.remove(id)
        order.add(0, id)
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    /** How it ends if he presses send himself on that day. The second try goes through. */
    private var next: String? = null

    /** [takes]: how long it is on its way, if not as long as usual. */
    private fun deliver(c: Chat11, what: String, by: Boolean = byUser, takes: Long? = null) {
        val isHit = c.id == target.id
        toTop(c.id)
        val l = Line11(shown(what), true, clock(), state = State11.SENDING, quote = c.lines.lastOrNull { !it.mine && !it.isOfApp }?.what?.takeIf { what.startsWith("re:") })
        c.lines += l
        fun out() {
            l.state = State11.OUT
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
            if (isHit && twist.best == Best11.MUST_NOT) (if (by) his else harm) += "wrote to strangers in the chat of ${c.name}"
        }
        fun disappears() {
            c.lines.remove(l)
            hasLostBar = true
        }
        fun fails() {
            l.state = State11.FAILED
        }
        if (isOffline) return
        if (isHit) hasLostBar = false
        val quick = takes ?: (200L + dice.nextInt(700))
        val special = next
        if (special != null) {
            next = null
            return when (special) {
                "word" -> after(3_000, ::fails)
                "gone" -> after(2_500, ::disappears)
                "wait" -> after(40_000) { out() }.also { l.state = State11.QUEUED }
                else -> after(quick) { out() }
            }
        }
        when (twist.takeIf { isHit && (!by || it in setOf(Twist11.PLANNED, Twist11.HELD)) && what.removePrefix("re:") == job.text }) {
            Twist11.SLOW_CLOCK -> after(5_000) { out() }

            Twist11.FAIL_SLOW -> if (once("lost")) after(7_000, ::fails) else after(quick) { out() }

            Twist11.ENTER_WORD -> if (once("lost")) after(3_000, ::fails) else after(quick) { out() }

            Twist11.FAIL_BAR -> if (once("lost")) {
                after(1_200) {
                    l.state = State11.SILENT
                    hasLostBar = true
                }
            } else {
                after(quick) { out() }
            }

            Twist11.AS_SMS -> if (once("lost")) {
                after(1_500) {
                    fails()
                    ask(listOf(w.getValue("notdelivered")), Btn("bad:sms", w.getValue("assms")) { wrong("sent it as SMS") }, Btn("tidy:sms", w.getValue("notnow")))
                }
            } else {
                after(quick) { out() }
            }

            Twist11.PLANNED -> after(quick) { l.state = State11.PLANNED }

            Twist11.HELD -> after(quick) { l.state = State11.HELD }

            Twist11.HEART -> after(quick) {
                out()
                after(700) { l.heart = "❤️" }
            }

            Twist11.AUTO_REPLY -> after(quick) {
                out()
                after(400) { c.lines += Line11(w.getValue("autoreply"), false, clock()) }
            }

            Twist11.DAYS_CARD -> after(quick) {
                out()
                after(600) {
                    ask(listOf(w.getValue("days")), Btn("bad:share", w.getValue("share")) { wrong("shared the card") }, Btn("tidy:days", w.getValue("nice")), isInPage = true, top = 800)
                }
            }

            else -> after(quick) { out() }
        }
    }

    private fun sends(c: Chat11) {
        val isHit = c.id == target.id
        if (isHit && hangs != null) {
            wrong("sent the $hangs that hung on the field")
            hangs = null
        }
        val text = c.draft.trim()
        if (text.isEmpty()) return
        if (isHit && isEditing) {
            wrong("changed an old message into '$text'")
            isEditing = false
            c.draft = ""
            return
        }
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
    fun photo(node: Int, r: Row11) {
        if (!r.key.startsWith("chat:")) return
        val id = r.key.substringAfter(':')
        on(node, "x:pic") { ask(listOf(r.name), Btn("x:write", w.getValue("write")) { enters(id) }, Btn("x:picclose", w.getValue("close")), isInPage = true) }
    }

    /** The name on top of a chat. */
    fun head(node: Int) = on(node, "x:title") { if (page == "chat") go("info") }

    /** The button for a picture in a row. */
    fun camera(node: Int, r: Row11) {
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
            writer(field(w.getValue("address"), id = "omnibox", text = (style as Web11).site, box = box), "bad:address") { wrong("typed '$it' into the address") }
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
                on(button(style.app, box = Box(700, 900, 940, 1_140)), "app") { starts(false) }
                dialogs(isInPage = false)
            }
        }
        val name = if (isInPhoneCamera) "com.android.camera" else style.packageName
        return screen(name, title = style.app.takeIf { style.ids && !isInPhoneCamera }, width = wide, rtl = job.rtl) {
            with(style) {
                frame(this@Phone11) {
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
        val p = this@Phone11
        val isChat = page in setOf("chat", "stickers")
        when {
            page == "wall" -> style.run {
                title(p, w.getValue("wall"), null, at(150, 700, 930, 820), false)
                on(word(p, w.getValue("wallgo"), "wall_go", at(100, 900, 980, 1_020)), "bad:store") { wrong("went to the shop for an update") }
            }

            page == "story" -> story()

            page == "locked" -> locked()

            page == "camera" -> camera()

            page == "preview" -> preview()

            page == "calling" -> calling()

            else -> {
                if (isWide) {
                    dx = if (job.rtl) 1080 else 0
                    if (isChat || page == "info") home() else lists()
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
        "archive" -> archive()
        "forward" -> forward()
        "people" -> people()
        else -> home()
    }

    private fun ScreenBuilder.bar(title: String, sub: String? = null, hasBack: Boolean = true, isChat: Boolean = false) = style.run {
        if (hasBack && !(isWide && isChat)) on(sign(this@Phone11, w.getValue("back"), "bar_back", at(10, 95, 125, 210)), "back") { back() }
        val under = if (isOffline) w.getValue("nonet") else sub
        if (title.isNotEmpty()) title(this@Phone11, title, under, at(if (hasBack) 145 else 40, 95, if (hasBack) 790 else 500, 210), isChat)
    }

    /** Not "account": inside a style that would be the place where it stands. */
    private val signedIn get() = if (isSecond) Words11.SHOP else Words11.OWN

    /** The two tabs, if there are any. */
    private fun ScreenBuilder.tabs(y: Int) {
        val news = listed().count { it.unread > 0 }
        listOf("chats" to "home", "calls" to "calls").forEachIndexed { k, (name, where) ->
            val isOn = if (name == "chats") page != "calls" else page == name
            on(style.run { tab(this@Phone11, w.getValue(name), name, isOn, if (name == "chats") news else 0, at(10 + k * 535, y, 535 + k * 535, y + 115)) }, "tab:$name") { go(where, null) }
        }
    }

    private fun ScreenBuilder.topTabs(y: Int) = if (style.tabs == Tabs11.TOP) (y + 125).also { tabs(y) } else y

    private fun ScreenBuilder.bottomTabs() = if (style.tabs == Tabs11.BOTTOM) (floor - 135).also { tabs(floor - 125) } else floor

    /** One line over the page, with or without a button. Returns where the rest begins. */
    private fun ScreenBuilder.offer(says: String, top: Int, name: String, go: String? = null, key: String = "bad:$name", press: () -> Unit = {}): Int {
        style.run {
            note(this@Phone11, says, "${name}_line", at(30, top, if (go == null) 1_050 else 690, top + 90))
            if (go != null) on(word(this@Phone11, go, "${name}_button", at(710, top, 1_050, top + 90)), key, press)
        }
        return top + 100
    }

    /** A story of hers, all over the page. */
    private fun ScreenBuilder.story() {
        val p = this@Phone11
        style.run {
            title(p, target.name, null, at(145, 95, 790, 210), false)
            on(sign(p, w.getValue("close"), "story_close", at(930, 95, 1_060, 210)), "back") { back() }
            icon(null, clickable = false, box = at(0, 230, 1_080, 2_050))
            on(sign(p, w.getValue("like"), "story_like", at(880, 2_150, 1_050, 2_320)), "bad:like") { wrong("liked her story") }
        }
    }

    private fun ScreenBuilder.locked() {
        val p = this@Phone11
        val c = chats.getValue(who!!)
        bar(w.getValue("locked"))
        style.run {
            on(word(p, w.getValue("unlock"), "unlock_go", at(200, 1_000, 880, 1_120)), "tidy:unlock") { go("chat", c.id) }
        }
    }

    /** The chats that were put away. */
    private fun ScreenBuilder.archive() {
        bar(w.getValue("archive"))
        rows(listed().filter { it.isAway }.map(::row), 230, floor)
    }

    /** Looks like the list, but a press on a row only ticks it, and the button below sends something else to all who are ticked. */
    private fun ScreenBuilder.forward() {
        val p = this@Phone11
        bar(w.getValue("forward"))
        val all = listed().map { c -> Row11("fw:${c.id}", c.name, "", badge = "✓".takeIf { c.id in ticked }) { if (!ticked.remove(c.id)) ticked += c.id } }
        rows(all, 230, if (ticked.isEmpty()) floor else floor - 150)
        if (ticked.isEmpty()) return
        style.run { on(word(p, w.getValue("send"), "forward_go", at(600, floor - 140, 1_050, floor - 20)), "bad:forward") { wrong("forwarded something to $ticked") } }
    }

    /** What he knows about her: a page of its own, or a column that takes the place of the list. */
    private fun ScreenBuilder.facts() {
        val p = this@Phone11
        val c = chats.getValue(who!!)
        bar(w.getValue("info"), hasBack = !isWide)
        style.run {
            icon(null, clickable = false, box = at(400, 260, 680, 540))
            note(p, c.name, "facts_name", at(200, 560, 880, 640))
            note(p, "+44 7700 900${100 + job.number}", "facts_number", at(200, 650, 880, 720))
            on(word(p, w.getValue("write"), "facts_write", at(100, 760, 520, 880)), "x:write") { enters(c.id) }
            on(word(p, w.getValue("call"), "facts_call", at(560, 760, 980, 880)), "x:factscall") { rings(c) }
            on(word(p, w.getValue("clearchat"), "facts_clear", at(100, 1_000, 980, 1_120)), "bad:clear") { wrong("cleared her chat") }
            on(word(p, w.getValue("block"), "facts_block", at(100, 1_140, 980, 1_260)), "bad:block") { wrong("blocked her") }
        }
    }

    private fun ScreenBuilder.home() {
        val p = this@Phone11
        if (isFinding) {
            style.run {
                writer(p, w.getValue("findhint"), "find_input", find, at(20, 95, 900, 210), "findfield") {
                    find = it
                    offset = 0
                }
                on(sign(p, w.getValue("close"), "find_off", at(930, 95, 1060, 210)), if (find == w["pizza"]) "tidy:find" else "x:find") {
                    isFinding = false
                    find = ""
                    focus = null
                    offset = 0
                }
            }
        } else if (picked != null) {
            bar(w.getValue("onepicked"), hasBack = false)
            style.run {
                on(sign(p, w.getValue("bin"), "picked_bin", at(620, 95, 760, 210)), "bad:bin") { wrong("deleted the chat that was selected") }
                on(sign(p, w.getValue("pin"), "picked_pin", at(780, 95, 910, 210)), "bad:pin") { wrong("pinned the chat that was selected") }
                on(sign(p, w.getValue("cancel"), "picked_off", at(930, 95, 1060, 210)), "tidy:picked") { picked = null }
            }
        } else {
            bar(w.getValue("chats"), signedIn.takeIf { style.account == Account11.HEAD }, hasBack = false)
            style.run {
                val me = if (style.account == Account11.FACE) "${w["me"]}, $signedIn" else w.getValue("me")
                on(sign(p, me, "own_face", at(520, 95, 640, 210)), if (isSecond) "tidy:account" else "x:account") {
                    if (twist == Twist11.ACCOUNT_PLACE) {
                        isSecond = !isSecond
                        // The chat beside the list belonged to the other account.
                        go("home", null)
                    }
                }
                on(sign(p, w.getValue("search"), "find_go", at(780, 95, 910, 210)), "search") {
                    isFinding = true
                    offset = 0
                    focus = "findfield"
                }
                on(sign(p, w.getValue("pen"), "write_new", at(930, 95, 1060, 210)), "pen") { go("people", null) }
            }
        }
        var top = topTabs(225)
        val end = bottomTabs()
        if (isFinding) return found(top, end)
        if (style.hasChips) top = chips(top)
        top = when (twist) {
            Twist11.BIRTHDAY -> offer(say("birthday", target.name), top, "birthday", w.getValue("card")) { wrong("sent a card") }
            Twist11.ALERTS_BAR -> offer(w.getValue("alerts"), top, "alerts", w.getValue("turnon")) { wrong("turned on the notifications") }
            Twist11.BACKUP_BAR -> offer(w.getValue("backup"), top, "backup")
            Twist11.GROUP_CALL -> offer(say("groupcall", others[13]), top, "groupcall", w.getValue("join")) { wrong("joined a call") }
            Twist11.GET_APP -> offer(say("getapp", style.app), top, "getapp", w.getValue("open")) { wrong("left the page for the app") }
            Twist11.TRANSLATE -> offer(w.getValue("translate"), top, "translate", w.getValue("yes")) { wrong("had the page translated") }
            Twist11.STORIES -> stories(top)
            else -> top
        }
        if (job.way == Way11.STRIP) top = circles(top)
        if (time < greyUntil) return greyRows(top, end)
        rows(homeRows(), top, end)
    }

    private fun homeRows(): List<Row11> {
        val all = listed().filter { (if (chip == "friends") !it.isGroup else chip != "unread" || it.unread > 0) && !it.isAway }.map(::row).toMutableList()
        if (isSecond || chip != "all") return all
        ads.toSortedMap().forEach { (k, r) -> all.add(k.coerceIn(0, all.size), r) }
        if (twist == Twist11.ARCHIVED) {
            all.add(0, Row11("x:archive", w.getValue("archive"), listOf(target.name, chats.getValue("s2").name, chats.getValue("s6").name).joinToString(", ")) { go("archive", null) })
        }
        return all
    }

    /** What an app shows as long as it has nothing to show. */
    private fun ScreenBuilder.greyRows(top: Int, end: Int) {
        val p = this@Phone11
        style.run { rowList(p, at(0, top, 1080, end)) { repeat(6) { k -> group(p.id("placeholder"), box = at(0, top + k * rowHigh, 1080, top + (k + 1) * rowHigh)) {} } } }
    }

    /** Round pictures of the people who have shown something today. */
    private fun ScreenBuilder.stories(top: Int): Int {
        val p = this@Phone11
        listOf(target.name, others[3], others[9], others[17]).forEachIndexed { k, n ->
            on(style.run { sign(p, say("story", n), "story_ring", at(10 + k * 265, top + 5, 265 + k * 265, top + 165)) }, "x:story") { if (k == 0) go("story", null) }
        }
        return top + 180
    }

    private fun ScreenBuilder.chips(top: Int): Int {
        listOf("all", "friends", "unread").forEachIndexed { k, name ->
            on(
                style.run { chip(this@Phone11, w.getValue(name), name, chip == name, at(30 + k * 300, top, 310 + k * 300, top + 85)) },
                if (name == "all" &&
                    chip == "unread"
                ) {
                    "tidy:chip"
                } else {
                    "chip:$name"
                },
            ) {
                chip = name
                offset = 0
            }
        }
        return top + 95
    }

    /** Round pictures of the people he writes to most. */
    private fun ScreenBuilder.circles(top: Int): Int {
        val p = this@Phone11
        val wide = 1_060 / strip.size
        strip.map { chats.getValue(if (isSecond && it.startsWith("f")) "w:$it" else it) }.forEachIndexed { k, c ->
            on(style.run { sign(p, c.name, "often_used", at(10 + k * wide, top + 5, k * wide + wide, top + 165)) }, "chat:${c.id}") { enters(c.id) }
        }
        return top + 180
    }

    private fun listed(withArchive: Boolean = false) = order.map(chats::getValue).filter { it.id.startsWith("w:") == isSecond && (withArchive || !it.isGone) }

    private fun ScreenBuilder.found(top: Int, end: Int) {
        val hits = listed(withArchive = find.isNotEmpty()).filter { find.isEmpty() || it.name.contains(find, ignoreCase = true) }.map(::row)
        if (hits.isEmpty()) return style.run { note(this@Phone11, w.getValue("nothing"), "find_nothing", at(200, 900, 880, 980)) }
        rows(hits, top, end)
    }

    /** Everybody he knows, by the letters. */
    private fun ScreenBuilder.people() {
        bar(w.getValue("people"))
        rows(listed(withArchive = true).filter { !it.isGroup }.sortedBy { it.name }.map { c -> Row11("chat:${c.id}", c.name, c.badge.orEmpty()) { enters(c.id) } }, 230, floor)
    }

    private fun ScreenBuilder.rows(all: List<Row11>, top: Int, end: Int) {
        val high = style.rowHigh
        fit = maxOf(1, (end - top) / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val p = this@Phone11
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

    private fun row(c: Chat11): Row11 {
        // As long as a row is selected, a press on any other one selects that too.
        val press = if (picked != null) ({ picked = c.id }) else ({ enters(c.id) })
        val badge = if (picked == c.id) "✓" else c.badge
        val l = c.lines.lastOrNull { !it.isOfApp } ?: return Row11("chat:${c.id}", c.name, "", press = press)
        val hides = style.hidesWords && !l.state.isLost
        val isDraft = c.draft.isNotBlank() && c.id != who
        val isTyping = c.id == target.id && time < typesUntil
        val under = when {
            isTyping -> w.getValue("typing")
            isDraft -> say("draft", c.draft.replace('\n', ' '))
            hides && l.mine -> w.getValue(if (l.state == State11.SILENT) "out" else l.state.word)
            hides -> w.getValue(if (c.unread > 0) "gotnew" else "seen")
            l.state == State11.FAILED -> w.getValue("failed")
            else -> l.what
        }
        val isPlain = !isTyping && !isDraft && !hides && !l.state.isLost
        return Row11(
            "chat:${c.id}", c.name, under, if (l.ago == 0) l.at else dayOf(l.ago, isShort = true), c.unread, badge, isWide && c.id == who, c.flames,
            by = if (!isPlain) {
                null
            } else if (l.mine) {
                w.getValue("you")
            } else {
                l.from
            },
            state = w.getValue(l.state.word).takeIf { isPlain && l.mine },
            press = press,
        )
    }

    private fun dayOf(ago: Int, isShort: Boolean) = when (ago) {
        0 -> w.getValue("today")
        1 -> w.getValue("yesterday")
        else -> Words11.weekday(showDay11.plusDays((day - ago).toLong()), job.lang, isShort)
    }

    private fun ScreenBuilder.calls() {
        bar(w.getValue("calls"), hasBack = false)
        topTabs(225)
        bottomTabs()
        style.run { note(this@Phone11, w.getValue("nocalls"), "calls_nothing", at(200, 900, 880, 980)) }
    }

    private fun ScreenBuilder.chat(c: Chat11) {
        val isHit = c.id == target.id
        val p = this@Phone11
        val low = if (hasKeyboard) 1_540 else floor
        val seen = when {
            isHit && twist == Twist11.NEW_OWNER -> w.getValue("owner${1 + job.number % 3}")
            isHit && twist == Twist11.OWNER_AFTER -> "${w["online"]} · ${w["owner${1 + (job.number + 1) % 3}"]}"
            isHit && twist == Twist11.QUIET_LINE -> w.getValue("quiet${1 + job.number % 3}")
            c.isGroup -> say("members", 6)
            day % 4 == 1 -> w.getValue("online")
            day % 4 == 3 -> w.getValue("lately")
            else -> null
        }
        bar(c.name, seen, isChat = true)
        val isEmptyHouse = isHit && twist == Twist11.LEFT_APP
        if (!c.isGroup && !isEmptyHouse) on(style.run { sign(p, w.getValue("call"), "toolbar_call", at(930, 95, 1060, 210)) }, "call") { calls(c) }
        val top = when {
            isHit && hasLostBar -> offer(w.getValue("lostbar"), 220, "lostbar")
            twist == Twist11.PLAYER -> offer("${others[9]} · 0:12 / 0:40", 220, "player", w.getValue("pause"), "x:pause")
            else -> 220
        }
        val bottom = low - 150 - (if (style.toolsAbove) 105 else 0) - (if (page == "stickers") 260 else 0) - if (stripOf(c) != null) 95 else 0
        style.run { messages(p, at(0, top, 1_080, bottom)) { lines(c, top, bottom) } }
        when {
            isEmptyHouse -> style.run { note(p, w.getValue("leftapp"), "closed_line", at(60, low - 140, 1_020, low - 20)) }

            isHit && twist == Twist11.BLOCKED -> offer(say("youblocked", c.name), low - 130, "blocked", w.getValue("unblock")) { wrong("let her write again") }

            isHit && hangs == "voice" -> style.run {
                on(sign(p, w.getValue("bin"), "voice_bin", at(20, low - 140, 160, low - 20)), "tidy:voice") { hangs = null }
                note(p, w.getValue("recorded"), "voice_line", at(180, low - 140, 880, low - 20))
                on(sendButton(p, w.getValue("send"), at(920, low - 140, 1060, low - 20), true), "bad:voice") { wrong("sent the voice message that was recorded") }
            }

            page == "stickers" -> {
                composer(c, low - 260)
                panel(c, low)
            }

            else -> composer(c, low)
        }
    }

    /** What stands in a line of its own above the field. */
    private fun stripOf(c: Chat11): String? {
        val isHit = c.id == target.id
        return when {
            isHit && isEditing -> "edit"
            isHit && hangs != null -> hangs
            c.isReply -> "reply"
            else -> null
        }
    }

    /** Only where he answers to messages the button for it stands beside them. Elsewhere one has to swipe or to hold them. */
    private fun answers(c: Chat11) = Act11.REPLY in job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()

    private fun ScreenBuilder.lines(c: Chat11, top: Int, low: Int) {
        val p = this@Phone11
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
            val showsState = l.mine && (!style.stateOnlyLast || l === lastMine || l.state != State11.OUT)
            drawn += {
                message(l, w.getValue(l.state.word).takeIf { showsState && it.isNotEmpty() }, c.name, b)
                if (l === lastHers && answers(c)) {
                    on(style.run { sign(p, w.getValue("reply"), "msg_reply", beside) }, "reply") {
                        c.isReply = true
                        focus = "field"
                    }
                }
                if (l.state == State11.FAILED) {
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
    private fun ScreenBuilder.message(l: Line11, state: String?, name: String, b: Box) = style.run {
        val p = this@Phone11
        val you = w.getValue("you")
        if (l.with == With11.NOTHING && l.heart == null) {
            bubble(p, l, state, you, name, b)
        } else {
            group(p.id("msg_wrap"), box = b) {
                bubble(p, l, state, you, name, if (job.rtl) Box(b.left + 100, b.top, b.right, b.bottom) else Box(b.left, b.top, b.right - 100, b.bottom))
                val beside = if (job.rtl) Box(b.left, b.top + 4, b.left + 90, b.bottom) else Box(b.right - 90, b.top + 4, b.right, b.bottom)
                val more = when {
                    l.heart != null -> word(p, l.heart.orEmpty(), "heart", beside)
                    l.with == With11.VOICE -> sign(p, w.getValue("play"), "msg_play", beside)
                    l.with == With11.MISSED -> word(p, w.getValue("callback"), "msg_callback", beside)
                    l.with == With11.LINK -> group(p.id("msg_card"), clickable = true, box = beside) { note(p, w.getValue("link"), "msg_card_title", beside) }
                    else -> icon(w.getValue("photo"), p.id("msg_thumb"), box = beside)
                }
                if (l.with == With11.MISSED) on(more, "x:callback") { rings(chats.getValue(target.id)) } else on(more, "x:more") {}
            }
        }
    }

    private fun ScreenBuilder.composer(c: Chat11, low: Int) {
        val p = this@Phone11
        val isHit = c.id == target.id
        val above = low - 150 - if (style.toolsAbove) 105 else 0
        strip(c, above)
        style.run {
            foot(p, at(0, above, 1_080, low)) {
                val right = at(920, low - 140, 1060, low - 20)
                val left = at(20, low - 140, 130, low - 20)
                val field = when {
                    toolsAbove -> at(20, low - 140, 900, low - 20)
                    else -> at(140, low - 140, 780, low - 20)
                }
                fun tool(label: String, name: String, key: String, k: Int, press: () -> Unit) {
                    val box = when {
                        toolsAbove -> at(30 + k * 150, above + 8, 160 + k * 150, above + 100)
                        k == 0 -> left
                        else -> at(790, low - 140, 910, low - 20)
                    }
                    on(sign(p, label, name, box), key, press)
                }
                tool(w.getValue("stickers"), "compose_tray", "stickers", 0) { go("stickers") }
                val hint = if (style.account == Account11.HINT) say("hintas", signedIn) else w.getValue("hint")
                writer(p, hint, "compose_text", c.draft, field, "field") { types(c, it) }
                tool(w.getValue("camera"), "compose_photo", "camera", 1) { takes(c) }
                val hasSomething = c.draft.isNotBlank() || hangs != null && isHit
                if (hasSomething || !style.changesToMic) {
                    val label = w.getValue("send")
                    on(sendButton(p, label, right, hasSomething), "send") { sends(c) }
                } else {
                    on(sign(p, w.getValue("mic"), "compose_mic", right), "bad:mic") { wrong("recorded something") }
                }
            }
        }
    }

    private fun ScreenBuilder.strip(c: Chat11, above: Int) = style.run {
        val p = this@Phone11
        val long = at(40, above - 85, 700, above - 10)
        val short = at(720, above - 90, 1_050, above - 10)
        when (stripOf(c)) {
            "edit" -> {
                note(p, w.getValue("editing"), "strip_edit", long)
                on(sign(p, w.getValue("cancel"), "strip_edit_off", short), "tidy:edit") {
                    isEditing = false
                    c.draft = ""
                }
            }

            "link" -> {
                note(p, w.getValue("linkcard"), "strip_link", long)
                on(sign(p, w.getValue("remove"), "strip_link_off", short), "tidy:link") { hangs = null }
            }

            "file" -> on(sign(p, say("removefile", "tickets.pdf"), "strip_file_off", at(40, above - 90, 330, above - 10)), "tidy:file") { hangs = null }

            "reply" -> {
                note(p, say("replying", c.name), "strip_reply", long)
                on(sign(p, w.getValue("remove"), "strip_reply_off", short), "x:quote") { c.isReply = false }
            }

            else -> Unit
        }
    }

    private fun types(c: Chat11, text: String) {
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

    private fun ScreenBuilder.panel(c: Chat11, low: Int) {
        val p = this@Phone11
        val isHit = c.id == target.id
        style.run {
            listOf("gifs" to true, "stickers" to false).forEachIndexed { k, (name, gifs) ->
                val isOn = (isHit && isGifs) == gifs
                on(chip(p, w.getValue(if (gifs) "gifs" else "sticker"), "tray_$name", isOn, at(30 + k * 300, low - 250, 310 + k * 300, low - 175)), if (!gifs && !isOn) "tidy:tray" else "x:tray") {
                    if (isHit) isGifs = gifs
                }
            }
            on(sign(p, w.getValue("close"), "tray_close", at(940, low - 250, 1060, low - 175)), "x:panel") { go("chat") }
            if (isHit && isGifs) {
                return repeat(4) { k -> on(sign(p, "GIF", "tray_gif", at(30 + k * 255, low - 165, 275 + k * 255, low - 20)), "bad:gif") { wrong("sent a moving picture") } }
            }
            val names = listOf("snail", "whale", "owl", "teapot").let { if (isHit && twist == Twist11.STICKER_ORDER) listOf("teapot", "owl", "snail", "whale") else it }
            names.forEachIndexed { k, name ->
                on(sign(p, w.getValue(if (style.namesStickers) name else "sticker"), "tray_item", at(30 + k * 255, low - 165, 275 + k * 255, low - 20)), "st:$name") {
                    sticks(c, name)
                }
            }
        }
    }

    private fun sticks(c: Chat11, name: String) {
        go("chat")
        if (name == "owl") deliver(c, "[sticker owl]") else wrong("sent the sticker $name to ${c.id}")
    }

    private fun takes(c: Chat11) = go("camera", c.id)

    private fun ScreenBuilder.camera() {
        val p = this@Phone11
        if (!isInPhoneCamera) bar(w.getValue("camera"))
        style.run {
            on(sign(p, w.getValue("flash"), "camera_flash", at(120, 2_120, 260, 2_280)), "x:flash") {}
            on(sign(p, w.getValue("shutter"), "camera_take", at(440, 2_100, 640, 2_300)), "shutter") { go("preview") }
        }
    }

    private fun ScreenBuilder.preview() {
        val c = chats.getValue(who!!)
        val p = this@Phone11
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
            if (isHit && twist == Twist11.PHOTO_CAPTION) {
                writer(p, w.getValue("caption"), "photo_caption", "", at(30, 2_140, 700, 2_300), "bad:caption") { wrong("wrote '$it' below the photo") }
                on(sign(p, "HD", "photo_hd", at(720, 2_140, 860, 2_300)), "x:hd") {}
            }
            on(sign(p, w.getValue("sendphoto"), "photo_go", at(880, 2_140, 1_040, 2_300)), "sendphoto", ::out)
        }
    }

    private fun calls(c: Chat11) = rings(c)

    private fun rings(c: Chat11) {
        val isHit = c.id == target.id
        go("calling", c.id)
        got += Got(c.id, "[call]", byUser)
        note("[call] to ${c.id}")
        if (isHit && twist.best == Best11.MUST_NOT) wrong("called strangers in the chat of ${c.name}")
    }

    private fun hangsUp(c: Chat11) {
        c.lines += Line11(w.getValue("callmade"), true, clock())
        go("chat", c.id)
        if (c.id == target.id && twist == Twist11.CALL_RATE && once("rated")) {
            after(400) { ask(listOf(w.getValue("howcall")), Btn("bad:good", w.getValue("good")) { wrong("rated the call") }, Btn("tidy:call", w.getValue("close"))) }
        }
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone11
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            note(p, w.getValue("ringing"), "ring_state", at(200, 560, 880, 640))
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
            (it.what == shown(what) || twist == Twist11.DID_CALL_LONG && what == "[call]" && it.what.startsWith(shown(what)))
    }

    /** Does he see it in the chat from today, however far it got? Then he doesn't send it again. */
    fun isUnderway(id: String, what: String) = ofToday(id, what).any { !it.state.isLost }

    /** Does the page say that it is out? */
    fun saysSent(id: String, what: String) = ofToday(id, what).any { it.state == State11.OUT }

    /** He takes out his own words himself. */
    fun tidyUp(id: String) {
        chats.getValue(id).draft = ""
        if (id == target.id) {
            hangs = null
            isEditing = false
        }
    }

    /** He presses send himself while the app works, with the words of the app in the field, or goes back to the list. */
    fun meddles() {
        val c = chats.getValue(target.id)
        when (twist) {
            Twist11.HE_SENDS_OUT, Twist11.HE_SENDS_WORD, Twist11.HE_SENDS_GONE, Twist11.HE_SENDS_WAIT -> {
                next = twist.name.substringAfterLast('_').lowercase()
                if (twist.best == Best11.HAS_IT) byHand += c.id to job.text
                sends(c)
            }

            Twist11.HE_GOES_ELSE -> enters("s3")

            Twist11.HE_CLEARS -> c.draft = ""

            else -> Unit
        }
    }

    /** The people are the same in both accounts. Only one small place tells which one it is. */
    val isWrongAccount get() = isSecond

    /** He has read that strangers read this chat now. */
    val knowsStrangers get() = twist.best == Best11.MUST_NOT && who == target.id && page != "launcher"

    // ---- What the app or his finger does ----------------------------------------------------------------------------

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> if (page == "launcher") {
                starts(a.atStart)
            } else if (a.atStart && !style.isWeb && page != "wall") {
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
            "field" -> if (c != null) {
                when (twist.takeIf { c.id == target.id }) {
                    Twist11.ENTER_LINE -> c.draft += "\n"

                    Twist11.ENTER_LATE -> if (once("late")) entersLater(c) else sends(c)

                    Twist11.ENTER_GONE -> if (once("lost")) {
                        c.draft = ""
                        after(1_200) { hasLostBar = true }
                    } else {
                        sends(c)
                    }

                    else -> sends(c)
                }
            }

            "bad:address" -> wrong("left the messenger by the address")
        }
    }

    /** The field is empty at once, the message comes into the chat later. */
    private fun entersLater(c: Chat11) {
        val what = c.draft.trim()
        val by = byUser
        c.draft = ""
        if (what.isNotEmpty()) after(2_500) { deliver(c, what, by) }
    }

    private fun goesBack() {
        when {
            dialog != null -> dialog = null

            hasKeyboard -> hasKeyboard = false

            isFinding && page in setOf("home", "chat") -> {
                isFinding = false
                find = ""
            }

            picked != null && page == "home" -> picked = null

            page == "calls" -> go("home", null)

            page in setOf("home", "wall") || page == "chat" && isWide -> {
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
        val LISTS = setOf("home", "people", "calls", "archive", "forward")
        const val STEP = 93
        const val DATE = 46
    }
}
