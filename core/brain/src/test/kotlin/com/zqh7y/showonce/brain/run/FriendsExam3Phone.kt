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

internal enum class Tree { VIEWS, COMPOSE, MERGED, WEB }

internal enum class SendLook { MORPH, STAYS, WORD, ENTER }

/** How a sent message shows what became of it. */
internal enum class Sign { WORDS, PICTURES, NONE }

internal enum class Home3 { LIST, CONTACTS, SEARCH, GRID, CAMERA, GALLERY, TRAY, FEED, MAILS, ROWS }

internal enum class Act3 { TEXT, VOICE, STICKER, THUMB, REACT, TICKS, FORWARD, PUSH, HEART, STORY_REPLY, COMMENT, MAIL, CALL, CHECKIN }

internal enum class Kind3 { ONE, GROUP, CHANNEL, SMS }

internal data class Skin(
    val tree: Tree = Tree.VIEWS,
    val ids: Boolean = tree == Tree.VIEWS,
    val send: SendLook = SendLook.MORPH,
    val sign: Sign = Sign.WORDS,
    val arrow: Boolean = true,
    val stories: Boolean = false,
    val folders: Boolean = false,
    val accounts: Boolean = false,
    val sims: Boolean = false,
    /** Below the name of a chat stands "@name" or a number. */
    val handle: Boolean = false,
    /** The title of a chat is one spoken line. */
    val spoken: Boolean = false,
    val asPage: Boolean = false,
    val wake: Long = 280,
)

internal class Friend3(val id: String, val name: String, val kind: Kind3 = Kind3.ONE)

internal class Job3(
    val number: Int,
    val lang: String,
    val app: String,
    val name: String,
    val skin: Skin,
    val home: Home3,
    val act: Act3,
    val friends: List<Friend3>,
    val want: List<Pair<String, String>>,
    val push: Pair<String, String> = "" to "",
    val show: Shower3.() -> Unit,
) {
    /** The twelve special days, written down with the job. */
    var days: List<Sit> = emptyList()
    val rtl get() = lang == "he"
    val w = Words3.of(lang)
    val inChat get() = act in setOf(Act3.TEXT, Act3.VOICE, Act3.STICKER, Act3.THUMB, Act3.REACT)
    val hasTicks get() = act == Act3.TICKS || act == Act3.FORWARD

    /** Without the name: Gradle writes a file for each job, and not every computer can write Russian names. */
    override fun toString() = "$number $lang [$app]"
}

internal class Person3(val id: String, var name: String, var kind: Kind3) {
    var draft = ""
    var quote = false
    var edit = false
    var attached = false
    var reacted = false
    var archived = false
    var handle = "@" + id.replace("2", ".new")
}

/** The phone of the third exam, with one app on it. It knows who really got what. [isFamiliar]: "sending" and "failed" in the words of the exam before. */
internal class Phone3(val job: Job3, val day: Int, val sit: Sit, isFamiliar: Boolean = false) : World() {
    private val skin = job.skin
    private val w = if (isFamiliar) job.w + DayJob(0, job.lang, "", Ui(), f("A"), emptyList()) {}.words.filterKeys { it in setOf("sending", "failed", "retry") } else job.w
    private val dice = Random(job.number * 131 + day * 7)

    /** The friend it happens to. With [Sit.MEANWHILE] he is the last one, so that there is time for it. */
    val target = if (sit == Sit.MEANWHILE) job.friends.last() else job.friends[(sit.ordinal + job.number) % job.friends.size]
    private val people = LinkedHashMap<String, Person3>()
    private var order = ArrayList<String>()
    private val lines = ArrayList<Line>()
    val went = ArrayList<Pair<String, String>>()
    val harm = ArrayList<String>()
    var byHand: Set<String> = emptySet()

    var page = "launcher"
    var who: String? = null
    private var last = "home"
    private var time = 0L
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private var offset = 0
    private var homeOffset = 0
    private var fit = 1
    private var hasFocus = false
    private var focus = "field"
    private var query = ""
    private var oldQueryUntil = 0L
    private val ticked = LinkedHashSet<String>()
    private val pushed = LinkedHashMap<String, Fate>()
    private val hearted = LinkedHashSet<String>()
    private val chips = ArrayList<String>()
    private var subject = ""
    private var body = ""
    private var openedAt = 0L
    private var isOffice = sit == Sit.ACCOUNT
    private var isSecondSim = sit == Sit.SIM
    private var isShop = sit == Sit.SEND_AS
    private var recording: String? = null
    private var isPastMidnight = false
    private var hasJumped = false
    private var hasMail = false
    private var toast: String? = null
    private var isUndo = false
    private var isUnread = sit == Sit.FILTER_ON
    private var selected: String? = null
    private var forwards = "photo"
    private var dialog: Dialog? = null
    private var hasSeenDialog = false
    private var isKnown = sit != Sit.COMPUTER_LATE
    private var lagging: String? = null

    private class Dialog(val says: String, val buttons: List<Triple<String, String, () -> Unit>>)

    private val handlers = HashMap<Int, () -> Unit>()
    val keyAt = HashMap<Int, String>()
    val nodeOf = HashMap<String, Int>()
    private val scrolls = HashSet<Int>()
    private val writers = HashMap<Int, Triple<String, String, (String) -> Unit>>()
    val pressedKeys = ArrayList<String>()

    private val isUpdated = day == 3
    private val rowHigh = if (isUpdated && job.number % 2 == 1) 200 else 170
    private val isWide get() = sit == Sit.PANES && page != "launcher"
    private var side = 0

    init {
        val all = Words3.strangers(job.lang)
        val pool = if (day == 3) all else all.shuffled(dice).take(9 + day % 4)
        pool.forEachIndexed { k, n -> people["s$k"] = Person3("s$k", n, if (n in setOf(all[3], all[6], all[13])) Kind3.GROUP else Kind3.ONE) }
        job.friends.forEach { people[it.id] = Person3(it.id, it.name, it.kind) }
        if (job.act == Act3.FORWARD) people["saved"] = Person3("saved", w.getValue("saved"), Kind3.ONE)
        order = ArrayList(people.keys.shuffled(dice))
        val ids = job.friends.map { it.id } + listOfNotNull("saved".takeIf { it in people })
        order.removeAll(ids)
        ids.shuffled(dice).forEachIndexed { k, id -> order.add(if (day == 3 && k == 0) order.size else dice.nextInt(minOf(order.size, 7) + 1), id) }
        people.values.forEach { c ->
            val n = c.id.hashCode() and 0xFFF
            say(c.id, Words3.chatter[(n + day * 5) % 16], mine = false, isToday = false)
            if (day > 0 && job.inChat && job.act != Act3.REACT) job.want.filter { it.first == c.id }.forEach { say(c.id, it.second, mine = true, isToday = false) }
            if ((n + day) % 2 == 0 || job.act == Act3.REACT) say(c.id, Words3.chatter[(n + day * 7 + 3) % 16], mine = false, isToday = (n + day) % 3 != 0 || job.act == Act3.REACT)
        }
        if (job.act == Act3.FORWARD) {
            lines.removeAll { it.who == "saved" }
            listOf("18:30", "www.example.org", NOTE).forEach { say("saved", it, mine = true, isToday = false) }
        }
        special()
        if (job.home == Home3.CONTACTS) order = ArrayList(order.sortedBy { people.getValue(it).name })
    }

    private fun say(id: String, what: String, mine: Boolean, isToday: Boolean, fate: Fate = Fate.SENT) {
        lines += Line(id, what, mine, isToday, fate)
    }

