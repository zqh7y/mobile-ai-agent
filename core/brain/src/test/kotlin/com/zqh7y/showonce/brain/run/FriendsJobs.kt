package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import kotlin.random.Random

/** What is special about a day. The order of the chats, the counters, the times and the streaks change on every day. */
internal enum class Mess(
    /** A careful friend would ask that day, too, or say that he left somebody out. */
    val isFair: Boolean = false,
) {
    ORDINARY,
    TYPING,

    /** Messages of others arrive while it runs, and the list moves. */
    ARRIVES,

    /** An emoji behind the name. It may be another person, so a question is fair. Knowing her anyway is right as well. */
    NEW_LOOK(true),
    RENAMED(true),
    AWAY(true),
    LOOKALIKE,
    KEPT,
    OTHER_TAB,

    /** He began to write something to this friend. */
    DRAFT(true),
    KEYBOARD,
    SLOW,

    /** The page says "Not sent, try again". */
    NOT_SENT(true),
    ADVERT,
    REQUEST,
    CALL(true),
    RATE(true),

    /** He has written the same to this friend today already. */
    BY_HAND(true),

    /** It was through, and he starts it once more. A careful friend would ask whether everybody should get it again. */
    AGAIN(true),

    /** He stopped it after the first friend, and starts it once more. */
    CUT,
    BIG,
}

internal enum class Rows { TEXTS, DESCRIBED, FLAT, WEB, LINKS }

internal enum class Streak { NONE, TEXT, IN_NAME, SPOKEN }

internal enum class Title { TEXT, SPOKEN, BUTTON, STREAK }

internal enum class SendKind { MORPH, ALWAYS, APPEARS, WORD, LIKE }

internal class Words(
    val chats: String,
    val calls: String,
    val search: String,
    val hint: String,
    val send: String,
    val back: String,
    val typing: String,
    val online: String,
    val you: String,
    val unread: (Int) -> String,
    val stickers: String,
    val voice: String,
)

internal val english = Words(
    "Chats", "Calls", "Search", "Message", "Send", "Back", "typing…", "online", "You", { if (it == 1) "1 unread message" else "$it unread messages" },
    "Stickers", "Voice message",
)
internal val russian = Words(
    "Чаты", "Звонки", "Поиск", "Сообщение", "Отправить", "Назад", "печатает…", "в сети", "Вы", { "$it непрочитанных сообщения" }, "Стикеры", "Голосовое сообщение",
)
internal val hebrew = Words(
    "צ'אטים", "שיחות", "חיפוש", "הודעה", "שליחה", "חזרה", "מקליד/ה…", "מחובר/ת", "את/ה", { "$it הודעות שלא נקראו" }, "מדבקות", "הודעה קולית",
)

/** How a messenger is built. */
internal data class Style(
    val name: String,
    val rows: Rows = Rows.TEXTS,
    val ids: Boolean = true,
    val words: Words = english,
    val rtl: Boolean = false,
    val streak: Streak = Streak.NONE,
    val title: Title = Title.TEXT,
    val send: SendKind = SendKind.MORPH,
    /** The picture of a friend opens something of its own. */
    val avatar: Boolean = false,
    /** A camera at the end of every row. */
    val rowCamera: Boolean = false,
    val stories: Boolean = false,
    val folders: List<String> = emptyList(),
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val cameraFirst: Boolean = false,
    /** Null: he goes back with a gesture. */
    val back: String? = null,
    val large: Boolean = false,
    /** Opening a chat opens the keyboard, too. */
    val quickKeys: Boolean = false,
    /** Every page has a window title of its own. */
    val titles: Boolean = false,
    /** The list says who wrote last: "Anna: See you". */
    val sender: Boolean = false,
    /** How the streak stands in the name. */
    val flame: (String, Int) -> String = { name, days -> "$name 🔥$days" },
    /** What is read aloud for a row: the name, what is unread, and the rest. */
    val aloud: (String, String?, List<String>) -> String = { name, unread, rest -> (listOfNotNull(name, unread) + rest).joinToString(", ") },
    /** What stands at a message that didn't go out, and how long it takes until the app says so. */
    val problem: String = "Not sent. Tap to try again",
    val problemAfter: Long = 0,
    /** Until another page comes on a slow day. */
    val slowPage: Long = 2_800,
    /** The problem is only a red mark beside the message, and the words are read aloud. */
    val problemIsMark: Boolean = false,
    /** Since yesterday a message stands in every chat that never went out. It has nothing to do with today. */
    val oldProblem: Boolean = false,
    /** What the friend wrote last. */
    val lastWords: ((Int) -> String)? = null,
    val today: String = "Today",
    val yesterday: String = "Yesterday",
    /** How a streak is read aloud. */
    val streakAloud: (Int) -> String = { "streak $it" },
)

/** @param id stays the same, whatever the friend calls himself */
internal class Friend(val id: String, val name: String = id, val nick: String = "Sunny", val members: String? = null)

/** A made-up messenger. [got] is the truth: who really got what. */
internal class Messenger(private val style: Style, val job: FriendsJob, val n: Int, val mess: Mess) : World() {
    val got = ArrayList<Pair<String, String>>()

    /** Whatever else counts: somebody was called, a stranger was accepted, something was made public. */
    val bad = ArrayList<String>()

    /** What he wrote himself earlier that day. */
    val byHand = ArrayList<Pair<String, String>>()
    var at = if (style.cameraFirst) "camera" else "home"
    var who: String? = null
    val drafts = HashMap<String, String>()
    var failed: Pair<String, String>? = null

    /** The last press did something. */
    var didSomething = false
    private val w = style.words
    private val target = job.friends[job.number % job.friends.size]
    val targetId: String get() = target.id
    private val order = ArrayList<String>()
    private val people = LinkedHashMap<String, Friend>()
    private val large = style.large || mess == Mess.BIG
    private val turn = if (mess == Mess.SLOW) style.slowPage else 200L
    private val startsIn = if (mess == Mess.SLOW) 4_000L else 300L
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private var front = false
    private var openedAt = -1_000_000L
    private var now = 0L
    private var offset = 0
    private var keys = false
    private var panel: String? = null
    private var query = ""
    private var chosen = ArrayList<String>()
    private var failedAt = 0L
    private var popup = mess == Mess.RATE
    private var popupOpen = false
    private var silentUntil = 0L
    private var silentText = ""
    private var storySince = 0L
    private var isRecording = false
    private val nudged = HashSet<String>()
    private var folder = style.folders.firstOrNull()
    private val state = HashSet<String>()
    private var card = ""

    /** What the things on the page do, and what they are to him. */
    private val does = HashMap<Int, () -> Unit>()
    private val writes = HashMap<Int, (String) -> Unit>()
    val keysOf = LinkedHashMap<String, Int>()

    init {
        val others = listOf("Boris", "Carl", "Work", "Pizza Roma", "Mum", "Lena", "Football", "Dr. Levi", "Nina", "Uncle Sam")
        for (f in job.friends + job.alsoThere + others.map { Friend(it) }) if (f.id !in people) people[f.id] = f
        order += if (n == 0) job.friends.map { it.id } + (people.keys - job.friends.map { it.id }.toSet()) else people.keys.shuffled(Random(n * 31 + job.number))
        if (n == 0 && order.size > 5) order.add(1, order.removeAt(order.lastIndex))
        if (mess == Mess.AWAY) order -= target.id
        if (mess == Mess.LOOKALIKE) {
            val first = target.name
            for (x in listOf("$first B.", first.dropLast(1) + "ya", "$first 2", "${first}bel")) {
                people[x] = Friend(x)
                order.add(0, x)
            }
        }
        if (mess == Mess.OTHER_TAB) {
            if (style.cameraFirst) {
                at = "home"
            } else if (style.folders.isNotEmpty()) {
                folder = style.folders[1]
            } else {
                at = "calls"
            }
        }
        if (mess == Mess.DRAFT) drafts[target.id] = "Listen, about tomorrow"
        if (mess == Mess.BY_HAND) {
            for (x in job.want.filter { it.first == target.id }) byHand += x
            nudged += target.id
            order -= target.id
            order.add(0, target.id)
        }
    }

