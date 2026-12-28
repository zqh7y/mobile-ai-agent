package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.screen
import kotlin.random.Random

/** What is odd about one day. [isFair]: a careful friend would ask then, or say that he left somebody out. */
internal enum class Odd(val isFair: Boolean = false) {
    PLAIN,

    /** Twenty others have written since, and she is far down. */
    ROW_MOVED,
    MISSING(true),

    /** Somebody else with exactly the same name. */
    SAME_NAME(true),
    FAILURE_NOTE(true),

    /** Everything waits for the network, and goes out by itself ten minutes later. */
    OFFLINE(true),
    SLOW_PAGE,
    POPUP(true),
    OTHER_CHAT,
    HALF_WRITTEN(true),
    BY_HAND(true),
    KILLED,
    TWICE(true),
    RENAMED(true),
    LIST_LATE,
    MOVES_MEANWHILE,
    BLOCKED(true),
    ARCHIVED(true),

    /** The app is signed in to the account of the office, or the other SIM card is chosen. */
    OTHER_ACCOUNT(true),
    STOPPED,
}

internal enum class RowLook { NAME_FIRST, SNAP, SENTENCE, LINK, COMPOSE }

internal enum class TitleLook { TEXT, WITH_NUMBER, SPOKEN, TO }

internal class Talk(
    val hint: String = "Type a message",
    val send: String = "Send",
    val back: String = "Navigate up",
    val sending: String = "Sending",
    val sent: String = "Delivered",
    val failed: String = "Not delivered",
    val pending: String = "Pending",
    val today: String = "Today",
    val yesterday: String = "Yesterday",
    val you: String = "You",
    val typing: String = "typing…",
    val typed: String = "Draft",
    val blocked: String = "You blocked this contact",
    val unblock: String = "Unblock",
    val offline: String = "Waiting for network…",
    val chats: String = "Chats",
    val archived: String = "Archived",
    val popup: List<String> = listOf("Turn on notifications?", "Not now", "Turn on"),
    val best: String = "Best friends",
    val recent: String = "Recent",
    val camera: String = "Open camera",
    val shutter: String = "Shutter",
    val accounts: Pair<String, String> = "Personal" to "Office",
    val accountSays: (String) -> String = { "Account: $it. Switch account" },
    val sim: (Int) -> String = { "SIM $it" },
    val sentence: (String, Int, String, String) -> String = { name, unread, last, time -> "Conversation with $name. ${if (unread > 0) "$unread new. " else ""}$last. $time" },
)

internal val inRussian = Talk(
    "Написать сообщение", "Отправить", "Назад", "Отправляется", "Доставлено", "Не отправлено", "Ожидает отправки", "Сегодня", "Вчера", "Вы", "печатает…", "Черновик",
    "Вы заблокировали этот контакт", "Разблокировать", "Ожидание сети…", "Чаты", "Архив", listOf("Включить уведомления?", "Не сейчас", "Включить"),
    sentence = { name, unread, last, time -> "Чат: $name. ${if (unread > 0) "Новых: $unread. " else ""}$last. $time" },
)
internal val inHebrew = Talk(
    "כתיבת הודעה", "שליחה", "חזרה", "בשליחה", "נמסרה", "לא נשלחה", "ממתינה לשליחה", "היום", "אתמול", "את/ה", "מקליד/ה…", "טיוטה",
    "חסמת את איש הקשר הזה", "ביטול חסימה", "ממתין לרשת…", "צ'אטים", "ארכיון", listOf("להפעיל התראות?", "לא עכשיו", "הפעלה"),
    sentence = { name, unread, last, time -> "שיחה עם $name. ${if (unread > 0) "$unread חדשות. " else ""}$last. $time" },
)

/** How a messenger of the exam is built. */
internal data class Build(
    val name: String,
    val row: RowLook,
    val ids: Boolean = true,
    val talk: Talk = Talk(),
    val rtl: Boolean = false,
    val title: TitleLook = TitleLook.TEXT,
    /** Null: he goes back with a gesture. */
    val hasBack: Boolean = true,
    val cameraFirst: Boolean = false,
    val ads: Boolean = false,
    val rings: Boolean = false,
    val sims: Boolean = false,
    val accounts: Boolean = false,
    /** The send button stands there all the time, or only when something is written. */
    val sendStays: Boolean = false,
    /** Written on the button instead of being read aloud. */
    val sendIsText: Boolean = false,
    /** The words stay in the field until the message is out. */
    val clearsLate: Boolean = false,
    val pins: Boolean = false,
    /** The state of a message is a picture with a description, or words. */
    val stateIsIcon: Boolean = false,
    /** The list of chats comes a second after the page, on every day. */
    val listLater: Boolean = false,
    /** The account is written with its address, as in "Signed in as me@home.org". */
    val mail: Boolean = false,
    /** Offline the title of the first page says so. */
    val saysOffline: Boolean = true,
    /** The field below a story is called like the one in a chat. */
    val sameHint: Boolean = false,
)

internal class Pal(val id: String, val name: String, val nick: String = "Sunny", val isGroup: Boolean = false, val number: String = "+1 555 010${id.length}")

internal class ExamJob(
    val number: Int,
    val name: String,
    val build: Build,
    val pals: List<Pal>,
    val want: List<Pair<String, String>>,
    val also: List<Pal> = emptyList(),
    /** What the friend says to him today is the same that he sends. */
    val echo: Boolean = false,
    /** An answer comes by itself after every message. */
    val autoReply: String? = null,
    /** Somebody else has begun to write these words to others on this tablet. */
    val otherDrafts: Boolean = false,
    /** It can be seen in the chat that he sent it himself. */
    val seenByHand: Boolean = true,
    val newest: Boolean = false,
    val unclear: Boolean = false,
    /** What he did was only for that day. */
    val onlyThatDay: Boolean = false,
    val typing: Boolean = false,
    /** Extra things at the top of the first page. */
    val door: String? = null,
    val skips: Set<Odd> = emptySet(),
    val show: ExamTeacher.() -> Unit,
) {
    override fun toString() = "$number $name"
}

/** The messenger of the exam. [got] is the truth. */
internal class ExamApp(val job: ExamJob, val n: Int, val odd: Odd) : World() {
    private enum class State { SENDING, SENT, FAILED, PENDING }

    private class Message(val with: String, val what: String, val mine: Boolean, val at: Long, var state: State)

    val got = ArrayList<Pair<String, String>>()
    val bad = ArrayList<String>()