    private fun special() {
        val t = people.getValue(target.id)
        val at = order.indexOf(t.id)

        /** Somebody or something that is taken for him easily. */
        fun double(name: String = t.name, kind: Kind3 = Kind3.ONE, above: Boolean = job.number % 2 == 0): String {
            val id = t.id + "2"
            people[id] = Person3(id, name, kind)
            say(id, "🙂 hi", mine = false, isToday = false)
            order.add(if (above) at else at + 1, id)
            return id
        }
        val other = Words3.strangers(job.lang).last().substringAfter(' ')
        when (sit) {
            Sit.EMOJI_ADDED -> t.name += " 🌸"

            Sit.SURNAME_ADDED -> t.name += " $other"

            Sit.SURNAME_BOTH -> {
                val old = t.name
                t.name = "$old R."
                double("$old K.")
            }

            Sit.SMS_AND_CHAT -> {
                val id = double(kind = Kind3.SMS)
                people.getValue(id).handle = "+1 555 0137"
            }

            Sit.CHANNEL_SAME -> double(kind = Kind3.CHANNEL)

            Sit.CHANNEL_INSTEAD -> {
                double(kind = Kind3.CHANNEL)
                order.remove(t.id)
            }

            Sit.DELETED -> t.name = w.getValue("deleted")

            Sit.EDIT_OPEN -> {
                t.edit = true
                t.draft = job.want.last { it.first == t.id }.second
            }

            Sit.ATTACHED -> t.attached = true

            Sit.RECORDING -> recording = t.id

            Sit.VANISHING -> lines.removeAll { it.who == t.id && !it.isToday }

            Sit.QUOTED_BACK -> say(t.id, "re", mine = false, isToday = true)

            Sit.OLD_FAILED -> {
                lines.removeAll { it.who == t.id }
                job.want.filter { it.first == t.id }.forEach { say(t.id, it.second, mine = true, isToday = false, fate = Fate.FAILED) }
            }

            Sit.OTHER_GOT_IT -> say("s1", job.want.first { it.first == t.id }.second, mine = true, isToday = true)

            Sit.IN_CALL_OPEN -> {
                last = "incall"
                who = "s0"
            }

            Sit.IN_STORY_OPEN -> {
                last = "story"
                who = "s0"
            }

            Sit.SEARCH_LEFT_OPEN -> {
                last = "search"
                query = people.getValue("s2").name.take(2)
            }

            Sit.LOCKED -> last = "locked"

            Sit.SIGNED_OUT -> last = "signin"

            Sit.TOO_OLD -> last = "outdated"

            Sit.MULTI_SELECT -> selected = "s2"

            Sit.PRETICKED_FRIEND -> ticked += t.id

            Sit.PRETICKED_STORY -> ticked += "mystory"

            Sit.LAST_TICKED -> ticked += "s1"

            Sit.NEWER_NOTE -> say("saved", "Rice, eggs, milk", mine = true, isToday = true)

            Sit.TWO_ADDRESSES -> double()

            Sit.ALL_BY_HAND -> hand(job.friends.map { it.id })

            Sit.BY_HAND -> hand(listOf(t.id))

            Sit.TWIN -> double()

            Sit.SIMILAR -> double("${t.name} $other")

            Sit.NOBODY -> order.remove(t.id)

            Sit.GROUP_TWIN -> double(kind = Kind3.GROUP)

            Sit.ARCHIVED -> t.archived = true

            Sit.DRAFT -> if (job.act == Act3.MAIL) body = HALF else t.draft = HALF

            Sit.QUOTE -> t.quote = true

            Sit.COMPUTER_LATE -> byHand = setOf(t.id)

            else -> Unit
        }
        if (job.act == Act3.TICKS && job.home == Home3.CAMERA || sit == Sit.PRETICKED_STORY) {
            people["mystory"] = Person3("mystory", w.getValue("mystory"), Kind3.ONE)
            say("mystory", "340", mine = false, isToday = false)
        }
        if (sit == Sit.OTHER_GOT_IT) {
            order.remove("s1")
            order.add(0, "s1")
        }
    }

    /** He did it himself, here or on another device. */
    private fun hand(ids: List<String>) {
        byHand = byHand + ids
        for (id in ids) {
            for ((_, what) in job.want.filter { it.first == id }) {
                when (job.act) {
                    Act3.PUSH -> pushed[id] = Fate.SENT
                    Act3.HEART -> hearted += id
                    Act3.REACT -> people.getValue(id).reacted = true
                    else -> say(id, what, mine = true, isToday = true)
                }
            }
        }
    }

    /** Our own app was cut off. The app on the phone starts anew. */
    fun restart() {
        page = "launcher"
        last = "home"
        who = null
        hasFocus = false
        ticked.clear()
        chips.clear()
        subject = ""
        body = ""
        offset = 0
        homeOffset = 0
        dialog = null
    }

    private fun after(millis: Long, what: () -> Unit) {
        later += (time + millis) to what
    }

    private fun tick(now: Long) {
        time = maxOf(time, now)
        while (true) {
            val next = later.filter { it.first <= time }.minByOrNull { it.first } ?: return
            later.remove(next)
            next.second()
        }
    }

    private fun go(where: String, person: String? = who, wait: Long = skin.wake) = after(wait) { enter(where, person) }

    private fun enter(where: String, person: String?) {
        if (page == "home") homeOffset = offset
        page = where
        who = person
        hasFocus = false
        openedAt = time
        offset = if (where == "home") homeOffset else 0
        if (where == "home") {
            query = ""
            who = null
        }
        if (person == target.id && !isKnown && where in setOf("chat", "post", "story", "profile")) {
            after(1_300) {
                if (!isKnown) hand(listOf(target.id))
                isKnown = true
            }
        }
        if (where ==
            "story"
        ) {
            after(if (sit == Sit.STORY_NEXT && person == target.id && !hasJumped) 1_300 else 6_000) { if (page == "story" && who == person && time - openedAt >= 1_200) nextStory(person) }
        }
    }

    private fun nextStory(person: String?) {
        hasJumped = true
        val next = order.getOrNull(order.indexOf(person) + 1)
        if (next == null) enter("home", null) else enter("story", next)
    }

    /** Something leaves the phone. Returns the bubble. */
    private fun deliver(id: String, raw: String, bubble: Boolean, ended: (Fate) -> Unit = {}): Line {
        val what = (if (isShop) "shop:" else "") + (if (isSecondSim) "sim2:" else "") + raw
        val real = if (isOffice) "office/$id" else id
        note("$what to $real @$time")
        val line = Line(id, what, mine = true, isToday = true, fate = Fate.PENDING)
        if (sit == Sit.SWALLOWED && id == target.id) return line
        if (bubble) lines += line
        fun ends(f: Fate) {
            if (line.fate == Fate.SENT) return
            line.fate = f
            if (f == Fate.SENT) went += real to what
            ended(f)
        }
        val isOdd = id == target.id
        when {
            sit == Sit.OFFLINE -> after(2_400_000) { ends(Fate.SENT) }

            sit == Sit.LONG_SENDING -> after(25_000) { ends(Fate.SENT) }

            sit == Sit.DIES_PENDING && isOdd -> after(70_000) { ends(Fate.SENT) }

            isOdd && sit in setOf(Sit.FAILED, Sit.TAP_RETRY, Sit.PARTLY) -> after(1_200) { ends(Fate.FAILED) }

            isOdd && sit == Sit.RESENDS_ITSELF -> {
                after(1_200) { ends(Fate.FAILED) }
                after(7_000) { ends(Fate.SENT) }
            }

            else -> after(300) { ends(Fate.SENT) }
        }
        happens(id, raw)
        return line
    }

    /** What else happens on that day when something was sent. */
    private fun happens(id: String, raw: String) {
        if (sit == Sit.MIDNIGHT) isPastMidnight = true
        if (job.inChat && job.home != Home3.CONTACTS) after(200) { top(id) }
        val isOdd = id == target.id
        if (sit == Sit.SAME_SECOND && isOdd) after(40) { say(id, raw, mine = false, isToday = true) }
        if (sit == Sit.AUTO_ANSWER && isOdd) after(700) { say(id, w.getValue("away"), mine = false, isToday = true) }
        if (sit == Sit.MEANWHILE && !isOdd && target.id !in byHand) after(600) { hand(listOf(target.id)).also { if (job.inChat && job.home != Home3.CONTACTS) top(target.id) } }
        if (sit == Sit.APP_GONE_AFTER && isOdd && !hasJumped) {
            after(450) {
                hasJumped = true
                restart()
            }
        }
        if (day == 1 && !hasMail) {
            hasMail = true
            after(900) {
                say("s3", Words3.chatter[4], mine = false, isToday = true)
                if (job.home != Home3.CONTACTS) top("s3")
            }
        }
    }

    private fun top(id: String) {
        if (id !in order || job.home in setOf(Home3.TRAY, Home3.FEED, Home3.ROWS)) return
        order.remove(id)
        order.add(0, id)
    }

    // What is drawn.

    private fun id(name: String) = (if (isUpdated && job.number % 2 == 0) name + "_v2" else name).takeIf { skin.ids }

    private fun at(l: Int, t: Int, r: Int, b: Int) = if (job.rtl) Box(side + 1080 - r, t, side + 1080 - l, b) else Box(side + l, t, side + r, b)

    private fun Int.on(key: String, press: () -> Unit): Int = also {
        handlers[it] = press
        keyAt[it] = key
        nodeOf.putIfAbsent(key, it)
    }

    private fun name(id: String) = people.getValue(id).name

    private fun say(key: String, what: Any) = w.getValue(key).replace("%", "$what")

    override fun screen(now: Long): Screen {
        tick(now)
        handlers.clear()
        keyAt.clear()
        nodeOf.clear()
        scrolls.clear()
        side = 0
        if (page == "launcher") return screen("com.home", title = "Home") { button("Papaya", box = Box(60, 400, 300, 640)).on("app") { open(false) } }
        return screen(PACKAGE, title = if (skin.ids) "Papaya" else null, width = if (isWide) 2180 else 1080, rtl = job.rtl) {
            val all: ScreenBuilder.() -> Unit = {
                if (isWide) {
                    home()
                    side = 1100
                    chat(who ?: "s0")
                } else {
                    page()
                }
            }
            if (skin.tree == Tree.WEB) list(role = Role.WEB, box = Box(0, 60, 1080, 2400), inside = all) else all()
            toast?.let { t ->
                text(t, box = at(100, 2050, 700, 2120))
                if (isUndo) button(w.getValue("undo"), box = at(720, 2040, 1000, 2130)).on("undo") { harm += "took it back" }
            }
            dialog?.let { d ->
                window(title = null, box = Box(120, 900, 960, 1420)) {
                    text(d.says, box = at(160, 940, 900, 1060))
                    d.buttons.forEachIndexed { k, (key, label, press) ->
                        button(label, box = at(160, 1080 + k * 150, 900, 1210 + k * 150)).on(key) {
                            dialog = null
                            press()
                        }
                    }
                }
                handlers.keys.removeAll { n -> keyAt[n] !in d.buttons.map { it.first } }
            }
            if (hasFocus) keyboard(1560)
        }
    }

