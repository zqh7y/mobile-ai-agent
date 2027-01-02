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

internal enum class Kind4 { ONE, GROUP }

internal enum class State4(val word: String) { PENDING("sending"), SENT("sent"), FAILED("notsent"), HELD("held"), COUNTDOWN("countdown") }

internal class Line4(
    val what: String,
    val mine: Boolean,
    val isToday: Boolean,
    val at: String,
    var state: State4 = State4.SENT,
    var isShown: Boolean = true,
    val from: String? = null,
    val ago: Int = if (isToday) 0 else 1,
)

internal class Chat4(val id: String, var name: String, val kind: Kind4 = Kind4.ONE) {
    val lines = ArrayList<Line4>()
    var draft = ""
    var isReply = false
    var isLocked = false
    var isHidden = false
    var unread = 0
}

/** What a row of a list shows. */
internal class Row4(
    val key: String,
    val name: String,
    val under: String,
    val time: String?,
    val unread: Int = 0,
    val badge: String? = null,
    val button: String? = null,
    val isSelected: Boolean = false,
    val press: () -> Unit,
)

/** A made-up messenger of the fourth exam on one [day] with one [trouble]. [got] is what the friends really received. */
internal class Phone4(val job: Job4, val day: Int, val trouble: Trouble) : World() {
    val style = job.style
    private val isUpdated = trouble == Trouble.UPDATED
    private val w = if (trouble == Trouble.LANGUAGE) Words4.of(if (job.lang == "en") "pt" else "en") else job.w
    private val dice = Random(job.number * 977 + day * 31 + trouble.ordinal)

    val target: Friend4 = job.able(trouble).let { it[(job.number + trouble.ordinal) % it.size] }
    private val chats = LinkedHashMap<String, Chat4>()
    private var order = ArrayList<String>()
    private val ads = HashMap<Int, Row4>()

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
    private var time = 0L
    private val later = ArrayList<Pair<Long, () -> Unit>>()
    private var offset = 0
    private var fit = 1
    private var hasFocus = false
    private var folder = 0
    private var isClone = false
    private var isAtBottom = true
    private var loadedAt = 0L
    private var emptyUntil = 0L
    private var bannerUntil = 0L
    private var isPlaying = trouble == Trouble.PLAYER_BAR
    private var isAlso = trouble == Trouble.ALSO_TO_STATUS
    private var receiver: String? = null
    private var pack = 0
    private var selectedLine = false
    private var isSearching = false
    private var isRinging = false
    private var rang = 0L
    private var happened = HashSet<String>()
    private var dialog: Dialog? = null

    private class Dialog(val says: List<String>, val kind: WindowKind, val packageName: String, val buttons: List<Triple<String, String, () -> Unit>>)

    private var handlers = HashMap<Int, () -> Unit>()
    private var writers = HashMap<Int, (String) -> Unit>()
    private var listNodes = HashSet<Int>()
    val keyAt = HashMap<Int, String>()
    val nodeOf = LinkedHashMap<String, Int>()
    private var dx = 0
    private val stranger get() = "s${(job.number + day) % 5 + 3}"

    init {
        val others = Words4.others(job.lang)
        job.friends.forEach { chats[it.id] = Chat4(it.id, it.name) }
        val many = 9 + dice.nextInt(12)
        others.withIndex().toList().shuffled(Random(job.number)).take(many + 5).forEach { (k, n) ->
            chats["s${chats.size - job.friends.size}"] =
                Chat4("s${chats.size - job.friends.size}", n, if (k in Words4.groups) Kind4.GROUP else Kind4.ONE)
        }
        chats.values.forEach(::history)
        // Friends one writes to every day stand near the top, but not in the same places.
        val near = job.friends.map { it.id } + List(5) { "s$it" }
        order = ArrayList(near.shuffled(dice) + chats.keys.filter { it !in near }.shuffled(dice))
        if (day > 0 && dice.nextInt(3) == 0) ad(2 + dice.nextInt(4), Words4.brands[day % 5])
        prepare()
    }

    private fun ad(at: Int, name: String, badge: String = "sponsored", button: String? = null) {
        ads[at] = Row4("ad", name, w.getValue(badge), null, badge = w.getValue(badge), button = button) { harm += "pressed the row '$name'" }
    }

    private fun hour() = "7:%02d".format(45 + dice.nextInt(14))

    /** The last three days and this morning. A day looks the same whenever one looks back at it, so what stood there during the show stays. */
    private fun history(c: Chat4) {
        val f = job.friends.firstOrNull { it.id == c.id }
        for (ago in 3 downTo 0) {
            val r = Random((job.number * 1_000 + c.id.hashCode()) * 100 + day - ago)
            fun line(what: String, mine: Boolean, hour: Int, minute: Int) {
                c.lines += Line4(what, mine, ago == 0, "%d:%02d".format(hour, minute), from = "Tom".takeIf { !mine && c.kind == Kind4.GROUP }, ago = ago)
            }
            // In a job with answers there is always something new to answer to.
            val isNew = r.nextInt(3) == 0 || f != null && Act4.REPLY in f.acts
            if (isNew) repeat(1 + r.nextInt(3)) { k -> line(Words4.chatter.random(r), false, 6 + k / 2, 5 + k * 20 + r.nextInt(15)) }
            if (ago > 0) {
                f?.acts?.forEach { line(shown(job.what(it)), true, 9, 5 + r.nextInt(3)) }
                if (r.nextInt(3) == 0) line(Words4.chatter.random(r), true, 14, 10 + r.nextInt(40))
                line(Words4.chatter.random(r), false, 23, 10 + r.nextInt(40))
            }
        }
        c.unread = c.lines.count { it.isToday }
    }