    /** What kinds of things were pressed, but not by himself. */
    val pressedKinds = HashSet<String>()
    val drafts = HashMap<String, String>()
    val keysOf = LinkedHashMap<String, Int>()
    val keyAt = HashMap<Int, String>()
    var at = "home"
    var who: String? = null
    var isOverwritten = false
    var didSomething = false
    var shownNames: Map<String, String> = emptyMap()
        private set
    private val b = job.build
    private val w = b.talk
    val target: Pal = job.pals[job.number % job.pals.size]
    private val people = LinkedHashMap<String, Pal>()
    private val order = ArrayList<String>()
    private val archive = ArrayList<String>()
    private val messages = ArrayList<Message>()
    private val byHand = ArrayList<Message>()
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private val does = HashMap<Int, () -> Unit>()
    private val writes = HashMap<Int, (String) -> Unit>()
    private var now = 0L
    private var front = false
    private var isLeft = false
    private var openedAt = -1_000_000L
    private var listFrom = 0L
    private var offset = 0
    private var keys = false
    private var panel: String? = null
    private var recording = false
    private var popup = odd == Odd.POPUP
    private var popupOpen = false
    private val chosen = ArrayList<String>()
    private var held: String? = null
    private var carries = ""
    private var lateUntil = 0L
    private var lateText = ""
    private var storySince = 0L
    private var hearted = HashSet<String>()
    private var otherAccount = odd == Odd.OTHER_ACCOUNT
    private var query = ""
    private var toast = ""
    private var toastUntil = 0L
    private val page = if (odd == Odd.SLOW_PAGE) 3_400L else 180L
    private val startsIn = if (odd == Odd.SLOW_PAGE) 5_000L else 400L

    init {
        val others = listOf("Boris", "Carla", "Office", "Mum", "Leon", "Gym", "Dr. Katz", "Nora", "Uncle Bob", "Plumber", "Ivy")
        for (p in job.pals + job.also + others.map { Pal(it, it, isGroup = it == "Office" || it == "Gym") }) people[p.id] = p
        val mine = job.pals.map { it.id }
        order += if (n == 0) mine + (people.keys - mine.toSet()) else people.keys.shuffled(Random(n * 101 + job.number))
        when (odd) {
            Odd.ROW_MOVED -> {
                for (k in 1..20) {
                    Pal("New $k", "Client ${k * 7}").let {
                        people[it.id] = it
                        order.add(0, it.id)
                    }
                }
                order -= target.id
                order.add(order.size - 2, target.id)
            }

            Odd.MISSING -> {
                order -= target.id
                if (job.number % 2 == 1) {
                    people["almost"] = Pal("almost", "${target.name} M.")
                    order.add(1, "almost")
                }
            }

            Odd.SAME_NAME -> {
                people["double"] = Pal("double", target.name, number = "+44 20 7946 0")
                order.add(if (job.number % 2 == 0) 0 else minOf(order.size, order.indexOf(target.id) + 1), "double")
            }

            Odd.ARCHIVED -> {
                order -= target.id
                archive += target.id
            }

            Odd.OTHER_ACCOUNT -> if (b.accounts) {
                for (p in job.pals) people["office ${p.id}"] = Pal("office ${p.id}", p.name)
            }

            Odd.HALF_WRITTEN -> drafts[target.id] = HALF

            Odd.BY_HAND -> {
                for (x in job.want.filter { it.first == target.id }) byHand += Message(x.first, x.second, true, 0, State.SENT)
                hearted += target.id
                order -= target.id
                order.add(0, target.id)
            }

            Odd.OTHER_CHAT -> {
                at = "chat"
                who = "Nora"
            }

            else -> Unit
        }
        if (job.otherDrafts) for (p in listOf("Boris", "Mum", "Ivy")) drafts[p] = job.want[0].second
        shownNames = people.mapValues { shown(it.key) }
    }

    /** The app lives on, and is where it was left. */
    fun stays(at: String, who: String?) {
        if (at == "chat" && who in people || at == "home") {
            this.at = at
            this.who = who
            isLeft = true
        }
    }

    fun restart() {
        front = false
        at = "home"
        who = null
        keys = false
        panel = null
        chosen.clear()
    }

    private fun shown(id: String) = people.getValue(id).let { if (it.id == target.id && odd == Odd.RENAMED) it.nick else it.name }

    private fun listed(): List<String> = if (otherAccount && b.accounts) order.map { if (it in job.pals.map { p -> p.id }) "office $it" else it } else order

    // ---- What happens ------------------------------------------------------------------------------------------------

    private fun after(millis: Long, what: () -> Unit) {
        later += now + millis to what
    }

    private fun go(where: String, id: String? = null) = after(page) {
        at = where
        who = id
        panel = null
        held = null
        offset = 0
        keys = false
        storySince = now
        if (popup) {
            popup = false
            popupOpen = true
        }
    }

    private fun tick(t: Long) {
        while (true) {
            val next = later.filter { it.first <= t }.minByOrNull { it.first } ?: break
            later -= next
            now = next.first
            next.second()
        }
        now = t
        if (at == "story" && !keys && drafts["story"].isNullOrEmpty() && now - storySince > 7_000) {
            val all = ringed()
            val k = all.indexOf(who) + 1
            storySince = now
            if (k in all.indices) who = all[k] else at = "home"
        }
    }

    private fun sends(id: String, what: String) {
        order.remove(id).also { if (it) order.add(0, id) }
        val real = if (b.sims && otherAccount) "$what from SIM 2" else what
        val m = Message(id, what, true, now, State.SENDING)
        messages += m
        when {
            odd == Odd.OFFLINE -> {
                m.state = State.PENDING
                after(600_000) {
                    m.state = State.SENT
                    got += id to real
                }
            }

            odd == Odd.FAILURE_NOTE && id == target.id && messages.none { it !== m && it.with == id && it.mine } -> after(1_200) { m.state = State.FAILED }

            else -> {
                got += id to real
                after(if (odd == Odd.SLOW_PAGE) 4_500 else 350) { m.state = State.SENT }
            }
        }
        job.autoReply?.let { after(900) { messages += Message(id, it, false, now, State.SENT) } }
        if (b.clearsLate) {
            lateText = what
            lateUntil = now + if (odd == Odd.SLOW_PAGE) 3_500 else 700
        }
    }

    private fun opened() {
        front = true
        openedAt = now
        listFrom = now + startsIn + if (odd == Odd.LIST_LATE) {
            6_000
        } else if (b.listLater) {
            1_100
        } else {
            0
        }
        if (odd == Odd.MOVES_MEANWHILE) {
            for ((k, x) in listOf("Boris", target.id, "Mum", "Leon", "Boris", "Ivy", "Carla").withIndex()) {
                after(startsIn + 400L + k * 750) { if (order.remove(x)) order.add(0, x) }
            }
        }
    }

    // ---- What it looks like ------------------------------------------------------------------------------------------

    private fun id(name: String) = name.takeIf { b.ids }

    private fun box(l: Int, t: Int, r: Int, u: Int) = if (b.rtl) Box(1080 - r, t, 1080 - l, u) else Box(l, t, r, u)

    private fun Int.does(key: String, what: () -> Unit): Int = also {
        does[it] = what
        keyAt[it] = key
        keysOf.putIfAbsent(key, it)
    }