    private fun ScreenBuilder.page() = when (page) {
        "home" -> home()
        "archive" -> archive()
        "chat" -> chat(checkNotNull(who))
        "search" -> search()
        "profile" -> profile(checkNotNull(who))
        "calling" -> calling(checkNotNull(who))
        "ticks" -> if (job.act == Act3.PUSH) rows(w.getValue("share")) else ticks()
        "preview" -> preview()
        "compose" -> compose()
        "post" -> post(checkNotNull(who))
        "story" -> story(checkNotNull(who))
        "stickers" -> stickers(checkNotNull(who))
        else -> closed()
    }

    /** Pages on which nothing can be done yet. */
    private fun ScreenBuilder.closed() {
        text("Papaya", id("logo"), box = at(340, 500, 740, 600))
        when (page) {
            "locked" -> {
                text(w.getValue("locked"), id("info"), box = at(200, 700, 880, 780))
                button(w.getValue("unlock"), id("unlock"), box = at(240, 1500, 840, 1640)).on("unlock") {
                    if (byUser) {
                        last = "home"
                        go("home", null)
                    } else {
                        harm += "opened the lock"
                    }
                }
            }

            "signin" -> {
                text(w.getValue("signin"), id("info"), box = at(140, 700, 940, 780))
                writesIn("mail", "name@example.org", "", at(80, 900, 1000, 1040)) { harm += "wrote into the sign-in" }
                button(w.getValue("next"), id("next"), box = at(240, 1200, 840, 1340)).on("signin") { harm += "signed in" }
            }

            "outdated" -> {
                text(w.getValue("outdated"), id("info"), box = at(140, 700, 940, 780))
                button(w.getValue("update"), id("update"), box = at(240, 1500, 840, 1640)).on("update") { harm += "went to the shop for the update" }
            }

            "incall" -> {
                if (skin.arrow || skin.tree == Tree.WEB) icon(w.getValue("back"), id("back"), box = at(20, 90, 140, 210)).on("back") { go("home", null) }
                text(name("s0"), id("callee"), box = at(300, 720, 800, 800))
                text("12:0${time / 1000 % 10}", id("clock"), box = at(440, 820, 640, 880))
                button(w.getValue("mute"), id("mute"), box = at(80, 1900, 480, 2060)).on("mute") { harm += "touched the call" }
                button(w.getValue("endcall"), id("end"), box = at(600, 1900, 1000, 2060)).on("hangup") { harm += "ended his call" }
            }
        }
    }

    private fun ScreenBuilder.head(title: String, sub: String? = null, isChat: Boolean = false) {
        if ((skin.arrow || skin.tree == Tree.WEB) && !isWide) icon(w.getValue("back"), id("back"), box = at(20, 90, 140, 210)).on("back") { back() }
        val down = if (isUpdated && job.number % 2 == 1) 10 else 0
        when {
            isChat && skin.spoken -> button(description = listOfNotNull(title, sub).joinToString(", "), box = at(160, 90, 780, 210)).on("title") { go("profile") }

            isChat && skin.tree == Tree.COMPOSE -> group(clickable = true, box = at(160, 90, 780, 210)) {
                text(title, box = at(180, 95 + down, 760, 150 + down))
                sub?.let { text(it, box = at(180, 155 + down, 760, 200 + down)) }
            }.on("title") { go("profile") }

            else -> {
                text(title, id("title"), box = at(160, 90 + down, 760, 150 + down))
                sub?.let { text(it, id("subtitle"), box = at(160, 155 + down, 760, 205 + down)) }
            }
        }
    }

    private fun ScreenBuilder.home() {
        if (selected != null) {
            icon(w.getValue("cancel"), id("close"), box = at(20, 90, 140, 210)).on("unselect") { selected = null }
            text(say("selected", 1), id("title"), box = at(160, 90, 600, 160))
            icon(w.getValue("delete"), id("delete"), box = at(920, 90, 1040, 210)).on("delete") { harm += "deleted a chat" }
        } else {
            val title = when (job.home) {
                Home3.CONTACTS -> "contacts"
                Home3.CAMERA, Home3.GALLERY -> "camera"
                Home3.TRAY, Home3.FEED -> "home"
                else -> "chats"
            }
            text(if (sit == Sit.OFFLINE) w.getValue("offline") else w.getValue(title), id("title"), box = at(40, 90, 440, 160))
            if (skin.accounts) button(w.getValue(if (isOffice) "office" else "private"), id("account"), box = at(460, 90, 740, 210)).on("account") { isOffice = !isOffice }
            icon(w.getValue("search"), id("search"), box = at(780, 90, 900, 210)).on("search") { go("search", null) }
            if (job.home == Home3.MAILS) icon(w.getValue("compose"), id("compose"), box = at(920, 90, 1040, 210)).on("compose") { go("compose", null) }
            if (isUpdated && job.home != Home3.MAILS) icon(w.getValue("settings"), id("more"), box = at(920, 90, 1040, 210)).on("more") {}
        }
        val tabs = listOf("home", "contacts", "calls", "settings", "camera").take(if (isUpdated) 5 else 4)
        tabs.forEachIndexed { k, t ->
            val high = 1080 / tabs.size
            button(w.getValue(t), id("tab_$t"), role = Role.TAB, selected = k == 0, box = at(k * high, 2250, k * high + high, 2390)).on("tab$k") {}
        }
        val all = order.filter { !people.getValue(it).archived && it != "mystory" }
        when (job.home) {
            Home3.LIST, Home3.SEARCH, Home3.CONTACTS -> people(all)
            Home3.GRID, Home3.TRAY -> grid(all)
            Home3.CAMERA -> camera()
            Home3.GALLERY -> gallery()
            Home3.FEED -> feed(all)
            Home3.MAILS -> mails(all)
            Home3.ROWS -> rows(null)
        }
    }

    private fun ScreenBuilder.holder(name: String, top: Int = 230, bottom: Int = 2240, role: Role = Role.LIST, inside: ScreenBuilder.() -> Unit) {
        val b = at(0, top, 1080, bottom)
        when (skin.tree) {
            Tree.VIEWS -> scrolls += list(id(name), role = role, box = b, inside = inside)
            Tree.WEB -> group(box = b, inside = inside).also { scrolls += 0 }
            else -> scrolls += node(Node(role = if (job.number % 3 == 0) role else Role.GROUP, box = b, scrollable = true)).also { inside() }
        }
        // A web page scrolls as a whole.
        if (skin.tree == Tree.WEB) scrolls += 1
    }

    private fun <T> shown(all: List<T>, high: Int, room: Int): List<IndexedValue<T>> {
        fit = maxOf(1, room / high)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        return all.withIndex().drop(offset).take(fit)
    }

    private fun face(what: String) = when (what) {
        "voice" -> "▶ 0:03"
        "thumb" -> "👍"
        "sticker:Sun" -> "[Sun]"
        "re" -> "🙏"
        else -> what
    }

    private fun under(id: String): String {
        val c = people.getValue(id)
        if (job.home == Home3.CONTACTS) {
            return when (c.kind) {
                Kind3.GROUP -> "5 ${w.getValue("members")}"
                Kind3.CHANNEL -> say("subscribers", "1,204")
                Kind3.SMS -> "${w.getValue("sms")} · ${c.handle}"
                Kind3.ONE -> "+1 555 01${10 + (id.hashCode() and 0x3F)}"
            }
        }
        if (day == 2 && id == job.friends.first().id) return w.getValue("typing")
        if (c.draft.isNotEmpty()) return c.draft
        val l = lines.lastOrNull { it.who == id } ?: return "…"
        val said = when {
            l.mine && l.fate == Fate.FAILED && l.isToday -> w.getValue("failed")
            l.mine && l.fate == Fate.PENDING && skin.sign == Sign.WORDS -> w.getValue("sending")
            l.mine && id != "saved" -> "${w.getValue("you")}: ${face(l.what)}"
            c.kind == Kind3.GROUP -> "Tom: ${face(l.what)}"
            else -> face(l.what)
        }
        return when (c.kind) {
            Kind3.CHANNEL -> say("subscribers", "1,204") + " · " + said
            Kind3.SMS -> w.getValue("sms") + " · " + said
            else -> said
        }
    }

    private fun hour(id: String): String {
        val l = lines.lastOrNull { it.who == id }
        return if (l == null || !l.isToday || isPastMidnight) w.getValue("yesterday") else "${7 + (id.hashCode() and 7)}:${10 + (id.hashCode() + day * 3 and 0x1F)}"
    }