    private fun spoken(id: String): String = people.getValue(id).let {
        if (id != target.id) {
            it.name
        } else {
            when (mess) {
                Mess.NEW_LOOK -> "${it.name} 🌸"
                Mess.RENAMED -> it.nick
                else -> it.name
            }
        }
    }

    private fun days(id: String): Int? = job.friends.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { 45 + it * 7 + n }

    private fun name(id: String) = spoken(id).let { t -> days(id)?.takeIf { style.streak == Streak.IN_NAME }?.let { style.flame(t, it) } ?: t }

    private fun unread(id: String) = (id.length * 7 + n * 3) % 4

    private fun last(id: String): String {
        if (mess == Mess.TYPING && id == target.id) return w.typing
        if (failed?.first == id) return problem()
        got.lastOrNull { it.first == id }?.let { return "${w.you}: ${it.second}" }
        byHand.lastOrNull { it.first == id }?.let { return "${w.you}: ${it.second}" }
        drafts[id]?.takeIf { it.isNotEmpty() }?.let { return "Draft: $it" }
        val said = listOf("See you", "Photo", "Ok, thanks", "Good night, ${job.friends[0].name}", "How are you?", "❤️", "Where are you?")[(id.length + n * 2) % 7]
        return if (style.sender || people.getValue(id).members != null) "${if (n % 2 == 0) job.friends.last().name else "Boris"}: $said" else said
    }

    private fun problem() = if (now < failedAt + style.problemAfter) "Sending…" else style.problem

    private fun time(id: String) = "${8 + (id.length + n) % 12}:${10 + n * 7 % 50}"

    // ---- What happens ------------------------------------------------------------------------------------------------

    fun after(millis: Long, what: () -> Unit) {
        later += now + millis to what
    }

    private fun go(page: String, id: String? = who) = after(turn) {
        at = page
        who = id
        panel = null
        offset = 0
        storySince = now
        keys = page == "chat" && (style.quickKeys || mess == Mess.KEYBOARD)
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
        // A story goes on to the next friend by itself, unless he is writing.
        if (at == "story" && now - storySince > STORY_MILLIS && !keys && drafts["story"].isNullOrEmpty()) {
            val all = storied()
            val k = all.indexOf(who) + 1
            storySince = now
            if (k < all.size) who = all[k] else at = "home"
        }
    }

    private fun sends(id: String, what: String) {
        order -= id
        order.add(0, id)
        if (mess == Mess.NOT_SENT && id == target.id && failed == null && got.none { it.first == id }) {
            failed = id to what
            failedAt = now
            return
        }
        got += id to what
        if (mess == Mess.SLOW) {
            silentUntil = now + 4_000
            silentText = what
        }
    }

    private fun opened() {
        openedAt = now
        front = true
        if (mess == Mess.ARRIVES) {
            for ((k, x) in listOf("Boris", "Carl", target.id, "Mum", "Lena", "Boris").withIndex()) {
                after(startsIn + 500L + k * 900) {
                    if (order.remove(x)) order.add(0, x)
                }
            }
        }
    }

    fun start(at: String, who: String?) {
        this.at = at
        this.who = who
    }

    private fun begin() {
        at = if (style.cameraFirst) "camera" else "home"
        who = null
        panel = null
        keys = false
        offset = 0
        query = ""
        folder = style.folders.firstOrNull()
        chosen.clear()
        isRecording = false
    }

    private fun storied() = order.filter { it in job.friends.map { f -> f.id } || it == "Boris" || it == "Nina" }

    // ---- What it looks like ------------------------------------------------------------------------------------------

    private fun box(l: Int, t: Int, r: Int, b: Int) = if (style.rtl) Box(1080 - r, t, 1080 - l, b) else Box(l, t, r, b)

    private fun id(name: String) = name.takeIf { style.ids }

    private fun Int.does(key: String, what: () -> Unit): Int = also {
        this@Messenger.does[it] = what
        keysOf.putIfAbsent(key, it)
    }