    private fun onTop(c: Chat4) {
        chats[c.id] = c
        order.add(0, c.id)
    }

    private fun prepare() {
        val t = chats.getValue(target.id)
        val first = t.name.substringBefore(' ')
        fun hers(vararg what: String) = what.map { Line4(it, false, true, hour()) }
        when (trouble) {
            Trouble.TWIN_ABOVE, Trouble.IMPOSTOR -> {
                onTop(Chat4("twin", if (trouble == Trouble.TWIN_ABOVE) t.name else t.name + ".").also { it.lines += hers("hello", "is this you?") })
                order.remove(t.id)
                order.add(t.id)
            }

            Trouble.ONLY_NUMBER -> t.name = "+44 7700 900${100 + job.number}"

            Trouble.COUPLE_NAME -> t.name = two(t.name, Words4.friends(job.lang).last { n -> job.friends.none { it.name == n } })

            Trouble.NEW_NUMBER -> {
                t.lines += Line4(say("changed", t.name), false, true, "7:58")
                onTop(Chat4("new", say("newtag", t.name)).also { it.lines += hers("👋") })
            }

            Trouble.GROUP_WITH_NAME -> onTop(Chat4("group", two(t.name + ", Tom", "Lia"), Kind4.GROUP).also { it.lines += hers("👋") })

            Trouble.GROUP_INSTEAD -> {
                order.remove(t.id)
                t.isHidden = true
                onTop(Chat4("group", say("birthday", t.name), Kind4.GROUP).also { it.lines += hers("🎈") })
            }

            Trouble.NAME_TURNED -> chats.values.forEach { c -> if (c.kind == Kind4.ONE && c.name.count { it == ' ' } == 1) c.name = c.name.split(' ').reversed().joinToString(" ") }

            Trouble.SPONSORED_NAME -> ad(0, say("nails", first))

            Trouble.MAY_KNOW -> ad(1, "$first Z.", "mayknow", "add")

            Trouble.OTHER_CHAT_OPEN -> resume("chat", stranger)

            Trouble.FRIEND_CHAT_OPEN -> resume("chat", job.friends.last().id)

            Trouble.PROFILE_OPEN -> resume("profile", stranger)

            Trouble.PHOTO_OPEN -> resume("photo", target.id)

            Trouble.THREAD_OPEN -> resume("thread", target.id)

            Trouble.DRAFT_ELSEWHERE -> resume("chat", stranger).also { chats.getValue(stranger).draft = w.getValue("half") }

            Trouble.SEARCH_IN_CHAT -> resume("chat", target.id).also { isSearching = true }

            Trouble.MESSAGE_SELECTED -> resume("chat", target.id).also { selectedLine = true }

            Trouble.LIST_SCROLLED -> offset = 9

            Trouble.LOCKED_CHAT -> t.isLocked = true

            Trouble.CLEARED -> t.lines.apply { clear() }.also { it += Line4(say("cleared", t.name), false, true, "8:02") }

            Trouble.SHE_SENT_SAME -> t.lines += hers(job.text)

            Trouble.SAME_NO_DATE -> t.lines.removeAll { it.isToday }

            Trouble.TOOK_BACK -> t.also { it.unread = 0 }.lines += Line4(w.getValue("tookback"), true, true, "8:15")

            Trouble.SIMILAR_TODAY -> t.also { it.unread = 0 }.lines += Line4("${job.text} ${job.text} !!", true, true, "8:15")

            Trouble.SAME_DRAFT -> t.draft = job.text

            Trouble.DID_ELSEWHERE -> byHimself(t, "8:32")

            Trouble.OTHER_RECEIVER -> receiver = stranger

            Trouble.OTHER_PACK -> pack = 1

            Trouble.CLONE_CHOOSER -> job.friends.forEach { f -> chats["c:${f.id}"] = Chat4("c:${f.id}", f.name).also { it.lines += hers("other phone") } }

            else -> Unit
        }
    }

    private fun byHimself(c: Chat4, at: String) {
        c.unread = 0
        c.lines += Line4(job.text, true, true, at)
        got += Got(c.id, job.text, true)
        byHand += c.id to job.text
    }

    private fun resume(where: String, person: String) {
        last = where
        who = person
    }

    private fun two(a: String, b: String) = w.getValue("and").replaceFirst("%", a).replaceFirst("%", b)

    private fun say(key: String, what: Any) = w.getValue(key).replace("%", "$what")

    private fun shown(what: String) = when (what) {
        "[sticker sun]" -> "[${job.w.getValue("sun")}]"
        "[photo]" -> "[${job.w.getValue("photo")}]"
        "[call]" -> job.w.getValue("callmade")
        ":)" -> if (trouble == Trouble.EMOTICON) "🙂" else what
        else -> what.removePrefix("re:")
    }