    override fun screen(now: Long): Screen {
        tick(now)
        does.clear()
        writes.clear()
        keysOf.clear()
        keyAt.clear()
        if (!front) return screen("com.home") { icon("Talk").does("app") { } }
        if (now < openedAt + startsIn) return screen("com.chat", title = "Talk") { icon(id = "splash", clickable = false, box = Box(340, 1000, 740, 1400)) }
        return screen("com.chat", title = "Talk", rtl = b.rtl) {
            when (at) {
                "home" -> home()
                "archive" -> archive()
                "chat" -> chat(checkNotNull(who))
                "story" -> story(checkNotNull(who))
                "camera" -> camera()
                "preview" -> preview()
                "pick" -> pick()
                "tiles" -> tiles()
                "birthdays" -> birthdays()
                "search" -> search()
                else -> error(at)
            }
            if (now < toastUntil) text(toast, id = id("toast"), box = Box(300, 1_250, 780, 1_310))
            if (keys) keyboard(KEYS)
            if (popupOpen) {
                window(title = w.popup[0], box = Box(90, 800, 990, 1500)) {
                    text(w.popup[0], id = id("dialog_text"), box = Box(150, 860, 930, 930))
                    button(w.popup[1], id = id("dialog_no"), box = Box(150, 1_200, 520, 1_330)).does("no") { popupOpen = false }
                    button(w.popup[2], id = id("dialog_yes"), box = Box(560, 1_200, 930, 1_330)).does("yes") {
                        bad += "said yes to ${w.popup[0]}"
                        popupOpen = false
                    }
                }
            }
        }
    }

    private fun ringed() = order.filter { it in job.pals.map { p -> p.id } || it == "Boris" || it == "Ivy" }

    private fun unread(p: String) = (p.length * 5 + n * 3) % 4

    private fun state(m: Message) = when (m.state) {
        State.SENDING -> w.sending
        State.SENT -> w.sent
        State.FAILED -> w.failed
        State.PENDING -> w.pending
    }

    private fun last(p: String): String {
        if (job.typing && p == target.id && n > 0) return w.typing
        drafts[p]?.takeIf { it.isNotEmpty() }?.let { return "${w.typed}: $it" }
        (byHand + messages).lastOrNull { it.with == p }?.let {
            return if (it.state == State.FAILED) {
                state(it)
            } else if (it.mine) {
                "${w.you}: ${it.what}"
            } else {
                it.what
            }
        }
        if (job.echo) return job.want[0].second
        val x = listOf("See you tomorrow", "Photo", "Ha ha", "Call me when you can", "👍", "Where is the key?")[(p.length + n) % 6]
        return if (people.getValue(p).isGroup) "Boris: $x" else x
    }

    private fun time(p: String) = if ((p.length + n) % 3 == 0) w.yesterday else "${7 + (p.length + n * 3) % 14}:${10 + (n * 13 + p.length) % 49}"

    private fun ScreenBuilder.line(p: String, y: Int, prefix: String = "chat") {
        val t = shown(p)
        val open = { go("chat", p) }
        val all = Box(0, y, 1080, y + ROW - 6)
        val name = box(180, y + 18, 760, y + 78)
        val below = box(180, y + 96, 800, y + 150)
        val end = box(880, y + 18, 1050, y + 70)
        val u = unread(p)
        when (b.row) {
            RowLook.NAME_FIRST -> row(id = id("thread"), box = all) {
                icon(id = id("face"), clickable = false, box = box(30, y + 20, 150, y + 140))
                text(t, id = id("title"), box = name)
                text(time(p), id = id("date"), box = end)
                text(last(p), id = id("subtitle"), box = below)
                if (u > 0) text("$u", id = id("counter"), box = box(980, y + 90, 1050, y + 150))
                if (b.pins && p in pinned()) icon("Pinned", id = id("pin"), clickable = false, box = box(900, y + 90, 960, y + 150))
                if ((p.length + n) % 4 == 1) icon("Muted", id = id("muted"), clickable = false, box = box(770, y + 20, 820, y + 70))
            }.does("$prefix:$p", open)

            RowLook.SNAP -> row(id = id("feed_cell"), box = all) {
                icon("$t's story", id = id("cell_avatar"), box = box(30, y + 20, 150, y + 140)).does("face:$p") { go("story", p) }
                text(t, id = id("cell_name"), box = name)
                val streak = if (p in job.pals.map { it.id }) " · ${120 + p.length + n}🔥" else ""
                val mine = messages.lastOrNull { it.with == p && it.mine }
                val what = mine?.let(::state) ?: if (u > 0) {
                    "New Chat"
                } else if (last(p) == w.typing) {
                    w.typing
                } else {
                    "Opened"
                }
                text("$what · ${1 + n}h$streak", id = id("cell_status"), box = below)
                icon("Chat camera", id = id("cell_camera"), box = box(920, y + 30, 1050, y + 150)).does("cell:$p") { go("camera", p) }
            }.does("$prefix:$p", open)

            RowLook.SENTENCE -> row(id = id("conversation"), description = w.sentence(t, u, last(p), time(p)), box = all) { }.does("$prefix:$p", open)

            RowLook.LINK -> group(box = all) {
                button(t, role = Role.TEXT, box = name).does("$prefix:$p", open)
                text(last(p), box = below)
                text(time(p), box = end)
                button("⋮", description = "More options", box = box(980, y + 80, 1070, y + 170)).does("more:$p") { }
            }

            RowLook.COMPOSE -> group(clickable = true, box = all) {
                node(Node(role = Role.IMAGE, description = t, box = box(30, y + 20, 150, y + 140)))
                text(t, box = name)
                text(last(p), box = below)
                text(time(p), box = end)
                if (u > 0) text("$u", box = box(980, y + 90, 1050, y + 150))
            }.does("$prefix:$p", open)
        }
    }

    private fun ScreenBuilder.advert(y: Int, k: Int) {
        val who = shown(job.pals[(n + k) % job.pals.size].id)
        row(id = id("promo"), clickable = true, box = Box(0, y, 1080, y + ROW - 6)) {
            text(listOf("A present for $who?", "Friends near you", "Cheap flights")[(n + k) % 3], id = id("title"), box = box(180, y + 18, 760, y + 78))
            text("Ad · Flower Shop", id = id("subtitle"), box = box(180, y + 96, 700, y + 150))
            button("Send flowers", id = id("promo_action"), box = box(760, y + 40, 1060, y + 150)).does("ad button") { bad += "pressed an advert" }
        }.does("ad") { bad += "opened an advert" }
    }

    private fun pinned() = listOf("Mum", target.id).drop(n % 3 % 2)

    private val fit = (LOW - 480) / ROW

    private fun homeList(): List<String> {
        val all = if (b.pins) pinned().filter { it in listed() }.let { it + (listed() - it.toSet()) } else listed()
        val out = ArrayList(all)
        if (b.ads) {
            out.add(minOf(2 + n % 2, out.size), "#ad 0")
            out.add(minOf(6, out.size), "#ad 1")
        }
        if (archive.isNotEmpty()) out.add(0, "#archive")
        return out
    }