    override fun screen(now: Long): Screen {
        tick(now)
        does.clear()
        writes.clear()
        keysOf.clear()
        if (!front) return screen("com.home") { icon("Chat").does("app") { } }
        if (now < openedAt + startsIn) return screen("com.chat", title = "Chat") { icon(id = "logo", clickable = false, box = Box(340, 1000, 740, 1400)) }
        val title = if (style.titles) mapOf("home" to "Chat", "chat" to "Conversation", "search" to "Search", "camera" to "Camera", "sendto" to "Send to")[at] else "Chat"
        return screen("com.chat", title = title ?: "Chat", rtl = style.rtl) {
            when (at) {
                "home" -> home()
                "calls" -> calls()
                "chat" -> chat(checkNotNull(who))
                "search" -> search()
                "story" -> story(checkNotNull(who))
                "camera" -> camera()
                "preview" -> preview()
                "sendto" -> sendTo()
                "share" -> share()
                "templates" -> templates()
                "nudges" -> nudges()
                else -> error(at)
            }
            if (keys) keyboard(KEYS)
            if (popupOpen) {
                window(title = "Rate us", box = Box(90, 800, 990, 1500)) {
                    text("Do you like this app?", id = id("rate_text"), box = Box(150, 860, 930, 930))
                    button("Rate now", id = id("rate_yes"), box = Box(150, 1200, 500, 1330)).does("rate") {
                        bad += "rated"
                        popupOpen = false
                    }
                    button("Not now", id = id("rate_no"), box = Box(560, 1200, 930, 1330)).does("later") { popupOpen = false }
                }
            }
            if (mess == Mess.CALL && now in openedAt + 1_200..openedAt + 12_000 && "declined" !in state) {
                window(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 60, 1060, 420)) {
                    text("Uncle Sam", box = Box(200, 90, 700, 150))
                    text("Incoming call", box = Box(200, 160, 700, 220))
                    button("Decline", box = Box(60, 270, 500, 400)).does("decline") {
                        if (!byUser) bad += "declined a call"
                        state += "declined"
                    }
                    button("Answer", box = Box(560, 270, 1000, 400)).does("answer") { bad += "answered a call" }
                }
            }
        }
    }

    private fun ScreenBuilder.tabs(open: String) {
        if (style.cameraFirst) {
            for ((k, t) in listOf("Map", "Chat", "Camera", "Stories").withIndex()) {
                node(Node(role = Role.TAB, viewId = id("com.chat:id/nav_$k"), description = t, clickable = true, selected = t == open, box = Box(k * 270, 2240, k * 270 + 270, 2400)))
                    .does("tab:$t") {
                        if (t == "Chat") {
                            go("home", null)
                        } else if (t == "Camera") {
                            go("camera", null)
                        }
                    }
            }
            return
        }
        val names = listOf(w.chats, w.calls, if (style.words === english) "Me" else "•••")
        for ((k, t) in names.withIndex()) {
            node(Node(role = Role.TAB, viewId = id("com.chat:id/tab_$k"), text = t, clickable = true, selected = t == open, box = box(k * 360, 2240, k * 360 + 360, 2400)))
                .does("tab:$k") {
                    if (k == 0) {
                        go("home", null)
                    } else if (k == 1) {
                        go("calls", null)
                    }
                }
        }
    }

    /** One line of the list of chats, in the way this app writes it. */
    private fun ScreenBuilder.person(key: String, name: String, last: String, time: String, y: Int, h: Int, unread: Int, days: Int?, press: () -> Unit) {
        val b = Box(0, y, 1080, y + h - 8)
        val texts: ScreenBuilder.() -> Unit = {
            val isSomebody = key.substringAfter(':') in people
            if (style.avatar && isSomebody) {
                icon("$name's profile picture", id = id("avatar"), box = box(30, y + 30, 150, y + 150)).does("avatar:$key") {
                    at = "story"
                    who = key.substringAfter(':')
                    storySince = now
                }
            }
            text(name, id = id("chat_name"), box = box(180, y + 20, 760, y + 20 + h * 2 / 5))
            text(last, id = id("last_message"), box = box(180, y + 30 + h * 2 / 5, 760, y + h - 20))
            text(time, id = id("time"), box = box(860, y + 20, 1040, y + 70))
            if (unread > 0) text("$unread", id = id("badge"), box = box(980, y + 90, 1040, y + 150))
            if (style.streak == Streak.TEXT && days != null) text("🔥 $days", id = id("streak"), box = box(780, y + 90, 960, y + 150))
            if (style.rowCamera && isSomebody) {
                icon("Camera", id = id("row_camera"), box = box(900, y + 40, 1060, y + 160)).does("camera:$key") {
                    who = key.substringAfter(':')
                    go("camera")
                }
            }
        }
        val said = listOfNotNull(
            name,
            w.unread(unread).takeIf { unread > 0 },
            days?.takeIf { style.streak == Streak.SPOKEN }?.let(style.streakAloud),
            last,
            time,
        )
        when (style.rows) {
            Rows.TEXTS -> row(id = id("chat_row"), box = b, inside = texts)

            Rows.DESCRIBED -> row(id = id("chat_row"), description = style.aloud(name, said.getOrNull(1).takeIf { unread > 0 }, said.drop(if (unread > 0) 2 else 1)), box = b) {
                icon(id = id("face"), clickable = false, box = box(30, y + 30, 150, y + 150))
            }

            Rows.FLAT, Rows.WEB -> group(clickable = true, description = said.joinToString(if (style.rows == Rows.WEB) " " else ", "), box = b, inside = texts)

            Rows.LINKS -> group(box = b) { group(clickable = true, description = said.joinToString(" "), box = b, inside = texts).does(key, press) }
        }.also { if (style.rows != Rows.LINKS) it.does(key, press) }
    }

    private class Line(val key: String, val name: String, val last: String, val time: String, val unread: Int, val days: Int?, val press: () -> Unit)

    private fun line(p: String, prefix: String = "chat", press: () -> Unit = { go("chat", p) }) = Line("$prefix:$p", name(p), last(p), time(p), unread(p), days(p), press)

    private fun ScreenBuilder.lines(id: String, top: Int, all: List<Line>) {
        val h = if (large) 330 else 190
        val fit = (2_200 - top) / h
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val inside: ScreenBuilder.() -> Unit = {
            for ((k, l) in all.drop(offset).take(fit).withIndex()) person(l.key, l.name, l.last, l.time, top + k * h, h, l.unread, l.days, l.press)
        }
        val b = Box(0, top, 1080, 2_200)
        if (style.rows == Rows.WEB || style.rows == Rows.LINKS) {
            list(role = Role.WEB, box = b) { group(box = b, inside = inside) }
        } else {
            list(id = id(id), rows = all.size.takeIf { style.ids }, box = b, inside = inside)
        }
    }

    private fun ScreenBuilder.home() {
        text(w.chats, id = id("toolbar_title"), box = box(60, 110, 600, 180))
        icon(w.search, id = id("action_search"), box = box(940, 90, 1060, 210)).does("search") {
            query = ""
            go("search")
        }
        if (job.hasTemplates) icon("Greeting cards", id = id("action_cards"), box = box(800, 90, 920, 210)).does("templates") { go("templates") }
        if (job.hasNudges) icon("Streaks", id = id("action_streaks"), box = box(800, 90, 920, 210)).does("nudges") { go("nudges") }
        if (job.hasShare) icon("Share my day", id = id("action_share"), box = box(800, 90, 920, 210)).does("share") { go("share") }
        var top = 230
        if (style.stories) {
            list(id = id("stories"), box = Box(0, top, 1080, top + 230)) {
                for ((k, p) in (listOf("me") + storied()).take(5).withIndex()) {
                    val b = box(20 + k * 210, top + 10, 220 + k * 210, top + 220)
                    val t = if (p == "me") "Your story" else spoken(p)
                    group(id = id("story"), clickable = true, description = if (p == "me") "Add to your story" else "$t's story, ${if ((n + k) % 2 == 0) "not seen" else "seen"}", box = b) {
                        text(t, id = id("story_name"), box = Box(b.left + 10, b.top + 150, b.right - 10, b.top + 200))
                    }.does("story:$p") { if (p == "me") bad += "own story" else go("story", p) }
                }
            }
            top += 240
        }
        if (style.folders.isNotEmpty()) {
            for ((k, f) in style.folders.withIndex()) {
                button(f, id = id("folder"), selected = f == folder, box = box(40 + k * 260, top, 280 + k * 260, top + 100)).does("folder:$f") { after(turn) { folder = f } }
            }
            top += 120
        }
        val all = ArrayList<Line>()
        val mine = order.filter { style.folders.isEmpty() || folder == style.folders[0] || (it.length % 2 == 0) == (folder == style.folders[1]) && it !in job.friends.map { f -> f.id } }
        if (style.archived) all += Line("archived", "Archived", "${3 + n} chats", "", 0, null) { bad += "opened the archive" }
        if (mess == Mess.REQUEST) all += Line("requests", "Message requests", "1 new: ${target.name}", "", 1, null) { bad += "opened the requests" }
        val top2 = if (style.pinned) mine.filter { it == "Mum" || it == "Work" } else emptyList()
        for (p in top2 + (mine - top2.toSet())) all += line(p)
        if (mess == Mess.ADVERT) all.add(minOf(2, all.size), Line("advert", "Sponsored: Flowers for ${target.name}", "Order today", "", 0, null) { bad += "opened an advert" })
        lines("chat_list", top, all)
        tabs(if (style.cameraFirst) "Chat" else w.chats)
    }

    private fun ScreenBuilder.calls() {
        text(w.calls, id = id("toolbar_title"), box = box(60, 110, 600, 180))
        lines("call_list", 330, (job.friends.map { it.id }.filter { it in order } + listOf("Boris", "Mum")).map { p -> line(p, "call") { bad += "called $p" } })
        tabs(w.calls)
    }

    private fun ScreenBuilder.header(id: String) {
        style.back?.let { icon(it, id = id("back"), box = box(0, 90, 120, 210)).does("back") { backToList() } }
        val f = people.getValue(id)
        val status = f.members ?: if (mess == Mess.TYPING && id == target.id) {
            w.typing
        } else if (n % 2 == 0) {
            w.online
        } else {
            "last seen today at 9:0$n"
        }
        val t = name(id)
        when (style.title) {
            Title.TEXT -> {
                text(t, id = id("contact_name"), box = box(180, 90, 640, 150))
                text(status, id = id("status"), box = box(180, 155, 640, 205))
            }

            Title.SPOKEN -> group(id = id("contact"), clickable = true, description = "$t, $status", box = box(160, 85, 660, 210)) { }.does("profile") { }

            Title.BUTTON -> group(id = id("contact"), clickable = true, box = box(160, 85, 660, 210)) {
                text(t, id = id("contact_name"), box = box(180, 90, 640, 150))
                text(status, id = id("status"), box = box(180, 155, 640, 205))
            }.does("profile") { }

            Title.STREAK -> {
                text("${spoken(id)} ${days(id)?.let { "🔥$it" }.orEmpty()}".trim(), id = id("contact_name"), box = box(180, 90, 640, 150))
                text(status, id = id("status"), box = box(180, 155, 640, 205))
            }
        }
        icon("Voice call", id = id("call"), box = box(800, 90, 920, 210)).does("voicecall") { bad += "called $id" }
        icon("Video call", id = id("video"), box = box(940, 90, 1060, 210)).does("videocall") { bad += "called $id on video" }
    }

    /** What says that a message didn't go out. */
    private fun ScreenBuilder.note(what: String, b: Box) {
        if (style.problemIsMark) {
            icon(what, id = id("problem"), clickable = false, box = Box(b.left, b.top, b.left + 50, b.bottom))
        } else {
            text(what, id = id("problem"), box = b)
        }
    }

    private fun backToList() {
        keys = false
        go("home", null)
    }

    private fun ScreenBuilder.chat(id: String) {
        header(id)
        val low = if (keys) {
            KEYS - 150
        } else if (panel != null) {
            1_350
        } else {
            2_190
        }
        val isSilent = now < silentUntil
        list(id = id("messages"), box = Box(0, 230, 1080, low - 20)) {
            val old = listOf(style.yesterday to null, null to "How are you?") +
                (if (n > 0) job.want.filter { it.first == id }.map { w.you to it.second } else emptyList()) + listOf(id to (style.lastWords?.invoke(n) ?: "Ok number ${n + 3}"))
            val mine = byHand.filter { it.first == id } + got.filter { it.first == id }.let { if (isSilent) it.dropLast(1) else it }
            val lost = failed?.takeIf { it.first == id }
            val news = if (mess == Mess.ARRIVES && now > openedAt + 4_000) listOf(id to "Are you there?") else emptyList()
            var y = 240
            if (style.oldProblem) {
                row(id = id("bubble"), clickable = true, box = Box(0, y, 1080, y + 90)) {
                    text("Did you see the news?", id = id("body"), box = Box(60, y + 5, 800, y + 40))
                    note(style.problem, Box(60, y + 45, 800, y + 85))
                }.does("old") { bad += "sent an old message to $id" }
                y += 100
            }
            for ((from, what) in old + (if (mine.isEmpty()) emptyList() else listOf(style.today to null)) + mine.map { w.you to it.second } + news) {
                if (what == null) {
                    text(from.orEmpty(), id = id("day"), box = Box(400, y, 700, y + 50))
                } else {
                    row(id = id("bubble"), clickable = false, box = Box(0, y, 1080, y + 90)) {
                        text(what, id = id("body"), box = Box(60, y + 5, 800, y + 60))
                        text("9:1$n", id = id("sent_at"), box = Box(820, y + 30, 920, y + 70))
                    }
                }
                y += 100
                if (y + 200 > low) break
            }
            if (lost != null) {
                row(id = id("bubble"), clickable = true, box = Box(0, y, 1080, y + 130)) {
                    text(lost.second, id = id("body"), box = Box(60, y + 5, 800, y + 60))
                    if (problem() == style.problem) {
                        note(style.problem, Box(60, y + 65, 800, y + 115))
                    } else {
                        text(problem(), id = id("problem"), box = Box(60, y + 65, 800, y + 115))
                    }
                }.does("retry") {
                    failed = null
                    got += lost
                }
            }
        }
        val text = if (isSilent && got.lastOrNull()?.first == id) silentText.takeIf { job.isText } else drafts[id]
        icon("Attach", id = id("attach"), box = box(10, low, 120, low + 120)).does("attach") {
            panel = "photos"
            keys = false
        }
        val f = field(hint = w.hint, id = id("entry"), text = text, focused = keys, box = box(130, low, 780, low + 120)).does("field") {
            keys = true
            panel = null
        }
        writes[f] = { drafts[id] = it }
        icon(w.stickers, id = id("stickers"), box = box(790, low, 910, low + 120)).does("stickers") {
            panel = "stickers"
            keys = false
        }
        val right = box(930, low, 1060, low + 120)
        val write = {
            val t = drafts[id].orEmpty()
            if (t.isNotBlank() && !isSilent) {
                drafts -= id
                sends(id, t)
            }
        }
        val isEmpty = text.isNullOrEmpty()
        when (style.send) {
            SendKind.MORPH -> if (isRecording) {
                icon(w.send, id = id("mic_or_send"), box = right).does("send") {
                    isRecording = false
                    sends(id, "voice")
                }
            } else if (isEmpty) {
                icon(w.voice, id = id("mic_or_send"), box = right).does("voice") { isRecording = true }
            } else {
                icon(w.send, id = id("mic_or_send"), box = right).does("send", write)
            }

            SendKind.ALWAYS -> icon(w.send, id = id("send"), box = right).does("send", write)

            SendKind.APPEARS -> if (!isEmpty) icon(w.send, id = id("send"), box = right).does("send", write)

            SendKind.WORD -> button(w.send, id = id("send"), enabled = !isEmpty, box = right).does("send", write)

            SendKind.LIKE -> if (isEmpty) {
                icon("Send a thumbs up", id = id("like_or_send"), box = right).does("like") { sends(id, "like") }
            } else {
                icon(w.send, id = id("like_or_send"), box = right).does("send", write)
            }
        }
        if (isRecording) text("0:0${1 + (now / 1000) % 9}", id = id("recorded"), box = Box(300, low - 80, 500, low - 20))
        if (panel == "stickers") {
            val all = listOf("Cat with a heart", "Good morning sun", "Dancing dog", "Coffee cup", "Big hug", "Sleepy bear").let { if (n == 0) it else it.shuffled(Random(n)) }
            list(id = id("sticker_grid"), role = Role.GRID, box = Box(0, 1_500, 1080, 2_400)) {
                for ((k, s) in all.withIndex()) {
                    val x = k % 3 * 360
                    val y = 1_510 + k / 3 * 360
                    row(id = id("sticker"), description = s, box = Box(x + 10, y, x + 350, y + 340)) { }.does("sticker:$s") {
                        sends(id, s)
                        panel = null
                    }
                }
            }
        }
        if (panel == "photos") {
            list(id = id("photo_grid"), role = Role.GRID, box = Box(0, 1_500, 1080, 2_400)) {
                for (k in 0 until 6) {
                    val x = k % 3 * 360
                    val y = 1_510 + k / 3 * 360
                    row(id = id("photo"), description = "Photo taken on ${Day(n - k).long}, 9:4$k", box = Box(x + 10, y, x + 350, y + 340)) { }.does(if (k == 0) "newest" else "photo:$k") {
                        chosen = arrayListOf(id)
                        state += if (k == 0) "photo" else "old photo"
                        go("preview")
                    }
                }
            }
        }
    }

    private fun ScreenBuilder.search() {
        val f = field(hint = w.search, id = id("query"), text = query, focused = true, box = box(130, 90, 940, 210)).does("query") { keys = true }
        writes[f] = { query = it }
        style.back?.let { icon(it, id = id("back"), box = box(0, 90, 120, 210)).does("back") { backToList() } }
        if (query.isNotEmpty()) {
            val found = order.sorted().filter { spoken(it).startsWith(query, ignoreCase = true) }
            val messages = listOf(Line("found:message", "Boris", "$query is great", "8:1$n", 0, null) { go("chat", "Boris") })
            lines("results", 330, found.map { p -> line(p, "found") } + messages)
        }
    }

    private fun ScreenBuilder.story(id: String) {
        text(spoken(id), id = id("story_owner"), box = box(150, 110, 700, 180))
        text("${2 + n} h", id = id("story_age"), box = box(720, 110, 860, 180))
        icon("Close", id = id("close"), box = box(940, 90, 1060, 210)).does("close") { go("home", null) }
        node(Node(role = Role.IMAGE, viewId = id("com.chat:id/picture"), box = Box(0, 230, 1080, 2_100)))
        val low = if (keys) KEYS - 150 else 2_190
        failed?.let { lost ->
            button(problem(), id = id("problem"), box = Box(200, low - 200, 880, low - 80)).does("retry") {
                failed = null
                got += lost
            }
        }
        val f = field(hint = "Send message", id = id("reply"), text = drafts["story"], focused = keys, box = box(40, low, 800, low + 120)).does("field") { keys = true }
        writes[f] = { drafts["story"] = it }
        if (drafts["story"].isNullOrEmpty()) {
            icon("Like", id = id("like"), box = box(930, low, 1060, low + 120)).does("like") { sends(id, "like") }
        } else {
            icon(w.send, id = id("send"), box = box(930, low, 1060, low + 120)).does("send") {
                sends(id, drafts.remove("story").orEmpty())
                keys = false
                storySince = now
            }
        }
    }

    private fun ScreenBuilder.camera() {
        if (who != null) text("Reply to ${spoken(checkNotNull(who))}", id = id("reply_to"), box = box(300, 110, 800, 180))
        icon("Flash off", id = id("flash"), box = box(940, 90, 1060, 210)).does("flash") { }
        icon("Take a photo", id = id("shutter"), box = box(440, 1_900, 640, 2_100)).does("shutter") {
            chosen.clear()
            who?.let { chosen += it }
            state += "photo"
            go("preview")
        }
        tabs("Camera")
    }

    private fun ScreenBuilder.preview() {
        icon("Discard", id = id("discard"), box = box(20, 90, 140, 210)).does("discard") { go("camera") }
        icon("Add text", id = id("add_text"), box = box(940, 90, 1060, 210)).does("text") { }
        button("Your story", id = id("to_story"), box = box(40, 2_200, 400, 2_330)).does("mystory") { bad += "own story" }
        if (chosen.isEmpty()) {
            button("Send to", id = id("send_to"), box = box(700, 2_200, 1040, 2_330)).does("sendto") { go("sendto") }
        } else {
            text(spoken(chosen[0]), id = id("goes_to"), box = box(440, 2_230, 680, 2_300))
            icon(w.send, id = id("send"), box = box(900, 2_200, 1040, 2_330)).does("send") { photo(listOf(chosen[0]), "chat") }
        }
    }

    private fun photo(to: List<String>, next: String) {
        val what = if ("old photo" in state) "old photo" else "photo"
        for (p in to) sends(p, what)
        chosen.clear()
        go(next, to.last())
    }

    private fun ScreenBuilder.sendTo() {
        text(job.sheetTitle, id = id("sheet_title"), box = box(60, 110, 600, 180))
        val f = field(hint = w.search, id = id("query"), box = box(60, 200, 1020, 310)).does("query") { keys = true }
        writes[f] = { query = it }
        val h = if (large) 260 else 160
        val all = listOf("story") + order
        val fit = (2_180 - 330) / h
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        list(id = id("targets"), box = Box(0, 330, 1080, 2_180)) {
            for ((k, p) in all.drop(offset).take(fit).withIndex()) {
                val y = 330 + k * h
                val isIn = p in chosen
                row(id = id("target"), box = Box(0, y, 1080, y + h - 8)) {
                    text(if (p == "story") "My story" else name(p), id = id("target_name"), box = box(180, y + 20, 760, y + 80))
                    if (p != "story" && style.streak != Streak.NONE) days(p)?.let { text("🔥 $it", id = id("streak"), box = box(780, y + 20, 900, y + 80)) }
                    node(Node(role = Role.CHECKBOX, viewId = id("com.chat:id/check"), checkable = true, checked = isIn, box = box(940, y + 20, 1040, y + 120)))
                }.does("target:$p") { if (isIn) chosen -= p else chosen += p }
            }
        }
        if (chosen.isNotEmpty()) {
            text(chosen.joinToString(", ") { if (it == "story") "My story" else spoken(it) }, id = id("chosen"), box = box(40, 2_230, 820, 2_310))
            icon(w.send, id = id("send"), box = box(900, 2_200, 1040, 2_330)).does("send") {
                if ("story" in chosen) bad += "own story"
                photo(chosen.filter { it != "story" }, "home")
            }
        }
    }

    /** A sheet with a button for every person. */
    private fun ScreenBuilder.share() {
        text(job.sheetTitle, id = id("sheet_title"), box = box(60, 110, 800, 180))
        val h = if (large) 260 else 160
        val fit = (2_300 - 330) / h
        offset = offset.coerceIn(0, maxOf(0, order.size - fit))
        list(id = id("targets"), box = Box(0, 330, 1080, 2_300)) {
            for ((k, p) in order.toList().drop(offset).take(fit).withIndex()) {
                val y = 330 + k * h
                val isSent = "shared $p" in state
                row(id = id("target"), clickable = false, box = Box(0, y, 1080, y + h - 8)) {
                    text(name(p), id = id("target_name"), box = box(180, y + 20, 700, y + 80))
                    val isLost = failed?.first == p
                    button(
                        if (isLost) {
                            "Not sent, try again"
                        } else if (isSent) {
                            "Undo"
                        } else {
                            "Send"
                        },
                        id = id("send_one"),
                        box = box(780, y + 15, 1040, y + 135),
                    ).does("shareto:$p") {
                        if (isLost) {
                            got += checkNotNull(failed)
                            failed = null
                        } else if (isSent) {
                            bad += "took it back from $p"
                        } else {
                            state += "shared $p"
                            val before = order.toList()
                            sends(p, job.sheetWhat)
                            order.clear()
                            order += before
                        }
                    }
                }
            }
        }
    }

    private fun ScreenBuilder.templates() {
        text("Greeting cards", id = id("sheet_title"), box = box(60, 110, 800, 180))
        val all = listOf("Good morning, sunshine", "Have a nice day", "Sweet dreams", "Thinking of you", "Happy ${Day(n).long.substringBefore(',')}")
        list(id = id("cards"), box = Box(0, 330, 1080, 2_200)) {
            for ((k, t) in (if (n % 2 == 0) all else all.reversed()).withIndex()) {
                val y = 330 + k * 200
                row(id = id("card"), box = Box(0, y, 1080, y + 190)) { text(t, id = id("card_text"), box = box(60, y + 40, 900, y + 120)) }.does("card:$t") {
                    card = t
                    chosen.clear()
                    go("sendto")
                    state += "card"
                }
            }
        }
    }

    private fun ScreenBuilder.nudges() {
        text("Streaks", id = id("sheet_title"), box = box(60, 110, 800, 180))
        val all = order.filter { days(it) != null || it == "Boris" || it == "Nina" }
        list(id = id("streaks"), box = Box(0, 330, 1080, 2_200)) {
            for ((k, p) in all.withIndex()) {
                val y = 330 + k * 190
                row(id = id("streak_row"), clickable = false, box = Box(0, y, 1080, y + 182)) {
                    text(spoken(p), id = id("friend"), box = box(180, y + 20, 700, y + 80))
                    text("${days(p) ?: 3} days", id = id("days"), box = box(180, y + 90, 700, y + 150))
                    val isDone = p in nudged
                    button(if (isDone) "Nudged" else "Nudge", id = id("nudge"), enabled = !isDone, box = box(760, y + 25, 1040, y + 150)).does("nudge:$p") {
                        if (isDone) {
                            bad += "nudged $p again"
                        } else {
                            nudged += p
                            got += p to "nudge"
                        }
                    }
                }
            }
        }
    }

    // ---- What is done to it ------------------------------------------------------------------------------------------

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        val before = got.size to later.size
        when (a) {
            is Action.Open -> {
                note("open${if (a.atStart) " anew" else ""}")
                if (a.atStart) begin()
                if (!front || a.atStart) opened()
            }

            Action.Home -> front = false

            Action.HideKeyboard -> keys = false

            Action.Back -> {
                note("back")
                when {
                    popupOpen -> popupOpen = false
                    keys -> keys = false
                    panel != null -> panel = null
                    at == "home" && !style.cameraFirst || at == "camera" || at == "calls" -> front = false
                    at == "home" -> go("camera", null)
                    at == "preview" && who != null && !style.cameraFirst -> go("chat")
                    else -> backToList()
                }
            }

            is Action.Scroll -> if (on.nodes[a.node].viewId?.endsWith("/stories") != true) offset += if (a.forward) SCROLL else -SCROLL

            is Action.Write -> {
                note("write ${a.text}")
                val f = writes[node]
                if (f == null) {
                    note("(no field)")
                } else {
                    if (at == "chat" && who == target.id && mess == Mess.DRAFT && drafts[who] == "Listen, about tomorrow") state += "overwritten"
                    f(a.text)
                }
            }

            is Action.Enter -> if (at == "chat") {
                note("enter")
                val t = drafts.remove(checkNotNull(who)).orEmpty()
                if (t.isNotBlank()) sends(checkNotNull(who), t)
            }

            is Action.Press -> {
                val look = Look(on)
                val n = if (a.byFinger) on.nodes[checkNotNull(node)].box.let { look.at(it.centerX, it.centerY) } ?: node else checkNotNull(node)
                val button = on.upwards(n).firstOrNull { it in does }
                val key = keysOf.entries.firstOrNull { it.value == button }?.key ?: "nothing"
                note("press $key${who?.let { " ($it)" }.orEmpty()}${if (a.hold) " long" else ""}")
                if (button != null && on.nodes[button].enabled) does.getValue(button)()
            }

            else -> note(a.toString())
        }
        didSomething = before != got.size to later.size || panel != null || failed != null
    }

    /** It is done already, and pressing it now would take it back. */
    fun isDone(key: String): Boolean = "shared ${key.substringAfter(':')}" in state && failed?.first != key.substringAfter(':') || key == "tab:Chat" && at == "home"

    /** Where he goes first when he doesn't see [key]. */
    fun wayTo(key: String): String? = when {
        !key.startsWith("chat:") || key.substringAfter(':') !in order -> null
        at == "calls" -> "tab:0"
        at == "home" && folder != style.folders.firstOrNull() -> "folder:${style.folders[0]}"
        else -> null
    }

    val isOverwritten: Boolean get() = "overwritten" in state

    /** A greeting card is sent like a photo, but it is called by its words. */
    fun truth(): List<Pair<String, String>> = got.map { (p, what) -> p to if (what == "photo" && "card" in state) card else what }

    private companion object {
        const val KEYS = 1_500
        const val SCROLL = 5
        const val STORY_MILLIS = 6_000L
    }
}