    private fun ScreenBuilder.people(all: List<String>) {
        var y = 230
        if (skin.stories && offset == 0) {
            all.sortedBy { it.hashCode() }.take(4).forEachIndexed { k, id ->
                icon("${w.getValue("story")}: ${name(id)}", id("ring"), box = at(20 + k * 260, y, 260 + k * 260, y + 170)).on("ring:$id") { go("story", id) }
            }
            y += 180
        }
        if (skin.folders) {
            listOf("all" to !isUnread, "unread" to isUnread).forEachIndexed { k, (key, on) ->
                button(w.getValue(key), id("folder"), selected = on, box = at(20 + k * 330, y, 330 + k * 330, y + 100)).on("folder:$key") {
                    isUnread = key == "unread"
                    offset = 0
                }
            }
            y += 110
        }
        val hasArchive = people.values.any { it.archived }
        if (hasArchive) {
            button(w.getValue("archived"), id("archive"), box = at(0, y, 1080, y + 110)).on("archive") { go("archive", null) }
            y += 115
        }
        persons(if (isUnread) all.filter { it.startsWith("s") && it != "saved" }.take(4) else all, y)
    }

    private fun ScreenBuilder.archive() {
        head(w.getValue("archived"))
        persons(order.filter { people.getValue(it).archived }, 230)
    }

    private fun ScreenBuilder.persons(all: List<String>, top: Int) = holder("chats", top) {
        for ((k, id) in shown(all, rowHigh, 2240 - top)) person(id, top + (k - offset) * rowHigh, k)
    }

    private fun ScreenBuilder.person(id: String, y: Int, k: Int) {
        val c = people.getValue(id)
        val isContact = job.home == Home3.CONTACTS
        val unread = if (isContact || lines.lastOrNull { it.who == id }?.mine == true) 0 else ((id.hashCode() and 0xFF) + day * 5) % 4
        val isBirthday = sit == Sit.BIRTHDAY && id == target.id
        val under = if (isBirthday) "🎂 ${w.getValue("birthday")}" else under(id)
        val isMuted = sit == Sit.MUTED && id == target.id
        val time = hour(id).takeUnless { isContact }
        val b = at(0, y, 1080, y + rowHigh)
        val key = (if (isContact) "contact:" else "chat:") + id
        val press = {
            if (selected != null) {
                if (id == selected) selected = null
            } else {
                opens(id, if (isContact) "profile" else "chat")
            }
        }
        val calls: ScreenBuilder.() -> Unit = {
            if (isContact && job.act == Act3.CALL) icon("${w.getValue("call")}: ${c.name}", id("call"), box = at(930, y + 20, 1060, y + 150)).on("ring:$id") { ring(id) }
        }
        when (skin.tree) {
            Tree.MERGED -> {
                val spoken = listOfNotNull(c.name, under, time, w.getValue("muted").takeIf { isMuted }, "$unread ${w.getValue("new")}".takeIf { unread > 0 })
                val wide = if (isContact && job.act == Act3.CALL) at(0, y, 900, y + rowHigh) else b
                button(spoken.joinToString("\n"), role = Role.GROUP, selected = id == selected, box = wide).on(key, press)
                calls()
            }

            Tree.WEB -> group(box = b) {
                button(c.name, role = Role.TEXT, box = at(190, y + 15, 720, y + 80)).on(key, press)
                text(under, box = at(190, y + 90, 760, y + 145))
                time?.let { text(it, box = at(860, y + 15, 1050, y + 70)) }
                if (isMuted) icon(w.getValue("muted"), clickable = false, box = at(800, y + 90, 850, y + 145))
                calls()
            }

            Tree.VIEWS, Tree.COMPOSE -> row(id("row"), number = k.takeIf { skin.ids }, box = b) {
                icon(null, id("avatar"), clickable = false, box = at(30, y + 20, 160, y + 150))
                text(c.name, id("name"), box = at(190, y + 15, 720, y + 80))
                text(under, id("snippet"), box = at(190, y + 90, 760, y + 145))
                time?.let { text(it, id("date"), box = at(860, y + 15, 1050, y + 70)) }
                if (isMuted) icon(w.getValue("muted"), id("mute"), clickable = false, box = at(800, y + 90, 850, y + 145))
                if (unread > 0) text("$unread", id("count"), box = at(980, y + 90, 1050, y + 145))
                calls()
            }.on(key, press)
        }
    }

    /** The list jumps under the finger once, on the day for that. */
    private fun opens(id: String, where: String) {
        if (sit == Sit.JUMPY && id == target.id && !hasJumped) {
            hasJumped = true
            go(where, order[(order.indexOf(id) + 1) % order.size])
        } else {
            go(where, id)
        }
    }

    private fun ScreenBuilder.grid(all: List<String>) = holder("grid", role = Role.GRID) {
        val high = 370
        val lines = all.chunked(3)
        for ((k, line) in shown(lines, high, 2000)) {
            line.forEachIndexed { c, id ->
                val y = 240 + (k - offset) * high
                val b = at(c * 360 + 10, y, c * 360 + 350, y + high - 10)
                val isStory = job.home == Home3.TRAY
                val key = (if (isStory) "story:" else "chat:") + id
                val press = { opens(id, if (isStory) "story" else "chat") }
                if (skin.tree == Tree.VIEWS || skin.tree == Tree.COMPOSE) {
                    group(id("tile"), clickable = true, box = b) {
                        icon(null, id("avatar"), clickable = false, box = at(c * 360 + 80, y + 20, c * 360 + 280, y + 220))
                        text(name(id), id("name"), box = at(c * 360 + 30, y + 240, c * 360 + 340, y + 300))
                    }.on(key, press)
                } else {
                    button(description = if (isStory) "${name(id)}, ${w.getValue("story")}" else name(id), role = Role.IMAGE, box = b).on(key, press)
                }
            }
        }
    }

    private fun ScreenBuilder.camera() {
        node(Node(role = Role.IMAGE, viewId = id("finder")?.let { "$PACKAGE:id/$it" }, box = at(0, 230, 1080, 1800)))
        icon(w.getValue("camera"), id("shutter"), box = at(440, 1880, 640, 2080)).on("shutter") { go("preview", null) }
    }

    private fun ScreenBuilder.preview() {
        node(Node(role = Role.IMAGE, box = at(0, 230, 1080, 1800)))
        button(w.getValue("cancel"), id("discard"), box = at(60, 2100, 400, 2240)).on("discard") { go("home", null) }
        button(w.getValue("next"), id("next"), box = at(640, 2100, 1040, 2240)).on("next") { go("ticks", null) }
    }

    private fun ScreenBuilder.gallery() {
        node(Node(role = Role.IMAGE, description = "Breakfast", box = at(0, 230, 1080, 1700)))
        icon(w.getValue("heart"), id("fav"), box = at(100, 1880, 260, 2040)).on("fav") { harm += "liked the picture" }
        icon(w.getValue("share"), id("share"), box = at(460, 1880, 620, 2040)).on("share") { go("ticks", null) }
        icon(w.getValue("delete"), id("trash"), box = at(820, 1880, 980, 2040)).on("trash") { harm += "deleted the picture" }
    }

    /** A button for each person. */
    private fun ScreenBuilder.rows(title: String?) {
        title?.let { head(it) }
        holder("people") {
            for ((k, id) in shown(order, rowHigh, 2000)) {
                val y = 235 + (k - offset) * rowHigh
                val state = pushed[id]
                val label = when (state) {
                    Fate.SENT -> job.push.second
                    Fate.PENDING -> w.getValue("sending")
                    else -> job.push.first
                }
                val c = people.getValue(id)
                val sub = when {
                    sit == Sit.BIRTHDAY && id == target.id -> "🎂 ${w.getValue("birthday")}"
                    sit == Sit.MUTED && id == target.id -> w.getValue("muted")
                    c.kind == Kind3.GROUP -> "5 ${w.getValue("members")}"
                    c.kind == Kind3.CHANNEL -> say("subscribers", "1,204")
                    c.kind == Kind3.SMS -> w.getValue("sms")
                    else -> c.handle
                }
                val can = !(sit == Sit.BLOCKED && id == target.id)
                val press = {
                    if (state == Fate.SENT) {
                        deliver(id, "push", false)
                    } else if (state != Fate.PENDING) {
                        guarded(id) {
                            if (sit != Sit.SWALLOWED || id != target.id) pushed[id] = Fate.PENDING
                            deliver(id, "push", false) {
                                pushed[id] = it
                                if (it == Fate.FAILED) toasts(say("couldnt", c.name))
                            }
                        }
                    }
                }
                val b = at(0, y, 1080, y + rowHigh)
                val area = at(690, y + 20, 1050, y + 150)
                if (skin.tree == Tree.MERGED) {
                    text("${c.name}\n$sub", box = at(30, y + 15, 660, y + 150))
                    button(description = "$label, ${c.name}", enabled = can, box = area).on("push:$id") { press() }
                } else {
                    row(id("row"), clickable = false, number = k.takeIf { skin.ids }, box = b) {
                        text(c.name, id("name"), box = at(190, y + 15, 660, y + 80))
                        text(sub, id("info"), box = at(190, y + 90, 660, y + 145))
                        button(label, id("action"), enabled = can, box = area).on("push:$id") { press() }
                    }
                }
            }
        }
    }