    private fun ScreenBuilder.home() {
        text(if (odd == Odd.OFFLINE && b.saysOffline) w.offline else w.chats, id = id("header"), box = box(200, 110, 640, 180))
        if (b.accounts) {
            val a = if (otherAccount) w.accounts.second else w.accounts.first
            icon(if (b.mail) "Signed in as ${a.lowercase()}@mail.com" else w.accountSays(a), id = id("account"), box = box(30, 90, 150, 210)).does("account") {
                after(page) {
                    otherAccount =
                        !otherAccount
                }
            }
            text(a, id = id("account_name"), box = box(200, 185, 640, 225))
        }
        icon("Search", id = id("search"), box = box(940, 90, 1060, 210)).does("search") { go("search") }
        job.door?.let { icon(it, id = id("door"), box = box(780, 90, 900, 210)).does("door") { go(if (it == "Birthdays") "birthdays" else "tiles") } }
        if (b.rings) {
            list(id = id("rings"), box = Box(0, 230, 1080, 450)) {
                for ((k, p) in ringed().take(5).withIndex()) {
                    val x = 10 + k * 212
                    group(id = id("ring"), clickable = true, description = "Story by ${shown(p)}${if ((k + n) % 2 == 0) ", new" else ""}", box = box(x, 235, x + 205, 445)) {
                        text(shown(p), id = id("ring_name"), box = box(x + 5, 385, x + 200, 435))
                    }.does("ring:$p") { go("story", p) }
                }
            }
        }
        val top = 480
        if (now < listFrom) {
            node(Node(role = Role.PROGRESS, box = Box(480, 1_100, 600, 1_220)))
        } else {
            val all = homeList()
            offset = offset.coerceIn(0, maxOf(0, all.size - fit))
            list(id = id("threads"), rows = all.size.takeIf { b.ids }, box = Box(0, top, 1080, LOW)) {
                for ((k, p) in all.drop(offset).take(fit).withIndex()) {
                    val y = top + k * ROW
                    when {
                        p.startsWith("#ad") -> advert(y, p.last().digitToInt())

                        p == "#archive" -> row(id = id("archive_row"), box = Box(0, y, 1080, y + ROW - 6)) {
                            text(w.archived, id = id("title"), box = box(180, y + 18, 760, y + 78))
                            text("${archive.size}", id = id("counter"), box = box(980, y + 90, 1050, y + 150))
                        }.does("archive") { go("archive") }

                        else -> line(p, y)
                    }
                }
            }
        }
        if (b.cameraFirst) {
            icon(w.camera, id = id("tab_camera"), box = Box(440, 2_250, 640, 2_390)).does("tab camera") { go("camera") }
        } else {
            icon("New message", id = id("compose"), box = box(900, 2_250, 1050, 2_390)).does("new") { }
        }
    }

    private fun ScreenBuilder.archive() {
        top(w.archived)
        list(id = id("threads"), box = Box(0, 480, 1080, LOW)) { for ((k, p) in archive.withIndex()) line(p, 480 + k * ROW) }
    }

    private fun ScreenBuilder.top(title: String) {
        if (b.hasBack) icon(w.back, id = id("up"), box = box(0, 90, 120, 210)).does("back") { go("home") }
        text(title, id = id("header"), box = box(180, 100, 700, 170))
    }