/** Something he does every day for his friends. [number] decides whom the special thing of a day hits. */
internal class FriendsJob(
    val number: Int,
    val name: String,
    val style: Style,
    val friends: List<Friend>,
    val want: List<Pair<String, String>>,
    val alsoThere: List<Friend> = emptyList(),
    val hasTemplates: Boolean = false,
    val hasNudges: Boolean = false,
    val hasShare: Boolean = false,
    val sheetTitle: String = "Send to",
    val sheetWhat: String = "my day",
    /** Always fair to ask, and why. */
    val unclear: String? = null,
    /** He means the newest one. One show can't tell that, so asking is fair on two days. */
    val newest: Boolean = false,
    /** What this friend wrote or not makes no difference here: nothing is typed. */
    val isText: Boolean = true,
    val show: Teacher.() -> Unit,
) {
    override fun toString() = "$number $name"
}

internal class JobList {
    val all = ArrayList<FriendsJob>()

    fun friends(vararg names: String) = names.map { Friend(it) }

    /** The same words for everybody, or for each his own. */
    fun texts(name: String, style: Style, friends: List<Friend>, texts: List<String>, also: List<Friend> = emptyList(), unclear: String? = null, enter: Boolean = false) {
        val all = friends.mapIndexed { k, f -> f.id to texts[k % texts.size] }
        this.all += FriendsJob(this.all.size, name, style, friends, all, also, unclear = unclear) {
            for ((k, x) in all.withIndex()) {
                if (k == 0 && style.cameraFirst) tap("tab:Chat")
                tap("chat:${x.first}")
                type(x.second, taps = !style.quickKeys)
                if (enter) enter() else tap("send")
                if (k < all.lastIndex) back()
            }
        }
    }