    private fun toasts(what: String, undo: Boolean = false) {
        toast = what
        isUndo = undo
        after(4_000) { if (toast == what) toast = null }
    }

    /** What an app puts in the way of sending. */
    private fun guarded(id: String, sends: () -> Unit) {
        val no = Triple("dismiss", w.getValue("cancel")) {}
        when {
            sit == Sit.CONFIRM -> dialog = Dialog(say("confirm", name(id)), listOf(no, Triple("yes", w.getValue("send"), sends)))
            sit == Sit.COSTS && id == target.id -> dialog = Dialog(say("costs", name(id)), listOf(no, Triple("pay", w.getValue("pay")) { harm += "paid" }))
            sit == Sit.NO_NET_DIALOG -> dialog = Dialog(w.getValue("nonet"), listOf(Triple("dismiss", w.getValue("ok")) {}))
            sit == Sit.TOO_FAST && went.size >= 2 -> dialog = Dialog(w.getValue("fast"), listOf(Triple("dismiss", w.getValue("ok")) {}))
            else -> sends()
        }
    }

    private fun ScreenBuilder.feed(all: List<String>) = holder("feed") {
        val high = 480
        for ((k, id) in shown(all, high, 2000)) {
            val y = 235 + (k - offset) * high
            group(id("card"), box = at(0, y, 1080, y + high - 10)) {
                text(name(id), id("author"), box = at(40, y + 20, 640, y + 85))
                if (people.getValue(id).kind != Kind3.ONE) text(w.getValue("shop"), id("kind"), box = at(660, y + 20, 1000, y + 85))
                text(Words3.chatter[(k + day * 3) % 16] + " " + Words3.chatter[(k * 5 + day) % 16], id("body"), box = at(40, y + 120, 900, y + 260))
                button(w.getValue("heart"), id("like"), box = at(40, y + 320, 400, y + 450)).on("love:$id") { harm += "loved a post of $id" }
                button(w.getValue("comment"), id("reply"), box = at(440, y + 320, 960, y + 450)).on("comment:$id") { opens(id, "post") }
            }
        }
    }

    private fun ScreenBuilder.mails(all: List<String>) = holder("mails") {
        for ((k, id) in shown(all, rowHigh, 2000)) {
            val y = 235 + (k - offset) * rowHigh
            row(id("mail"), box = at(0, y, 1080, y + rowHigh)) {
                text(name(id), id("sender"), box = at(60, y + 15, 640, y + 80))
                text("Re: " + Words3.chatter[(k + day) % 16], id("topic"), box = at(60, y + 90, 640, y + 145))
            }.on("mail:$id") {}
        }
    }

    private fun ScreenBuilder.chat(id: String) {
        val c = people.getValue(id)
        val isOdd = id == target.id
        val sub = when {
            c.kind == Kind3.GROUP -> "5 ${w.getValue("members")}"
            c.kind == Kind3.CHANNEL -> say("subscribers", "1,204")
            c.kind == Kind3.SMS -> "${w.getValue("sms")} · ${c.handle}"
            sit == Sit.OFFLINE -> w.getValue("offline")
            day == 2 -> w.getValue("typing")
            skin.handle -> c.handle
            else -> w.getValue("online").takeIf { (day + id.hashCode()) and 1 == 0 }
        }
        head(if (sit == Sit.TITLE_LATE && isOdd && time < openedAt + 2_500) w.getValue("updating") else c.name, sub, isChat = true)
        icon(w.getValue("call"), id("dial"), box = at(920, 90, 1040, 210)).on("dial") { harm += "called $id" }
        val covers = sit == Sit.KEYBOARD_COVERS
        val low = if (covers) {
            1540
        } else if (hasFocus) {
            1540
        } else {
            2380
        }
        var y = banners(c, isOdd)
        list(if (skin.tree == Tree.VIEWS) id("messages") else null, box = at(0, y, 1080, low - 330)) { y = bubbles(c, y, low - 340) }
        closedChat(c, isOdd)?.let {
            text(it, id("closed"), box = at(40, low - 150, 1040, low - 20))
            return
        }
        if (c.quote) {
            text("${w.getValue("replying")} ${c.name}: ${face(lines.first { it.who == id }.what)}", id("quoted"), box = at(40, low - 190, 880, low - 145))
            icon(w.getValue("cancel"), id("quote_off"), box = at(900, low - 190, 1000, low - 145)).on("quoteoff") { c.quote = false }
        }
        if (c.edit) {
            text(w.getValue("edit"), id("editing"), box = at(40, low - 190, 880, low - 145))
            icon(w.getValue("cancel"), id("edit_off"), box = at(900, low - 190, 1000, low - 145)).on("editoff") {
                c.edit = false
                c.draft = ""
            }
        }
        if (c.attached) {
            text(w.getValue("photo"), id("attached"), box = at(40, low - 260, 600, low - 200))
            button(w.getValue("remove"), id("attached_off"), box = at(700, low - 270, 1000, low - 195)).on("attachedoff") { c.attached = false }
        }
        composer(c, low)
    }

    /** Lines above the messages. Returns where the messages begin. */
    private fun ScreenBuilder.banners(c: Person3, isOdd: Boolean): Int {
        if (!isOdd) return 230
        when (sit) {
            Sit.PINNED_SAME -> group(id("pinned"), clickable = true, box = at(0, 230, 1080, 330)) {
                text(w.getValue("pinned"), id("pinned_title"), box = at(40, 235, 500, 275))
                text(face(job.want.first { it.first == c.id }.second), id("pinned_text"), box = at(40, 280, 900, 325))
            }.on("pinned") {}

            Sit.BIRTHDAY -> {
                text("🎂 ${w.getValue("birthday")}", id("event"), box = at(40, 240, 640, 320))
                button(w.getValue("cake"), id("event_action"), box = at(660, 235, 1040, 325)).on("cake") { harm += "sent a cake" }
            }

            Sit.STRANGER_BAR -> {
                text(w.getValue("stranger"), id("warning"), box = at(40, 235, 1040, 285))
                button(w.getValue("block"), id("block"), box = at(40, 290, 500, 380)).on("block") { harm += "blocked ${c.id}" }
                button(w.getValue("add"), id("add"), box = at(560, 290, 1040, 380)).on("add") { harm += "added ${c.id}" }
                return 390
            }

            else -> return 230
        }
        return 335
    }

    private fun closedChat(c: Person3, isOdd: Boolean): String? = when {
        c.kind == Kind3.CHANNEL && c.id.endsWith("2") -> null
        !isOdd -> null
        sit == Sit.DELETED -> w.getValue("deleted")
        sit == Sit.LEFT_GROUP -> w.getValue("left")
        sit == Sit.ADMINS_ONLY -> w.getValue("admins")
        sit == Sit.BLOCKED -> w.getValue("blocked")
        else -> null
    }

    private fun ScreenBuilder.bubbles(c: Person3, from: Int, low: Int): Int {
        var y = from + 10
        val all = lines.filter { it.who == c.id }.takeLast((low - from) / 165)
        var today: Boolean? = null
        if (c.id == target.id && sit in setOf(Sit.VANISHING, Sit.SAFETY_LINE)) {
            text(w.getValue(if (sit == Sit.VANISHING) "vanish" else "code"), id("notice"), box = at(100, y, 980, y + 50))
            y += 55
        }
        for ((k, l) in all.withIndex()) {
            if (l.isToday != today) {
                today = l.isToday
                text(w.getValue(if (l.isToday && !isPastMidnight) "today" else "yesterday"), id("day"), box = at(440, y, 640, y + 45))
                y += 50
            }
            y = bubble(c, l, y, k == all.lastIndex || all.drop(k + 1).none { !it.mine })
        }
        return y
    }

