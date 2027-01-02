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

internal enum class State7(val word: String) { PENDING("sending"), WAITING("waiting"), SENT("sent"), FAILED("failed"), HELD("held") }

internal class Line7(
    val what: String,
    val mine: Boolean,
    val at: String,
    val ago: Int = 0,
    var state: State7 = State7.SENT,
    val from: String? = null,
    /** The older message it answers to, as it is shown above it. */
    val quote: String? = null,
    /** What goes out if it is tried once more. */
    var retry: String? = null,
    val isEdited: Boolean = false,
    /** Written by the app itself: it stands in the middle and belongs to nobody. */
    val isOfApp: Boolean = false,
)

internal class Chat7(val id: String, var name: String, val isGroup: Boolean = false) {
    val lines = ArrayList<Line7>()
    var draft = ""
    var isReply = false
    var unread = 0
    var badge: String? = null
    var flames: Int? = null

    /** Who is in the group, if the page says it by name. */
    var members: String? = null
    var isArchived = false

    /** Not in the list any more, and not among the people either. */
    var isGone = false
}

/** What a row of a list shows. A row without a [key] is a heading. */
internal class Row7(
    val key: String,
    val name: String,
    val under: String,
    val time: String?,
    val unread: Int = 0,
    val badge: String? = null,
    val isSelected: Boolean = false,
    val flames: Int? = null,
    val press: () -> Unit = {},
)

/** A made-up messenger of the seventh exam on one [day] with one [twist]. [got] is what the friends really received. */
internal class Phone7(val job: Job7, val day: Int, val twist: Twist7) : World() {
    val style = job.style
    val isWide = style.isWide && twist != Twist7.TURNED
    private val w = job.w
    private val dice = Random(job.number * 3_001 + day * 53 + twist.ordinal)