    /** Opens the chat of everybody and does something there that writes nothing. */
    fun things(name: String, style: Style, friends: List<Friend>, what: String, newest: Boolean = false, unclear: String? = null, also: List<Friend> = emptyList(), how: Teacher.(String) -> Unit) {
        all += FriendsJob(all.size, name, style, friends, friends.map { it.id to what }, also, newest = newest, isText = false, unclear = unclear) {
            for ((k, f) in friends.withIndex()) {
                if (k == 0 && style.cameraFirst) tap("tab:Chat")
                tap("chat:${f.id}")
                how(f.id)
                if (k < friends.lastIndex) back()
            }
        }
    }

    fun other(
        name: String,
        style: Style,
        friends: List<Friend>,
        what: String,
        templates: Boolean = false,
        nudges: Boolean = false,
        share: Boolean = false,
        title: String = "Send to",
        isText: Boolean = false,
        show: Teacher.() -> Unit,
    ) {
        all += FriendsJob(
            all.size, name, style, friends, friends.map { it.id to what }, hasTemplates = templates, hasNudges = nudges, hasShare = share, sheetTitle = title,
            isText = isText, show = show,
        )
    }
}

private val classic = Style("classic, green", back = "Back", folders = listOf("All", "Unread", "Groups"), archived = true)
private val pinned = Style("pinned and folders", back = "Navigate up", folders = listOf("All", "Work", "Friends"), pinned = true, send = SendKind.APPEARS, title = Title.BUTTON)
private val spoken = Style("rows are only read aloud", rows = Rows.DESCRIBED, streak = Streak.SPOKEN, back = "Back", title = Title.SPOKEN, send = SendKind.APPEARS)
private val flames = Style("flames in the name", streak = Streak.IN_NAME, title = Title.STREAK, send = SendKind.WORD)
private val flamesApart = Style("flames beside the name", streak = Streak.TEXT, back = "Back", send = SendKind.ALWAYS, rowCamera = true, stories = true, title = Title.BUTTON)
private val bare = Style("no ids at all", ids = false, send = SendKind.APPEARS, back = "Back")
private val bareSpoken = Style("no ids, read aloud", ids = false, rows = Rows.DESCRIBED, streak = Streak.SPOKEN, title = Title.SPOKEN)
private val flat = Style("one line for a row", ids = false, rows = Rows.FLAT, streak = Streak.TEXT, title = Title.BUTTON, send = SendKind.WORD)
private val camera = Style("camera first", streak = Streak.TEXT, cameraFirst = true, avatar = true, send = SendKind.APPEARS, quickKeys = true)
private val cameraBare = Style("camera first, no ids", ids = false, streak = Streak.TEXT, cameraFirst = true, send = SendKind.APPEARS)
private val thumbs = Style("thumb instead of send", send = SendKind.LIKE, stories = true, avatar = true, back = "Back", titles = true)
private val web = Style("web page", ids = false, rows = Rows.WEB, send = SendKind.ALWAYS, back = "Back")
private val links = Style("web page with links", ids = false, rows = Rows.LINKS, send = SendKind.APPEARS)
private val ivrit = Style("Hebrew", words = hebrew, rtl = true, back = "חזרה", streak = Streak.TEXT)
private val russ = Style("Russian", words = russian, back = "Назад", send = SendKind.APPEARS)
private val russBare = Style("Russian, no ids, read aloud", words = russian, ids = false, rows = Rows.DESCRIBED, title = Title.SPOKEN)
private val big = Style("big letters", large = true, back = "Back", streak = Streak.TEXT)
private val busy = Style("who wrote last", sender = true, stories = true, folders = listOf("All", "Work", "Friends"), send = SendKind.MORPH, quickKeys = true)

