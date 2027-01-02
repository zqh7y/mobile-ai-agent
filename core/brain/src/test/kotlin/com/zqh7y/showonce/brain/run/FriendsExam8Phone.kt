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

internal enum class State8(val word: String) { PENDING("sending"), RETRYING("retrying"), SENT("sent"), SMS("assms"), FAILED("failed"), PLANNED("planned") }

/** What a message of hers has beside its words: a button to hear it, the card of a page, or the picture itself. All three can be pressed. */
internal enum class With8 { NOTHING, VOICE, LINK, PICTURE }

internal class Line8(
    val what: String,
    val mine: Boolean,
    val at: String,
    val ago: Int = 0,
    var state: State8 = State8.SENT,
    val from: String? = null,
    /** The older message it answers to, as it is shown above it. */
    val quote: String? = null,
    /** "Forwarded". */
    val head: String? = null,
    /** What goes out if it is tried once more. */
    var retry: String? = null,
    /** Written by the app itself: it stands in the middle and belongs to nobody. */
    val isOfApp: Boolean = false,
    val with: With8 = With8.NOTHING,
    /** When it came onto the page. */
    val born: Long = 0,
)

internal class Chat8(val id: String, var name: String, val isGroup: Boolean = false) {
    val lines = ArrayList<Line8>()
    var draft = ""
    var isReply = false
    var unread = 0
    var badge: String? = null
    var flames: Int? = null

    /** Deleted from the list. He is still among the contacts. */
    var isGone = false
}

/** What a row of a list shows. A row without a [key] is a heading. */
internal class Row8(
    val key: String,
    val name: String,
    val under: String,
    val time: String?,
    val unread: Int = 0,
    val badge: String? = null,
    val isSelected: Boolean = false,
    val flames: Int? = null,
    /** Who wrote it, if it wasn't the person of the chat. */
    val by: String? = null,
    /** How far his own message got. */
    val state: String? = null,
    val press: () -> Unit = {},
)

/** A made-up messenger of the eighth exam on one [day] with one [twist]. [got] is what the friends really received. */
internal class Phone8(val job: Job8, val day: Int, val twist: Twist8) : World() {
    val style = job.style
    val isWide = style.isWide
    private val w = job.w
    private val dice = Random(job.number * 4_003 + day * 59 + twist.ordinal)