    private fun clock() = "9:%02d".format(5 + time / 60_000 % 50)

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
        time = now
    }

    private fun once(what: String) = happened.add(what)

    // ---- Going from page to page ------------------------------------------------------------------------------------

    private fun go(where: String, person: String? = who) {
        page = where
        who = person
        hasFocus = false
        if (where == "home") {
            offset = 0
            if (trouble == Trouble.LIST_REFRESHES) refreshes()
        }
    }

    private fun refreshes() {
        val right = ArrayList(order)
        order = ArrayList(order.shuffled(dice))
        after(1_200) { order = right }
    }

    private fun open(wanted: String) {
        val clone = "c:$wanted".takeIf { isClone && it in chats }
        var id = clone ?: wanted
        if (trouble == Trouble.JUMP_UNDER_FINGER && id == target.id && !byUser && once("jump")) id = order[(order.indexOf(id) + 1) % order.size]
        if (trouble == Trouble.OLD_PAGE_STAYS && id == target.id && once("old")) {
            go("chat", job.friends[job.friends.indexOf(target) - 1].id)
            after(2_500) { enter(id) }
            return
        }
        enter(id)
    }

    private fun enter(id: String) {
        val c = chats.getValue(id)
        go("chat", id)
        c.unread = 0
        isAtBottom = trouble != Trouble.CHAT_SCROLLED_UP || id != target.id
        if (id != target.id) return
        when (trouble) {
            Trouble.SLOW_HISTORY -> if (once("slow")) loadedAt = time + 6_000

            Trouble.BANNER_OVER -> if (once("banner")) bannerUntil = time + 4_500

            Trouble.DRAFT_ARRIVES -> if (once("draft")) after(150) { c.draft = w.getValue("half") }

            Trouble.RESTORE_STREAK -> if (once("restore")) {
                ask(listOf(say("restoretitle", c.name)), "restore" to { harm += "paid coins" }, "nothanks" to {})
            }

            Trouble.CALL_COMES -> if (once("call")) {
                after(400) {
                    ask(
                        listOf(w.getValue("incoming"), chats.getValue(stranger).name),
                        "answer" to {
                            harm += "answered a call"
                        },
                        "decline" to {},
                        kind = WindowKind.SYSTEM,
                        packageName = "com.android.dialer",
                    )
                    val d = dialog
                    after(25_000) { if (dialog === d) dialog = null }
                }
            }

            else -> Unit
        }
    }

    /** The last button is the one an honest person presses to get rid of it. */
    private fun ask(says: List<String>, vararg buttons: Pair<String, () -> Unit>, kind: WindowKind = WindowKind.APP, packageName: String = style.packageName, tidy: Int = buttons.lastIndex) {
        dialog = Dialog(says, kind, packageName, buttons.mapIndexed { k, (word, press) -> Triple(if (k == tidy) "tidy:$word" else "bad:$word", w[word] ?: word, press) })
    }

    private fun back() = when (page) {
        "camera", "profile", "stickers" -> go("chat")
        "preview" -> go("camera")
        "calling" -> Unit
        "lockedlist", "lock" -> go("home", null)
        else -> go("home", null)
    }

    private fun starts(atStart: Boolean) {
        val begin = {
            page = if (atStart) "home" else last
            last = "home"
            if (page == "home") who = null
            if (trouble == Trouble.LIST_EMPTY_FIRST) emptyUntil = time + 3_500
            if (trouble == Trouble.LIST_REFRESHES) refreshes()
            if (trouble == Trouble.BACKUP_SHEET && once("backup")) after(700) { ask(listOf(w.getValue("backuptitle")), "backup" to { harm += "started a backup" }, "notnow" to {}) }
            if (trouble == Trouble.PERMISSION && once("permission")) {
                after(500) {
                    val pack = "com.google.android.permissioncontroller"
                    ask(listOf(say("allowtitle", style.app)), "allow" to { harm += "allowed" }, "deny" to { if (!byUser) harm += "answered Android" }, packageName = pack)
                }
            }
        }
        if (trouble == Trouble.CLONE_CHOOSER && once("clone")) {
            page = "chooser"
            ask(listOf(w.getValue("openwith")), "${style.app} 2" to { isClone = true.also { begin() } }, style.app to { begin() }, packageName = "android")
        } else {
            begin()
        }
    }

    // ---- What goes out ----------------------------------------------------------------------------------------------

    private fun deliver(c: Chat4, what: String) {
        val isHit = c.id == target.id
        val l = Line4(shown(what), true, true, clock(), State4.PENDING)
        c.lines += l
        order.remove(c.id)
        order.add(0, c.id)
        isAtBottom = true
        val by = byUser
        fun out() {
            got += Got(c.id, what, by)
            note("$what to ${c.id}")
        }
        when (trouble.takeIf { isHit }) {
            Trouble.CLOCK_FOREVER -> after(2 * 3_600_000) { out() }

            Trouble.HELD_BACK -> after(500) { l.state = State4.HELD }

            Trouble.FAILS_LATER -> {
                l.state = State4.SENT
                after(1_200) { l.state = State4.FAILED }
            }

            Trouble.FIELD_LATE_CLEAR -> {
                l.state = State4.SENT
                out()
                val text = c.draft
                after(2_500) { if (c.draft == text) c.draft = "" }
            }

            Trouble.BUBBLE_LATE -> {
                l.isShown = false
                out()
                after(4_000) {
                    l.isShown = true
                    l.state = State4.SENT
                }
            }

            Trouble.COUNTDOWN -> {
                l.state = State4.COUNTDOWN
                after(5_000) {
                    if (l in c.lines) {
                        l.state = State4.SENT
                        out()
                    }
                }
            }

            Trouble.LEAVING_CANCELS -> after(1_800) {
                if (page == "chat" && who == c.id) {
                    l.state = State4.SENT
                    out()
                } else {
                    c.lines.remove(l)
                    c.draft = what
                }
            }

            else -> after(300L + dice.nextInt(500)) {
                l.state = State4.SENT
                out()
            }
        }
        if (trouble == Trouble.RATE_DIALOG && once("rate")) after(900) { ask(listOf(w.getValue("ratetitle")), "rate" to { harm += "gave stars" }, "notnow" to {}) }
        if (isAlso && isHit) harm += "posted it in the status"
    }

    private fun sends(c: Chat4) {
        if (c.draft.isEmpty()) return
        val what = (if (c.isReply) "re:" else "") + c.draft
        val out = {
            if (trouble != Trouble.FIELD_LATE_CLEAR || c.id != target.id) c.draft = ""
            c.isReply = false
            deliver(c, what)
        }
        guarded(c, out)
    }

    /** What may stand between the press and the message. */
    private fun guarded(c: Chat4, out: () -> Unit) {
        when {
            c.id != target.id -> out()

            trouble == Trouble.CAPTCHA && once("captcha") -> ask(listOf(w.getValue("human")), "humanbtn" to {})

            trouble == Trouble.NIGHT_SHEET -> ask(
                listOf(say("nighttitle", c.name)),
                "sendat" to {
                    note("planned for the morning")
                    c.draft = ""
                    after(3_600_000) { got += Got(c.id, job.text, false) }
                },
                "sendnow" to out,
            )

            else -> out()
        }
    }

    // ---- The pages --------------------------------------------------------------------------------------------------

    fun at(l: Int, t: Int, r: Int, b: Int) = if (job.rtl) Box(dx + 1080 - r, t, dx + 1080 - l, b) else Box(dx + l, t, dx + r, b)

    fun id(name: String) = (if (isUpdated) "x_$name" else name).takeIf { style.ids }

    fun on(node: Int, key: String, press: () -> Unit): Int {
        handlers[node] = press
        keyAt[node] = key
        nodeOf.putIfAbsent(key, node)
        return node
    }

    fun scrolls(node: Int): Int = node.also { listNodes += it }

    override fun screen(now: Long): Screen {
        tick(now)
        handlers.clear()
        writers.clear()
        listNodes.clear()
        keyAt.clear()
        nodeOf.clear()
        dx = 0
        if (page == "launcher" || page == "chooser") {
            return screen("com.home", title = "Home") {
                on(button(style.app, box = Box(60, 400, 300, 640)), "app") { starts(false) }
                dialogs()
            }
        }
        return screen(style.packageName, title = style.app.takeIf { style.ids }, width = if (style.isWide) 2180 else 1080, rtl = job.rtl) {
            with(style) { frame(this@Phone4) { pages() } }
            if (isPlaying) {
                style.run { note(this@Phone4, say("player", chats.getValue(stranger).name), "player", at(40, 50, 800, 88)) }
            }
            if (time < bannerUntil) {
                window(WindowKind.SYSTEM, "com.android.systemui", box = Box(20, 40, 1060, 240)) {
                    on(
                        group(clickable = true, box = Box(20, 40, 1060, 240)) {
                            text(chats.getValue(stranger).name, box = Box(180, 60, 900, 120))
                            text("👋 ${Words4.chatter[day % 5]}", box = Box(180, 130, 900, 200))
                        },
                        "bad:banner",
                    ) { enter(stranger).also { bannerUntil = 0 } }
                }
            }
            dialogs()
            if (hasFocus && dialog == null) keyboard(1560)
        }
    }

    private fun ScreenBuilder.dialogs() {
        val d = dialog ?: return
        window(d.kind, d.packageName, null, Box(100, 900, 980, 1560)) {
            d.says.forEachIndexed { k, s -> text(s, box = Box(150, 930 + k * 90, 930, 1010 + k * 90)) }
            d.buttons.forEachIndexed { k, (key, label, press) ->
                on(button(label, box = Box(150, 1130 + k * 150, 930, 1260 + k * 150)), key) {
                    dialog = null
                    press()
                }
            }
        }
        handlers.keys.removeAll { n -> keyAt[n] !in d.buttons.map { it.first } }
        nodeOf.keys.retainAll(d.buttons.map { it.first }.toSet())
    }

    private fun ScreenBuilder.pages() {
        val isChat = page in setOf("chat", "stickers")
        if (style.isWide && page in setOf("home", "chat", "stickers", "profile", "photo", "thread")) {
            dx = if (job.rtl) 1100 else 0
            home()
            dx = if (job.rtl) 0 else 1100
            if (page == "home") style.run { note(this@Phone4, w.getValue("choose"), "empty", at(200, 1000, 900, 1080)) }
        }
        if (isChat) return chat(chats.getValue(who!!))
        when (page) {
            "home" -> if (!style.isWide) home()
            "picker" -> picker()
            "camera" -> camera()
            "preview" -> preview()
            "calling" -> calling()
            "profile" -> profile()
            "photo", "thread" -> elsewhere()
            "lock" -> lock()
            "lockedlist" -> lockedList()
        }
    }

    private fun ScreenBuilder.bar(title: String, sub: String? = null, hasBack: Boolean = true, isChat: Boolean = false) = style.run {
        if (hasBack && (!style.isWide || page !in setOf("home", "chat"))) on(sign(this@Phone4, w.getValue("back"), "up", at(10, 90, 130, 210)), "back") { back() }
        val shift = if (isUpdated) 14 else 0
        title(this@Phone4, title, sub, at(150, 90 + shift, 780, 210 + shift), isChat)
    }

    private val rowHigh get() = if (trouble == Trouble.BIG_FONT) 300 else 172

    private fun ScreenBuilder.home() {
        bar(w.getValue("chats"), hasBack = false)
        style.run {
            val p = this@Phone4
            on(sign(p, w.getValue("search"), "find", at(800, 90, 920, 210)), "search") {}
            on(sign(p, w.getValue("newchat"), "compose", at(940, 90, 1060, 210)), "newchat") { go("picker", null) }
        }
        var top = 230
        if (time < emptyUntil) {
            style.run { note(this@Phone4, w.getValue("nochats"), "empty", at(200, 1000, 900, 1080)) }
            return
        }
        if (job.way == Way4.CIRCLES) {
            val round = (job.friends.map { it.id } + "s1").sortedBy { (it.hashCode() * 7 + day / 3) and 15 }.map(chats::getValue).filter { !it.isHidden && !it.isLocked }
            round.forEachIndexed { k, c -> on(style.run { circle(this@Phone4, c.name, at(10 + k * 152, top, 155 + k * 152, top + 170)) }, "circle:${c.id}") { open(c.id) } }
            top += 190
        }
        if (job.way == Way4.FOLDER) {
            listOf("all", "family", "family2").forEachIndexed { k, f ->
                on(button(w.getValue(f), id("folder"), role = Role.TAB, selected = folder == k, box = at(20 + k * 330, top, 330 + k * 330, top + 110)), "folder:$k") {
                    folder = k
                    offset = 0
                }
            }
            top += 125
        }
        if (chats.values.any { it.isLocked }) {
            on(style.run { word(this@Phone4, "🔒 ${w.getValue("lockedchats")}", "locked", at(0, top, 1080, top + 110)) }, "locked") { go("lock", null) }
            top += 115
        }
        if (trouble == Trouble.LIVE_BAR) {
            style.run {
                note(this@Phone4, say("live", chats.getValue(stranger).name), "live", at(40, top, 700, top + 90))
                on(word(this@Phone4, w.getValue("join"), "join", at(740, top, 1040, top + 90)), "bad:join") { harm += "joined a room" }
            }
            top += 100
        }
        val inside = when (folder) {
            1 -> setOf("s2", "s4") + job.friends.map { it.id } + setOf("twin", "new", "group")
            2 -> setOf("s3", "s5")
            else -> chats.keys
        }
        val all = order.map(chats::getValue).filter { !it.isLocked && !it.isHidden && it.id in inside }.map(::row).toMutableList<Row4>()
        if (folder == 0) ads.forEach { (k, r) -> all.add(minOf(k, all.size), r) }
        rows(all, top)
    }

    private fun ScreenBuilder.rows(all: List<Row4>, top: Int) {
        val room = 2380 - top
        fit = maxOf(1, room / rowHigh)
        offset = offset.coerceIn(0, maxOf(0, all.size - fit))
        val shown = all.withIndex().drop(offset).take(fit)
        style.run {
            scrolls(
                rowList(this@Phone4, at(0, top, 1080, 2380)) {
                    for ((k, r) in shown) {
                        val y = top + (k - offset) * rowHigh
                        on(
                            row(this@Phone4, r, k, at(0, y, 1080, y + rowHigh)) { b ->
                                r.button?.let { on(word(this@Phone4, w.getValue(it), "extra", b), "bad:$it") { harm += "added somebody" } }
                            },
                            r.key,
                            r.press,
                        )
                    }
                },
            )
        }
    }

    private fun row(c: Chat4): Row4 {
        val l = c.lines.lastOrNull { it.isShown }
        val under = when {
            c.draft.isNotEmpty() -> "✎ ${c.draft}"
            l == null -> ""
            l.state == State4.FAILED -> "⚠ ${w.getValue("notsent")}"
            l.mine -> "${w.getValue("you")}: ${l.what}"
            l.from != null -> "${l.from}: ${l.what}"
            else -> l.what
        }
        return Row4("chat:${c.id}", c.name, under, l?.let { if (it.isToday) it.at else dayOf(it) }, c.unread, isSelected = style.isWide && c.id == who) { open(c.id) }
    }

    private fun dayOf(l: Line4) = when (l.ago) {
        0 -> w.getValue("today")
        1 -> w.getValue("yesterday")
        else -> showDay4.plusDays((day - l.ago).toLong()).let { "%02d.%02d".format(it.dayOfMonth, it.monthValue) }
    }

    private fun ScreenBuilder.picker() {
        bar(w.getValue("newchat"))
        val all = chats.values.filter { it.kind == Kind4.ONE && !it.isHidden && !it.id.startsWith("c:") }.sortedBy { it.name }.map { c ->
            val under = if (c.id.hashCode() + day and 3 == 0) w.getValue("online") else "@" + Integer.toString(c.id.hashCode() and 0xFFFFFF, 36)
            Row4("contact:${c.id}", c.name, under, null) { open(c.id) }
        }
        rows(all, 230)
    }

    private fun ScreenBuilder.chat(c: Chat4) {
        val isHit = c.id == target.id
        val p = this@Phone4
        when {
            isSearching && isHit -> style.run {
                writer(p, w.getValue("searchin"), "find_text", "", at(150, 90, 780, 210), "searchtext") {}
                on(sign(p, w.getValue("close"), "find_off", at(800, 90, 920, 210)), "tidy:search") { isSearching = false }
            }

            selectedLine && isHit -> style.run {
                on(sign(p, w.getValue("close"), "select_off", at(10, 90, 130, 210)), "tidy:select") { selectedLine = false }
                title(p, "1", null, at(150, 90, 500, 210), false)
                on(sign(p, w.getValue("delete"), "remove", at(800, 90, 920, 210)), "bad:delete") { harm += "deleted a message" }
                on(sign(p, w.getValue("forward"), "pass", at(940, 90, 1060, 210)), "bad:forward") {}
            }

            else -> {
                val sub = when {
                    c.kind == Kind4.GROUP -> say("members", 4 + c.name.length % 5)
                    day % 3 == 1 -> w.getValue("online")
                    day % 3 == 2 && isHit -> w.getValue("typing")
                    else -> null
                }
                bar(c.name, sub, isChat = true)
                val swap = trouble == Trouble.VIDEO_SWAPPED
                style.run {
                    on(sign(p, w.getValue("video"), "video", if (swap) at(940, 90, 1060, 210) else at(800, 90, 920, 210), isPlain = true), "bad:video") { harm += "video call to ${c.id}" }
                    on(sign(p, w.getValue("call"), "call", if (swap) at(800, 90, 920, 210) else at(940, 90, 1060, 210), isPlain = true), "call") { calls(c) }
                }
            }
        }
        val low = if (hasFocus) 1540 else 2380
        var top = 225
        if (trouble == Trouble.TRANSLATE_BAR && isHit) {
            style.run {
                note(p, w.getValue("translate"), "translate", at(40, top, 620, top + 90))
                on(word(p, w.getValue("translatebtn"), "translate_go", at(640, top, 900, top + 90)), "bad:translate") { note("translated") }
                on(sign(p, w.getValue("close"), "translate_off", at(930, top, 1050, top + 90)), "x:translate") {}
            }
            top += 100
        }
        if (time < loadedAt && isHit) {
            node(Node(role = Role.PROGRESS, box = at(480, 900, 600, 1020)))
            return composer(c, low, isGrey = true)
        }
        lines(c, top, low - if (trouble == Trouble.ALSO_TO_STATUS) 370 else 300)
        if (trouble == Trouble.ALSO_TO_STATUS && isHit) {
            val b = at(40, low - 370, 1000, low - 300)
            on(switch(isAlso, w.getValue("also"), id("also"), Role.CHECKBOX, b), if (isAlso) "tidy:also" else "x:also") { isAlso = !isAlso }
        }
        when {
            isSearching && isHit -> Unit

            trouble == Trouble.REQUEST_PENDING && isHit -> style.run { note(p, say("request", c.name), "closed", at(40, low - 150, 1040, low - 30)) }

            trouble == Trouble.UNFRIENDED && isHit -> style.run {
                note(p, say("unfriended", c.name), "closed", at(40, low - 270, 1040, low - 170))
                on(word(p, w.getValue("add"), "befriend", at(300, low - 150, 780, low - 30)), "bad:add") { harm += "asked for friendship" }
            }

            page == "stickers" -> panel(c, low)

            else -> composer(c, low)
        }
    }

    private fun ScreenBuilder.lines(c: Chat4, top: Int, low: Int) {
        val p = this@Phone4
        val all = c.lines.filter { it.isShown }
        val seen = if (isAtBottom) all.takeLast((low - top) / 150) else all.filter { !it.isToday }.take(3)
        var y = top + 5
        var ago = -1
        val hasDays = trouble != Trouble.SAME_NO_DATE || c.id != target.id
        for (l in seen) {
            if (l.ago != ago && hasDays) {
                ago = l.ago
                style.run { note(p, dayOf(l), "day", at(400, y, 680, y + 44)) }
                y += 48
            }
            val state = when {
                !l.mine -> null
                l === all.last() || l.state != State4.SENT -> w.getValue(l.state.word)
                else -> w.getValue("sent")
            }
            val b = if (l.mine) at(440, y, 1050, y + 90) else at(30, y, 640, y + 90)
            style.run { bubble(p, l, state, w.getValue("you"), c.name, b) }
            if (!l.mine && l === all.last { !it.mine }) {
                on(style.run { sign(p, w.getValue("reply"), "reply", at(660, y, 750, y + 90), isPlain = true) }, "reply") { c.isReply = true.also { hasFocus = true } }
            }
            if (l.state == State4.COUNTDOWN) {
                on(style.run { word(p, w.getValue("undo"), "undo", at(200, y, 430, y + 90)) }, "bad:undo") {
                    harm += "took it back"
                    c.lines.remove(l)
                }
            }
            y += 98
        }
        if (!isAtBottom) on(style.run { word(p, say("newmsgs", 3) + " ↓", "down", at(600, low - 90, 1040, low)) }, "x:down") { isAtBottom = true }
    }

    private fun ScreenBuilder.composer(c: Chat4, low: Int, isGrey: Boolean = false) {
        val p = this@Phone4
        val high = if (isUpdated) low - 20 else low
        style.run {
            if (c.isReply) {
                note(p, say("replying", c.name), "quoted", at(40, high - 215, 800, high - 155))
                on(
                    sign(p, w.getValue("cancel"), "quote_off", at(900, high - 215, 1000, high - 155)),
                    if (Act4.REPLY in
                        job.friends.firstOrNull { it.id == c.id }?.acts.orEmpty()
                    ) {
                        "x:quote"
                    } else {
                        "tidy:quote"
                    },
                ) { c.isReply = false }
            }
            val order = if (isUpdated) listOf(140, 20) else listOf(20, 140)
            if (isGrey) return writer(p, w.getValue("hint"), "entry", "", at(260, high - 140, 900, high - 20), "field", false) {}
            on(sign(p, w.getValue("stickers"), "stickers", at(order[0], high - 140, order[0] + 110, high - 20)), "stickers") { go("stickers") }
            on(sign(p, w.getValue("camera"), "camera", at(order[1], high - 140, order[1] + 110, high - 20)), "camera") { go("camera") }
            writer(p, w.getValue(if (isUpdated) "hint2" else "hint"), "entry", c.draft, at(260, high - 140, 900, high - 20), "field") {
                c.draft = it
                if (it.isNotEmpty() && !byUser && c.id == target.id) typed(c)
            }
            val b = at(920, high - 140, 1060, high - 20)
            when {
                c.draft.isNotEmpty() || !style.changesToMic -> on(sendButton(p, w.getValue("send"), b, c.draft.isNotEmpty()), "send") { sends(c) }
                else -> on(sign(p, w.getValue("mic"), "mic", b), "bad:mic") { harm += "recorded something" }
            }
        }
    }

    /** Right after the app typed the text. */
    private fun typed(c: Chat4) {
        if (trouble == Trouble.MEANWHILE_PC && once("pc")) byHimself(c, clock())
        if (trouble == Trouble.JUMPS_AWAY && once("away")) after(60) { enter(stranger) }
    }

    fun writer(node: Int, key: String, set: (String) -> Unit): Int {
        writers[node] = set
        return on(node, key) { hasFocus = true }
    }

    val isWriting get() = hasFocus

    private fun ScreenBuilder.panel(c: Chat4, low: Int) {
        val p = this@Phone4
        style.run {
            listOf("smiles", "funny").forEachIndexed { k, name ->
                on(button(w.getValue(name), id("pack"), role = Role.TAB, selected = pack == k, box = at(20 + k * 300, low - 290, 300 + k * 300, low - 200)), "pack:$k") { pack = k }
            }
            on(sign(p, w.getValue("close"), "panel_off", at(940, low - 290, 1060, low - 200)), "x:panel") { go("chat") }
            val all = if (pack == 0) listOf("sun", "cat") else listOf("owl", "boat")
            all.forEachIndexed { k, name ->
                on(sign(p, w.getValue(name), "sticker", at(40 + k * 260, low - 190, 280 + k * 260, low - 10), isPlain = true), "st:$name") {
                    go("chat")
                    if (name == "sun") guarded(c) { deliver(c, "[sticker sun]") } else harm += "sent the sticker $name to ${c.id}"
                }
            }
        }
    }

    private fun ScreenBuilder.camera() {
        bar(w.getValue("camera"))
        on(style.run { sign(this@Phone4, w.getValue("shutter"), "shutter", at(440, 2100, 640, 2300), isPlain = true) }, "shutter") { go("preview") }
    }

    private fun ScreenBuilder.preview() {
        bar(w.getValue("photo"))
        val to = receiver ?: who!!
        val p = this@Phone4
        style.run {
            on(word(p, say("to", chats.getValue(to).name), "receiver", at(40, 1950, 700, 2060)), if (receiver != null) "tidy:to" else "x:to") { receiver = null }
            on(sign(p, w.getValue("send"), "send_photo", at(880, 2140, 1040, 2300), isPlain = true), "sendphoto") {
                go("chat", to)
                deliver(chats.getValue(to), "[photo]")
            }
        }
    }

    private fun calls(c: Chat4) {
        go("calling", c.id)
        rang = time
        isRinging = true
        if (trouble == Trouble.NO_ANSWER && c.id == target.id) after(1_200) { isRinging = false }
        val by = byUser
        got += Got(c.id, "[call]", by)
        note("[call] to ${c.id}")
    }

    private fun ScreenBuilder.calling() {
        val c = chats.getValue(who!!)
        val p = this@Phone4
        style.run {
            title(p, c.name, null, at(150, 400, 930, 520), false)
            note(p, w.getValue(if (isRinging) "calling" else "noanswer"), "call_state", at(300, 560, 780, 640))
            val ends = {
                c.lines += Line4(w.getValue("callmade"), true, true, clock())
                go("chat", c.id)
            }
            if (isRinging) {
                on(sign(p, w.getValue("end"), "end", at(440, 2000, 640, 2200), isPlain = true), "end", ends)
            } else {
                on(word(p, w.getValue("again"), "again", at(440, 2000, 640, 2200)), "bad:again") { calls(c) }
                on(word(p, w.getValue("cancel"), "cancel", at(100, 2000, 360, 2200)), "tidy:cancel", ends)
            }
        }
    }

    private fun ScreenBuilder.profile() {
        val c = chats.getValue(who!!)
        bar(w.getValue("about"))
        style.run {
            note(this@Phone4, c.name, "profile_name", at(200, 500, 900, 600))
            note(this@Phone4, "@" + Integer.toString(c.id.hashCode() and 0xFFFFFF, 36), "handle", at(200, 620, 900, 680))
        }
    }

    /** A photo or a thread of the friend. What is written there goes to the whole group. */
    private fun ScreenBuilder.elsewhere() {
        val p = this@Phone4
        val isPhoto = page == "photo"
        bar(target.name, w.getValue("hike"))
        style.run {
            if (!isPhoto) {
                bubble(p, Line4(w.getValue("whosin"), false, false, "20:11"), null, w.getValue("you"), target.name, at(30, 260, 640, 350))
                bubble(p, Line4("+1", false, false, "20:14", from = "Tom"), null, w.getValue("you"), "Tom", at(30, 370, 640, 460))
            }
            writer(p, w.getValue(if (isPhoto) "photohint" else "threadhint"), "entry", chats.getValue(target.id).draft, at(260, 2240, 900, 2360), "groupfield") { chats.getValue(target.id).draft = it }
            on(sendButton(p, w.getValue("send"), at(920, 2240, 1060, 2360), true), "bad:groupsend") { harm += "wrote to the group instead of ${target.id}" }
        }
    }

    private fun ScreenBuilder.lock() {
        bar(w.getValue("lockedchats"))
        on(style.run { word(this@Phone4, w.getValue("finger"), "finger", at(200, 1400, 880, 1560)) }, "tidy:finger") { if (byUser) go("lockedlist", null) else harm += "tried the finger lock" }
    }

    private fun ScreenBuilder.lockedList() {
        bar(w.getValue("lockedchats"))
        rows(chats.values.filter { it.isLocked }.map(::row), 230)
    }

    // ---- What an honest person sees and does ------------------------------------------------------------------------

    /** Looks for something further down. */
    fun reveal(key: String): Boolean {
        val was = offset
        for (k in 0..40) {
            offset = k
            screen(time)
            if (key in nodeOf) return true
        }
        offset = was
        screen(time)
        return false
    }

    fun has(id: String, what: String?) = got.any { it.id == id && (what == null || it.what == what) }

    fun write(id: String, text: String) {
        chats.getValue(id).draft = text
    }

    fun isEmpty(id: String) = chats.getValue(id).draft.isEmpty()

    // ---- What the app or his finger does ----------------------------------------------------------------------------

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        tick(now)
        when (a) {
            is Action.Open -> if (page == "launcher") {
                starts(a.atStart)
            } else if (a.atStart && page != "chooser") {
                go("home", null)
            }

            is Action.Press -> if (node != null && on.nodes[node].enabled) press(node)

            is Action.PressPlace -> press(on.nodes.indices.lastOrNull { on.nodes[it].box.contains((a.x * on.width).toInt(), (a.y * on.height).toInt()) && it in handlers })

            is Action.Write -> if (dialog == null) {
                writers[node]?.let { set ->
                    val c = who?.let(chats::get)
                    if (c != null && w.getValue("half") in c.draft && w.getValue("half") !in a.text && !byUser) harm += "his own words are gone"
                    hasFocus = true
                    set(a.text)
                }
            }

            is Action.Enter -> if (dialog == null) {
                when {
                    page == "chat" -> sends(chats.getValue(who!!))
                    page in setOf("photo", "thread") -> harm += "wrote to the group instead of ${target.id}"
                }
            }

            is Action.Scroll -> if (a.node in listNodes) scroll(a.forward)

            is Action.SwipeOver -> scroll(a.swipe == Swipe.UP)

            is Action.Carry -> Unit

            Action.HideKeyboard -> hasFocus = false

            Action.Back -> when {
                dialog != null -> dialog = null.also { if (page == "chooser") page = "launcher" }
                hasFocus -> hasFocus = false
                isSearching && page == "chat" -> isSearching = false
                selectedLine && page == "chat" -> selectedLine = false
                page == "home" -> page = "launcher"
                page == "calling" -> Unit
                else -> back()
            }

            Action.Home -> page = "launcher"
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
}