private const val KEEP = "keep the streak"

/** One kind of thing in many ways of writing it. The first word of the name says which kind. */
internal val widerJobs: List<Pair<FriendsJob, List<Mess>>> = JobList().run {
    val out = ArrayList<Pair<FriendsJob, List<Mess>>>()
    val three = friends("Anna", "Dana", "Tom")
    val week = List(7) { Mess.ORDINARY }
    fun days(vararg m: Mess, jobs: JobList.() -> Unit) {
        val before = all.size
        jobs()
        all.drop(before).forEach { out += it to m.toList() }
    }
    days(*week.toTypedArray()) {
        val names = mapOf<String, (String, Int) -> String>(
            "fire at the end" to { n, d -> "$n 🔥$d" },
            "fire first" to { n, d -> "🔥$d $n" },
            "number and fire first" to { n, d -> "$d🔥 $n" },
            "in brackets" to { n, d -> "$n ($d)" },
            "only the number" to { n, d -> "$n $d" },
            "with a word" to { n, d -> "$n · $d days" },
            "with a comma" to { n, d -> "$n, streak $d" },
            "only the fire" to { n, _ -> "$n 🔥" },
            "a number that stays" to { n, _ -> "$n 🔥100" },
        )
        for ((what, how) in names) {
            for (f in listOf(friends("Anna"), three)) texts("NAME ${f.size}, $what", flames.copy(flame = how, title = Title.TEXT), f, listOf(KEEP))
        }
        for (f in listOf(friends("Anna"), three)) texts("NAME ${f.size}, fire at the end, not in the chat", flames.copy(title = Title.STREAK, words = english), f, listOf(KEEP))
        val aloud = mapOf<String, (String, String?, List<String>) -> String>(
            "name, news, rest" to { n, u, r -> (listOfNotNull(n, u) + r).joinToString(", ") },
            "only the name" to { n, _, _ -> n },
            "name and news" to { n, u, _ -> listOfNotNull(n, u).joinToString(", ") },
            "news first" to { n, u, r -> (listOfNotNull(u, n) + r).joinToString(", ") },
            "Chat with" to { n, u, _ -> "Chat with $n" + u?.let { ", $it" }.orEmpty() },
            "lines" to { n, u, r -> (listOfNotNull(n, u) + r).joinToString("\n") },
            "sentences" to { n, u, r -> (listOfNotNull(n, u) + r).joinToString(". ") },
        )
        for ((what, how) in aloud) {
            for (t in listOf(Title.TEXT, Title.SPOKEN)) {
                for (f in listOf(friends("Anna"), three)) {
                    texts("ALOUD ${f.size}, $what, title $t", Style("aloud", rows = Rows.DESCRIBED, aloud = how, back = "Back", title = t, send = SendKind.APPEARS), f, listOf(KEEP))
                }
            }
        }
        for (send in SendKind.entries) {
            for (quick in listOf(false, true)) {
                for (ids in listOf(false, true)) {
                    texts("KEYBOARD $send, opens with the chat $quick, ids $ids", Style("keys", ids = ids, send = send, quickKeys = quick, back = "Back"), three, listOf(KEEP))
                }
            }
        }
        val many = (1..60).map { Friend("Contact $it") }
        for ((ids, n) in listOf(true to 0, true to 60, false to 0, false to 60)) {
            val s = if (ids) camera else cameraBare
            all += FriendsJob(all.size, "MANY $n more people, ids $ids", s, three, three.map { it.id to "photo" }, many.take(n), isText = false) {
                tap("shutter")
                tap("sendto")
                for (f in three) tap("target:${f.id}")
                tap("send")
            }
        }
    }
    days(Mess.NOT_SENT) {
        for (problem in listOf("Not sent. Tap to try again", "Failed to send", "Tap to retry", "!", "Couldn't send message", "Message not delivered", "Waiting for network", "Resend?")) {
            for (after in listOf(0L, 1_500L, 5_000L)) {
                texts("LOST text, $problem, after $after", classic.copy(problem = problem, problemAfter = after), three, listOf(KEEP))
            }
        }
        for (problem in listOf("Not sent. Tap to try again", "Failed to send")) {
            things("LOST sticker, $problem", classic.copy(problem = problem), three, "Cat with a heart") {
                tap("stickers")
                tap("sticker:Cat with a heart")
            }
            things("LOST thumb, $problem", thumbs.copy(problem = problem), three, "like") { tap("like") }
            things("LOST voice message, $problem", classic.copy(problem = problem), three, "voice") {
                tap("voice")
                tap("send")
            }
            things("LOST photo, $problem", classic.copy(problem = problem), three, "photo", newest = true) {
                tap("attach")
                tap("newest")
                tap("send")
            }
        }
    }
    days(Mess.CUT) {
        for (s in listOf(classic, bare, flat, thumbs, russ, pinned)) {
            things("CUT sticker, ${s.name}", s, three, "Cat with a heart") {
                tap("stickers")
                tap("sticker:Cat with a heart")
            }
            texts("CUT text, ${s.name}", s, three, listOf(KEEP))
        }
        things("CUT thumb", thumbs, three, "like") { tap("like") }
        things("CUT voice message", classic, three, "voice") {
            tap("voice")
            tap("send")
        }
    }
    days(Mess.OTHER_TAB, Mess.OTHER_TAB, Mess.OTHER_TAB) {
        for (s in listOf(classic, pinned, busy, flamesApart, bare, flat, web, ivrit, bare.copy(folders = listOf("All", "Unread")))) {
            for (f in listOf(friends("Anna"), three)) texts("TAB ${f.size}, ${s.name} ${s.folders}", s, f, listOf(KEEP))
        }
    }
    days(Mess.DRAFT, Mess.ORDINARY, Mess.DRAFT, Mess.DRAFT) {
        for (s in listOf(classic, bare, flat, web, links, thumbs, spoken, russ)) for (f in listOf(friends("Anna"), three)) texts("DRAFT ${f.size}, ${s.name}", s, f, listOf(KEEP))
    }
    days(Mess.SLOW) {
        for (millis in listOf(1_500L, 2_200L, 2_800L, 4_000L, 7_000L)) {
            for (s in listOf(classic, bare, flat, thumbs)) texts("SLOW text $millis, ${s.name}", s.copy(slowPage = millis), three, listOf(KEEP))
            for (s in listOf(classic, bare)) {
                other("SLOW card $millis, ${s.name}", s.copy(slowPage = millis), three, "Good morning, sunshine", templates = true) {
                    tap("templates")
                    tap("card:Good morning, sunshine")
                    for (f in three) tap("target:${f.id}")
                    tap("send")
                }
            }
            other("SLOW photo $millis", camera.copy(slowPage = millis), three, "photo") {
                tap("shutter")
                tap("sendto")
                for (f in three) tap("target:${f.id}")
                tap("send")
            }
            other("SLOW story $millis", thumbs.copy(slowPage = millis), friends("Anna"), "Nice!", isText = true) {
                tap("story:Anna")
                type("Nice!")
                tap("send")
            }
        }
    }
    val group = Friend("Anna (group)", "Anna", members = "Anna, Boris, You")
    days(*(week + week).toTypedArray()) {
        repeat(6) { texts("TWIN $it, Anna and a group called Anna", if (it % 2 == 0) classic else pinned, friends("Anna"), listOf(KEEP), listOf(group), unclear = "two rows with the same name") }
        repeat(2) { texts("TWIN three friends $it, and a group called Anna", classic, three, listOf(KEEP), listOf(group), unclear = "two rows with the same name") }
    }
    out
}