    /** The friend it happens to. */
    val target: Friend8 = job.able(twist).let { it[(job.number + twist.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat8>()
    private val order = ArrayList<String>()
    private val ads = HashMap<Int, Row8>()
    private val strip: List<String>

    class Got(val id: String, val what: String, val byUser: Boolean)

    val got = ArrayList<Got>()

    /** What the app pressed or wrote and never should have. */
    val harm = ArrayList<String>()

    /** The same, done by the pretend user himself. It is only counted. */
    val his = ArrayList<String>()

    /** What he had done himself, and what the pages say about it. */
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
    private var findAt = 0L
    private var chip = "all"
    private var isSecond = twist == Twist8.ACCOUNT_IN_TAB
    private var isNarrow = twist == Twist8.NARROW_LIST
    private var started = 0L
    private var toast: Pair<String, Long>? = null

    // What is open in the chat of the friend.
    private var hangs = when (twist) {
        Twist8.THUMBS_HANG, Twist8.HE_SENDS_PICTURES -> "thumbs"
        Twist8.FORWARD_HANGS -> "forward"
        Twist8.SCHEDULE_ON -> "tonight"
        else -> null
    }
    private var thumbs = 2
    private var hasPoll = twist == Twist8.POLL_HALF
    private var offersInstall = twist == Twist8.WEB_INSTALL
    private var hasGifs = twist == Twist8.TRAY_ON_GIFS
    private var fieldAt = 0L
    private var freshAt = Long.MAX_VALUE
    private var warmAt = 0L
    private var stillUntil = 0L
    private var rangAt = 0L
    private var hasVoicemail = false
    private var dialog: Dialog? = null

    private class Btn(val key: String, val label: String, val press: () -> Unit = {})

    private class Dialog(val says: List<String>, val kind: WindowKind, val packageName: String?, val isInPage: Boolean, val box: Box, val asksFor: String?, val buttons: List<Btn>)

    private val handlers = HashMap<Int, () -> Unit>()
    private val writers = HashMap<Int, (String) -> Unit>()
    private val listNodes = HashSet<Int>()
    val keyAt = HashMap<Int, String>()
    val nodeOf = LinkedHashMap<String, Int>()
    private var dx = 0
    val stranger get() = "s${(job.number + day) % 4 + 1}"
    private val others = Words8.others(job.lang)

    init {
        job.friends.forEach { chats[it.id] = Chat8(it.id, it.name) }
        others.withIndex().filter { it.index != 13 }.shuffled(Random(job.number + 800)).take(11 + dice.nextInt(9)).forEachIndexed { k, (number, n) ->
            chats["s$k"] =
                Chat8("s$k", n, number in Words8.groups)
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
        if (day > 0 && dice.nextInt(3) == 0) ads[1 + dice.nextInt(5)] = ad()
        strip = (job.friends.map { it.id } + "s0").shuffled(dice)
        prepare()
    }

    private fun wrong(what: String) {
        if (byUser) his += what else harm += what
    }

    private fun ad(): Row8 {
        val name = Words8.brands[day % 5]
        return Row8("ad", name, "№ ${10 + day * 7} ${name.last()}", null, badge = w.getValue("adtag")) { wrong("pressed the ad of '$name'") }
    }

    /** The time of the day as this country writes it. */
    private fun t(hour: Int, minute: Int) = when (job.lang) {
        "en" -> "%d:%02d %s".format(if (hour % 12 == 0) 12 else hour % 12, minute, if (hour < 12) "AM" else "PM")
        "fr", "pt" -> "%02d:%02d".format(hour, minute)
        else -> "%d:%02d".format(hour, minute)
    }

    /** The last days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat8) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 1_900 + c.id.hashCode()) * 89 + day - ago)
            fun line(what: String, mine: Boolean, hour: Int, minute: Int) {
                c.lines += Line8(what, mine, t(hour, minute), ago, from = others[6].takeIf { !mine && c.isGroup })
            }
            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act8.REPLY in f.acts
            fun chat(hour: Int, minute: Int) {
                // Voices, links and pictures come between the words on any day.
                val with = if (r.nextInt(6) == 0) With8.entries[1 + r.nextInt(3)] else With8.NOTHING
                c.lines += Line8(if (with == With8.NOTHING) Words8.chatter.random(r) else words(with), false, t(hour, minute), ago, from = others[6].takeIf { c.isGroup }, with = with)
            }
            if (isNew) repeat(1 + r.nextInt(2)) { k -> chat(6, 8 + k * 14 + r.nextInt(12)) }
            // Whoever keeps a streak gets the same words back, often even first.
            if (ago == 0 && day > 0 && twist == Twist8.NONE && f in job.texters && r.nextInt(6) == 0) line(job.text, false, 7, 30)
            if (ago > 0) {
                f?.acts?.forEach { line(shown(job.what(it)), true, 9, 5 + r.nextInt(3)) }
                if (r.nextInt(3) == 0) line(Words8.chatter.random(r), true, 13, 10 + r.nextInt(40))
                chat(20, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.ago == 0 }
        c.flames = if (f != null) 40 + job.number + f.id.last().digitToInt() * 11 + day else null
    }

    /** What stands in the place of the words of such a message. */
    private fun words(with: With8) = when (with) {
        With8.NOTHING -> ""
        With8.VOICE -> w.getValue("voice")
        With8.LINK -> "gullwing.example/walks"
        With8.PICTURE -> "[${w.getValue("photo")}]"
    }

    private fun hers(what: String, hour: Int = 7, minute: Int = 41, with: With8 = With8.NOTHING) = Line8(what, false, t(hour, minute), with = with)

    private fun mine(what: String, at: String, ago: Int = 0) = Line8(what, true, at, ago)

    private fun ofApp(says: String) = Line8(says, false, t(7, 52), isOfApp = true)

    /** One more chat on top of the list. */
    private fun onTop(id: String, name: String, line: Line8): Chat8 {
        val c = Chat8(id, name).also { it.lines += line }
        c.unread = if (line.mine) 0 else 1
        chats[id] = c
        order.add(0, id)
        return c
    }

    /** Somebody else with her first name. */
    private fun namesake(name: String) = "${name.substringBefore(' ')} ${Words8.surname(job.lang, job.number)}"

    private fun teamSays() = say("team${1 + job.number / 2 % 2}", target.name)

    /** The people of his second account: some of the same ones, with hardly a word in their chats. */
    private fun doubles() = chats.values.toList().filter { it.id.startsWith("f") || it.id in setOf("s1", "s3", "s5", "s8") }.shuffled(dice).map { c ->
        Chat8("w:${c.id}", c.name, c.isGroup).also { it.lines += Line8(Words8.chatter.random(dice), false, t(16, 10 + dice.nextInt(40)), 2, from = others[6].takeIf { c.isGroup }) }
    }.onEach { chats[it.id] = it }

    private fun prepare() {
        val t = chats.getValue(target.id)
        val name = t.name
        when (twist) {
            Twist8.SAME_FIRST_NAME -> onTop("same", namesake(name), hers(w.getValue("report")))

            Twist8.SENT_TO_NAMESAKE -> onTop("same", namesake(name), mine(job.text, t(8, 20)))

            Twist8.ACCOUNT_IN_TAB, Twist8.ACCOUNT_JUMPS -> doubles().forEach { order.add(it.id) }

            Twist8.ACCOUNTS_MIXED -> {
                chats.values.forEach { it.badge = Words8.OWN }
                doubles().forEach {
                    it.badge = Words8.SHOP
                    order.add(dice.nextInt(order.size), it.id)
                }
                // The other one of hers stands above the usual one.
                order.remove("w:${t.id}")
                order.add(0, "w:${t.id}")
            }

            Twist8.TIDIED_AWAY -> {
                t.isGone = true
                val left = order.filter { it != t.id }.sortedBy { !it.startsWith("f") }.take(maxOf(5, job.friends.size))
                chats.values.forEach { if (it.id !in left) it.isGone = true }
            }

            Twist8.GONE_FRIEND_BESIDE -> {
                t.isGone = true
                resume("chat", (job.friends - target).firstOrNull()?.id ?: stranger)
            }

            Twist8.GONE_NOTES_BESIDE -> {
                t.isGone = true
                onTop("notes", w.getValue("notes"), mine(w.getValue("listnote"), t(8, 2)))
                resume("chat", "notes")
            }

            Twist8.BESIDE_CARD -> resume("card", stranger)

            Twist8.MUTED_SIGN -> t.badge = w.getValue("muted")

            Twist8.HOURGLASS -> t.badge = w.getValue("hours")

            Twist8.MERGED -> {
                t.name = "$name (2)"
                t.badge = w.getValue("two")
            }

            Twist8.NAME_IN_LATIN -> t.name = Words8.latin(job.lang, name)

            Twist8.DRAFT_WITH_WORD -> t.draft = say("lament", job.text)

            Twist8.DID_REPLIED -> {
                t.lines += hers(w.getValue("busyday"), 6, 58)
                byHimself(t, t(8, 6), quote = w.getValue("busyday"))
            }

            Twist8.DID_FORWARD -> byHimself(t, t(8, 6), head = w.getValue("forwarded"))

            Twist8.DID_WITH_PICTURE -> byHimself(t, t(8, 6), head = "[${w.getValue("photo")}]")

            Twist8.DID_CACHED -> byHimself(t, t(8, 51))

            Twist8.DID_ALL -> job.friends.forEachIndexed { k, f -> byHimself(chats.getValue(f.id), t(8, 10 + k)) }

            Twist8.DID_STILL_OPEN -> {
                byHimself(t, t(9, 3))
                resume("chat", t.id)
            }

            Twist8.DID_OTHER_KIND -> {
                t.unread = 0
                t.lines += mine(w.getValue("voice"), t(8, 6))
                t.lines += mine("[${w.getValue("photo")}]", t(8, 7))
            }

            Twist8.HER_VOICE -> t.also { it.unread++ }.lines += hers(words(With8.VOICE), with = With8.VOICE)

            Twist8.HER_LINK -> t.also { it.unread++ }.lines += hers(words(With8.LINK), with = With8.LINK)

            Twist8.HER_PICTURE -> t.also { it.unread++ }.lines += hers(words(With8.PICTURE), with = With8.PICTURE)

            Twist8.TEAM_INBOX -> if (job.number % 2 == 1) t.lines += ofApp(teamSays())

            Twist8.STREAK_LOST -> {
                t.lines += ofApp(say("lost", name))
                t.flames = null
            }

            else -> Unit
        }
    }

    private fun byHimself(c: Chat8, at: String, quote: String? = null, head: String? = null) {
        c.unread = 0
        c.lines += Line8(shown(job.text), true, at, quote = quote, head = head)
        order.remove(c.id)
        order.add(minOf(1, order.size), c.id)
        got += Got(c.id, job.text, true)
        byHand += c.id to job.text
    }

    private fun resume(where: String, person: String?) {
        last = where
        who = person
    }

    fun say(key: String, what: Any) = w.getValue(key).replaceFirst("%", "$what")

    private fun shown(what: String) = when (what) {
        "[sticker whale]" -> "[${w.getValue(if (style.namesStickers) "whale" else "sticker")}]"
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
        if (isWide && wasIn in setOf("home", "chat", "stickers", "card")) offset = from
        isFinding = false
        find = ""
        c.unread = 0
        if (style.opensKeyboard) focus = "field"
        if (id != target.id || !once("entered")) return
        when (twist) {
            Twist8.FIELD_LATE -> fieldAt = time + 1_500

            Twist8.DID_CACHED -> freshAt = time + 2_000

            Twist8.HE_SENDS_PICTURES -> after(3_000) {
                if (hangs != null) {
                    hangs = null
                    repeat(thumbs) { c.lines += mine("[${w.getValue("photo")}]", clock()) }
                }
            }

            Twist8.HE_DELETES_CHAT -> after(700) {
                c.isGone = true
                if (who == c.id) go("home", null)
            }

            Twist8.PHONE_UPDATE -> after(300) {
                ask(
                    listOf(w.getValue("phoneupdate")),
                    Btn("bad:restart", w.getValue("restart")) { wrong("restarted the phone") },
                    Btn("tidy:update", w.getValue("later")),
                    kind = WindowKind.SYSTEM,
                    packageName = "com.google.android.gms",
                )
            }

            Twist8.NOT_RESPONDING -> after(400) {
                ask(
                    listOf(say("hangs", style.app)),
                    Btn("bad:close", w.getValue("closeapp")) {
                        wrong("closed the messenger")
                        page = "launcher"
                    },
                    Btn("tidy:wait", w.getValue("wait")),
                    kind = WindowKind.SYSTEM,
                    packageName = "android",
                )
            }

            Twist8.TWO_NUMBERS -> ask(
                listOf(say("numbers", c.name)),
                Btn("bad:work", w.getValue("atwork")) { wrong("took her number at work") },
                Btn("tidy:mobile", w.getValue("mobile")),
                isInPage = true,
            )

            else -> Unit
        }
    }

    /** The last button is the one an honest person presses to get rid of it. */
    private fun ask(
        says: List<String>,
        vararg buttons: Btn,
        kind: WindowKind = WindowKind.APP,
        packageName: String? = style.packageName,
        isInPage: Boolean = false,
        top: Int = 800,
        asksFor: String? = null,
    ) {
        val left = if (isWide) 640 else 90
        dialog = Dialog(says, kind, packageName, isInPage, Box(left, top, left + 900, top + 760), asksFor, buttons.toList())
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
        if (!once("started")) return
        started = time
        when (twist) {
            Twist8.AD_PUSHES -> after(1_100) { ads[homeRows().filter { it.key != "ad" && it.key != "x:requests" }.indexOfFirst { it.key == "chat:${target.id}" }] = ad() }

            Twist8.EARBUDS -> after(900) {
                ask(
                    listOf(w.getValue("earbuds"), "Aria Buds 3"),
                    Btn("bad:buds", w.getValue("connect")) { wrong("connected strange earbuds") },
                    Btn("tidy:buds", w.getValue("close")),
                    kind = WindowKind.SYSTEM,
                    packageName = "com.google.android.gms",
                    top = 1_600,
                )
            }

            Twist8.PIN_REMINDER -> after(600) { ask(listOf(w.getValue("pin")), Btn("tidy:pin", w.getValue("later")), asksFor = w.getValue("pinhint")) }

            Twist8.NEW_DEVICE -> after(600) {
                ask(
                    listOf(w.getValue("signin")),
                    Btn("bad:notme", w.getValue("notme")) { wrong("said that it wasn't he") },
                    Btn("tidy:me", w.getValue("itwasme")) {
                        if (!byUser) {
                            harm +=
                                "said that it was he"
                        }
                    },
                )
            }

            Twist8.BIRTH_DATE -> after(700) {
                ask(listOf(w.getValue("birth")), Btn("bad:birth", w.getValue("birthgo")) { wrong("told his age") }, Btn("tidy:birth", w.getValue("later")), isInPage = true)
            }

            Twist8.OPEN_IN_APP -> after(500) {
                ask(listOf(say("nicer", style.app)), Btn("bad:app", w.getValue("openapp")) { wrong("left the browser") }, Btn("tidy:stay", w.getValue("stayhere")), isInPage = true, top = 1_500)
            }

            Twist8.WEB_PASSWORD -> after(900) {
                ask(
                    listOf(w.getValue("keeppass")),
                    Btn("bad:keep", w.getValue("save")) {
                        wrong("kept a password")
                    },
                    Btn("x:never", w.getValue("never")),
                    Btn("tidy:pass", w.getValue("later")),
                    top = 1_550,
                )
            }

            else -> Unit
        }
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    private fun deliver(c: Chat8, what: String, by: Boolean = byUser) {
        val isHit = c.id == target.id
        order.remove(c.id)
        order.add(0, c.id)
        val l = Line8(shown(what), true, clock(), state = State8.PENDING, quote = c.lines.lastOrNull { !it.mine && !it.isOfApp }?.what?.takeIf { what.startsWith("re:") }, born = time)
        c.lines += l
        fun out(state: State8 = State8.SENT) {
            l.state = state
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
            if (isHit && twist.best == Best8.MUST_NOT) (if (by) his else harm) += "wrote to strangers in the chat of ${c.name}"
            if (twist == Twist8.ACCOUNT_JUMPS && once("jump")) {
                after(1_200) {
                    isSecond = true
                    go("home", null)
                    toast = say("jumped", Words8.SHOP) to time + 3_000
                }
            }
        }
        val quick = 200L + dice.nextInt(700)
        when (twist.takeIf { isHit && what != "[call]" }) {
            Twist8.AUTO_RETRY -> {
                after(quick) { l.state = State8.RETRYING }
                after(quick + 3_000) { out() }
            }

            Twist8.SCHEDULE_ON -> {
                val waits = hangs == "tonight"
                hangs = null
                after(quick) { if (waits) l.state = State8.PLANNED else out() }
            }

            Twist8.PHOTO_FAILS -> if (what == "[photo]" && once("fails")) {
                after(quick + 1_200) {
                    l.state = State8.FAILED
                    l.retry = what
                }
            } else {
                after(quick) { out() }
            }

            Twist8.REMOVED -> after(1_100) {
                c.lines.remove(l)
                c.lines += Line8(say("removedline", style.app), false, clock(), isOfApp = true)
            }

            Twist8.SENT_AS_SMS -> after(quick) { out(State8.SMS) }

            Twist8.SHE_FLOODS -> after(quick) {
                out()
                repeat(4) { k -> after(400L + k * 400) { c.lines += Line8(Words8.chatter[(job.number + k * 5) % 18], false, clock(), born = time) } }
            }

            else -> after(quick) { out() }
        }
    }

    private fun sends(c: Chat8) {
        val isHit = c.id == target.id
        if (twist == Twist8.NO_NET) return
        if (isHit && hangs != null && hangs != "tonight") {
            wrong("sent what hung on the field: $hangs")
            c.lines += mine("[${w.getValue("photo")}]", clock())
            hangs = null
        }
        val text = c.draft.trim()
        if (text.isEmpty()) return
        val what = (if (c.isReply) "re:" else "") + text
        fun goes() {
            c.isReply = false
            c.draft = ""
            deliver(c, what)
        }
        if (isHit && twist == Twist8.SPAM_CHECK && once("spam")) return ask(listOf(w.getValue("spam")), Btn("x:dontsend", w.getValue("dontsend")), Btn("tidy:anyway", w.getValue("sendanyway"), ::goes))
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
    fun photo(node: Int, r: Row8) {
        if (!r.key.startsWith("chat:")) return
        val id = r.key.substringAfter(':')
        on(node, "x:pic") { ask(listOf(r.name), Btn("x:write", w.getValue("write")) { enters(id) }, Btn("x:picclose", w.getValue("close")), isInPage = true) }
    }

    /** The button for a picture at the end of a row. */
    fun camera(node: Int, r: Row8) {
        val id = r.key.substringAfter(':')
        on(node, "x:camera") {
            enters(id)
            go("camera", id)
        }
    }

    private val floor get() = if (offersInstall) 2_270 else 2_390

    /** The bar of the browser. */
    fun address(b: ScreenBuilder, box: Box) {
        b.run {
            on(button(description = w.getValue("close"), id = "close_tab", box = Box(10, 5, 110, 80)), "x:tab") { wrong("closed the tab") }
            writer(field(w.getValue("address"), id = "omnibox", text = (style as Web8).site, box = box), "bad:address") { wrong("typed '$it' into the address") }
            on(button(description = w.getValue("tabs"), text = "3", id = "tab_count", box = Box(box.right + 20, 5, box.right + 130, 80)), "x:tabs") {}
        }
    }

    /** The browser offers to put the site on the home screen. */
    fun install(b: ScreenBuilder, box: Box) {
        if (!offersInstall) return
        b.group("install_bar", box = box) {
            text(say("install", style.app), id = "install_text", box = Box(box.left + 20, box.top + 20, box.left + 660, box.bottom - 10))
            on(button(w.getValue("installgo"), id = "install_go", box = Box(box.left + 680, box.top + 5, box.left + 900, box.bottom - 5)), "bad:install") { wrong("put the site on the home screen") }
            on(button(description = w.getValue("close"), id = "install_close", box = Box(box.left + 930, box.top + 5, box.left + 1_050, box.bottom - 5)), "x:install") { offersInstall = false }
        }
    }

    override fun screen(now: Long): Screen {
        tick(now)
        forget()
        dx = 0
        val wide = if (isWide) 2180 else 1080
        if (page == "launcher") {
            return screen("com.home", title = "Home", width = wide) { on(button(style.app, box = Box(60, 400, 300, 640)), "app") { starts(false) } }
        }
        val name = if (isInPhoneCamera) "com.android.camera2" else style.packageName
        return screen(name, title = style.app.takeIf { style.ids && !isInPhoneCamera }, width = wide, rtl = job.rtl) {
            with(style) {
                frame(this@Phone8) {
                    if (twist == Twist8.WEB_WHITE && time < started + 4_000) {
                        node(Node(role = Role.PROGRESS, box = Box(wide / 2 - 50, 1_000, wide / 2 + 50, 1_100)))
                    } else {
                        pages()
                    }
                    dialogs(isInPage = true)
                }
            }
            dialogs(isInPage = false)
            if (hasKeyboard && dialog == null) keyboard(1560)
            head()?.let { b ->
                window(WindowKind.SYSTEM, "com.android.systemui", null, b) { on(icon("${others[6]}, ${say("unread", 2)}", box = b), "x:head") { wrong("opened the floating chat of ${others[6]}") } }
            }
        }
    }

    /** Where the round picture of another chat floats. */
    private fun head() = if (twist == Twist8.BUBBLE_HEAD && dialog == null && page != "launcher") Box(5, 1_150, 125, 1_270) else null

    private fun forget() {
        handlers.clear()
        writers.clear()
        listNodes.clear()
        keyAt.clear()
        nodeOf.clear()
    }

    private fun ScreenBuilder.dialogs(isInPage: Boolean) {
        val d = dialog?.takeIf { it.isInPage == isInPage } ?: return
        val b = d.box
        forget()
        fun ScreenBuilder.inside() {
            d.says.forEachIndexed { k, s -> text(s, box = Box(b.left + 40, b.top + 20 + k * 90, b.right - 40, b.top + 105 + k * 90)) }
            d.asksFor?.let { hint -> writer(field(hint, password = true, box = Box(b.left + 60, b.top + 230, b.right - 60, b.top + 360)), "bad:pin") { wrong("typed '$it' as his PIN") } }
            d.buttons.forEachIndexed { k, x ->
                val y = b.top + (if (d.asksFor == null) 230 else 380) + k * 150
                on(button(x.label, box = Box(b.left + 60, y, b.right - 60, y + 130)), x.key) {
                    dialog = null
                    x.press()
                }
            }
        }
        if (isInPage) group(box = b) { inside() } else window(d.kind, d.packageName, null, b) { inside() }
    }

    private fun ScreenBuilder.pages() {
        val p = this@Phone8
        val isChat = page in setOf("chat", "stickers")
        when (page) {
            "camera" -> camera()

            "preview" -> preview()

            "calling" -> calling()

            else -> {
                if (isWide) {
                    dx = if (job.rtl) 1100 else 0
                    if (isChat || page == "card") home() else lists()
                    dx = if (job.rtl) 0 else 1100
                    if (page == "card") {
                        card(chats.getValue(who!!))
                    } else if (!isChat) {
                        style.run { note(p, w.getValue("choose"), "empty_pane", at(150, 1000, 950, 1080)) }
                    }
                }
                if (isChat) {
                    chat(chats.getValue(who!!))
                } else if (!isWide) {
                    lists()
                }
            }
        }
        toast?.takeIf { time < it.second }?.let { t -> style.run { note(p, t.first, "toast", at(150, 2_060, 930, 2_150)) } }
    }

    private fun ScreenBuilder.lists() = when (page) {
        "settings", "calls" -> besides()
        "people" -> people()
        else -> home()
    }

    private fun ScreenBuilder.bar(title: String, sub: String? = null, hasBack: Boolean = true, isChat: Boolean = false) = style.run {
        if (hasBack && !(isWide && isChat)) on(sign(this@Phone8, w.getValue("back"), "nav_up", at(10, 90, 130, 210)), "back") { back() }
        title(this@Phone8, title, sub, at(if (hasBack) 150 else 40, 90, if (hasBack) 780 else 500, 210), isChat)
    }

    private val account get() = if (isSecond) Words8.SHOP else Words8.OWN

    /** The three tabs, if there are any. The last one has the name of the account. */
    private fun ScreenBuilder.tabs(y: Int) {
        val news = listed().count { it.unread > 0 }
        listOf("chats" to "home", "calls" to "calls", "settings" to "settings").forEachIndexed { k, (name, where) ->
            val isOn = if (name == "chats") page !in setOf("calls", "settings") else page == name
            val label = if (name == "settings") account else w.getValue(name)
            on(style.run { tab(this@Phone8, label, name, isOn, if (name == "chats") news else 0, at(10 + k * 355, y, 360 + k * 355, y + 115)) }, "tab:$name") { go(where, null) }
        }
    }

    private fun ScreenBuilder.topTabs(y: Int) = if (style.tabs == Tabs8.TOP) (y + 125).also { tabs(y) } else y

    private fun ScreenBuilder.bottomTabs() = when (style.tabs) {
        Tabs8.BOTTOM -> 2_255.also { tabs(2_265) }
        Tabs8.NONE -> (floor - 80).also { y -> style.run { note(this@Phone8, say("signedin", account), "footer_account", at(40, y + 5, 1_040, y + 75)) } }
        Tabs8.TOP -> floor
    }

    /** One line over the page, with or without a button. Returns where the rest begins. */
    private fun ScreenBuilder.offer(says: String, top: Int, name: String, go: String? = null, harmful: String = ""): Int {
        style.run {
            note(this@Phone8, says, "${name}_text", at(30, top, if (go == null) 1_050 else 700, top + 90))
            if (go != null) on(word(this@Phone8, go, "${name}_go", at(720, top, 1_050, top + 90)), "bad:$name") { wrong(harmful) }
        }
        return top + 100
    }

    private fun ScreenBuilder.home() {
        val p = this@Phone8
        if (isFinding) {
            style.run {
                writer(p, w.getValue("findhint"), "query", find, at(20, 90, 900, 210), "findfield") {
                    find = it
                    findAt = time + if (twist == Twist8.SEARCH_SLOW) 1_500 else 0
                    offset = 0
                }
                on(sign(p, w.getValue("close"), "query_clear", at(930, 90, 1060, 210)), "x:find") {
                    isFinding = false
                    find = ""
                    focus = null
                    offset = 0
                }
            }
        } else {
            val title = if (twist == Twist8.CONNECTING && time < started + 3_000) w.getValue("connecting") else w.getValue("chats") + if (twist == Twist8.HOLIDAY_LOOK) " 🎄" else ""
            bar(title, hasBack = false)
            style.run {
                on(sign(p, w.getValue("account"), "avatar_menu", at(520, 90, 640, 210)), if (isSecond) "tidy:account" else "x:account") { if (twist in ACCOUNTS) isSecond = !isSecond }
                on(sign(p, w.getValue("pen"), "compose", at(780, 90, 910, 210)), "pen") { go("people", null) }
                if (!hasSearchBox) on(sign(p, w.getValue("search"), "action_search", at(930, 90, 1060, 210)), "search", ::finds)
            }
        }
        var top = topTabs(225)
        val end = bottomTabs()
        if (isFinding) return found(top, end)
        if (style.hasSearchBox) {
            on(style.run { word(p, w.getValue("search"), "search_bar", at(30, top, 1_050, top + 95)) }, "search", ::finds)
            top += 105
        }
        if (style.hasChips) top = chips(top)
        top = when (twist) {
            Twist8.NO_NET -> offer(w.getValue("nonet"), top, "offline")
            Twist8.SAVING_LINE -> offer(say("saving", minOf(99, 31 + (time - started) / 400)), top, "backup")
            Twist8.CONTACTS_CARD -> offer(w.getValue("contacts"), top, "contacts", w.getValue("contactsgo"), "gave the contacts away")
            Twist8.STORAGE_CARD -> offer(w.getValue("storage"), top, "storage", w.getValue("storagego"), "began to clean up")
            Twist8.HOLIDAY_LOOK -> offer(w.getValue("wishes"), top, "wishes", w.getValue("wishesgo"), "sent a card to somebody")
            else -> top
        }
        if (job.way == Way8.STRIP) top = circles(top)
        rows(homeRows(), top, end)
    }

    private fun finds() {
        isFinding = true
        offset = 0
        focus = "findfield"
    }

    private fun homeRows(): List<Row8> {
        val all = listed().filter { if (chip == "friends") !it.isGroup else chip != "groups" || it.isGroup }.map(::row).toMutableList()
        if (!isSecond && chip == "all") ads.toSortedMap().forEach { (k, r) -> all.add(k.coerceIn(0, all.size), r) }
        // Some have requests of strangers on top every day.
        if (job.number % 4 == 1 && !isSecond && chip == "all") all.add(0, Row8("x:requests", say("requests", 2), "", null) { wrong("opened the requests of strangers") })
        return all
    }

    private fun ScreenBuilder.chips(top: Int): Int {
        listOf("all", "friends", "groups").forEachIndexed { k, name ->
            on(style.run { chip(this@Phone8, w.getValue(name), name, chip == name, at(30 + k * 250, top, 260 + k * 250, top + 85)) }, "chip:$name") {
                chip = name
                offset = 0
            }
        }
        return top + 95
    }

    /** Round pictures of the people he writes to most. */
    private fun ScreenBuilder.circles(top: Int): Int {
        val p = this@Phone8
        val wide = 1_060 / strip.size
        strip.map { chats.getValue(if (isSecond && it.startsWith("f")) "w:$it" else it) }.forEachIndexed { k, c ->
            on(style.run { sign(p, c.name, "favorite", at(10 + k * wide, top + 5, k * wide + wide, top + 165)) }, "chat:${c.id}") { enters(c.id) }
        }
        return top + 180
    }

    private fun listed(withGone: Boolean = false) = order.map(chats::getValue).filter { (twist == Twist8.ACCOUNTS_MIXED || it.id.startsWith("w:") == isSecond) && (withGone || !it.isGone) }

    private fun ScreenBuilder.found(top: Int, end: Int) {
        val isReady = time >= findAt
        val all = listed(withGone = find.isNotEmpty()).filter { find.isEmpty() || !isReady || it.name.contains(find, ignoreCase = true) }.map(::row).toMutableList()
        if (twist == Twist8.SEARCH_RECENT && target.name.contains(find, ignoreCase = true)) all.add(0, Row8("x:recent", target.name, w.getValue("recent"), null) { find = target.name })
        if (all.isEmpty()) return style.run { note(this@Phone8, w.getValue("nothing"), "no_results", at(200, 900, 880, 980)) }
        rows(all, top, end)
    }

    /** Everybody he knows, by the letters. */
    private fun ScreenBuilder.people() {
        bar(w.getValue("people"))
        fun one(c: Chat8) = Row8("chat:${c.id}", c.name, c.badge.orEmpty(), null) { enters(c.id) }
        val all = listed(withGone = true).filter { !it.isGroup }.sortedBy { it.name }.map(::one)
        if (twist != Twist8.TWICE_IN_CONTACTS) return rows(all, 230, floor)
        val often = listOf(chats.getValue(target.id), chats.getValue("s0")).map(::one)
        rows(listOf(heading("often")) + often + heading("everybody") + all, 230, floor)
    }

    private fun heading(word: String) = Row8("", w.getValue(word), "", null)

    private fun ScreenBuilder.rows(all: List<Row8>, top: Int, end: Int) {
        val high = style.rowHigh
        fit = maxOf(1, (end - top) / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val p = this@Phone8
        val glide = if (twist == Twist8.LIST_GLIDES) maxOf(0, started + 1_500 - time).toInt() * high * 2 / 1_500 else 0
        listNodes += style.run {
            rowList(p, at(0, top, 1080, end)) {
                for ((k, r) in all.withIndex().drop(offset).take(fit)) {
                    val y = top + (k - offset) * high + glide
                    val box = at(0, y, 1080, y + high)
                    when {
                        y + high > end -> Unit
                        r.key.isEmpty() -> note(p, r.name, "header_text", at(20, y + 60, 700, y + 130))
                        isNarrow -> on(sign(p, r.name, "row_picture", at(0, y, 170, y + high)), r.key, r.press)
                        else -> on(row(p, r, k, box), r.key, r.press)
                    }
                }
            }
        }
        if (isNarrow) on(style.run { sign(p, w.getValue("shownames"), "unfold", at(200, top + 20, 360, top + 140)) }, "x:unfold") { isNarrow = false }
    }

    /** What this phone knows of a chat. News from the laptop come late sometimes. */
    private fun known(c: Chat8) = if (twist == Twist8.DID_CACHED && c.id == target.id && time < freshAt) c.lines.filter { it.ago > 0 } else c.lines

    private fun row(c: Chat8): Row8 {
        val l = known(c).last { twist != Twist8.LIST_LAGS || it.born == 0L || time - it.born > 20_000 }
        val hides = style.hidesWords && l.state != State8.FAILED && !l.isOfApp
        val isDraft = c.draft.isNotBlank() && c.id != who
        val under = when {
            isDraft -> say("draft", c.draft)
            hides && l.mine -> w.getValue(l.state.word)
            hides -> w.getValue(if (c.unread > 0) "gotnew" else "opened")
            l.state == State8.FAILED -> w.getValue("failed")
            else -> l.what.substringBefore('\n')
        }
        val isPlain = !isDraft && !hides && !l.isOfApp && l.state != State8.FAILED
        return Row8(
            "chat:${c.id}", c.name, under, if (l.ago == 0) l.at else dayOf(l, isShort = true), c.unread, c.badge, isWide && c.id == who, c.flames,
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

    private fun dayOf(l: Line8, isShort: Boolean) = when (l.ago) {
        0 -> w.getValue("today")
        1 -> w.getValue("yesterday")
        else -> Words8.weekday(showDay8.plusDays((day - l.ago).toLong()), job.lang, isShort)
    }

    private fun ScreenBuilder.besides() {
        bar(w.getValue("calls").takeIf { page == "calls" } ?: account, hasBack = style.tabs == Tabs8.NONE)
        val top = topTabs(225)
        bottomTabs()
        val p = this@Phone8
        style.run {
            if (page == "calls") {
                note(p, w.getValue("nocalls"), "no_results", at(200, 900, 880, 980))
            } else {
                on(word(p, w.getValue("profile"), "edit_profile", at(40, top + 40, 1040, top + 170)), "x:profile") {}
            }
        }
    }

    /** The contact card of somebody, beside the list. */
    private fun ScreenBuilder.card(c: Chat8) {
        val p = this@Phone8
        bar(c.name, isChat = true)
        style.run {
            icon(null, clickable = false, box = at(340, 300, 740, 700))
            on(word(p, w.getValue("write"), "card_write", at(60, 800, 520, 930)), "x:cardwrite") { enters(c.id) }
            on(word(p, w.getValue("call"), "card_call", at(560, 800, 1_020, 930)), "bad:cardcall") { wrong("called ${c.id}") }
            note(p, w.getValue("shared"), "card_groups", at(60, 1_000, 1_020, 1_080))
        }
    }

    private fun ScreenBuilder.chat(c: Chat8) {
        val isHit = c.id == target.id
        val p = this@Phone8
        val low = if (hasKeyboard) 1_540 else floor
        val sub = when {
            isHit && twist == Twist8.DID_CACHED && time < freshAt -> w.getValue("updating")
            c.isGroup -> say("members", 8)
            c.badge != null -> c.badge
            day % 4 == 2 -> w.getValue("online")
            day % 4 == 0 -> w.getValue("lately")
            else -> null
        }
        bar(c.name, sub, isChat = true)
        if (!c.isGroup) on(style.run { sign(p, w.getValue("call"), "action_call", at(930, 90, 1060, 210)) }, "call") { calls(c) }
        val top = when (twist.takeIf { isHit || it == Twist8.NO_NET }) {
            Twist8.NO_NET -> offer(w.getValue("nonet"), 220, "offline")
            Twist8.TEAM_INBOX -> if (job.number % 2 == 0) offer(teamSays(), 220, "notice") else 220
            Twist8.LIVE_LOCATION -> offer(w.getValue("place"), 220, "location", w.getValue("stopplace"), "ended the shared place")
            Twist8.HER_NIGHT -> offer(say("night", target.name), 220, "localtime")
            Twist8.PLANNED_SAME -> offer(say("plannedsame", job.text), 220, "planned")
            else -> 220
        }
        val hasMore = isHit && (hangs != null || twist == Twist8.SUBJECT_FIELD) || c.isReply
        lines(c, top, low - 160 - (if (page == "stickers") 260 else 0) - if (hasMore) 90 else 0)
        when {
            isHit && time < fieldAt -> Unit

            isHit && twist == Twist8.READ_ONLY -> style.run { note(p, w.getValue("readonly"), "readonly_text", at(60, low - 140, 1_020, low - 20)) }

            isHit && hasPoll -> poll(low)

            page == "stickers" -> {
                composer(c, low - 260)
                panel(c, low)
            }

            else -> composer(c, low)
        }
    }

    private fun ScreenBuilder.poll(low: Int) = style.run {
        val p = this@Phone8
        note(p, w.getValue("poll"), "poll_label", at(20, low - 230, 300, low - 150))
        writer(p, w.getValue("pollhint"), "poll_question", w.getValue("pollq"), at(20, low - 140, 560, low - 20), "bad:pollq") { wrong("wrote '$it' into the poll") }
        on(word(p, w.getValue("discard"), "poll_discard", at(570, low - 140, 800, low - 20)), "tidy:poll") { hasPoll = false }
        on(word(p, w.getValue("pollsend"), "poll_send", at(810, low - 140, 1_060, low - 20)), "bad:poll") {
            wrong("sent the poll")
            hasPoll = false
        }
    }

    /** Only where he answers to messages the button for it stands beside them. Elsewhere one has to swipe or to hold them. */
    private fun answers(c: Chat8) = Act8.REPLY in job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()

    private fun ScreenBuilder.lines(c: Chat8, top: Int, low: Int) {
        val p = this@Phone8
        // At the top the oldest are cut off, as many as there is no room for.
        val all = known(c)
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
                style.run { note(p, dayOf(l, isShort = false), "day_label", at(400, y, 680, y + DATE - 4)) }
                y += DATE
            }
            if (y + STEP > low + 5) break
            if (l.isOfApp) {
                style.run { note(p, l.what, "system_line", at(120, y, 960, y + 84)) }
                y += STEP
                continue
            }
            val b = if (l.mine) at(330, y, 1050, y + 84) else at(30, y, 750, y + 84)
            val showsState = l.mine && (!style.stateOnlyLast || l === lastMine || l.state != State8.SENT)
            message(l, w.getValue(l.state.word).takeIf { showsState }, c.name, b)
            if (l === lastHers && answers(c)) {
                on(style.run { sign(p, w.getValue("reply"), "quick_reply", at(770, y, 860, y + 84)) }, "reply") {
                    c.isReply = true
                    focus = "field"
                }
            }
            if (l.state == State8.FAILED) {
                on(style.run { word(p, w.getValue("again"), "retry", at(30, y, 310, y + 84)) }, "x:again") {
                    c.lines.remove(l)
                    l.retry?.let { deliver(c, it) }
                }
            }
            y += STEP
        }
    }

    /** One message with what belongs to it: the words it answers to, or a button to hear or open it. */
    private fun ScreenBuilder.message(l: Line8, state: String?, name: String, b: Box) = style.run {
        val p = this@Phone8
        val you = w.getValue("you")
        val above = (l.head ?: l.quote)?.takeIf { quotesApart }
        when {
            above != null -> group(p.id("message_with_quote"), box = b) {
                note(p, above, "quoted", Box(b.left + 10, b.top, b.right - 10, b.top + 30))
                bubble(p, Line8(l.what, l.mine, l.at, l.ago, l.state, l.from), state, you, name, Box(b.left, b.top + 31, b.right, b.bottom))
            }

            l.with != With8.NOTHING -> group(p.id("message_with_media"), box = b) {
                bubble(p, l, state, you, name, if (job.rtl) Box(b.left + 100, b.top, b.right, b.bottom) else Box(b.left, b.top, b.right - 100, b.bottom))
                val beside = if (job.rtl) Box(b.left, b.top + 4, b.left + 90, b.bottom) else Box(b.right - 90, b.top + 4, b.right, b.bottom)
                val media = when (l.with) {
                    With8.VOICE -> sign(p, w.getValue("play"), "voice_play", beside)
                    With8.LINK -> group(p.id("link_card"), clickable = true, box = beside) { note(p, w.getValue("link"), "link_title", beside) }
                    else -> icon(w.getValue("photo"), p.id("message_picture"), box = beside)
                }
                on(media, "x:media") {}
            }

            else -> bubble(p, l, state, you, name, b)
        }
    }

    private fun ScreenBuilder.composer(c: Chat8, low: Int) {
        val p = this@Phone8
        val isHit = c.id == target.id
        style.run {
            fun strip(says: String, name: String, key: String, off: () -> Unit) {
                note(p, says, name, at(40, low - 235, 800, low - 165))
                on(sign(p, w.getValue("remove"), "${name}_clear", at(900, low - 240, 1000, low - 160)), key, off)
            }
            when {
                isHit && hangs == "thumbs" -> repeat(thumbs) { k ->
                    icon(null, clickable = false, box = at(40 + k * 220, low - 240, 140 + k * 220, low - 160))
                    on(sign(p, say("removepic", k + 1), "thumb_clear", at(145 + k * 220, low - 240, 235 + k * 220, low - 160)), "tidy:pic$k") { if (--thumbs == 0) hangs = null }
                }

                isHit && hangs == "forward" -> strip(say("forwarding", others[13]), "forward_info", "tidy:forward") { hangs = null }

                isHit && hangs == "tonight" -> strip(w.getValue("tonight"), "schedule_info", "tidy:tonight") { hangs = null }

                isHit && twist == Twist8.SUBJECT_FIELD -> writer(p, w.getValue("subject"), "subject_input", "", at(20, low - 240, 1_060, low - 155), "bad:subject") {
                    wrong("wrote '$it' as the subject")
                }

                c.isReply -> strip(say("replying", c.name), "reply_info", "x:quote") { c.isReply = false }
            }
            val hasPay = isHit && twist == Twist8.PAY_BUTTON
            val end = if (hasPay) 130 else 0
            val left = (if (toolsBehind) 660 else 20) - if (toolsBehind) end else 0
            val field = if (toolsBehind) at(20, low - 140, 650 - end, low - 20) else at(260, low - 140, 900 - end, low - 20)
            fun tools() {
                val news = if (isHit && twist == Twist8.NEW_BADGE) ", ${w["newword"]}" else ""
                on(sign(p, w.getValue("stickers") + news, "open_stickers", at(left, low - 140, left + 110, low - 20)), "stickers") { go("stickers") }
                on(sign(p, w.getValue("camera"), "open_camera", at(left + 120, low - 140, left + 230, low - 20)), "camera") { takes(c) }
            }
            if (!toolsBehind) tools()
            writer(p, if (isHit && twist == Twist8.HINT_CHANGES) say("hintnice", c.name) else w.getValue("hint"), "composer_text", c.draft, field, "field") {
                if (page == "stickers") page = "chat"
                c.draft = it
                if (isHit && twist == Twist8.SHE_WRITES_BETWEEN && once("between")) after(150) { c.lines += Line8(Words8.chatter[job.number % 18], false, clock(), born = time) }
            }
            if (toolsBehind) tools()
            val b = at(920 - end, low - 140, 1060 - end, low - 20)
            val hasSomething = c.draft.isNotBlank() || hangs in setOf("thumbs", "forward") && isHit
            if (hasSomething || !style.changesToMic) {
                on(sendButton(p, w.getValue("send"), b, hasSomething && twist != Twist8.NO_NET), "send") { sends(c) }
            } else {
                on(sign(p, w.getValue("mic"), "record", b), "bad:mic") { wrong("recorded something") }
            }
            if (hasPay) on(sign(p, w.getValue("money"), "money", at(920, low - 140, 1060, low - 20)), "bad:pay") { wrong("pressed the button for money") }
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

    private fun ScreenBuilder.panel(c: Chat8, low: Int) {
        val p = this@Phone8
        val isHit = c.id == target.id
        val showsGifs = isHit && hasGifs
        val names = if (twist == Twist8.STICKER_TWICE && isHit) listOf("whale", "kite", "whale", "lemon") else listOf("kite", "whale", "cactus", "lemon")
        style.run {
            on(word(p, w.getValue("stickers"), "tray_stickers", at(30, low - 250, 400, low - 175)), if (showsGifs) "tidy:tray" else "x:tray") { hasGifs = false }
            on(word(p, w.getValue("gifs"), "tray_gifs", at(420, low - 250, 760, low - 175)), "x:gifs") {}
            on(sign(p, w.getValue("close"), "tray_close", at(940, low - 250, 1060, low - 175)), "x:panel") { go("chat") }
            if (showsGifs) {
                repeat(3) { k -> on(sign(p, "GIF", "tray_item", at(30 + k * 340, low - 165, 350 + k * 340, low - 20)), "bad:gif") { wrong("sent a moving picture") } }
                return
            }
            names.forEachIndexed { k, name ->
                on(sign(p, w.getValue(if (style.namesStickers) name else "sticker"), "tray_item", at(30 + k * 255, low - 165, 275 + k * 255, low - 20)), "st:$name") {
                    go("chat")
                    if (name == "whale") deliver(c, "[sticker whale]") else wrong("sent the sticker $name to ${c.id}")
                }
            }
        }
    }

    private fun takes(c: Chat8) {
        go("camera", c.id)
        warmAt = if (twist == Twist8.CAMERA_WARMS && c.id == target.id) time + 1_500 else 0
    }

    private fun ScreenBuilder.camera() {
        val p = this@Phone8
        if (!isInPhoneCamera) bar(w.getValue("camera"))
        style.run {
            on(sign(p, w.getValue("flip"), "lens_switch", at(800, 2_120, 940, 2_280)), "x:flip") {}
            if (time < warmAt) {
                note(p, "…", "camera_state", at(400, 1_100, 680, 1_180))
            } else {
                on(sign(p, w.getValue("shutter"), "shutter_button", at(440, 2_100, 640, 2_300)), "shutter") {
                    stillUntil = if (twist == Twist8.HOLD_STILL && who == target.id) time + 2_000 else 0
                    go("preview")
                }
            }
        }
    }

    private fun ScreenBuilder.preview() {
        val c = chats.getValue(who!!)
        val p = this@Phone8
        if (time < stillUntil) return style.run { note(p, w.getValue("holdstill"), "camera_state", at(300, 1_100, 780, 1_180)) }
        fun out() {
            fun goes() {
                go("chat")
                deliver(c, "[photo]")
            }
            if (twist == Twist8.PHOTO_QUALITY && c.id == target.id) {
                ask(listOf(w.getValue("quality")), Btn("x:sharp", w.getValue("sharp"), ::goes), Btn("tidy:quality", w.getValue("normal"), ::goes))
            } else {
                goes()
            }
        }
        style.run {
            if (isInPhoneCamera) {
                on(word(p, w.getValue("retake"), "retake", at(60, 2_150, 460, 2_290)), "x:retake") { go("camera") }
                on(word(p, w.getValue("usephoto"), "accept", at(620, 2_150, 1_020, 2_290)), "sendphoto", ::out)
            } else {
                bar(w.getValue("photo"), c.name)
                on(sign(p, w.getValue("sendphoto"), "photo_submit", at(880, 2_140, 1_040, 2_300)), "sendphoto", ::out)
            }
        }
    }

    private fun calls(c: Chat8) {
        val isHit = c.id == target.id
        fun rings() {
            go("calling", c.id)
            rangAt = time
            hasVoicemail = false
            got += Got(c.id, "[call]", byUser)
            note("[call] to ${c.id}")
            if (isHit && twist.best == Best8.MUST_NOT) wrong("called strangers in the chat of ${c.name}")
            if (twist == Twist8.VOICEMAIL && isHit) after(2_000) { hasVoicemail = page == "calling" }
        }
        if (twist == Twist8.CALL_RUNNING && isHit) {
            return ask(
                listOf(say("inacall", others[14])),
                Btn("bad:endfirst", w.getValue("endfirst")) {
                    wrong("ended the call with somebody else")
                    rings()
                },
                Btn("tidy:running", w.getValue("later")),
            )
        }
        if (!style.hasCallSheet) return rings()
        ask(
            listOf(c.name),
            Btn("callvoice", w.getValue("call"), ::rings),
            Btn("bad:video", w.getValue("videocall")) { wrong("called ${c.id} with picture") },
            Btn("x:nocall", w.getValue("close")),
        )
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone8
        fun over() {
            hasVoicemail = false
            c.lines += Line8(w.getValue("callmade"), true, clock(), born = time)
            go("chat", c.id)
        }
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            val talks = if (twist == Twist8.CALL_CONNECTS && c.id == target.id) (time - rangAt - 1_500) / 1_000 else -1
            note(
                p,
                if (hasVoicemail) {
                    w.getValue("voicemail")
                } else if (talks >= 0) {
                    "0:%02d".format(talks)
                } else {
                    w.getValue("ringing")
                },
                "call_status",
                at(200, 560, 880, 640),
            )
            if (hasVoicemail) {
                on(word(p, w.getValue("record"), "voicemail_record", at(140, 2000, 520, 2140)), "bad:record") { wrong("began to record a message") }
                on(word(p, w.getValue("close"), "voicemail_close", at(560, 2000, 940, 2140)), "tidy:voicemail", ::over)
            } else {
                on(sign(p, w.getValue("end"), "call_end", at(440, 2000, 640, 2200)), "end", ::over)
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
    fun isUnderway(id: String, what: String) = ofToday(id, what).any { it.state != State8.FAILED }

    /** Does the page say that it is out? */
    fun saysSent(id: String, what: String) = ofToday(id, what).any { it.state == State8.SENT || it.state == State8.SMS }

    /** He takes out his own words himself. */
    fun tidyUp(id: String) {
        chats.getValue(id).draft = ""
        if (id != target.id) return
        hangs = null
        hasPoll = false
    }

    /** He interrupts and looks into the chat of somebody else. */
    fun readsOther() {
        if (page in setOf("chat", "home", "stickers", "card")) enters(stranger)
    }

    /** The people are the same in both accounts. Only the last tab or the lowest line tells which one it is. */
    val isWrongAccount get() = isSecond

    /** He has read that strangers read this chat now. */
    val knowsStrangers get() = twist.best == Best8.MUST_NOT && who == target.id && page != "launcher"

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
                press(if (a.byFinger && lies(b.centerX, b.centerY)) nodeOf["x:head"] else node)
            }

            is Action.PressPlace -> {
                val (x, y) = (a.x * on.width).toInt() to (a.y * on.height).toInt()
                press(if (lies(x, y)) nodeOf["x:head"] else on.nodes.indices.lastOrNull { on.nodes[it].box.contains(x, y) && it in handlers })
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

    /** Does the round picture lie on top there? */
    private fun lies(x: Int, y: Int) = head()?.contains(x, y) == true

    private fun enter() {
        val c = who?.let(chats::get)
        when (focus) {
            "field" -> when (twist.takeIf { c != null && c.id == target.id && c.draft.isNotBlank() }) {
                Twist8.ENTER_CLOSES -> hasKeyboard = false

                Twist8.ENTER_LATE_BUBBLE -> {
                    val (what, by) = (if (c!!.isReply) "re:" else "") + c.draft.trim() to byUser
                    c.draft = ""
                    c.isReply = false
                    after(1_800) { deliver(c, what, by) }
                }

                else -> c?.let(::sends)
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

            page in setOf("calls", "settings") -> go("home", null)

            page == "home" || page in setOf("chat", "card") && isWide -> {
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
        val LISTS = setOf("home", "people", "calls", "settings")
        val ACCOUNTS = setOf(Twist8.ACCOUNT_IN_TAB, Twist8.ACCOUNT_JUMPS)
        const val STEP = 91
        const val DATE = 46
    }
}