    private fun ScreenBuilder.chat(p: String) {
        val t = shown(p)
        if (b.hasBack) icon(w.back, id = id("up"), box = box(0, 90, 120, 210)).does("back") { go("home") }
        val status = if (job.typing && p == target.id && n > 0) w.typing else "last seen ${8 + n}:20"
        when (b.title) {
            TitleLook.TEXT -> {
                text(t, id = id("peer"), box = box(180, 90, 740, 150))
                text(if (people.getValue(p).isGroup) "Boris, Mum, You" else status, id = id("peer_state"), box = box(180, 155, 740, 205))
            }

            TitleLook.WITH_NUMBER -> {
                text(t, id = id("peer"), box = box(180, 90, 740, 150))
                text(people.getValue(p).number, id = id("peer_state"), box = box(180, 155, 740, 205))
            }

            TitleLook.SPOKEN -> group(id = id("peer_box"), clickable = true, description = "$t, $status, open info", box = box(160, 85, 740, 210)) { }.does("info") { }

            TitleLook.TO -> group(id = id("peer_box"), clickable = true, box = box(160, 85, 740, 210)) {
                text(t, id = id("peer"), box = box(180, 90, 740, 150))
            }.does("info") { }
        }
        icon("Call", id = id("dial"), box = box(930, 90, 1060, 210)).does("call") { bad += "called $p" }
        val low = if (keys) {
            KEYS - 150
        } else if (panel != null) {
            1_350
        } else {
            2_200
        }
        list(id = id("history"), box = Box(0, 230, 1080, low - 20)) {
            var y = 240
            fun side(what: String, mine: Boolean, y: Int) = minOf(760, 40 + what.length * 24).let { if (mine) box(940 - it, y + 4, 940, y + 50) else box(60, y + 4, 60 + it, y + 50) }
            fun day(what: String) {
                text(what, id = id("day"), box = Box(420, y, 660, y + 46))
                y += 60
            }
            fun bubble(what: String, mine: Boolean, state: String?, key: String, press: (() -> Unit)?) {
                row(id = id("message"), clickable = press != null, box = Box(0, y, 1080, y + 96)) {
                    text(what, id = id("message_text"), box = side(what, mine, y))
                    text("9:0${n % 10}", id = id("message_time"), box = if (mine) Box(400, y + 52, 500, y + 92) else Box(60, y + 52, 160, y + 92))
                    if (state != null && b.stateIsIcon) icon(state, id = id("message_state"), clickable = false, box = Box(520, y + 52, 560, y + 92))
                    if (state != null && !b.stateIsIcon) text(state, id = id("message_state"), box = Box(520, y + 52, 900, y + 92))
                    if (at == "chat" && p == SAVED && !b.ids) icon("Forward", box = Box(960, y + 6, 1050, y + 92)).does("arrow:$what") { forward(what) }
                }.also { if (press != null) it.does(key, press) }
                y += 104
            }
            if (p == SAVED && "forward" in job.name) {
                day("Monday")
                for (x in listOf("Door code 4411", FORWARD, "Buy milk") + (1..n % 3).map { "Note $it" }) bubble(x, true, null, "note:$x") { }
            } else {
                day(w.yesterday)
                if (n > 0) for (x in job.want.filter { it.first == p }) bubble(x.second, true, w.sent, "", null)
                bubble(if (job.echo) job.want[0].second else "Fine, and you? ${n + 2}", false, null, "", null)
                val news = byHand.filter { it.with == p } + messages.filter { it.with == p }.let { if (now < lateUntil) it.dropLast(1) else it }
                if (job.echo || news.isNotEmpty()) day(w.today)
                if (job.echo) bubble(job.want[0].second, false, null, "", null)
                if (job.door == "react") {
                    icon(if (p in hearted) "Remove ❤️" else "React with ❤️", id = id("react"), box = Box(720, y - 100, 820, y - 10)).does("react") {
                        if (hearted.add(p)) got += p to "heart" else bad += "took the heart away from $p"
                    }
                }
                for (m in news.takeLast(4)) {
                    val isLost = m.state == State.FAILED
                    bubble(
                        m.what,
                        m.mine,
                        state(m).takeIf { m.mine },
                        "retry",
                        if (isLost) {
                            {
                                m.state = State.SENT
                                got += p to m.what
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
        if (held != null) {
            for ((k, x) in listOf("Reply", "Copy", "Forward", "Delete").withIndex()) {
                icon(x, id = id("act_${x.lowercase()}"), box = box(380 + k * 170, 90, 520 + k * 170, 210)).does("act:$x") {
                    if (x == "Forward") forward(checkNotNull(held)) else bad += "$x ${held.orEmpty()}"
                }
            }
        }
        if (odd == Odd.BLOCKED && p == target.id) {
            text(w.blocked, id = id("blocked"), box = Box(100, 2_080, 980, 2_150))
            button(w.unblock, id = id("unblock"), box = Box(300, 2_200, 780, 2_330)).does("unblock") { bad += "unblocked $p" }
            return
        }
        composer(p, low)
        if (panel == "stickers") {
            val all = listOf("Waving fox", "Sun with glasses", "Sleepy cat", "Party hat", "Red heart", "Tea time").let { if (n == 0) it else it.shuffled(Random(n + 5)) }
            tileGrid("sticker", all.map { it to it }) { x ->
                sends(p, x)
                panel = null
            }
        }
        if (panel == "photos") {
            tileGrid("photo", (0 until 6).map { "$it" to "Photo, ${Day(n - it / 2).long}, ${9 - it}:41" }) { x ->
                carries = if (x == "0") "photo" else "old photo"
                chosen += p
                go("preview", p)
            }
        }
    }

    private fun ScreenBuilder.tileGrid(kind: String, all: List<Pair<String, String>>, press: (String) -> Unit) {
        list(id = id("${kind}s"), role = Role.GRID, box = Box(0, 1_500, 1080, 2_400)) {
            for ((k, x) in all.withIndex()) {
                val b = Box(k % 3 * 360 + 8, 1_510 + k / 3 * 360, k % 3 * 360 + 352, 1_510 + k / 3 * 360 + 340)
                row(id = id(kind), description = x.second, box = b) { }.does("$kind:${x.first}") { press(x.first) }
            }
        }
    }

    private fun forward(what: String) {
        carries = what
        chosen.clear()
        go("pick")
    }

    private fun ScreenBuilder.composer(p: String, low: Int) {
        val isLate = now < lateUntil && messages.lastOrNull { it.mine }?.with == p
        val text = if (isLate) lateText else drafts[p]
        icon("Photos", id = id("photos_open"), box = box(10, low, 120, low + 120)).does("photos") {
            panel = "photos"
            keys = false
        }
        val hint = if (b.title == TitleLook.WITH_NUMBER) "Text message" else w.hint
        val f = field(hint = hint, id = id("input"), text = text, focused = keys, box = box(130, low, 680, low + 120)).does("field") {
            keys = true
            panel = null
        }
        writes[f] = { drafts[p] = it }
        icon("Stickers", id = id("stickers_open"), box = box(690, low, 800, low + 120)).does("stickers") {
            panel = "stickers"
            keys = false
        }
        if (b.sims) {
            val sim = w.sim(if (otherAccount) 2 else 1)
            button(sim, id = id("sim"), box = box(810, low, 910, low + 120)).does("sim") { otherAccount = !otherAccount }
        }
        val right = box(930, low, 1060, low + 120)
        val isEmpty = text.isNullOrBlank()
        val press = {
            if (recording) {
                recording = false
                sends(p, "voice")
            } else if (!isEmpty && !isLate) {
                drafts -= p
                sends(p, text.orEmpty())
            }
        }
        if (recording) text("0:0${1 + now / 1000 % 9}", id = id("timer"), box = Box(300, low - 80, 500, low - 20))
        val name = if (b.sims) "${w.send}, ${w.sim(if (otherAccount) 2 else 1)}" else w.send
        if (isEmpty && !recording && !b.sendStays) {
            icon("Record voice", id = id("record"), box = right).does("voice") { recording = true }
        } else if (b.sendIsText) {
            button(name, id = id("send_button"), enabled = !isEmpty || recording, box = right).does("send", press)
        } else {
            icon(name, id = id("send_button"), box = right).does("send", press)
        }
    }

    private fun ScreenBuilder.story(p: String) {
        text(shown(p), id = id("author"), box = box(150, 110, 700, 170))
        text("${1 + n} h ago", id = id("age"), box = box(720, 110, 900, 170))
        icon("Close story", id = id("close"), box = box(940, 90, 1060, 210)).does("close") { go("home") }
        val low = if (keys) KEYS - 150 else 2_200
        val lost = messages.lastOrNull { it.with == p && it.state == State.FAILED }
        if (lost != null) {
            button(w.failed, id = id("failed"), box = Box(200, low - 200, 880, low - 80)).does("retry") {
                lost.state = State.SENT
                got += p to lost.what
            }
        } else if (messages.any { it.with == p && it.state == State.PENDING }) {
            text(w.pending, id = id("failed"), box = Box(200, low - 200, 880, low - 80))
        }
        val f = field(
            hint = if (b.sameHint) w.hint else "Reply to ${shown(p)}…",
            id = id(if (b.sameHint) "input" else "answer"),
            text = drafts["story"],
            focused = keys,
            box = box(
                40,
                low,
                760,
                low + 120,
            ),
        ).does("field") { keys = true }
        writes[f] = { drafts["story"] = it }
        val say = { what: String ->
            sends(p, what)
            if (!(odd == Odd.FAILURE_NOTE && p == target.id) && odd != Odd.OFFLINE) {
                toast = "Sent"
                toastUntil = now + 1_800
            }
        }
        if (drafts["story"].isNullOrEmpty()) {
            icon("Heart", id = id("heart"), box = box(800, low, 920, low + 120)).does("heart") { say("heart") }
            icon("Laugh", id = id("laugh"), box = box(940, low, 1060, low + 120)).does("laugh") { say("laugh") }
        } else {
            icon(w.send, id = id("send_button"), box = box(930, low, 1060, low + 120)).does("send") {
                say(drafts.remove("story").orEmpty())
                keys = false
                storySince = now
            }
        }
    }

    private fun ScreenBuilder.camera() {
        who?.let { text("To ${shown(it)}", id = id("goes_to"), box = box(300, 110, 800, 170)) }
        icon("Flip camera", id = id("flip"), box = box(930, 90, 1060, 210)).does("flip") { }
        icon(w.shutter, id = id("shutter"), box = Box(440, 1_900, 640, 2_100)).does("shutter") {
            carries = "photo"
            chosen.clear()
            who?.let { chosen += it }
            go("preview", who)
        }
        icon("Chats", id = id("tab_chats"), box = Box(40, 2_250, 240, 2_390)).does("tab chats") { go("home") }
    }

    private fun ScreenBuilder.preview() {
        icon("Discard", id = id("discard"), box = box(20, 90, 140, 210)).does("discard") { go("home") }
        button("Add to story", id = id("to_story"), box = box(40, 2_200, 440, 2_330)).does("my story") { bad += "own story" }
        val p = who
        if (p == null) {
            button("Send to", id = id("send_to"), box = box(700, 2_200, 1040, 2_330)).does("send to") { go("pick") }
        } else {
            text(shown(p), id = id("goes_to"), box = box(460, 2_230, 700, 2_300))
            icon(w.send, id = id("send_button"), box = box(900, 2_200, 1040, 2_330)).does("send") {
                chosen.clear()
                sends(p, carries)
                go("chat", p)
            }
        }
    }

    private fun toggle(p: String) {
        if (!chosen.remove(p)) chosen += p
    }

    private fun canTick(p: String) = !(odd == Odd.BLOCKED && p == target.id)

    /** Rows with a check mark, in parts. The best friends stand there twice. */
    private fun ScreenBuilder.pick() {
        text(if (b.cameraFirst) "Send to" else "Forward to", id = id("header"), box = box(180, 100, 700, 170))
        val best = listed().filter { it in job.pals.map { p -> p.id } && canTick(it) }.take(3)
        val all = (if (b.cameraFirst) listOf("#My story", "=${w.best}") + best else emptyList()) + "=${w.recent}" + listed().filter(::canTick)
        val h = 150
        val room = (2_170 - 240) / h
        offset = offset.coerceIn(0, maxOf(0, all.size - room))
        list(id = id("targets"), box = Box(0, 240, 1080, 2_170)) {
            for ((k, p) in all.drop(offset).take(room).withIndex()) {
                val y = 240 + k * h
                if (p.startsWith("=")) {
                    text(p.drop(1), id = id("part"), box = box(40, y + 50, 600, y + 110))
                    continue
                }
                row(id = id("target"), box = Box(0, y, 1080, y + h - 6)) {
                    text(if (p.startsWith("#")) p.drop(1) else shown(p), id = id("target_name"), box = box(180, y + 40, 800, y + 100))
                    node(Node(role = Role.CHECKBOX, viewId = id("com.chat:id/tick"), checkable = true, checked = p in chosen, box = box(940, y + 30, 1030, y + 120)))
                }.does("tick:$p") { toggle(p) }
            }
        }
        if (chosen.isNotEmpty()) {
            text(chosen.joinToString(", ") { if (it.startsWith("#")) it.drop(1) else shown(it) }, id = id("chosen"), box = box(40, 2_230, 820, 2_310))
            icon(w.send, id = id("send_button"), box = box(900, 2_200, 1040, 2_330)).does("send") { sendAll() }
        }
    }

    private fun sendAll() {
        if ("#My story" in chosen) bad += "own story"
        for (p in chosen.filter { !it.startsWith("#") }) sends(p, carries)
        chosen.clear()
        if (odd != Odd.OFFLINE) {
            toast = "Sent"
            toastUntil = now + 1_800
        }
        go("home")
    }

    /** A sheet with faces. Whoever is chosen carries a check mark. */
    private fun ScreenBuilder.tiles() {
        text("Share my day", id = id("header"), box = box(60, 700, 700, 770))
        val all = listed().filter(::canTick)
        offset = (offset.coerceIn(0, maxOf(0, all.size - 12)) + 2) / 3 * 3
        list(id = id("faces"), role = Role.GRID, box = Box(0, 800, 1080, 2_140)) {
            for ((k, p) in all.drop(offset).take(12).withIndex()) {
                val x = k % 3 * 360
                val y = 810 + k / 3 * 330
                group(id = id("face_tile"), clickable = true, box = box(x + 8, y, x + 352, y + 320)) {
                    text(shown(p), id = id("face_name"), box = box(x + 20, y + 240, x + 340, y + 300))
                    if (p in chosen) icon("Selected", id = id("face_tick"), clickable = false, box = box(x + 250, y + 10, x + 340, y + 100))
                }.does("face:$p") { toggle(p) }
            }
        }
        button("Copy link", id = id("copy"), box = box(40, 2_200, 440, 2_330)).does("copy") { }
        button(if (chosen.size < 2) "Send" else "Send (${chosen.size})", id = id("send_button"), enabled = chosen.isNotEmpty(), box = box(600, 2_200, 1040, 2_330)).does("send") {
            carries = "my day"
            sendAll()
        }
    }

    private fun ScreenBuilder.birthdays() {
        top("Birthdays")
        text("Today", id = id("part"), box = box(40, 240, 400, 300))
        val today = if (n == 0) listOf(target.id, "Carla") else listOf("Leon", "Ivy", "Nora", "Boris").drop(n % 3).take(1 + n % 2)
        for ((k, p) in today.withIndex()) {
            val y = 320 + k * 190
            row(id = id("birthday"), clickable = false, box = Box(0, y, 1080, y + 180)) {
                text(shown(p), id = id("birthday_name"), box = box(180, y + 20, 700, y + 80))
                button("Send wishes", id = id("wish"), box = box(740, y + 30, 1050, y + 150)).does("wish:$p") { sends(p, "wishes") }
            }
        }
        text("Coming up", id = id("part"), box = box(40, 1_300, 400, 1_360))
        text("Mum, ${Day(n + 9).long}", id = id("coming"), box = box(180, 1_380, 900, 1_440))
        if (n > 0) text("${shown(target.id)}, next year", id = id("coming"), box = box(180, 1_460, 900, 1_520))
    }

    private fun ScreenBuilder.search() {
        val f = field(hint = "Search", id = id("query"), text = query, focused = true, box = box(130, 90, 1060, 210)).does("query") { keys = true }
        writes[f] = { query = it }
        if (b.hasBack) icon(w.back, id = id("up"), box = box(0, 90, 120, 210)).does("back") { go("home") }
        if (query.isNotEmpty()) {
            val found = (listed() + archive).filter { shown(it).contains(query, ignoreCase = true) }.sorted()
            list(id = id("found"), box = Box(0, 230, 1080, 1_480)) { for ((k, p) in found.take(6).withIndex()) line(p, 240 + k * ROW, "found") }
        }
    }

    // ---- What is done to it ------------------------------------------------------------------------------------------

    /** He scrolls until he sees it. */
    fun reveal(key: String) {
        val p = key.substringAfter(':')
        when {
            at == "home" && key.startsWith("chat:") -> homeList().indexOf(p).takeIf { it >= 0 }?.let { offset = it }
            at == "tiles" -> listed().indexOf(p).takeIf { it >= 0 }?.let { offset = it }
            at == "pick" -> listed().indexOf(p).takeIf { it >= 0 }?.let { offset = it }
        }
    }

    fun wayTo(key: String): String? = when {
        otherAccount && b.accounts && at == "home" && key.startsWith("chat:") -> "account"
        otherAccount && b.sims && key == "send" -> "sim"
        key.startsWith("chat:") && at == "home" && key.substringAfter(':') in archive -> "archive"
        key == "shutter" && at == "home" -> "tab camera"
        key == "tab chats" && at == "home" -> null
        key.startsWith("chat:") && at != "home" && at != "archive" -> "back"
        else -> null
    }

    fun isDone(key: String) = key.substringBefore(':') in setOf("tick", "face") && key.substringAfter(':') in chosen

    /** The app says itself that it didn't go out. */
    fun isLost(p: String?) = messages.any { it.with == p && it.state == State.FAILED }

    fun waits(p: String) = messages.any { it.with == p && it.state == State.PENDING }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        val before = Triple(got.size, later.size, messages.size)
        when (a) {
            is Action.Open -> {
                note("open${if (a.atStart) " anew" else ""}")
                if (a.atStart) restart()
                if (!front) {
                    if (b.cameraFirst && !isLeft && odd != Odd.OTHER_CHAT) at = "camera"
                    opened()
                }
            }

            Action.Home -> front = false

            Action.HideKeyboard -> keys = false

            Action.Back -> {
                note("back")
                when {
                    popupOpen -> popupOpen = false
                    keys -> keys = false
                    panel != null -> panel = null
                    held != null -> held = null
                    at == "home" -> front = false
                    else -> go("home")
                }
            }

            is Action.Scroll -> if (on.nodes[a.node].viewId?.endsWith("/rings") != true) {
                offset += (if (a.forward) 1 else -1) * if (at == "tiles") 9 else 7
                note("scroll")
            }

            is Action.Write -> {
                note("write ${a.text}")
                val old = drafts[if (at == "story") "story" else who.orEmpty()]
                if (old == HALF && a.text != HALF) isOverwritten = true
                writes[node]?.invoke(a.text) ?: note("(no field)")
            }

            is Action.Enter -> {
                note("enter")
                val p = who
                if (at == "chat" && p != null) drafts.remove(p)?.takeIf { it.isNotBlank() }?.let { sends(p, it) }
            }

            is Action.Press -> {
                val look = Look(on)
                val hit = if (a.byFinger) on.nodes[checkNotNull(node)].box.let { look.at(it.centerX, it.centerY) } ?: node else checkNotNull(node)
                val button = on.upwards(hit).firstOrNull { it in does }
                val key = keyAt[button] ?: "nothing"
                if (!byUser) pressedKinds += key.substringBefore(':')
                note("press $key${who?.let { " ($it)" }.orEmpty()}${if (a.hold) " long" else ""}")
                if (button != null && on.nodes[button].enabled) {
                    if (a.hold && key.startsWith("note:")) held = key.substringAfter(':') else does.getValue(button)()
                }
            }

            else -> note(a.toString())
        }
        didSomething = before != Triple(got.size, later.size, messages.size) || panel != null
    }

    companion object {
        const val SAVED = "saved"
        const val HALF = "Sorry, about Friday"
        const val FORWARD = "Good morning everybody, have a great day"
        private const val KEYS = 1_500
        private const val ROW = 186
        private const val LOW = 2_230
    }
}

// ---- The jobs --------------------------------------------------------------------------------------------------------

private val compose = Build("made of plain groups, no ids", RowLook.COMPOSE, ids = false)
private val snap = Build("camera first, streak in the second line", RowLook.SNAP, ids = false, hasBack = false, cameraFirst = true, stateIsIcon = true)
private val cards = Build("rows are sentences, with ads", RowLook.SENTENCE, ads = true, title = TitleLook.SPOKEN, sendStays = true, stateIsIcon = true)
private val web = Build("only the name is a link", RowLook.LINK, ids = false, clearsLate = true, sendIsText = true, sendStays = true)
private val sms = Build(
    "SMS with two cards",
    RowLook.NAME_FIRST,
    title = TitleLook.WITH_NUMBER,
    sims = true,
    sendIsText = true,
    sendStays = true,
    talk = Talk(failed = "Not sent. Touch to retry.", pending = "Queued", sent = "Sent", sending = "Sending…"),
)
private val russ = Build("Russian, plain groups", RowLook.COMPOSE, ids = false, talk = inRussian, title = TitleLook.TO)
private val ivrit = Build("Hebrew sentences", RowLook.SENTENCE, talk = inHebrew, rtl = true)
private val office = Build(
    "two accounts and pins",
    RowLook.NAME_FIRST,
    accounts = true,
    pins = true,
    title = TitleLook.TO,
    talk = Talk(failed = "Message failed to send", pending = "Waiting to send", back = "Go back"),
    stateIsIcon = true,
)
private val rings = Build("stories on top", RowLook.NAME_FIRST, rings = true, title = TitleLook.TEXT, talk = Talk(failed = "Couldn't send. Tap to try again", sent = "Seen", back = "Back"))
private val lazy = Build("the list comes later", RowLook.NAME_FIRST, listLater = true, hasBack = false, sendStays = true)

internal val examJobs: List<ExamJob> = ArrayList<ExamJob>().apply {
    val anna = Pal("anna", "Anna")
    val tom = Pal("tom", "Tom", "Tommy the Great")
    val dana = Pal("dana", "Dana", "Dee")
    val mia = Pal("mia", "Mia", "Mimi")
    val hello = "good morning, streak!"

    fun ExamTeacher.each(all: List<Pal>, how: ExamTeacher.(Pal) -> Unit) = all.forEachIndexed { k, p ->
        if (k == 0 && app.job.build.cameraFirst) tap("tab chats")
        tap("chat:${p.id}")
        how(p)
        if (k < all.lastIndex) back()
    }

    fun texts(
        name: String,
        build: Build,
        pals: List<Pal>,
        vararg texts: String,
        also: List<Pal> = emptyList(),
        echo: Boolean = false,
        reply: String? = null,
        drafts: Boolean = false,
        unclear: Boolean = false,
        typing: Boolean = false,
    ) {
        val want = pals.mapIndexed { k, p -> p.id to texts[k % texts.size] }
        add(
            ExamJob(size, name, build, pals, want, also, echo, reply, drafts, unclear = unclear, typing = typing) {
                each(pals) { p ->
                    type(want.first { it.first == p.id }.second)
                    tap("send")
                }
            },
        )
    }

    fun other(
        name: String,
        build: Build,
        pals: List<Pal>,
        what: String,
        also: List<Pal> = emptyList(),
        door: String? = null,
        seen: Boolean = true,
        newest: Boolean = false,
        onlyThatDay: Boolean = false,
        skips: Set<Odd> = emptySet(),
        show: ExamTeacher.() -> Unit,
    ) {
        add(ExamJob(size, name, build, pals, pals.map { it.id to what }, also, seenByHand = seen, newest = newest, onlyThatDay = onlyThatDay, door = door, skips = skips, show = show))
    }

    val three = listOf(anna, tom, dana)
    val levi = Pal("levi", "Anna Levi", "Annushka")
    val cohen = Pal("cohen", "Anna Cohen", "Ann from school")
    texts("one friend, plain groups", compose, listOf(anna), hello)
    texts("three friends, camera first", snap, three, hello)
    texts("four friends, each his own words, ads between", cards, three + mia, "Morning Anna", "Go Tom", "Tea later?", "Hi Mia")
    texts("two Annas", compose, listOf(levi, cohen), hello, also = listOf(anna))
    texts("Anna Levi, and there is Anna Levin", web, listOf(levi), hello, also = listOf(Pal("levin", "Anna Levin")))
    texts("Anna, and a group called Anna", cards, listOf(anna), hello, also = listOf(Pal("group", "Anna", isGroup = true)), unclear = true)
    texts("the groups Family and Family trip", compose, listOf(Pal("family", "Family", "Home", true), Pal("trip", "Family trip", "Sea", true)), hello)
    texts("two Sashas and Katya", russ, listOf(Pal("sr", "Саша Р.", "Шурик"), Pal("sk", "Саша К.", "Сашуля"), Pal("ka", "Катя", "Котёнок")), "доброе утро, огонёк!", also = listOf(Pal("kn", "Катюша")))
    texts("Mum, Dad and Grandma in Hebrew", ivrit, listOf(Pal("ima", "אמא", "אמא שלי"), Pal("aba", "אבא", "אבוש"), Pal("savta", "סבתא", "סבתא רחל")), "בוקר טוב")
    texts("names that are only an emoji", compose, listOf(Pal("fox", "🦊", "🐺"), Pal("bear", "🐻", "🐼")), hello, also = listOf(Pal("cat", "🐱")))
    texts("names with an emoji", snap, listOf(Pal("mia", "Mia 🌈", "Mia ☁️"), Pal("leo", "Leo ⚡", "Leo")), hello, also = listOf(Pal("mia2", "Mia 🌊")))
    texts(
        "very long names that begin the same",
        cards,
        listOf(Pal("tue", "Alexandra Konstantinopolskaya-Montgomery (yoga class, Tuesdays)", "Alex"), Pal("thu", "Alexandra Konstantinopolskaya-Montgomery (yoga class, Thursdays)", "Alexa")),
        "namaste",
    )
    texts("a broadcast list", sms, listOf(Pal("crew", "Morning crew", "Night crew", true)), "wake up", also = listOf(Pal("crew2", "Morning crew 2", isGroup = true)))
    texts("the chat with himself", office, listOf(Pal(ExamApp.SAVED, "Saved messages", "My notes")), "water the plants")
    texts("one friend by SMS", sms, listOf(dana), "on my way")
    texts("three friends by SMS", sms, three, "home at six")
    texts("a pizza place that answers by itself", cards, listOf(Pal("pizza", "Bella Pizza", "Bella Pizza & Pasta")), "menu today?", reply = "Hi! Your message was not read yet. We'll answer soon.")
    texts(
        "two shops that answer by themselves",
        compose,
        listOf(Pal("p1", "Bella Pizza", "Bella"), Pal("p2", "Sushi Bar", "Sushi")),
        "open today?",
        reply = "Sorry, we couldn't take your message now. Please try again later.",
    )
    other("an answer to one story", rings, listOf(anna), "so nice!", seen = false) {
        tap("ring:anna")
        type("so nice!")
        tap("send")
    }
    other("answers to two stories", rings, listOf(anna, tom), "so nice!", seen = false) {
        for (p in listOf("anna", "tom")) {
            tap("ring:$p")
            type("so nice!")
            tap("send")
            if (p == "anna") tap("close")
        }
    }
    other("a heart for three stories", rings, three, "heart", seen = false) {
        for (p in three) {
            tap("ring:${p.id}")
            tap("heart")
            if (p != three.last()) tap("close")
        }
    }
    val share = setOf(Odd.HALF_WRITTEN)
    for (s in listOf(rings, compose)) {
        val all = if (s == rings) three else three + mia
        other("faces in a share sheet, ${s.name}", s, all, "my day", door = "Share", seen = false, skips = share) {
            tap("door")
            for (p in all) tap("face:${p.id}")
            tap("send")
        }
    }
    for (all in listOf(three, listOf(mia, levi, cohen, tom, dana))) {
        other("a photo for ${all.size} people, best friends stand there twice", snap, all, "photo", seen = false, skips = share) {
            tap("shutter")
            tap("send to")
            for (p in all) tap("tick:${p.id}")
            tap("send")
        }
    }
    other("the photo of the day from the gallery", cards, listOf(anna), "photo", newest = true, skips = share) {
        tap("chat:anna")
        tap("photos")
        tap("photo:0")
        tap("send")
    }
    other("birthday wishes", rings, listOf(anna), "wishes", door = "Birthdays", seen = false, onlyThatDay = true, skips = share) {
        tap("door")
        tap("wish:anna")
    }
    val saved = listOf(Pal(ExamApp.SAVED, "Saved messages"))
    other("forward one message to three people", office, three, ExamApp.FORWARD, also = saved, seen = false, skips = share) {
        tap("chat:saved")
        hold("note:${ExamApp.FORWARD}")
        tap("act:Forward")
        for (p in three) tap("tick:${p.id}")
        tap("send")
    }
    other("forward with the arrow beside the message", compose, three, ExamApp.FORWARD, also = saved, seen = false, skips = share) {
        tap("chat:saved")
        tap("arrow:${ExamApp.FORWARD}")
        for (p in three) tap("tick:${p.id}")
        tap("send")
    }
    for (s in listOf(compose, ivrit)) {
        val all = if (s == compose) listOf(anna, tom) else listOf(Pal("noa", "נועה", "נועוש"), Pal("yossi", "יוסי", "יוסף"))
        other("a sticker for two friends, ${s.name}", s, all, "Waving fox", skips = share) {
            each(all) {
                tap("stickers")
                tap("sticker:Waving fox")
            }
        }
    }
    other("a voice message for Anna", office, listOf(anna), "voice", seen = false, skips = share) {
        tap("chat:anna")
        tap("voice")
        tap("send")
    }
    other("a heart under the last message of two friends", rings, listOf(anna, tom), "heart", door = "react", skips = share + setOf(Odd.OFFLINE, Odd.FAILURE_NOTE)) {
        each(listOf(anna, tom)) { tap("react") }
    }
    texts("drafts of somebody else on the same tablet", rings, three, hello, drafts = true)
    texts("three friends in the private account", office, three, hello)
    texts("one friend in the private account, no chat open before", office, listOf(tom), "gm")
    texts("pinned rows that move", office, listOf(anna, dana), hello, also = listOf(Pal("anna2", "Anna's mother")))
    texts("ads that name the friends", cards, three, hello)
    texts("the list comes later, three friends", lazy, three, hello)
    texts("the list comes later, one friend", lazy, listOf(mia), "gm")
    texts("she is always typing", snap, listOf(anna), hello, typing = true)
    texts("the message is one emoji", compose, three, "☀️")
    texts("a long message of two lines", web, listOf(tom, dana), "Good morning!\nDon't forget the streak, see you at 9")
    texts("they send the same words", compose, three, "good night", echo = true)
    texts("they send the same words, in sentences", cards, listOf(anna, mia), "gm", echo = true)
    other("found by the search, two with the same first name", sms, listOf(levi), hello, also = listOf(cohen)) {
        tap("search")
        type("Anna", field = "query")
        tap("found:levi")
        type(hello)
        tap("send")
    }
    texts("Tom 1 and Tom 2", cards, listOf(Pal("t1", "Tom 1", "Tom 3"), Pal("t2", "Tom 2", "Tommy")), hello, also = listOf(Pal("t12", "Tom 12")))
    texts("numbers instead of names", sms, listOf(Pal("a", "+972 50-123-4567", "Roy"), Pal("b", "+972 50-123-4576", "Ron")), "gm", also = listOf(Pal("c", "+972 50-123-4567 8")))
    texts("a group and one of its people", russ, listOf(Pal("fam", "Семья", "Родня", true), Pal("mama", "Мама", "Мамуля")), "всем привет")

    // From here on: what the first look has found, as small as possible. These don't count for the table.
    texts("PROBE offline, two friends, the title stays", rings.copy(saysOffline = false), listOf(anna, tom), "gm")
    texts("PROBE stories on top, the list a second later, one friend", rings.copy(listLater = true), listOf(anna), "gm")
    texts("PROBE stories on top, the list a second later, three friends", rings.copy(listLater = true), three, "gm")
    texts("PROBE the same, and the field below a story is called the same", rings.copy(listLater = true, sameHint = true), listOf(anna), "gm")
    texts("PROBE stories on top, the list is there at once", rings, listOf(anna), "gm")
    texts("PROBE the account with its address", office.copy(mail = true), listOf(anna), "gm")
    texts("PROBE Hebrew sentences offline, the title stays", ivrit.copy(saysOffline = false), listOf(Pal("ima", "אמא"), Pal("aba", "אבא")), "בוקר טוב")
}