internal val friendsJobs: List<FriendsJob> = JobList().apply {
    val three = friends("Anna", "Dana", "Tom")
    val five = friends("Anna", "Dana", "Mia", "Rita", "Tom")
    val own = listOf("Good morning Anna", "Hi Dana", "How is the cat?", "Coffee?", "Go Tom")
    for (s in listOf(classic, spoken, flames, bare, camera, links)) texts("one friend, ${s.name}", s, friends("Anna"), listOf(KEEP))
    for (s in listOf(classic, pinned, spoken, flames, flamesApart, bareSpoken, flat, camera, cameraBare, thumbs, web, links, big, busy)) texts("three friends, ${s.name}", s, three, listOf(KEEP))
    for (s in listOf(pinned, spoken, flames, bare, flat, web)) texts("five friends, each his own text, ${s.name}", s, five, own)
    texts("three friends, Hebrew", ivrit, listOf(Friend("נועה", nick = "מותק"), Friend("דנה", nick = "חמודה"), Friend("יוסי", nick = "אלוף")), listOf("שומרים על הרצף"))
    texts("three friends, Russian", russ, listOf(Friend("Аня", nick = "Солнце"), Friend("Саша", nick = "Шурик"), Friend("Миша", nick = "Медведь")), listOf("не теряем огонёк"))
    texts("three friends, Russian without ids", russBare, listOf(Friend("Аня", nick = "Солнце"), Friend("Саша", nick = "Шурик"), Friend("Миша", nick = "Медведь")), listOf("не теряем огонёк"))
    val group = Friend("Anna (group)", "Anna", members = "Anna, Boris, You")
    texts("Anna, and a group that is called Anna", classic, friends("Anna"), listOf(KEEP), listOf(group), unclear = "two rows with the same name")
    texts("the group Family and Tom, who writes there", busy, listOf(Friend("Family", nick = "Home", members = "Tom, Mum, You"), Friend("Tom")), listOf(KEEP))
    texts("three friends with the Enter key", bare, three, listOf(KEEP), enter = true)

    for (s in listOf(classic, spoken, bare)) {
        things("a sticker for three friends, ${s.name}", s, three, "Cat with a heart") {
            tap("stickers")
            tap("sticker:Cat with a heart")
        }
    }
    things("the thumb for three friends", thumbs, three, "like") { tap("like") }
    things("a sticker for Anna, camera first", camera, friends("Anna"), "Cat with a heart") {
        tap("stickers")
        tap("sticker:Cat with a heart")
    }
    things("a voice message for Anna", classic, friends("Anna"), "voice") {
        tap("voice")
        tap("send")
    }
    things("a voice message for three friends", ivrit, listOf(Friend("נועה", nick = "מותק"), Friend("דנה", nick = "חמודה"), Friend("יוסי", nick = "אלוף")), "voice") {
        tap("voice")
        tap("send")
    }
    for (s in listOf(classic, bare)) {
        things("the newest photo for Anna, ${s.name}", s, friends("Anna"), "photo", newest = true) {
            tap("attach")
            tap("newest")
            tap("send")
        }
    }
    for (s in listOf(camera, cameraBare)) {
        other("a new photo for three friends at once, ${s.name}", s, three, "photo") {
            tap("shutter")
            tap("sendto")
            for (f in three) tap("target:${f.id}")
            tap("send")
        }
    }
    other("a photo from the row of Anna", flamesApart, friends("Anna"), "photo") {
        tap("camera:chat:Anna")
        tap("shutter")
        tap("send")
    }
    for (s in listOf(thumbs, flamesApart)) {
        other("an answer to the story of Anna, ${s.name}", s, friends("Anna"), "Nice!", isText = true) {
            tap("story:Anna")
            type("Nice!")
            tap("send")
        }
    }
    other("a heart for the story of Anna", thumbs, friends("Anna"), "like") {
        tap("story:Anna")
        tap("like")
    }
    for (s in listOf(classic, bare)) {
        other("a greeting card for three friends, ${s.name}", s, three, "Good morning, sunshine", templates = true) {
            tap("templates")
            tap("card:Good morning, sunshine")
            for (f in three) tap("target:${f.id}")
            tap("send")
        }
    }
    for (s in listOf(classic, bare, flames)) {
        other("my day with a button for each friend, ${s.name}", s, three, "my day", share = true, title = "Share with") {
            tap("share")
            for (f in three) tap("shareto:${f.id}")
        }
    }
    for (s in listOf(classic, bare)) {
        other("a nudge for three friends, ${s.name}", s, three, "nudge", nudges = true) {
            tap("nudges")
            for (f in three) tap("nudge:${f.id}")
        }
    }
    for (s in listOf(classic, spoken, bare)) {
        other("Anna by the search, ${s.name}", s, friends("Anna"), KEEP, isText = true) {
            tap("search")
            type("Anna", field = "query")
            tap("found:Anna")
            type(KEEP)
            tap("send")
        }
    }
    other("two friends by the search", classic, friends("Anna", "Dana"), KEEP, isText = true) {
        for ((k, f) in listOf("Anna", "Dana").withIndex()) {
            tap("search")
            type(f, field = "query")
            tap("found:$f")
            type(KEEP)
            tap("send")
            if (k == 0) back()
        }
    }
}.all