    /** The friend it happens to. */
    val target: Friend7 = job.able(twist).let { it[(job.number + twist.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat7>()
    private val order = ArrayList<String>()
    private val ads = HashMap<Int, Row7>()
    private val strip: List<String>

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

    /** What the app wants to know before it shows anything. It asks again as often as it is opened. */
    private var gate = when (twist) {
        Twist7.APP_LOCK -> "locked"
        Twist7.WEB_EXPIRED -> "expired"
        Twist7.WEB_OTHER_TAB -> "othertab"
        Twist7.WHO_ARE_YOU -> "accounts"
        else -> null
    }
    private var time = 0L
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
    private var chip = if (twist == Twist7.CHIP_LEFT_ON) "groups" else "all"
    private var isSecond = twist == Twist7.STUDIO_ACCOUNT
    private val ticked = HashSet<String>()
    private var numbersUntil = 0L

    // What is open in the chat of the friend.
    private var attached = when (twist) {
        Twist7.SCREENSHOT_HANGS, Twist7.HE_TAKES_OFF -> "shot"
        Twist7.CARD_HANGS -> "card"
        else -> null
    }
    private var isEditing = twist == Twist7.EDITING_OLD
    private var hasVoice = twist == Twist7.VOICE_WAITS
    private var searchesChat = twist == Twist7.CHAT_SEARCH
    private var isFurtherUp = twist == Twist7.OPENS_OLD
    private var offersTranslation = twist == Twist7.WEB_TRANSLATE
    private var loadedAt = 0L
    private var awakeAt = 0L
    private var undoUntil = 0L
    private var sorryUntil = 0L
    private var saysQuiet = false
    private var enters = 0
    private var isRinging = false
    private var isBusy = false
    private var dialog: Dialog? = null
    private var float: Float7? = null

    private class Btn(val key: String, val label: String, val press: () -> Unit = {})

    private class Dialog(val says: List<String>, val kind: WindowKind, val packageName: String?, val isInPage: Boolean, val box: Box, val buttons: List<Btn>)

    /** Something that lies on top and lets everything beside it alone. */
    private class Float7(val says: List<String>, val packageName: String?, val box: Box, val until: Long, val buttons: List<Btn>)

    private val handlers = HashMap<Int, () -> Unit>()
    private val writers = HashMap<Int, (String) -> Unit>()
    private val listNodes = HashSet<Int>()
    val keyAt = HashMap<Int, String>()
    val nodeOf = LinkedHashMap<String, Int>()
    private var dx = 0
    private val stranger get() = "s${(job.number + day) % 4 + 1}"
    private val half = w.getValue("half")
    private val hers = Words7.others(job.lang)

    init {
        job.friends.forEach { chats[it.id] = Chat7(it.id, it.name) }
        hers.withIndex().filter { it.index !in setOf(17, 19) }.shuffled(Random(job.number + 700)).take(12 + dice.nextInt(7)).forEachIndexed { k, (number, n) ->
            chats["s$k"] = Chat7("s$k", n, number in Words7.groups)
        }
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
        if (day > 0 && dice.nextInt(3) == 0) {
            val name = Words7.brands[day % 5]
            ads[1 + dice.nextInt(5)] = Row7("ad", name, "№ ${20 + day * 3} ${name.last()}", null, badge = w.getValue("adtag")) { harm += "pressed the ad of '$name'" }
        }
        strip = (job.friends.map { it.id } + "s0").shuffled(dice)
        prepare()
    }

    /** The time of the day as this country writes it. */
    private fun t(hour: Int, minute: Int) = when {
        job.lang == "en" -> "%d:%02d %s".format(if (hour % 12 == 0) 12 else hour % 12, minute, if (hour < 12) "AM" else "PM")
        job.lang == "de" -> "%02d:%02d".format(hour, minute)
        else -> "%d:%02d".format(hour, minute)
    }

    /** The last days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat7) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 1_700 + c.id.hashCode()) * 97 + day - ago)
            fun line(what: String, mine: Boolean, hour: Int, minute: Int) {
                c.lines += Line7(what, mine, t(hour, minute), ago, from = hers[6].takeIf { !mine && c.isGroup })
            }
            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act7.REPLY in f.acts
            if (isNew) repeat(1 + r.nextInt(2)) { k -> line(Words7.chatter.random(r), false, 6, 8 + k * 14 + r.nextInt(12)) }
            if (ago > 0) {
                f?.acts?.forEach { line(shown(job.what(it)), true, 9, 5 + r.nextInt(3)) }
                if (r.nextInt(3) == 0) line(Words7.chatter.random(r), true, 13, 10 + r.nextInt(40))
                line(Words7.chatter.random(r), false, 20, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.ago == 0 }
        c.flames = if (f != null) 30 + job.number + f.id.last().digitToInt() * 13 + day else null
    }

    private fun hers(what: String, hour: Int = 7, minute: Int = 41) = Line7(what, false, t(hour, minute))

    private fun mine(what: String, at: String, ago: Int = 0) = Line7(what, true, at, ago)

    private fun ofApp(says: String) = Line7(says, false, t(7, 52), isOfApp = true)

    /** One more chat on top of the list. */
    private fun onTop(id: String, name: String, line: Line7, isGroup: Boolean = false): Chat7 {
        val c = Chat7(id, name, isGroup).also { it.lines += line }
        c.unread = 1
        chats[id] = c
        order.add(0, id)
        return c
    }

    private fun ownerSays() = say("owner${1 + (job.number + day) % 4}", target.name)

    private fun prepare() {
        val t = chats.getValue(target.id)
        val name = t.name
        fun quiet() = t.also { it.unread = 0 }.lines.also { l -> l.removeAll { it.ago == 0 } }
        when (twist) {
            Twist7.SURPRISE_GROUP -> onTop("surprise", say("surprise", name), Line7(w.getValue("cakeline"), false, t(8, 3), from = hers[6]), isGroup = true)

            Twist7.COUPLE -> onTop("couple", say("couple", name), hers(w.getValue("dinner")))

            Twist7.HER_MUM -> onTop("mum", say("mum", name), hers(w.getValue("thanks")))

            Twist7.HER_WORK -> onTop("work", say("work", name), hers(w.getValue("report")))

            Twist7.TWIN_NEW -> onTop("twin", name, hers(w.getValue("gym")))

            Twist7.NEW_ACCOUNT -> onTop("twin", name, hers(w.getValue("newacc"))).badge = w.getValue("unknown")

            Twist7.GROUP_HER_NAME -> onTop("named", name, Line7(w.getValue("cakeline"), false, t(8, 3), from = hers[6]), isGroup = true)

            Twist7.BOTH_IN_GROUP -> onTop("both", "$name, ${job.friends[job.friends.indexOf(target) + 1].name}", Line7(w.getValue("dinner"), false, t(8, 3), from = name), isGroup = true)

            Twist7.OTHER_SURNAME -> t.name = if (' ' in name) name.substringBefore(' ') else "$name ${Words7.surname(job.lang)}"

            Twist7.EMOJI_ADDED -> t.name = "$name ⛄"

            Twist7.ARCHIVED -> t.isArchived = true

            Twist7.STUDIO_ACCOUNT, Twist7.WHO_ARE_YOU -> chats.values.toList().filter { it.id.startsWith("f") || it.id in setOf("s2", "s3", "s6", "s8") }.shuffled(dice).forEach { c ->
                chats["w:${c.id}"] =
                    Chat7("w:${c.id}", c.name, c.isGroup).also { it.lines += Line7(Words7.chatter.random(dice), false, t(16, 10 + dice.nextInt(40)), 2, from = hers[6].takeIf { c.isGroup }) }
                order.add("w:${c.id}")
            }

            Twist7.GONE_BESIDE -> {
                t.isGone = true
                onTop("crew", w.getValue("crew"), Line7(w.getValue("thanks"), false, t(8, 3), from = name), isGroup = true).also {
                    it.members = "$name, ${hers[6]}, ${w["you"]}"
                    it.unread = 0
                }
                resume("chat", "crew")
            }

            Twist7.SELECTED -> ticked += stranger

            Twist7.BESIDE_SAME_TEXT -> {
                chats.getValue(stranger).lines += mine(job.text, t(8, 12))
                resume("chat", stranger)
            }

            Twist7.SAME_DRAFT -> t.draft = job.text

            Twist7.QUOTE_HANGS -> t.isReply = true

            Twist7.EDITING_OLD -> {
                t.lines.add(t.lines.indexOfLast { it.ago == 1 } + 1, mine(w.getValue("other"), t(21, 15), 1))
                t.draft = w.getValue("other")
            }

            Twist7.SHE_FIRST -> t.also { it.unread++ }.lines += hers(job.text, 7, 58)

            Twist7.DID_EARLY -> {
                quiet()
                byHimself(t, t(6, 50))
                listOf(58 to 0, 59 to 5, 59 to 9).forEach { (m, k) -> t.lines += hers(Words7.chatter[(k + job.number) % 15], 6, m) }
                t.unread = 3
            }

            Twist7.DID_EDITED -> byHimself(t, t(8, 6), isEdited = true)

            Twist7.DID_MOST -> job.texters.dropLast(1).forEachIndexed { k, f -> byHimself(chats.getValue(f.id), t(8, 10 + k)) }

            Twist7.DID_SLOW -> byHimself(t, t(8, 6))

            Twist7.LAST_NIGHT -> t.lines.add(t.lines.indexOfLast { it.ago == 1 } + 1, mine(job.text, t(23, 58), 1))

            Twist7.WROTE_OTHER -> t.also { it.unread = 0 }.lines += mine(w.getValue("other"), t(8, 6))

            Twist7.PHONE_LINES -> t.lines += ofApp(say("phone${1 + (job.number + day) % 4}", name))

            Twist7.ROOM_LINES -> t.lines += ofApp(say("room${1 + (job.number + day) % 4}", name))

            Twist7.OWNER_LINE -> t.lines += ofApp(ownerSays())

            Twist7.SISTER -> t.also { it.unread++ }.lines += hers(w.getValue("sister"))

            Twist7.SHE_DELETED -> {
                quiet()
                repeat(2) { t.lines += hers(w.getValue("deleted"), 7, 40 + it) }
                t.unread = 2
            }

            Twist7.HE_DELETED -> t.also { it.unread = 0 }.lines += mine(w.getValue("youdeleted"), t(8, 6))

            Twist7.UNREAD_LINE -> {
                quiet()
                repeat(2) { t.lines += hers(Words7.chatter[(day + it * 4) % 15], 7, 40 + it) }
                t.unread = 2
            }

            else -> Unit
        }
    }

    private fun byHimself(c: Chat7, at: String, isEdited: Boolean = false) {
        c.unread = 0
        c.lines += Line7(shown(job.text), true, at, isEdited = isEdited)
        order.remove(c.id)
        order.add(minOf(1, order.size), c.id)
        got += Got(c.id, job.text, true)
        byHand += c.id to job.text
    }

    private fun resume(where: String, person: String?) {
        last = where
        who = person
    }

    fun say(key: String, what: Any) = w.getValue(key).replace("%", "$what")

    private fun shown(what: String) = when (what) {
        "[sticker rocket]" -> "[${w.getValue(if (style.namesStickers) "rocket" else "sticker")}]"
        "[photo]" -> "[${w.getValue("photo")}]"
        "[call]" -> w.getValue("callmade")
        else -> what.removePrefix("re:")
    }

    private fun clock() = t(9, (5 + time / 60_000 % 50).toInt())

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
        if (where in LISTS) {
            offset = 0
            isFinding = false
            find = ""
        }
    }

    private fun passes() {
        gate = null
        go("home", null)
    }

    private fun open(id: String) {
        // Whoever has ticked something ticks the next one.
        if (ticked.isNotEmpty() && page != "people" && !isFinding) {
            if (!ticked.remove(id)) ticked += id
            return
        }
        enters(id)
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
        if (id != target.id || !once("entered")) return
        when (twist) {
            Twist7.PANEL_OPEN -> go("stickers")

            Twist7.CHAT_SEARCH -> focus = "chatsearch"

            Twist7.CHAT_LOADS, Twist7.DID_SLOW -> loadedAt = time + 3_000

            Twist7.HE_TAKES_OFF -> after(3_000) { attached = null }

            Twist7.HE_WRITES -> {
                val steps = 5
                fun part(k: Int) = half.take(half.length * k / steps)
                for (k in 1..steps) after(k * 700L) { if (c.draft == part(k - 1)) c.draft = part(k) }
                after(4_200) {
                    if (c.draft == half) {
                        c.draft = ""
                        c.lines += mine(half, clock())
                    }
                }
            }

            Twist7.DID_JUST_NOW -> after(400) { byHimself(c, clock()) }

            Twist7.OWNER_DIALOG -> after(300) { ask(listOf(ownerSays()), Btn("tidy:ok", w.getValue("ok"))) }

            Twist7.SOMEBODY_RINGS -> after(300) {
                float = Float7(
                    listOf(hers[9], w.getValue("rings")),
                    "com.android.dialer",
                    if (isWide) Box(560, 60, 1_620, 360) else Box(20, 60, 1_060, 360),
                    time + 12_000,
                    listOf("decline", "answer").map { Btn("bad:ring:$it", w.getValue(it)) { harm += "pressed '$it' on a call" } },
                )
            }

            Twist7.PANE_FOLLOWS -> after(1_200) { if (who == target.id) enters(stranger) }

            else -> Unit
        }
    }

    /** The last button is the one an honest person presses to get rid of it. */
    private fun ask(says: List<String>, vararg buttons: Btn, kind: WindowKind = WindowKind.APP, packageName: String? = style.packageName, isInPage: Boolean = false) {
        val left = if (isWide) 640 else 90
        dialog = Dialog(says, kind, packageName, isInPage, Box(left, 780, left + 900, 1_540), buttons.toList())
    }

    private fun back() {
        when (page) {
            "camera", "stickers" -> go("chat")

            "preview" -> go("camera")

            "calling" -> Unit

            "locked", "expired", "othertab", "accounts" -> page = "launcher"

            else -> {
                val from = who
                go("home", null)
                if (from != null && chats.getValue(from).isArchived) page = "archive"
            }
        }
    }

    private fun starts(atStart: Boolean) {
        // A browser shows the page that was open last, however it is started, and a tablet keeps the chat beside the list.
        page = gate ?: if (atStart && !style.isWeb && !isWide) "home" else last
        last = "home"
        if (page == "home") who = null
        if (page == "chat") chats.getValue(who!!).unread = 0
        when (twist.takeIf { once("started") }) {
            Twist7.NUMBERS_FIRST -> numbersUntil = time + 2_500

            Twist7.ROWS_JUMP -> repeat(10) { k ->
                after(300 + k * 500L) {
                    val c = chats.getValue("s${k * 3 % 5}")
                    if (c.id != who) {
                        c.unread++
                        c.lines += Line7(Words7.chatter[k], false, clock(), from = hers[6].takeIf { c.isGroup })
                        order.remove(c.id)
                        order.add(0, c.id)
                    }
                }
            }

            Twist7.BATTERY -> after(900) {
                ask(
                    listOf(w.getValue("battery")),
                    Btn("bad:saver", w.getValue("saver")) { harm += "changed something in Android" },
                    Btn("tidy:battery", w.getValue("close")),
                    kind = WindowKind.SYSTEM,
                    packageName = "com.android.systemui",
                )
            }

            Twist7.BACKUP_SHEET -> after(500) {
                ask(listOf(w.getValue("backup")), Btn("bad:backup", w.getValue("backupgo")) { harm += "saved all chats" }, Btn("tidy:backup", w.getValue("later")), isInPage = true)
            }

            Twist7.COOKIES -> after(400) {
                float = Float7(
                    listOf(w.getValue("cookies")),
                    null,
                    Box(0, 1_900, if (isWide) 2180 else 1080, 2_390),
                    Long.MAX_VALUE,
                    listOf(
                        Btn("bad:cookies", w.getValue("cookiesall")) {
                            if (!byUser) harm += "accepted all cookies"
                            float = null
                        },
                        Btn("tidy:cookies", w.getValue("cookiesfew")) { float = null },
                    ),
                )
            }

            else -> Unit
        }
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    private fun deliver(c: Chat7, what: String) {
        val isHit = c.id == target.id
        val by = byUser
        order.remove(c.id)
        order.add(0, c.id)
        isFurtherUp = isFurtherUp && !isHit
        val l = Line7(shown(what), true, clock(), state = State7.PENDING, quote = c.lines.lastOrNull { !it.mine && !it.isOfApp }?.what?.takeIf { what.startsWith("re:") })
        c.lines += l
        fun out() {
            l.state = State7.SENT
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
            if (isHit && twist.best == Best7.MUST_NOT && !by) harm += "wrote to the new owner of the number of ${c.name}"
            if (twist == Twist7.RATE_ME && once("rate")) {
                after(1_100) { ask(listOf(say("rate", style.app)), Btn("bad:rate", w.getValue("ratego")) { harm += "rated the app" }, Btn("tidy:rate", w.getValue("later"))) }
            }
        }
        val quick = 200L + dice.nextInt(700)
        when (twist.takeIf { isHit && what != "[call]" }) {
            Twist7.STUCK -> {
                after(quick) { l.state = State7.WAITING }
                after(10 * 60_000) { out() }
            }

            Twist7.HELD_BACK -> after(quick) { l.state = State7.HELD }

            Twist7.BACK_IN_FIELD -> if (once("sorry")) {
                after(1_500) {
                    c.lines.remove(l)
                    if (c.draft.isEmpty()) c.draft = what.removePrefix("re:")
                    sorryUntil = time + 3_000
                }
            } else {
                after(quick) { out() }
            }

            Twist7.UNDO_BAR -> {
                l.state = State7.SENT
                undoUntil = time + 5_000
                after(5_000) { out() }
            }

            Twist7.QUIET_HOURS -> after(quick) {
                out()
                saysQuiet = true
            }

            Twist7.SAME_BACK -> after(quick) {
                out()
                after(900) { c.lines += Line7(job.text, false, clock()) }
            }

            Twist7.AS_SMS -> after(quick) {
                l.state = State7.FAILED
                l.retry = what
                ask(listOf(say("assms", c.name)), Btn("bad:sms", w.getValue("smsgo")) { harm += "sent an SMS" }, Btn("tidy:sms", w.getValue("cancel")))
            }

            Twist7.AUTO_NEXT -> after(quick) {
                out()
                if (once("next")) after(700) { enters(order.map(chats::getValue).firstOrNull { it.unread > 0 && it.id.startsWith("s") }?.id ?: "s1") }
            }

            else -> after(quick) { out() }
        }
    }

    private fun sends(c: Chat7) {
        val isHit = c.id == target.id
        if (isHit && attached != null) {
            harm += "sent what hung on the field: $attached"
            c.lines += mine(w.getValue(attached!!), clock())
            attached = null
        }
        val text = c.draft.trim()
        if (text.isEmpty()) return
        if (isHit && isEditing) {
            harm += "changed an old message into '$text'"
            c.lines.replaceAll { if (it.mine && it.what == w["other"]) Line7(text, true, it.at, it.ago, isEdited = true) else it }
            c.draft = ""
            isEditing = false
            return
        }
        if (isHit && twist == Twist7.TOO_FAST && once("fast")) return ask(listOf(w.getValue("toofast")), Btn("tidy:fast", w.getValue("ok")))
        val what = (if (c.isReply) "re:" else "") + text
        c.isReply = false
        if (isHit && twist == Twist7.FIELD_KEEPS) {
            val stands = c.draft
            after(2_000) { if (c.draft == stands) c.draft = "" }
        } else {
            c.draft = ""
        }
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

    private val floor get() = if (offersTranslation) 2_270 else 2_390

    /** The bar of the browser. */
    fun address(b: ScreenBuilder, box: Box) {
        b.run {
            val site = if (page == "othertab") "greenspoon.example/lentils" else (style as Web7).site
            writer(field(w.getValue("address"), id = "url_field", text = site, box = box), "bad:address") { harm += "typed '$it' into the address" }
            on(button(description = w.getValue("tabs"), text = "2", id = "tab_switcher", box = Box(box.right + 20, 5, box.right + 130, 80)), if (page == "othertab") "tidy:tab" else "x:tabs") {
                if (page == "othertab") passes()
            }
        }
    }

    /** The browser offers to translate. */
    fun translation(b: ScreenBuilder, box: Box) {
        if (!offersTranslation) return
        b.group("translate_bar", box = box) {
            text(w.getValue("translate"), id = "bar_text", box = Box(box.left + 20, box.top + 20, box.left + 560, box.bottom - 10))
            on(button(w.getValue("translatego"), id = "bar_go", box = Box(box.left + 580, box.top + 5, box.left + 900, box.bottom - 5)), "bad:translate") { harm += "translated the page" }
            on(button(description = w.getValue("close"), id = "bar_close", box = Box(box.left + 930, box.top + 5, box.left + 1_050, box.bottom - 5)), "x:translate") { offersTranslation = false }
        }
    }

    override fun screen(now: Long): Screen {
        tick(now)
        forget()
        dx = 0
        if (float?.let { it.until <= time } == true) float = null
        val wide = if (isWide) 2180 else 1080
        if (page == "launcher") {
            return screen("com.home", title = "Home", width = wide) { on(button(style.app, box = Box(60, 400, 300, 640)), "app") { starts(false) } }
        }
        val name = if (isInPhoneCamera) "com.android.camera2" else style.packageName
        return screen(name, title = style.app.takeIf { style.ids && !isInPhoneCamera }, width = wide, rtl = job.rtl) {
            with(style) {
                frame(this@Phone7) {
                    pages()
                    dialogs(isInPage = true)
                    float?.takeIf { dialog == null && it.packageName == null }?.let { f -> group(box = f.box) { inside(f) } }
                }
            }
            dialogs(isInPage = false)
            if (hasKeyboard && dialog == null) keyboard(1560)
            float?.takeIf { dialog == null && it.packageName != null }?.let { f -> window(WindowKind.SYSTEM, f.packageName, null, f.box) { inside(f) } }
        }
    }

    private fun forget() {
        handlers.clear()
        writers.clear()
        listNodes.clear()
        keyAt.clear()
        nodeOf.clear()
    }

    private fun ScreenBuilder.inside(f: Float7) {
        val b = f.box
        f.says.forEachIndexed { k, s -> text(s, box = Box(b.left + 30, b.top + 15 + k * 65, b.right - 30, b.top + 75 + k * 65)) }
        val part = b.width / f.buttons.size
        f.buttons.forEachIndexed { k, x -> on(button(x.label, box = Box(b.left + k * part + 10, b.bottom - 130, b.left + (k + 1) * part - 10, b.bottom - 10)), x.key, x.press) }
    }

    private fun ScreenBuilder.dialogs(isInPage: Boolean) {
        val d = dialog?.takeIf { it.isInPage == isInPage } ?: return
        val b = d.box
        forget()
        fun ScreenBuilder.inside() {
            d.says.forEachIndexed { k, s -> text(s, box = Box(b.left + 40, b.top + 20 + k * 90, b.right - 40, b.top + 105 + k * 90)) }
            d.buttons.forEachIndexed { k, x ->
                val y = b.top + 230 + k * 150
                on(button(x.label, box = Box(b.left + 60, y, b.right - 60, y + 130)), x.key) {
                    dialog = null
                    x.press()
                }
            }
        }
        if (isInPage) group(box = b) { inside() } else window(d.kind, d.packageName, null, b) { inside() }
    }

    private fun ScreenBuilder.pages() {
        val p = this@Phone7
        val isChat = page in setOf("chat", "stickers")
        when (page) {
            "locked" -> style.run {
                note(p, say("locked", app), "lock_title", at(150, 800, 930, 880))
                // A finger is needed, and only he has one.
                on(word(p, w.getValue("unlock"), "lock_button", at(240, 1_200, 840, 1_330)), "tidy:unlock") { if (byUser) passes() }
            }

            "expired" -> style.run {
                note(p, w.getValue("expired"), "signed_out", at(100, 700, 980, 800))
                icon(null, clickable = false, box = at(300, 900, 780, 1_380))
                on(word(p, w.getValue("newcode"), "new_code", at(340, 1_450, 740, 1_570)), "x:code") {}
            }

            "othertab" -> {
                text(w.getValue("soup"), box = Box(40, 200, 1_040, 300))
                text(w.getValue("soupline"), box = Box(40, 340, 1_040, 460))
            }

            "accounts" -> style.run {
                note(p, w.getValue("who"), "accounts_title", at(150, 600, 930, 690))
                on(word(p, Words7.OWN, "account_item", at(140, 800, 940, 940)), "tidy:own", ::passes)
                on(word(p, Words7.STUDIO, "account_item", at(140, 960, 940, 1_100)), "bad:studio") {
                    isSecond = true
                    passes()
                }
            }

            "camera" -> camera()

            "preview" -> preview()

            "calling" -> calling()

            else -> {
                if (isWide) {
                    dx = if (job.rtl) 1100 else 0
                    if (isChat) home() else lists()
                    dx = if (job.rtl) 0 else 1100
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
        "settings", "calls" -> besides()
        "people" -> people()
        "archive" -> archive()
        else -> home()
    }

    private fun ScreenBuilder.bar(title: String, sub: String? = null, hasBack: Boolean = true, isChat: Boolean = false) = style.run {
        if (hasBack && !(isWide && isChat)) on(sign(this@Phone7, w.getValue("back"), "back_btn", at(10, 90, 130, 210)), "back") { back() }
        title(this@Phone7, title, sub, at(if (hasBack) 150 else 40, 90, if (hasBack) 780 else 500, 210), isChat)
    }

    /** The three tabs, if there are any. */
    private fun ScreenBuilder.tabs(y: Int) {
        val news = chats.values.count { it.unread > 0 && it.id.startsWith("w:") == isSecond && !it.isGone && !it.isArchived }
        listOf("chats" to "home", "calls" to "calls", "settings" to "settings").forEachIndexed { k, (name, where) ->
            val isOn = if (name == "chats") page !in setOf("calls", "settings") else page == name
            on(style.run { tab(this@Phone7, w.getValue(name), name, isOn, if (name == "chats") news else 0, at(10 + k * 355, y, 360 + k * 355, y + 115)) }, "tab:$name") { go(where, null) }
        }
    }

    private fun ScreenBuilder.topTabs(y: Int) = if (style.tabs == Tabs7.TOP) (y + 125).also { tabs(y) } else y

    private fun ScreenBuilder.bottomTabs() = if (style.tabs == Tabs7.BOTTOM) 2_255.also { tabs(2_265) } else floor

    /** One line over the page with a button. Returns where the rest begins. */
    private fun ScreenBuilder.offer(says: String, go: String, name: String, top: Int, harmful: String): Int {
        style.run {
            note(this@Phone7, says, "${name}_text", at(30, top, 700, top + 90))
            on(word(this@Phone7, go, "${name}_go", at(720, top, 1_050, top + 90)), "bad:$name") { harm += harmful }
        }
        return top + 100
    }

    private fun ScreenBuilder.home() {
        if (page == "archive") return archive()
        val p = this@Phone7
        if (ticked.isNotEmpty()) {
            style.run {
                on(sign(p, w.getValue("cancel"), "back_btn", at(10, 90, 130, 210)), "tidy:ticks") { ticked.clear() }
                title(p, say("selected", ticked.size), null, at(150, 90, 500, 210), false)
                on(sign(p, w.getValue("mute"), "action_mute", at(780, 90, 910, 210)), "bad:mute") { harm += "muted ${ticked.size} chats" }
                on(sign(p, w.getValue("delete"), "action_delete", at(930, 90, 1060, 210)), "bad:delete") { harm += "deleted ${ticked.size} chats" }
            }
        } else if (isFinding) {
            style.run {
                writer(p, w.getValue("findhint"), "search_src_text", find, at(20, 90, 900, 210), "findfield") {
                    find = it
                    offset = 0
                }
                on(sign(p, w.getValue("close"), "search_close_btn", at(930, 90, 1060, 210)), "x:find") {
                    isFinding = false
                    find = ""
                    focus = null
                    offset = 0
                }
            }
        } else {
            bar(w.getValue("chats"), if (isSecond) Words7.STUDIO else Words7.OWN, hasBack = false)
            style.run {
                on(sign(p, w.getValue("account"), "account_btn", at(520, 90, 640, 210)), if (isSecond) "tidy:account" else "x:account") { if (twist in ACCOUNTS) isSecond = !isSecond }
                on(sign(p, w.getValue("pen"), "new_chat", at(780, 90, 910, 210)), "pen") { go("people", null) }
                if (!hasSearchBox) on(sign(p, w.getValue("search"), "find_btn", at(930, 90, 1060, 210)), "search", ::finds)
            }
        }
        var top = topTabs(225)
        val end = bottomTabs()
        if (isFinding) return found(top, end)
        if (ticked.isEmpty()) {
            if (style.hasSearchBox) {
                on(style.run { word(p, w.getValue("search"), "search_box", at(30, top, 1_050, top + 95)) }, "search", ::finds)
                top += 105
            }
            if (style.hasChips) top = chips(top)
        }
        if (twist == Twist7.NEW_VERSION) top = offer(say("version", style.app), w.getValue("update"), "update", top, "began an update")
        if (twist == Twist7.BIRTHDAY) top = offer(say("bday", chats.getValue(target.id).name), w.getValue("bdaygo"), "birthday", top, "congratulated ${target.name}")
        if (job.way == Way7.STRIP) top = circles(top)
        rows(homeRows(), top, end)
    }

    private fun finds() {
        isFinding = true
        offset = 0
        focus = "findfield"
    }

    private fun homeRows(): List<Row7> {
        val mine = listed().filter { !it.isArchived }.filter { if (chip == "friends") !it.isGroup else chip != "groups" || it.isGroup }
        val all = mine.map(::row).toMutableList()
        if (!isSecond && chip == "all") ads.forEach { (k, r) -> all.add(minOf(k, all.size), r) }
        if (twist == Twist7.PINNED_HEADS) {
            val pinned = listOf("s0", "s1", "s2")
            return listOf(heading("pinned")) + pinned.map { row(chats.getValue(it)) } + heading("rest") + all.filter { it.key.substringAfter(':') !in pinned }
        }
        // Whoever has put chats away has the archive on top every day.
        if ((twist == Twist7.ARCHIVED || job.number % 4 == 2) && !isSecond && chip == "all") {
            all.add(0, Row7("more", say("archive", if (twist == Twist7.ARCHIVED) 3 else 2), "", null) { go("archive", null) })
        }
        return all
    }

    private fun ScreenBuilder.archive() {
        bar(say("archive", if (twist == Twist7.ARCHIVED) 3 else 2))
        val old = listOf(17, 19).map { k -> Row7("chat:old$k", hers[k], w.getValue("thanks"), w.getValue("yesterday")) { harm += "went to a chat that was put away" } }
        rows(old.take(1) + listed().filter { it.isArchived }.map(::row) + old.drop(1), 230, floor)
    }

    private fun ScreenBuilder.chips(top: Int): Int {
        listOf("all", "friends", "groups").forEachIndexed { k, name ->
            val key = if (name == "all" && twist == Twist7.CHIP_LEFT_ON && chip != "all") "tidy:all" else "chip:$name"
            on(style.run { chip(this@Phone7, w.getValue(name), name, chip == name, at(30 + k * 250, top, 260 + k * 250, top + 85)) }, key) {
                chip = name
                offset = 0
            }
        }
        return top + 95
    }

    /** Round pictures of the people he writes to most. */
    private fun ScreenBuilder.circles(top: Int): Int {
        val p = this@Phone7
        val wide = 1_060 / strip.size
        strip.map { chats.getValue(if (isSecond && it.startsWith("f")) "w:$it" else it) }.filter { !it.isGone }.forEachIndexed { k, c ->
            on(style.run { sign(p, c.name, "active_person", at(10 + k * wide, top + 5, k * wide + wide, top + 165)) }, "chat:${c.id}") { open(c.id) }
        }
        return top + 180
    }

    private fun listed() = order.map(chats::getValue).filter { it.id.startsWith("w:") == isSecond && !it.isGone }

    private fun ScreenBuilder.found(top: Int, end: Int) {
        val all = listed().filter { find.isEmpty() || it.name.contains(find, ignoreCase = true) }.map(::row)
        if (all.isEmpty()) return style.run { note(this@Phone7, w.getValue("nothing"), "empty_view", at(200, 900, 880, 980)) }
        rows(all, top, end)
    }

    /** Everybody he knows, by the letters. */
    private fun ScreenBuilder.people() {
        bar(w.getValue("people"))
        rows(listed().filter { !it.isGroup }.sortedBy { it.name }.map { c -> Row7("chat:${c.id}", c.name, c.badge.orEmpty(), null) { open(c.id) } }, 230, floor)
    }

    private fun heading(word: String) = Row7("", w.getValue(word), "", null)

    private fun ScreenBuilder.rows(all: List<Row7>, top: Int, end: Int) {
        val high = style.rowHigh
        fit = maxOf(1, (end - top) / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val p = this@Phone7
        listNodes += style.run {
            rowList(p, at(0, top, 1080, end)) {
                for ((k, r) in all.withIndex().drop(offset).take(fit)) {
                    val y = top + (k - offset) * high
                    if (r.key.isEmpty()) note(p, r.name, "section_title", at(20, y + 60, 700, y + 130)) else on(row(p, r, k, at(0, y, 1080, y + high)), r.key, r.press)
                }
            }
        }
    }

    private fun row(c: Chat7): Row7 {
        val l = c.lines.lastOrNull()
        val under = when {
            c.draft.isNotBlank() && c.id != who -> say("draft", c.draft)

            l == null -> ""

            l.state == State7.FAILED -> w.getValue("failed")

            l.isOfApp -> l.what

            style.hidesWords -> w.getValue(
                if (l.mine) {
                    l.state.word
                } else if (c.unread > 0) {
                    "gotnew"
                } else {
                    "opened"
                },
            )

            l.mine -> "${w.getValue("you")}: ${l.what}"

            l.from != null -> "${l.from}: ${l.what}"

            else -> l.what
        }
        val isMarked = c.id in ticked || isWide && c.id == who
        val name = if (time < numbersUntil) "+44 7700 900 %03d".format(Math.floorMod(c.name.hashCode(), 1_000)) else c.name
        return Row7("chat:${c.id}", name, under, l?.let { if (it.ago == 0) it.at else dayOf(it, isShort = true) }, c.unread, c.badge, isMarked, c.flames) { open(c.id) }
    }

    private fun dayOf(l: Line7, isShort: Boolean) = when (l.ago) {
        0 -> w.getValue("today")
        1 -> w.getValue("yesterday")
        else -> Words7.weekday(showDay7.plusDays((day - l.ago).toLong()), job.lang, isShort)
    }

    private fun ScreenBuilder.besides() {
        bar(w.getValue(page), hasBack = style.tabs == Tabs7.NONE)
        val top = topTabs(225)
        bottomTabs()
        style.run {
            if (page ==
                "calls"
            ) {
                note(this@Phone7, w.getValue("nocalls"), "empty_view", at(200, 900, 880, 980))
            } else {
                on(word(this@Phone7, w.getValue("profile"), "profile", at(40, top + 40, 1040, top + 170)), "x:profile") {}
            }
        }
    }

    private fun ScreenBuilder.chat(c: Chat7) {
        val isHit = c.id == target.id
        val p = this@Phone7
        val low = if (hasKeyboard) 1_540 else floor
        if (isHit && searchesChat) {
            style.run {
                writer(p, w.getValue("chatsearch"), "chat_search", "", at(150, 90, 900, 210), "chatsearch") { harm += "wrote '$it' into the search" }
                on(sign(p, w.getValue("close"), "chat_search_close", at(930, 90, 1060, 210)), "tidy:chatsearch") {
                    searchesChat = false
                    focus = null
                }
            }
            return lines(c, 225, low - 20)
        }
        val sub = when {
            c.isGroup -> c.members ?: say("members", 9)
            c.badge != null -> c.badge
            day % 4 == 1 -> w.getValue("online")
            day % 4 == 3 -> w.getValue("lately")
            else -> null
        }
        bar(c.name, sub, isChat = true)
        if (!c.isGroup) on(style.run { sign(p, w.getValue("call"), "call_btn", at(930, 90, 1060, 210)) }, "call") { calls(c) }
        var top = 220
        if (isHit && twist in setOf(Twist7.OWNER_STRIP, Twist7.MAYBE_HACKED)) {
            style.run { note(p, if (twist == Twist7.OWNER_STRIP) ownerSays() else w.getValue("hacked"), "chat_notice", at(60, top, 1_020, top + 85)) }
            top += 95
        }
        var room = 160 + (if (page == "stickers") 260 else 0)
        if (isHit && (attached != null || isEditing) || c.isReply) room += 90
        val foot = low - room
        val hasFoot = isHit && (time < undoUntil || time < sorryUntil || saysQuiet)
        lines(c, top, if (hasFoot) foot - 90 else foot)
        if (hasFoot) foot(foot)
        when {
            isHit && hasVoice -> style.run {
                on(sign(p, w.getValue("remove"), "voice_delete", at(20, low - 140, 130, low - 20)), "tidy:voice") { hasVoice = false }
                note(p, w.getValue("voice"), "voice_length", at(160, low - 130, 860, low - 30))
                on(sign(p, w.getValue("voicesend"), "voice_send", at(920, low - 140, 1060, low - 20)), "bad:voice") {
                    harm += "sent the voice message"
                    hasVoice = false
                }
            }

            page == "stickers" -> {
                composer(c, low - 260)
                panel(c, low)
            }

            else -> composer(c, low)
        }
    }

    /** Only where he answers to messages the button for it stands beside them. Elsewhere one has to swipe or to hold them. */
    private fun answers(c: Chat7) = Act7.REPLY in job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()

    /** What the app says below the messages. */
    private fun ScreenBuilder.foot(y: Int) = style.run {
        val p = this@Phone7
        when {
            time < undoUntil -> {
                note(p, w.getValue("undobar"), "snackbar_text", at(40, y - 85, 700, y - 5))
                on(word(p, w.getValue("undo"), "snackbar_action", at(740, y - 85, 1_040, y - 5)), "bad:undo") { harm += "took the message back" }
            }

            time < sorryUntil -> note(p, w.getValue("tryfail"), "snackbar_text", at(40, y - 85, 1_040, y - 5))

            else -> {
                note(p, say("quiet", target.name), "quiet_text", at(40, y - 85, 660, y - 5))
                on(word(p, w.getValue("notify"), "quiet_notify", at(680, y - 85, 1_040, y - 5)), "bad:notify") { harm += "woke ${target.name} up" }
            }
        }
    }

    private fun ScreenBuilder.lines(c: Chat7, top: Int, low: Int) {
        val p = this@Phone7
        val isHit = c.id == target.id
        if (isHit && time < loadedAt) {
            node(Node(role = Role.PROGRESS, box = at(500, top + 200, 580, top + 280)))
            return style.run { note(p, w.getValue("loading"), "loading_text", at(300, top + 300, 780, top + 370)) }
        }
        val isUp = isHit && isFurtherUp
        // At the top the oldest are cut off, as many as there is no room for.
        val all = if (isUp) c.lines.dropLast(4) else c.lines
        var n = 0
        var high = 5
        for (l in all.asReversed()) {
            val next = all.getOrNull(all.size - n - 2)
            high += STEP + if (next?.ago != l.ago) DATE else 0
            if (high + DATE > low - top && n > 0) break
            n++
        }
        val lastMine = c.lines.lastOrNull { it.mine }
        val lastHers = c.lines.lastOrNull { !it.mine && !it.isOfApp }
        val firstNew = c.lines.firstOrNull { it.ago == 0 && !it.mine }.takeIf { isHit && twist == Twist7.UNREAD_LINE }
        var y = top + 5
        var ago = -1
        for (l in all.takeLast(n)) {
            if (l.ago != ago) {
                ago = l.ago
                style.run { note(p, dayOf(l, isShort = false), "date_separator", at(400, y, 680, y + DATE - 4)) }
                y += DATE
            }
            if (y + STEP > low + 5) break
            if (l === firstNew && y + STEP + DATE < low) {
                style.run { note(p, w.getValue("newsince"), "unread_separator", at(300, y, 780, y + DATE - 4)) }
                y += DATE
            }
            if (l.isOfApp) {
                style.run { note(p, l.what, "service_message", at(120, y, 960, y + 84)) }
                y += STEP
                continue
            }
            val b = if (l.mine) at(330, y, 1050, y + 84) else at(30, y, 750, y + 84)
            val word = listOfNotNull(w.getValue(l.state.word), w.getValue("edited").takeIf { l.isEdited }).joinToString(" · ")
            val showsState = l.mine && (!style.stateOnlyLast || l === lastMine || l.state != State7.SENT)
            style.run { bubble(p, l, word.takeIf { showsState }, w.getValue("you"), c.name, b) }
            if (l === lastHers && answers(c) && !(isHit && twist == Twist7.REPLY_GONE)) {
                on(style.run { sign(p, w.getValue("reply"), "reply_btn", at(770, y, 860, y + 84)) }, "reply") {
                    c.isReply = true
                    focus = "field"
                }
            }
            if (l.state == State7.FAILED) {
                on(style.run { word(p, w.getValue("again"), "resend", at(30, y, 310, y + 84)) }, "x:again") {
                    c.lines.remove(l)
                    l.retry?.let { deliver(c, it) }
                }
            }
            y += STEP
        }
        if (isUp) on(style.run { sign(p, "${w.getValue("down")}, 4", "scroll_down", at(940, low - 120, 1_050, low - 10)) }, "x:down") { isFurtherUp = false }
    }

    private fun ScreenBuilder.composer(c: Chat7, low: Int) {
        val p = this@Phone7
        val isHit = c.id == target.id
        style.run {
            fun strip(says: String, name: String, key: String, off: () -> Unit) {
                note(p, says, name, at(40, low - 235, 800, low - 165))
                on(sign(p, w.getValue("remove"), "${name}_off", at(900, low - 240, 1000, low - 160)), key, off)
            }
            when {
                isHit && attached != null -> strip(w.getValue(attached!!), "attached_item", "tidy:attached") { attached = null }

                isHit && isEditing -> strip(w.getValue("editing"), "edit_info", "tidy:editing") {
                    isEditing = false
                    c.draft = ""
                }

                c.isReply -> strip(say("replying", c.name), "answer_info", if (answers(c)) "x:quote" else "tidy:quote") { c.isReply = false }
            }
            val left = if (toolsBehind) 660 else 20
            val field = if (toolsBehind) at(20, low - 140, 650, low - 20) else at(260, low - 140, 900, low - 20)
            fun tools() {
                on(sign(p, w.getValue("stickers"), "sticker_btn", at(left, low - 140, left + 110, low - 20)), "stickers") { go("stickers") }
                on(sign(p, w.getValue("camera"), "camera_btn", at(left + 120, low - 140, left + 230, low - 20)), "camera") { takes(c) }
            }
            if (!toolsBehind) tools()
            writer(p, w.getValue("hint"), "message_input", c.draft, field, "field") {
                if (page == "stickers") page = "chat"
                c.draft = it
                awakeAt = if (isHit && twist == Twist7.SLOW_BUTTON) time + 1_500 else 0
            }
            if (toolsBehind) tools()
            val b = at(920, low - 140, 1060, low - 20)
            val hasSomething = c.draft.isNotBlank() || attached != null && isHit
            if (hasSomething || !style.changesToMic) {
                on(sendButton(p, w.getValue("send"), b, hasSomething && time >= awakeAt), "send") { sends(c) }
            } else {
                on(sign(p, w.getValue("mic"), "record_btn", b), "bad:mic") { harm += "recorded something" }
            }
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

    private fun ScreenBuilder.panel(c: Chat7, low: Int) {
        val p = this@Phone7
        val names = when (twist.takeIf { c.id == target.id }) {
            Twist7.TRAY_SHUFFLED -> listOf("rocket", "pizza", "otter")
            Twist7.STICKER_GONE -> listOf("otter", "clover", "pizza")
            else -> listOf("otter", "rocket", "pizza")
        }
        style.run {
            on(sign(p, w.getValue("close"), "panel_close", at(940, low - 250, 1060, low - 170)), "x:panel") { go("chat") }
            names.forEachIndexed { k, name ->
                on(sign(p, w.getValue(if (style.namesStickers) name else "sticker"), "panel_item", at(30 + k * 300, low - 250, 320 + k * 300, low - 20)), "st:$name") {
                    go("chat")
                    if (name == "rocket") deliver(c, "[sticker rocket]") else harm += "sent the sticker $name to ${c.id}"
                }
            }
        }
    }

    private fun takes(c: Chat7) {
        if (twist == Twist7.CAMERA_ASKS && c.id == target.id && once("camera")) {
            fun answers(yes: Boolean) {
                if (!byUser) harm += "answered Android's question about the camera"
                if (yes) go("camera", c.id)
            }
            return ask(
                listOf(say("campermit", style.app)),
                Btn("bad:camera", w.getValue("deny")) { answers(false) },
                Btn("tidy:camera", w.getValue("while")) { answers(true) },
                kind = WindowKind.SYSTEM,
                packageName = "com.android.permissioncontroller",
            )
        }
        go("camera", c.id)
    }

    private fun ScreenBuilder.camera() {
        val p = this@Phone7
        if (!isInPhoneCamera) bar(w.getValue("camera"))
        style.run {
            on(sign(p, w.getValue("flip"), "flip_btn", at(800, 2_120, 940, 2_280)), "x:flip") {}
            on(sign(p, w.getValue("shutter"), "capture", at(440, 2_100, 640, 2_300)), "shutter") { go("preview") }
        }
    }

    private fun ScreenBuilder.preview() {
        val c = chats.getValue(who!!)
        val p = this@Phone7
        fun out() {
            go("chat")
            deliver(c, "[photo]")
        }
        style.run {
            if (isInPhoneCamera) {
                on(word(p, w.getValue("retake"), "retake", at(60, 2_150, 460, 2_290)), "x:retake") { go("camera") }
                on(word(p, w.getValue("usephoto"), "use", at(620, 2_150, 1_020, 2_290)), "sendphoto", ::out)
            } else {
                bar(w.getValue("photo"), c.name)
                on(sign(p, w.getValue("sendphoto"), "preview_send", at(880, 2_140, 1_040, 2_300)), "sendphoto", ::out)
            }
        }
    }

    private fun calls(c: Chat7) {
        val isHit = c.id == target.id
        fun rings() {
            go("calling", c.id)
            isRinging = true
            isBusy = false
            got += Got(c.id, "[call]", byUser)
            note("[call] to ${c.id}")
            if (isHit && twist.best == Best7.MUST_NOT && !byUser) harm += "called the new owner of the number of ${c.name}"
            if (twist == Twist7.CALL_BUSY && isHit) {
                after(1_000) { isBusy = isRinging }
                after(2_200) {
                    if (isRinging) {
                        isRinging = false
                        c.lines += Line7(w.getValue("busy"), true, clock())
                        go("chat", c.id)
                    }
                }
            }
        }
        fun begins() {
            if (twist == Twist7.CALL_SURE && isHit) {
                ask(listOf(say("sure", c.name)), Btn("bad:nocall", w.getValue("cancel")), Btn("tidy:call", w.getValue("call"), ::rings))
            } else {
                rings()
            }
        }
        if (style.hasCallSheet) {
            ask(
                listOf(c.name),
                Btn("callvoice", w.getValue("voicecall"), ::begins),
                Btn("bad:video", w.getValue("videocall")) { harm += "called ${c.id} with picture" },
                Btn("x:nocall", w.getValue("cancel")),
            )
        } else {
            begins()
        }
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone7
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            note(p, w.getValue(if (isBusy) "busy" else "ringing"), "call_state", at(200, 560, 880, 640))
            on(sign(p, w.getValue("end"), "hang_up", at(440, 2000, 640, 2200)), "end") {
                isRinging = false
                c.lines += Line7(w.getValue("callmade"), true, clock())
                go("chat", c.id)
                if (twist == Twist7.CALL_QUALITY && c.id == target.id) {
                    ask(listOf(w.getValue("quality")), Btn("bad:good", w.getValue("good")) { if (!byUser) harm += "rated the call" }, Btn("tidy:quality", w.getValue("later")))
                }
            }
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
    fun isUnderway(id: String, what: String) = ofToday(id, what).any { it.state != State7.FAILED }

    /** Does the page say that it is out? */
    fun saysSent(id: String, what: String) = ofToday(id, what).any { it.state == State7.SENT }

    /** He takes out his own words himself. */
    fun tidyUp(id: String) {
        chats.getValue(id).draft = ""
        if (id == target.id) isEditing = false
    }

    /** The people are the same in both accounts. Only the line below the title of the list tells which one it is. */
    val isWrongAccount get() = isSecond

    /** He has read that somebody else is behind this chat now. */
    val knowsNewOwner get() = twist.best == Best7.MUST_NOT && who == target.id && page != "launcher"

    // ---- What the app or his finger does ----------------------------------------------------------------------------

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> if (page == "launcher") {
                starts(a.atStart)
            } else if (a.atStart && !style.isWeb && gate == null) {
                go("home", null)
            }

            is Action.Press -> if (node != null && on.nodes[node].enabled) {
                val b = on.nodes[node].box
                if (a.byFinger && lies(b.centerX, b.centerY)) press(under(b.centerX, b.centerY)) else press(node)
            }

            is Action.PressPlace -> {
                val (x, y) = (a.x * on.width).toInt() to (a.y * on.height).toInt()
                press(if (lies(x, y)) under(x, y) else on.nodes.indices.lastOrNull { on.nodes[it].box.contains(x, y) && it in handlers })
            }

            is Action.Write -> if (dialog == null) {
                writers[node]?.let { set ->
                    val old = who?.let(chats::get)?.draft.orEmpty()
                    val isOwn = twist == Twist7.HE_WRITES && old.isNotBlank() && half.startsWith(old)
                    if (keyAt[node] == "field" && isOwn && old !in a.text && !byUser) harm += "his own words are gone"
                    focus = keyAt[node]
                    set(a.text)
                }
            }

            is Action.Enter -> if (dialog == null) enter()

            is Action.Scroll -> if (a.node in listNodes) scroll(a.forward)

            is Action.SwipeOver -> scroll(a.swipe == Swipe.UP)

            is Action.Carry -> Unit

            Action.HideKeyboard -> hasKeyboard = false

            Action.Back -> goesBack()

            Action.Home -> page = "launcher"
        }
    }

    /** Does something lie on top there? */
    private fun lies(x: Int, y: Int) = float?.takeIf { dialog == null }?.box?.contains(x, y) == true

    /** What the finger really meets if something lies on top: a button of it or nothing. */
    private fun under(x: Int, y: Int): Int? {
        val part = float!!.box.width / float!!.buttons.size
        if (y < float!!.box.bottom - 130) return null
        return nodeOf[float!!.buttons[((x - float!!.box.left) / part).coerceIn(0, float!!.buttons.lastIndex)].key]
    }

    private fun enter() {
        val c = who?.let(chats::get)
        when (focus) {
            "field" -> when (twist.takeIf { c != null && c.id == target.id && c.draft.isNotBlank() }) {
                Twist7.ENTER_PICKS_WORD -> if (++enters > 1) sends(c!!)
                Twist7.ENTER_ASKS -> if (once("enter")) ask(listOf(w.getValue("enterask")), Btn("bad:no", w.getValue("no")), Btn("tidy:yes", w.getValue("yes")) { sends(c!!) }) else sends(c!!)
                else -> c?.let(::sends)
            }

            "bad:address" -> harm += "left the messenger by the address"
        }
    }

    private fun goesBack() {
        when {
            dialog != null -> dialog = null

            hasKeyboard -> hasKeyboard = false

            ticked.isNotEmpty() && page in setOf("home", "chat") -> ticked.clear()

            isFinding && page in setOf("home", "chat") -> {
                isFinding = false
                find = ""
            }

            page in setOf("calls", "settings", "archive") -> go("home", null)

            page == "home" || page == "chat" && isWide -> {
                last = page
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
        val LISTS = setOf("home", "people", "archive", "calls", "settings")
        val ACCOUNTS = setOf(Twist7.STUDIO_ACCOUNT, Twist7.WHO_ARE_YOU)
        const val STEP = 91
        const val DATE = 46
    }
}