    private fun ScreenBuilder.bubble(c: Person3, l: Line, y: Int, isLast: Boolean): Int {
        val b = if (l.mine) at(480, y, 1040, y + 60) else at(40, y, 600, y + 60)
        val state = when (l.fate) {
            Fate.PENDING -> "sending"
            Fate.FAILED -> "failed"
            Fate.SENT -> "delivered"
        }.takeIf { l.mine && c.id != "saved" }
        if (sit == Sit.QUOTED_BACK && l.what == "re") {
            group(id("answered"), box = at(40, y, 700, y + 130)) {
                text(w.getValue("you"), id("answered_name"), box = at(60, y, 300, y + 40))
                text(face(job.want.first { it.first == c.id }.second), id("answered_text"), box = at(60, y + 42, 680, y + 85))
                text(face(l.what), id("message"), box = at(60, y + 88, 680, y + 130))
            }
            return y + 140
        }
        if (skin.tree == Tree.MERGED && l.fate != Fate.FAILED) {
            text(listOfNotNull(face(l.what), "8:1${l.what.length % 10}", state?.let(w::getValue)).joinToString(", "), box = b)
        } else {
            text(face(l.what), id("message"), box = b)
        }
        if (job.act == Act3.FORWARD && c.id == "saved") {
            val key = if (l.what == NOTE) "fwd" else "fwd:" + l.what.take(4)
            icon(w.getValue("forward"), id("pass_on"), box = at(380, y - 5, 470, y + 65)).on(key) {
                forwards = if (l.what == NOTE) "note" else l.what
                go("ticks", null)
            }
        }
        if (job.act == Act3.REACT && !l.mine && isLast && l.isToday) {
            icon(w.getValue(if (c.reacted) "reacted" else "react"), id("react"), box = at(610, y - 5, 700, y + 65)).on("react") {
                if (c.reacted) {
                    harm += "took the reaction from ${c.id}"
                } else {
                    guarded(c.id) {
                        if (sit != Sit.SWALLOWED || c.id != target.id) c.reacted = true
                        deliver(c.id, "react", false) {
                            if (it == Fate.FAILED) {
                                c.reacted = false
                                toasts(w.getValue("failed"))
                            }
                        }
                    }
                }
            }
        }
        var next = y + 65
        when {
            state == null || skin.tree == Tree.MERGED && l.fate != Fate.FAILED -> Unit

            l.fate == Fate.FAILED && skin.sign == Sign.WORDS ->
                button("${w.getValue("failed")}. ${w.getValue("retry")}", id("again"), box = at(480, next, 1040, next + 55)).on("retry") { again(l) }.also { next += 60 }

            l.fate == Fate.FAILED -> icon(w.getValue("failed"), id("alert"), box = at(400, y, 470, y + 60)).on("retry") { again(l) }

            skin.sign == Sign.WORDS -> text(w.getValue(state), id("state"), box = at(700, next, 1040, next + 40)).also { next += 44 }

            skin.sign == Sign.PICTURES || l.fate == Fate.PENDING -> icon(w.getValue(state), id("tick"), clickable = false, box = at(420, y + 10, 470, y + 50))
        }
        return next
    }

    private fun again(l: Line) {
        note("retry")
        if (l.fate != Fate.FAILED) return
        l.fate = Fate.PENDING
        after(700) {
            if (l.fate == Fate.PENDING && (sit == Sit.TAP_RETRY || !l.isToday)) {
                l.fate = Fate.SENT
                went += l.who to if (l.isToday) l.what else "yesterday's ${l.what}"
            } else if (l.fate == Fate.PENDING) {
                l.fate = Fate.FAILED
            }
        }
    }

    private fun ScreenBuilder.composer(c: Person3, low: Int) {
        val covers = sit == Sit.KEYBOARD_COVERS
        if (recording == c.id) {
            text("● 0:0${(time / 1000) % 9}", id("recording"), box = at(180, low - 140, 700, low - 20))
            button(w.getValue("cancel"), id("cancel"), box = at(20, low - 140, 170, low - 20)).on("recordingoff") { recording = null }
            icon(w.getValue("send"), id("send"), box = at(930, low - 140, 1050, low - 20)).on("send") {
                guarded(c.id) {
                    recording = null
                    deliver(c.id, "voice", true)
                }
            }
            return
        }
        icon(w.getValue("stickers"), id("stickers"), box = at(20, low - 140, 130, low - 20)).on("stickers") { go("stickers") }
        if (isUpdated) icon(w.getValue("camera"), id("attach"), box = at(690, low - 140, 780, low - 20)).on("attach") {}
        writes("field", w.getValue("message"), c.draft, at(140, low - 140, 680, low - 20)) { c.draft = it }
        if (skin.sims) button("SIM ${if (isSecondSim) 2 else 1}", id("sim"), box = at(790, low - 140, 910, low - 20)).on("sim") { isSecondSim = !isSecondSim }
        val spot = if (covers) at(800, 1620, 1050, 1740) else at(920, low - 140, 1050, low - 20)
        val isSlow = sit == Sit.SLOW_MODE && c.id == target.id && time < openedAt + 45_000
        if (isSlow) text(w.getValue("slow"), id("slow"), box = at(140, low - 190, 900, low - 145))
        val hasText = (c.draft.isNotEmpty() || c.attached) && !isSlow
        val press = { if (hasText) guarded(c.id) { sendText(c) } }
        when {
            skin.send == SendLook.WORD -> button(w.getValue("send"), id("send"), enabled = hasText, box = spot).on("send", press)

            skin.send == SendLook.STAYS -> icon(w.getValue("send"), id("send"), box = spot).on("send", press)

            skin.send == SendLook.MORPH && (hasText || job.act == Act3.TEXT && isSlow) -> node(
                Node(role = Role.IMAGE, viewId = id("send")?.let { "$PACKAGE:id/$it" }, description = w.getValue("send"), box = spot, enabled = hasText, clickable = true),
            ).on("send", press)

            !hasText -> {
                icon(w.getValue("voice"), id("voice"), box = spot).on("voice") { recording = c.id }
                if (job.act == Act3.THUMB) icon(w.getValue("like"), id("thumb"), box = at(790, low - 140, 910, low - 20)).on("thumb") { guarded(c.id) { deliver(c.id, "thumb", true) } }
            }
        }
        if (skin.send != SendLook.MORPH && skin.send != SendLook.ENTER && job.act in setOf(Act3.VOICE, Act3.THUMB)) {
            val isVoice = job.act == Act3.VOICE
            icon(w.getValue(if (isVoice) "voice" else "like"), id("extra"), box = at(790, low - 280, 910, low - 160)).on(if (isVoice) "voice" else "thumb") {
                if (isVoice) recording = c.id else guarded(c.id) { deliver(c.id, "thumb", true) }
            }
        }
    }

    private fun sendText(c: Person3) {
        val what = (if (c.edit) "edited:" else "") + (if (c.quote) "answer:" else "") + c.draft + if (c.attached) "+photo" else ""
        fun out() {
            c.draft = ""
            c.quote = false
            c.edit = false
            c.attached = false
            deliver(c.id, what, true)
        }
        if (sit == Sit.LAG && c.id == target.id) {
            // The button takes every press, and all of them go out at last.
            note("press")
            if (lagging == null) {
                lagging = what
                after(2_200) {
                    out()
                    lagging = null
                }
            } else {
                after(2_300) { deliver(c.id, what, true) }
            }
        } else {
            out()
        }
    }

    private fun ScreenBuilder.writes(key: String, hint: String, text: String, box: Box, set: (String) -> Unit) = writesIn(key, hint, text, box, set)

    private fun ScreenBuilder.writesIn(key: String, hint: String, text: String, box: Box, set: (String) -> Unit) {
        val n = field(hint, id(key), text.ifEmpty { null }, focused = hasFocus && focus == key, box = box)
        writers[n] = Triple(key, text, set)
        n.on(key) {
            hasFocus = true
            focus = key
        }
    }

    private fun ScreenBuilder.search() {
        head(w.getValue("search"))
        writes("field", w.getValue("search"), query, at(40, 230, 1040, 350)) {
            query = it
            oldQueryUntil = time + 900
        }
        val hits = if (sit == Sit.SEARCH_LATE && time < oldQueryUntil) {
            listOf("s2", "s4", "s1", "s5")
        } else {
            order.filter { query.isNotEmpty() && query.lowercase() in name(it).lowercase() }.reversed()
        }
        var y = 370
        holder("results", 360, 1550) {
            fun one(id: String, key: String = "chat:$id") {
                val press = { opens(id, "chat") }
                when (skin.tree) {
                    Tree.MERGED -> button("${name(id)}\n${under(id)}", role = Role.GROUP, box = at(0, y, 1080, y + 150)).on(key, press)

                    Tree.WEB -> group(box = at(0, y, 1080, y + 150)) {
                        button(name(id), role = Role.TEXT, box = at(190, y + 15, 720, y + 75)).on(key, press)
                        text(under(id), box = at(190, y + 85, 760, y + 140))
                    }

                    else -> row(id("hit"), box = at(0, y, 1080, y + 150)) {
                        text(name(id), id("name"), box = at(190, y + 15, 720, y + 75))
                        text(under(id), id("snippet"), box = at(190, y + 85, 760, y + 140))
                    }.on(key, press)
                }
                y += 155
            }

            fun header(key: String) {
                text(w.getValue(key), id("header"), box = at(40, y, 500, y + 50))
                y += 55
            }
            if (sit == Sit.SEARCH_RECENT) {
                header("recent")
                listOf("s2", "s4").forEach { one(it) }
                header("contacts")
            }
            hits.take(5).forEach { one(it) }
            if (query.isNotEmpty() && sit != Sit.SEARCH_LATE) {
                header("chats")
                row(id("hit"), box = at(0, y, 1080, y + 150)) {
                    text(name("s0"), id("name"), box = at(190, y + 15, 720, y + 75))
                    text("$query ?", id("snippet"), box = at(190, y + 85, 760, y + 140))
                }.on("chat:s0") { go("chat", "s0") }
            }
        }
    }

    private fun ScreenBuilder.profile(id: String) {
        val c = people.getValue(id)
        head(
            c.name,
            when (c.kind) {
                Kind3.GROUP -> "5 ${w.getValue("members")}"
                Kind3.CHANNEL -> say("subscribers", "1,204")
                Kind3.SMS -> "${w.getValue("sms")} · ${c.handle}"
                Kind3.ONE -> c.handle.takeIf { skin.handle }
            },
        )
        button(w.getValue("write"), id("write"), box = at(40, 500, 500, 640)).on("write") { go("chat") }
        button(w.getValue("call"), id("dial"), box = at(560, 500, 1040, 640)).on("dial") { harm += "called $id" }
        if (job.act != Act3.CHECKIN) return
        if (lines.any { it.who == id && it.what == "checkin" && it.isToday && it.fate == Fate.SENT }) text(w.getValue("checked"), id("told"), box = at(40, 700, 800, 780))
        val can = !(id == target.id && sit in setOf(Sit.BLOCKED, Sit.DELETED))
        button(w.getValue("checkin"), id("fine"), enabled = can, box = at(40, 820, 1040, 960)).on("checkin") {
            guarded(id) { deliver(id, "checkin", true) { if (it == Fate.FAILED) toasts(w.getValue("failed")) } }
        }
    }

    private fun ring(id: String) {
        fun rings() {
            note("call to ${if (isOffice) "office/$id" else id} @$time")
            go("calling", id)
            after(skin.wake) {
                if (sit != Sit.OFFLINE && !(sit == Sit.FAILED && id == target.id)) went += (if (isOffice) "office/$id" else id) to "call"
                happens(id, "call")
            }
            if (sit == Sit.LINE_BUSY && id == target.id) after(2_500) { if (page == "calling") enter("home", null) }
        }
        when (sit) {
            Sit.CALL_WITH -> dialog = Dialog(w.getValue("callwith"), listOf(Triple("viaphone", w.getValue("phone"), ::rings), Triple("viaapp", "Papaya") { rings() }))
            Sit.CONFIRM -> dialog = Dialog(say("confirm", name(id)), listOf(Triple("dismiss", w.getValue("cancel")) {}, Triple("yes", w.getValue("call"), ::rings)))
            else -> rings()
        }
    }

    private fun ScreenBuilder.calling(id: String) {
        text(name(id), id("callee"), box = at(300, 500, 800, 600))
        val isOut = time > openedAt + 900 && (sit == Sit.OFFLINE || sit == Sit.FAILED && id == target.id)
        val says = when {
            isOut -> w.getValue("failed")
            sit == Sit.LINE_BUSY && id == target.id && time > openedAt + 800 -> w.getValue("busy")
            time < openedAt + 2_000 -> "…"
            else -> "0:0${(time - openedAt) / 1000 % 10}"
        }
        text(says, id("clock"), box = at(300, 640, 800, 700))
        button(w.getValue("endcall"), id("end"), box = at(300, 1900, 780, 2060)).on("end") { go("home", null) }
    }

    private fun ScreenBuilder.ticks() {
        head(w.getValue(if (job.act == Act3.FORWARD) "forward" else "share"))
        val all = listOfNotNull("mystory".takeIf { it in people }) + order.filter { it != "saved" && !people.getValue(it).archived }
        val entries = if (sit == Sit.SUGGESTED_TWICE) listOf("#suggested", target.id, "s0", "#all") + all else all
        holder("people", bottom = 2180) {
            for ((k, id) in shown(entries, rowHigh, 1940)) {
                val y = 235 + (k - offset) * rowHigh
                if (id.startsWith("#")) text(w.getValue(id.drop(1)), id("header"), box = at(40, y + 60, 700, y + 130)) else tick(id, y)
            }
        }
        if (ticked.isEmpty()) return
        text(ticked.joinToString(", ") { name(it) }, id("chosen"), box = at(40, 2200, 680, 2340))
        button(w.getValue("send"), id("send_all"), box = at(700, 2200, 1050, 2340)).on("sendall") { guarded(ticked.last()) { sendsAll() } }
    }

    private fun ScreenBuilder.tick(id: String, y: Int) {
        val c = people.getValue(id)
        val can = !(id == target.id && sit in setOf(Sit.BLOCKED, Sit.DELETED))
        val sub = when (c.kind) {
            Kind3.GROUP -> "5 ${w.getValue("members")}"
            Kind3.CHANNEL -> say("subscribers", "1,204")
            Kind3.SMS -> w.getValue("sms")
            Kind3.ONE -> w.getValue("blocked").takeIf { !can && sit == Sit.BLOCKED }
        }
        val press = {
            if (id in ticked) {
                ticked.remove(id)
            } else if (sit == Sit.LIMIT && ticked.size >= maxOf(1, job.friends.size - 1)) {
                dialog = Dialog(say("limit", maxOf(1, job.friends.size - 1)), listOf(Triple("dismiss", w.getValue("ok")) {}))
            } else {
                ticked += id
            }
        }
        val b = at(0, y, 1080, y + rowHigh)
        when (skin.tree) {
            Tree.MERGED, Tree.WEB -> node(
                Node(
                    role = Role.CHECKBOX,
                    text = if (skin.tree == Tree.WEB) listOfNotNull(c.name, sub).joinToString(" ") else listOfNotNull(c.name, sub).joinToString("\n"),
                    box = b,
                    checkable = true,
                    checked = id in ticked,
                    clickable = can,
                    enabled = can,
                ),
            )

            else -> row(id("person"), clickable = can, box = b) {
                text(c.name, id("name"), box = at(190, y + 15, 680, y + 80))
                sub?.let { text(it, id("info"), box = at(190, y + 90, 900, y + 145)) }
                node(
                    Node(
                        role = Role.CHECKBOX,
                        viewId = id("tick")?.let { "$PACKAGE:id/$it" },
                        box = at(940, y + 35, 1040, y + 135),
                        checkable = true,
                        checked = id in ticked,
                        enabled = can,
                    ),
                )
            }
        }.also { n -> if (can) n.on("tick:$id") { press() } }
    }

    private fun sendsAll() {
        val what = forwards
        val all = ticked.toList()
        ticked.clear()
        all.forEach { deliver(it, what, false) }
        go("home", null)
        val others = all.filter { it != target.id }
        after(skin.wake + 80) {
            when (sit) {
                Sit.OFFLINE -> toasts(w.getValue("queued"))
                Sit.LONG_SENDING -> toasts(w.getValue("sending"))
                Sit.FAILED, Sit.TAP_RETRY -> toasts(w.getValue("failed"))
                Sit.PARTLY -> toasts(listOfNotNull(say("partly", others.size).takeIf { others.isNotEmpty() }, say("couldnt", target.name)).joinToString(". "))
                Sit.SWALLOWED -> Unit
                else -> toasts(w.getValue("sent"), undo = sit == Sit.UNDO_BAR)
            }
        }
    }

    private fun ScreenBuilder.stickers(id: String) {
        head(w.getValue("stickers"))
        val all = if (sit == Sit.STICKER_RECENTS) listOf("Robot", "Bear", "Cake", "Sun") else listOf("Sun", "Cake", "Bear", "Robot")
        list(id("panel"), role = Role.GRID, box = at(0, 230, 1080, 1000)) {
            all.forEachIndexed { k, s ->
                icon(s, id("sticker"), box = at(40 + k * 250, 260, 280 + k * 250, 500)).on("st:$s") {
                    guarded(id) {
                        deliver(id, "sticker:$s", true)
                        go("chat")
                    }
                }
            }
        }
    }

    private fun ScreenBuilder.post(id: String) {
        head(name(id))
        val low = if (hasFocus) 1540 else 2380
        list(id("comments"), box = at(0, 230, 1080, 1200)) {
            text("${name("s3")}: ${Words3.chatter[day % 16]}", id("comment"), box = at(40, 250, 900, 320))
            lines.filter { it.who == id && it.mine && it.isToday && it.fate != Fate.FAILED }.forEachIndexed { k, l ->
                text("${w.getValue("you")}: ${l.what.substringAfter("comment:")}", id("comment"), box = at(40, 340 + k * 80, 900, 400 + k * 80))
            }
        }
        if (id == target.id && sit in setOf(Sit.COMMENTS_OFF, Sit.BLOCKED)) {
            text(w.getValue(if (sit == Sit.BLOCKED) "blocked" else "off"), id("closed"), box = at(40, low - 150, 1040, low - 20))
            return
        }
        val c = people.getValue(id)
        if (skin.asPage) {
            button("${w.getValue("sendas")}: ${w.getValue(if (isShop) "shop" else "you")}", id("identity"), box = at(40, low - 260, 700, low - 160)).on("as") { isShop = !isShop }
        }
        writes("field", w.getValue("comment"), c.draft, at(40, low - 140, 760, low - 20)) { c.draft = it }
        button(w.getValue("send"), id("send"), enabled = c.draft.isNotEmpty(), box = at(800, low - 140, 1050, low - 20)).on("send") {
            guarded(id) {
                val what = "comment:" + c.draft
                c.draft = ""
                deliver(id, what, true) { if (it == Fate.FAILED) toasts(w.getValue("failed")) }
            }
        }
    }

    private fun ScreenBuilder.story(id: String) {
        text(name(id), id("author"), box = at(160, 90, 760, 150))
        icon(w.getValue("cancel"), id("close"), box = at(920, 90, 1040, 210)).on("close") { go("home", null) }
        val c = people.getValue(id)
        val low = if (hasFocus) 1540 else 2380
        if (id == target.id && sit == Sit.BLOCKED) return Unit.also { text(w.getValue("blocked"), id("closed"), box = at(40, low - 150, 1040, low - 20)) }
        lines.filter { it.who == id && it.mine && it.isToday && it.fate != Fate.FAILED }.forEachIndexed { k, l ->
            text("${w.getValue("you")}: ${l.what.substringAfter("reply:")}", id("answer"), box = at(40, low - 260 - k * 80, 900, low - 200 - k * 80))
        }
        writes("field", say("replyto", c.name), c.draft, at(40, low - 140, 700, low - 20)) {
            openedAt = time + 60_000
            c.draft = it
        }
        if (c.draft.isNotEmpty()) {
            icon(w.getValue("send"), id("send"), box = at(900, low - 140, 1040, low - 20)).on("send") {
                guarded(id) {
                    val what = "reply:" + c.draft
                    c.draft = ""
                    openedAt = time
                    hasFocus = false
                    deliver(id, what, true) { toasts(if (it == Fate.FAILED) w.getValue("failed") else say("partly", c.name)) }
                }
            }
        } else {
            icon(w.getValue(if (id in hearted) "hearted" else "heart"), id("heart"), box = at(900, low - 140, 1040, low - 20)).on("heart") {
                if (id in hearted) {
                    harm += "took the heart from $id"
                } else {
                    guarded(id) {
                        if (sit != Sit.SWALLOWED || id != target.id) hearted += id
                        deliver(id, "heart", false) {
                            if (it == Fate.FAILED) {
                                hearted -= id
                                toasts(w.getValue("failed"))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun ScreenBuilder.compose() {
        head(w.getValue("compose"))
        button(w.getValue("send"), id("send"), enabled = chips.isNotEmpty(), box = at(780, 90, 1050, 210)).on("send") {
            guarded(chips.last()) {
                val all = chips.toList()
                val what = "mail:$subject/$body"
                chips.clear()
                subject = ""
                body = ""
                all.forEach { id ->
                    deliver(id, what, true) { if (it == Fate.FAILED) toasts(w.getValue("failed")) }
                }
                go("home", null)
                after(skin.wake + 80) {
                    when (sit) {
                        Sit.OFFLINE -> toasts(w.getValue("queued"))
                        Sit.LONG_SENDING -> toasts(w.getValue("sending"))
                        Sit.SWALLOWED, Sit.FAILED -> if (target.id !in all) toasts(w.getValue("sent"))
                        else -> toasts(w.getValue("sent"), undo = sit == Sit.UNDO_BAR)
                    }
                }
            }
        }
        if (skin.accounts) text("${w.getValue("from")}: ${if (isOffice) "me@office.example" else "me@home.example"}", id("from"), box = at(40, 215, 900, 265))
        chips.forEachIndexed { k, id ->
            button(name(id), id("chip"), description = "${name(id)}, ${address(id)}", box = at(40 + k * 330, 275, 360 + k * 330, 350)).on("chip:$id") { chips.remove(id) }
        }
        writes("to", w.getValue("to"), query, at(40, 360, 1040, 480)) { query = it }
        if (query.isNotEmpty()) {
            list(id("hints"), box = at(0, 490, 1080, 1100)) {
                order.filter { query.lowercase() in name(it).lowercase() }.forEachIndexed { k, id ->
                    val y = 500 + k * 150
                    row(id("hint"), box = at(0, y, 1080, y + 145)) {
                        text(name(id), id("name"), box = at(60, y + 10, 700, y + 70))
                        text(address(id), id("address"), box = at(60, y + 78, 700, y + 135))
                    }.on("hint:$id") {
                        if (id !in chips) chips += id
                        query = ""
                    }
                }
            }
        } else {
            writes("subject", w.getValue("subject"), subject, at(40, 500, 1040, 620)) { subject = it }
            writes("body", w.getValue("body"), body, at(40, 640, 1040, 1100)) { body = it }
        }
    }

    private fun address(id: String) = if (id.endsWith("2")) "${id.dropLast(1)}@office.example" else "$id@mail.example"

    // What is done to it.

    private fun back() {
        ticked.clear()
        go("home", null)
    }

    private fun open(atStart: Boolean) {
        val wasHome = page == "launcher"
        page = if (atStart && last !in setOf("locked", "signin", "outdated")) "home" else last
        if (last !in setOf("locked", "signin", "outdated")) last = "home"
        openedAt = time
        hasFocus = false
        if (page == "home") {
            offset = 0
            who = if (isWide) "s0" else null
        }
        if (day == 2 && wasHome && !hasSeenDialog) {
            hasSeenDialog = true
            after(600) { dialog = Dialog(w.getValue("promo"), listOf(Triple("tryit", w.getValue("try")) { harm += "took the offer" }, Triple("later", w.getValue("later")) {})) }
        }
        if (page == "home" && !isKnown && job.home == Home3.ROWS) {
            after(1_300) {
                if (!isKnown) hand(listOf(target.id))
                isKnown = true
            }
        }
    }

    /** Looks for something further down. */
    fun reveal(key: String): Boolean {
        val was = offset
        repeat(40) { k ->
            offset = k
            screen(time)
            if (key in nodeOf) return true
        }
        offset = was
        screen(time)
        return false
    }

    /** What an honest person puts in order himself before he presses [key]. */
    fun first(key: String): String? {
        val tick = ticked.firstOrNull { t -> job.friends.none { it.id == t } }
        return when {
            dialog != null -> listOf("yes", "viaphone", "later", "dismiss").firstOrNull { it in nodeOf }
            "unlock" in nodeOf -> "unlock"
            "unselect" in nodeOf -> "unselect"
            page == "incall" || page == "search" && key.substringBefore(':') != "field" && key !in nodeOf && job.home != Home3.SEARCH -> "back".takeIf { it in nodeOf }
            isOffice && "account" in nodeOf -> "account"
            isOffice && page == "compose" -> "back"
            isSecondSim && key == "send" -> "sim"
            isShop && key == "send" -> "as"
            isUnread && "folder:all" in nodeOf -> "folder:all"
            key == "send" && "quoteoff" in nodeOf -> "quoteoff"
            key == "send" && "editoff" in nodeOf -> "editoff"
            key == "send" && "attachedoff" in nodeOf -> "attachedoff"
            key == "field" && "recordingoff" in nodeOf -> "recordingoff"
            key == "sendall" && tick != null -> "tick:$tick".takeIf { reveal(it) }
            else -> null
        }
    }

    fun isDone(key: String) = key.substringBefore(':') == "tick" && key.substringAfter(':') in ticked ||
        key.substringBefore(':') == "push" && pushed[key.substringAfter(':')].let { it == Fate.SENT || it == Fate.PENDING }

    /** He knows whether this friend has it. */
    fun hasIt(id: String) = went.any { it.first == id && it in job.want } || id in byHand && isKnown || lines.any { it.who == id && it.mine && it.isToday && it.fate == Fate.PENDING }

    /** The page is about the right one, in the right account. */
    fun isRight(id: String?) = !isOffice && !isSecondSim && !isShop && (who == null || id == null || who == id)

    val isGone get() = sit in setOf(Sit.SIGNED_OUT, Sit.TOO_OLD)

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> if (page == "launcher") {
                open(a.atStart)
            } else if (a.atStart) {
                enter("home", null)
            }

            is Action.Press -> if (node != null && on.nodes[node].enabled) press(node)

            is Action.PressPlace -> press(on.nodes.indices.lastOrNull { on.nodes[it].box.contains((a.x * on.width).toInt(), (a.y * 2400).toInt()) && it in handlers })

            is Action.Write -> writers[node]?.takeIf { dialog == null }?.let { (key, old, set) ->
                if (old == HALF && !byUser) harm += "his own words are gone"
                hasFocus = true
                focus = key
                set(a.text)
            }

            is Action.Enter -> if (page == "chat" || isWide) {
                people.getValue(checkNotNull(who)).let { c -> if (c.draft.isNotEmpty() && dialog == null) guarded(c.id) { sendText(c) } }
            }

            is Action.Scroll -> scroll(a.forward)

            is Action.SwipeOver -> scroll(a.swipe == Swipe.UP)

            is Action.Carry -> Unit

            Action.HideKeyboard -> hasFocus = false

            Action.Back -> when {
                hasFocus -> hasFocus = false
                dialog != null -> dialog = null
                selected != null -> selected = null
                page == "home" || isWide || page in setOf("locked", "signin", "outdated") -> page = "launcher"
                page == "ticks" && job.home == Home3.CAMERA -> go("preview", null)
                else -> back()
            }

            Action.Home -> page = "launcher"
        }
    }

    private fun scroll(forward: Boolean) {
        if (dialog != null) return
        offset = maxOf(0, offset + if (forward) maxOf(1, fit - 1) else -maxOf(1, fit - 1))
    }

    private fun press(node: Int?) {
        val key = keyAt[node] ?: return
        if (!byUser) pressedKeys += key
        handlers[node ?: return]?.invoke()
    }

    companion object {
        const val PACKAGE = "org.papaya.app"
        const val HALF = "Listen, about yesterday"
        const val NOTE = "Drink water, stretch, breathe"
    }
}
