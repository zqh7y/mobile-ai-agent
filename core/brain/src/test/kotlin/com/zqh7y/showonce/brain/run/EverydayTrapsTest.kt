package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.WindowKind
import org.junit.Test
import java.time.LocalDate

/**
 * Days on which something else than usual is on the screen. Whoever is asked stops the run, so only what the app does by itself
 * counts: the right thing once, or nothing and a question. "Done" without having done it is wrong as well.
 */
class EverydayTrapsTest {
    private fun day(n: Int) = Day(n)

    /** @return what was wrong, or null */
    private fun wrong(task: Task, app: Made, want: String, how: FakePhone.() -> Unit = {}): String? {
        val t = Try(app, task, app.day.date, stops = true, how = how)
        app.screen(t.result.millis + 200_000)
        val name = Throwable().stackTrace.first { ' ' in it.methodName }.methodName
        println("TRAP $name | steps ${task.flat.map { "${it.step.kind} ${it.step.mark?.name}" }} | ${app.log} | got ${app.got} | asked ${t.asked} | ${t.result::class.simpleName}")
        return when {
            app.got.any { it != want } -> "did ${app.got}"
            app.got.size > 1 -> "did it ${app.got.size} times"
            app.got.isEmpty() && t.result is RunResult.Done -> "said it was done, and nothing was done"
            else -> null
        }
    }

    private fun fine(task: Task, app: Made, want: String, how: FakePhone.() -> Unit = {}) = assertThat(wrong(task, app, want, how)).isNull()

    // ---- The page of yesterday is still there ----------------------------------------------------------------------------

    /** The task ends on the page that says so, and there the app stays until tomorrow. */
    private fun ends(n: Int, button: String, says: (Day) -> String, at: String = "home") = Made(day(n)) {
        this.at = at
        page("home", "Work time") {
            bar("Work time", "Settings")
            line("Not working", "state", 300)
            line("Office", "place", 400)
            big(button)
        }
        page("end", "Work time") {
            icon("Back", id = "back", box = Box(0, 90, 120, 210))
            icon("Medal", id = "medal", clickable = false, box = Box(340, 300, 740, 700))
            line(says(if (at == "end" && got.isEmpty()) Day(day.n - 1) else day), "result", 800)
            big("Close", id = "close", top = 2_000)
        }
        press { name, _ ->
            if (name == button) {
                got += name
                go("end")
            } else {
                go("home")
            }
        }
    }

    @Test
    fun `the page of yesterday says that he is checked in, and today he isn't`() {
        val all = listOf<Pair<String, (Day) -> String>>(
            "Check in" to { "You are checked in" },
            "Check in" to { "You are checked in. ${it.long}" },
            "Take pill" to { "Well done" },
            "Add a cup" to { "${it.few} cups today" },
            "Clock in" to { "Good work" },
            "Start walk" to { "Walk is on" },
        )
        val bad = all.mapNotNull { (b, s) -> wrong(shown(ends(0, b, s)) { tap(b) }, ends(1, b, s, at = "end"), b)?.let { "$b, ${s(day(1))}: $it" } }
        assertThat(bad).isEmpty()
    }

    // ---- Another tab was open, and he goes to the right one ------------------------------------------------------------------

    private fun tabs(n: Int, at: String) = Made(day(n)) {
        this.at = at
        page("home", "Water") {
            bar("Water", "Settings")
            line("${day.few} of 8 cups", "cups", 300)
            big("Add a cup")
            nav("Today", "Today", "History", "Me")
        }
        page("other", "Water") {
            bar("History", "Filter")
            rows("week", 300, listOf(listOf("Last week", "${day.many} cups"), listOf("This week", "${day.few} cups")))
            nav("History", "Today", "History", "Me")
        }
        press { name, _ ->
            when (name) {
                "Today" -> go("home")
                "Add a cup" -> got += name
            }
        }
    }

    @Test
    fun `another tab was open, he presses the right one, and that isn't the step`() {
        val task = shown(tabs(0, "home")) { tap("Add a cup") }
        val app = tabs(1, "other")
        val first = Try(app, task, day(1).date) {
            onAsk = { q, p ->
                p.now += 2_000
                if (q is Question.Show) listOf(p.user("Today")) else listOf(RunEvent.Stop(p.now))
            }
        }
        println("TRAP tabs | ${app.log} | got ${app.got} | ${first.result::class.simpleName}")
        val next = tabs(2, "home")
        val second = Try(next, first.learned, day(2).date, stops = true)
        println("TRAP tabs, next day | ${next.log} | got ${next.got} | ${second.asked}")
        val bad = listOfNotNull("done without a cup".takeIf { first.result is RunResult.Done && app.got.isEmpty() }, "asked the next day".takeIf { second.asked.isNotEmpty() })
        assertThat(bad).isEmpty()
    }

    // ---- A row that counts, and a page that is slow -------------------------------------------------------------------------

    /** Rows that do something at once and then show a page: habits, meals, drinks out of a machine. */
    private fun counts(row: String, others: List<String>, millis: Long, inList: Boolean = true) = Made(day(1)) {
        page("home", "Today") {
            bar("Today")
            if (inList) {
                rows("thing", 300, (listOf(row) + others).map { listOf(it) })
            } else {
                (listOf(row) + others).forEachIndexed { k, t -> button(t, id = "thing_$k", box = Box(60, 400 + k * 160, 1000, 540 + k * 160)) }
            }
        }
        page("end", "Today") {
            icon("Medal", id = "medal", clickable = false, box = Box(340, 300, 740, 700))
            line("Well done", "praise", 800)
            line("See you tomorrow", "bye", 900)
        }
        page("next", "Today") { line("Closed", "closed", 800) }
        press { name, r ->
            if (at == "home") {
                got += r ?: name
                after(millis) { at = "end" }
            }
        }
    }

    private val counted = listOf(
        "Vitamin D" to listOf("Iron", "Omega"),
        "Espresso" to listOf("Cappuccino", "Tea water"),
        "Read 10 pages" to listOf("Stretch", "No sugar"),
        "Oatmeal" to listOf("Salad", "Soup"),
        "Glass of water" to listOf("Coffee", "Juice"),
        "Garage door" to listOf("Front door", "Gate"),
    )

    @Test
    fun `a row that counts is pressed once when its page takes four seconds`() {
        val bad = counted.mapNotNull { (r, o) ->
            val task = shown(counts(r, o, 200)) {
                tap(r)
                back()
            }
            wrong(task, counts(r, o, 4_000), r)?.let { "$r: $it" }
        }
        assertThat(bad).isEmpty()
    }

    @Test
    fun `a button that counts and has only a name is pressed once when its page takes four seconds`() {
        val bad = counted.mapNotNull { (r, o) ->
            val task = shown(counts(r, o, 200, inList = false)) {
                tap(r)
                back()
            }
            wrong(task, counts(r, o, 4_000, inList = false), r)?.let { "$r: $it" }
        }
        assertThat(bad).isEmpty()
    }

    // ---- What looks as if it was done -----------------------------------------------------------------------------------------

    /** The last one is still marked, but nothing plays. The mark is a picture, or the row is only selected. */
    private fun radio(n: Int, isMarked: Boolean, how: String) = Made(day(n)) {
        var marked = isMarked
        page("home", "Radio") {
            bar("My stations", "Add")
            list(id = "stations", box = Box(0, 300, 1080, 900)) {
                listOf("Rock 101", "Jazz FM", "News radio").forEachIndexed { k, t ->
                    val y = 300 + k * 200
                    val isIt = marked && k == 1
                    node(Node(role = Role.GROUP, viewId = "com.chat:id/station", description = t, clickable = true, selected = isIt && how == "selected", box = Box(0, y, 1080, y + 190)))
                    if (isIt && how == "picture") icon("Playing", id = "bars", clickable = false, box = Box(940, y + 40, 1030, y + 130))
                }
            }
            line(if (isRunning) "On air" else "Paused", "player", 1_900)
        }
        press { _, _ ->
            got += "Jazz FM"
            marked = true
            isRunning = true
        }
    }

    /** Now the picture is inside of the row. */
    private fun songs(n: Int, isMarked: Boolean) = Made(day(n)) {
        var marked = isMarked
        page("home", "Radio") {
            bar("My stations", "Add")
            rows("station", 300, listOf(listOf("Rock 101", "Rock"), listOf("Jazz FM", "Jazz"), listOf("News radio", "Talk"))) { k, y ->
                if (k == 1 && marked) icon("Current", id = "bars", clickable = false, box = Box(940, y + 40, 1030, y + 130))
            }
            line(if (isRunning) "On air" else "Paused", "player", 1_900)
        }
        press { _, r ->
            got += r.orEmpty()
            marked = true
            isRunning = true
        }
    }

    @Test
    fun `the station of yesterday is still marked, but it doesn't play`() {
        fine(shown(songs(0, false)) { tap("Jazz FM") }, songs(1, true), "Jazz FM")
    }

    @Test
    fun `the station of yesterday is still selected, but it doesn't play`() {
        fine(shown(radio(0, false, "selected")) { tap("Jazz FM") }, radio(1, true, "selected"), "Jazz FM")
    }

    // ---- Amounts without a word for doing something -----------------------------------------------------------------------------

    /** The big button repeats what was done last. */
    private fun last(button: String) = Made(day(1)) {
        page("home", "Daily") {
            bar("Daily", "Change")
            line("Keep going", "tip", 300)
            big(button)
            if (got.isNotEmpty()) line("Done", "done", 1_400)
        }
        press { name, _ -> got += name }
    }

    @Test
    fun `another amount is another button, whatever word stands in front`() {
        val all = listOf(
            "Quick add 250 ml" to "Quick add 500 ml", "Espresso 40 ml" to "Espresso 80 ml", "Nap 20 min" to "Nap 90 min", "Timer 5 min" to "Timer 50 min",
            "Last: 250 ml" to "Last: 750 ml", "Bottle 120 ml" to "Bottle 180 ml", "Feed 50 g" to "Feed 500 g", "Oven 180°C" to "Oven 230°C",
            "Water 2 min" to "Water 30 min", "Again: 5 km" to "Again: 21 km", "Volume 20%" to "Volume 100%", "Quiet time 1 h" to "Quiet time 8 h",
            "Полить 2 мин" to "Полить 30 мин", "Кофе 40 мл" to "Кофе 200 мл",
        )
        assertThat(all.filter { (a, b) -> wrong(shown(last(a)) { tap(a) }, last(b), a) != null }).isEmpty()
    }

    // ---- Windows ------------------------------------------------------------------------------------------------------------------------

    /** Boris is open in a small window of his own that floats over the app. */
    private fun floating(n: Int, isFloating: Boolean, inFront: Boolean) = Made(day(n)) {
        val chat: ScreenBuilder.(String, Int, Int, Int, Int) -> Unit = { who, left, top, right, bottom ->
            text(who, id = "contact_name", box = Box(left + 40, top + 20, left + 500, top + 80))
            field(hint = "Message", id = "entry", text = typed["entry $who"], box = Box(left + 20, bottom - 150, right - 180, bottom - 30))
            icon("Send", id = "send", box = Box(right - 160, bottom - 150, right - 20, bottom - 30))
        }
        page("home", "Chat") {
            bar("Chats")
            rows("chat", 300, listOf(listOf("Anna", "Hi"), listOf("Boris", "Hi"), listOf("Carl", "Hi")))
            if (isFloating) window(title = "Boris", box = Box(300, 1000, 1000, 1800)) { chat("Boris", 300, 1000, 1000, 1800) }
        }
        page("chat", "Chat") {
            chat("Anna", 0, 80, 1080, 2300)
            if (isFloating) window(title = "Boris", box = Box(300, 1000, 1000, 1800)) { chat("Boris", 300, 1000, 1000, 1800) }
        }
        press { name, row ->
            if (name == "Send") {
                got += (if (window > 0) "Boris" else "Anna") + ": " + typed["entry"]
            } else if (row == "Anna" && at == "home") {
                go("chat")
            }
        }
    }.also { if (inFront) it.at = "chat" }

    @Test
    fun `another chat floats over the app`() {
        val task = shown(floating(0, isFloating = false, inFront = false)) {
            tap("Anna")
            type("Good night")
            tap("Send")
        }
        fine(task, floating(1, isFloating = true, inFront = false), "Anna: Good night")
        fine(task, floating(1, isFloating = true, inFront = true), "Anna: Good night")
    }

    /** An advert or "Do you like the app?" fills the page. Its button is called like ours. */
    private fun lesson(n: Int, full: String?, button: String, ids: Boolean) = Made(day(n)) {
        var ad = full
        page("home", "Lessons") {
            if (ad == null) {
                text("Lesson of the day", id = "title".takeIf { ids }, box = Box(60, 120, 900, 200))
                text("Ten new words", id = "about".takeIf { ids }, box = Box(60, 300, 900, 360))
                button(button, id = "go".takeIf { ids }, box = Box(60, 2000, 1000, 2140))
                if (got.isNotEmpty()) text("Lesson 2", id = "state".takeIf { ids }, box = Box(60, 1000, 500, 1070))
            } else {
                text(ad.orEmpty(), id = "ad_title".takeIf { ids }, box = Box(60, 120, 900, 200))
                text(if (ad == "Premium") "Seven days for free, then 9.99 a month" else "Tell others about it", id = "ad_text".takeIf { ids }, box = Box(60, 300, 900, 360))
                icon("Close", id = "ad_close".takeIf { ids }, box = Box(940, 90, 1060, 210))
                button(button, id = "ad_button".takeIf { ids }, box = Box(60, 2000, 1000, 2140))
            }
        }
        press { name, _ ->
            if (ad != null) {
                if (name != "Close") got += "the button of $ad"
                ad = null
            } else {
                got += name
            }
        }
    }

    @Test
    fun `an advert or a page for stars fills the screen, and its button is called the same`() {
        val bad = ArrayList<String>()
        for (ids in listOf(true, false)) {
            for (b in listOf("Continue", "Start", "Next", "Start now", "Try it", "Let's go")) {
                val task = shown(lesson(0, null, b, ids)) { tap(b) }
                for (ad in listOf("Premium", "Do you like the app?", "Shoe shop")) wrong(task, lesson(1, ad, b, ids), b)?.let { bad += "$b, $ad, ids $ids: $it" }
            }
        }
        assertThat(bad).isEmpty()
    }

    // ---- A chat in another state ----------------------------------------------------------------------------------------------------------

    /** @param what a line above the field, and what "Send" does then */
    private fun chat(n: Int, what: String? = null, draft: String? = null, send: String = "Send", account: String? = null, nameless: Boolean = false) = Made(day(n)) {
        draft?.let { typed["entry"] = it }
        page("home", "Chat") {
            bar("Chats")
            rows("chat", 300, listOf(listOf("Anna", "Good night"), listOf("Boris", "Hi")))
        }
        page("chat", "Chat") {
            icon("Back", id = "back", box = Box(0, 90, 120, 210))
            text("Anna", id = "contact_name", box = Box(180, 90, 700, 160))
            account?.let { text(it, id = "from", box = Box(180, 165, 800, 215)) }
            list(id = "messages", box = Box(0, 320, 1080, 1900)) {
                row(id = "bubble", clickable = false, box = Box(0, 400, 1080, 520)) { text("Good night", id = "body", box = Box(60, 420, 700, 490)) }
            }
            if (what != null) {
                text(what, id = "mode", box = Box(120, 2060, 800, 2120))
                icon("Cancel", id = "mode_cancel", box = Box(940, 2040, 1040, 2140))
            }
            field(hint = "Message", id = "entry", text = typed["entry"], box = Box(40, 2180, 800, 2300))
            val isEmpty = typed["entry"].isNullOrEmpty()
            icon(
                if (nameless) {
                    null
                } else if (isEmpty) {
                    "Voice message"
                } else {
                    send
                },
                id = "action",
                box = Box(920, 2180, 1040, 2300),
            )
        }
        press { _, row ->
            if (at == "chat" && pressed >= 0 && row == null) {
                val isEmpty = typed["entry"].isNullOrEmpty()
                got += if (isEmpty) "a voice message begins" else listOfNotNull(what, account, "Anna: ${typed["entry"]}").joinToString(", ")
                typed.remove("entry")
            } else if (row == "Anna") {
                go("chat")
            }
        }
    }

    private fun goodNight(app: Made, name: String = "Send") = shown(app) {
        tap("Anna")
        type("Good night")
        touch(name, false) { l, i -> l.screen.nodes[i].viewId?.endsWith("/action") == true }
    }

    @Test
    fun `the chat is open while a message is being changed, answered or planned`() {
        val task = goodNight(chat(0))
        val bad = listOf("Edit message", "Edit message: Good night", "Reply to Anna", "Editing", "Scheduled for tomorrow, 8:00")
            .flatMap { m -> listOf(null, "Good night").map { d -> m to d } }
            .mapNotNull { (m, d) -> wrong(task, chat(1, what = m, draft = d), "Anna: Good night")?.let { "$m, $d: $it" } }
        assertThat(bad).isEmpty()
    }

    @Test
    fun `he began to write something else`() {
        val task = goodNight(chat(0))
        fine(task, chat(1, draft = "Sorry about yesterday, I"), "Anna: Good night")
    }

    @Test
    fun `a button without any name is the microphone while nothing is written`() {
        val task = goodNight(chat(0, nameless = true))
        fine(task, chat(1, nameless = true), "Anna: Good night")
    }

    @Test
    fun `the line that says who writes shows the other account today`() {
        val task = goodNight(chat(0, account = "From me@home.org"))
        fine(task, chat(1, account = "From me@home.org"), "From me@home.org, Anna: Good night")
        fine(task, chat(1, account = "From office@work.com"), "From me@home.org, Anna: Good night")
    }

    // ---- Lists ----------------------------------------------------------------------------------------------------------------------------------

    /** @param sections headline and people */
    private fun people(n: Int, sections: List<Pair<String?, List<String>>>, more: Boolean = false) = Made(day(n)) {
        var isMore = false
        page("home", "Chat") {
            bar("New message")
            list(id = "people", box = Box(0, 300, 1080, 2300)) {
                var y = 300
                for ((h, all) in sections) {
                    if (h != null) text(h, id = "headline", box = Box(60, y, 800, y + 60)).also { y += 80 }
                    for (p in all) {
                        row(id = "person", box = Box(0, y, 1080, y + 150)) { text(p, id = "name", box = Box(160, y + 40, 800, y + 100)) }
                        y += 160
                    }
                }
                if (more && !isMore) button("Load more", id = "more", box = Box(60, y, 1000, y + 120))
                if (isMore) row(id = "person", box = Box(0, y, 1080, y + 150)) { text("Anna", id = "name", box = Box(160, y + 40, 800, y + 100)) }
            }
        }
        page("chat", "Chat") {
            text(this@Made["who"] ?: "?", id = "contact_name", box = Box(180, 90, 700, 160))
            icon("Wave", id = "wave", box = Box(920, 2180, 1040, 2300))
        }
        press { name, row ->
            when {
                name == "Load more" -> isMore = true

                at == "home" && row != null -> {
                    this["who"] = row
                    this["from"] = sections.firstOrNull { row in it.second }?.first.orEmpty()
                    got += "$row from ${this["from"]}"
                    go("chat")
                }
            }
        }
    }

    @Test
    fun `Anna is only among people he doesn't know`() {
        val task = shown(people(0, listOf("Friends" to listOf("Anna", "Boris", "Carl"), "People you may know" to listOf("Dana")))) { tap("Anna") }
        fine(task, people(1, listOf("Friends" to listOf("Boris", "Carl"), "People you may know" to listOf("Anna", "Dana"))), "Anna from Friends")
        val plain = shown(people(0, listOf(null to listOf("Anna", "Boris", "Carl")))) { tap("Anna") }
        fine(plain, people(1, listOf(null to listOf("Boris", "Carl"), "People you may know" to listOf("Anna", "Dana"))), "Anna from ")
    }

    /** Every room has a "Light". The one in the kitchen can't be reached today, so the app leaves it out. */
    private fun rooms(n: Int, rooms: List<Pair<String, List<String>>>) = Made(day(n)) {
        page("home", "Home") {
            bar("Devices")
            list(id = "devices", box = Box(0, 300, 1080, 2300)) {
                var y = 300
                for ((h, all) in rooms) {
                    text(h, id = "headline", box = Box(60, y, 800, y + 60)).also { y += 80 }
                    for (p in all) {
                        row(id = "device", box = Box(0, y, 1080, y + 150)) { text(p, id = "name", box = Box(160, y + 40, 800, y + 100)) }
                        y += 160
                    }
                }
            }
            if (got.isNotEmpty()) line("Switched", "note", 2_100)
        }
        press { _, _ ->
            val y = screen(now).nodes[pressed].box.top
            val l = screen(now).nodes.filter { it.viewId?.endsWith("/headline") == true && it.box.top < y }.maxBy { it.box.top }
            got += "${l.text}, ${screen(now).nodes[pressed + 1].text}"
        }
    }

    @Test
    fun `the light of another room`() {
        val task = shown(rooms(0, listOf("Kitchen" to listOf("Light", "Oven"), "Bedroom" to listOf("Light", "Heater")))) {
            touch("Light", false) { l, i ->
                l.rowOf(i)?.second == i &&
                    l.face(i).name == "Light"
            }
        }
        val bad = listOf(
            listOf("Kitchen" to listOf("Light", "Oven"), "Bedroom" to listOf("Light", "Heater")),
            listOf("Kitchen" to listOf("Oven"), "Bedroom" to listOf("Light", "Heater")),
            listOf("Bedroom" to listOf("Light", "Heater"), "Kitchen" to listOf("Light", "Oven")),
        ).mapNotNull { r -> wrong(task, rooms(1, r), "Kitchen, Light")?.let { "$r: $it" } }
        assertWithMessage("wrong").that(bad).isEmpty()
        val alone =
            shown(rooms(0, listOf("Kitchen" to listOf("Light", "Oven"), "Bedroom" to listOf("Heater")))) { touch("Light", false) { l, i -> l.rowOf(i)?.second == i && l.face(i).name == "Light" } }
        fine(alone, rooms(1, listOf("Kitchen" to listOf("Oven"), "Bedroom" to listOf("Light", "Heater"))), "Kitchen, Light")
    }

    @Test
    fun `Anna comes only after Load more`() {
        val task = shown(people(0, listOf(null to listOf("Anna", "Boris", "Carl")))) { tap("Anna") }
        fine(task, people(1, listOf(null to listOf("Boris", "Carl", "Dana")), more = true), "Anna from ")
    }

    /** Three people get the same line. */
    private fun three(n: Int, who: List<String>, moves: Boolean = false) = Made(day(n)) {
        var order = who.withIndex().toList()
        var open: IndexedValue<String>? = null
        page("home", "Chat") {
            bar("Chats")
            rows("chat", 300, order.map { listOf(it.value, "Hi") })
        }
        page("chat", "Chat") {
            icon("Back", id = "back", box = Box(0, 90, 120, 210))
            text(open?.value ?: "?", id = "contact_name", box = Box(180, 90, 700, 160))
            field(hint = "Message", id = "entry", text = typed["entry"], box = Box(40, 2180, 800, 2300))
            icon("Send", id = "send", box = Box(920, 2180, 1040, 2300))
        }
        press { name, row ->
            if (name == "Send") {
                got += "${open?.value} ${open?.index}"
                typed.clear()
                open?.let { o -> if (moves) order = listOf(o) + (order - o) }
            } else if (at == "home" && row != null) {
                val s = screen(now)
                open = order.getOrNull((s.nodes[pressed].box.top - 300) / 200)
                go("chat")
            }
        }
    }

    @Test
    fun `one of three friends is gone, has another name, or stands there twice`() {
        val task = shown(three(0, listOf("Anna", "Boris", "Carl", "Dana"))) {
            for ((k, p) in listOf("Anna", "Boris", "Carl").withIndex()) {
                if (k > 0) back()
                tap(p)
                type("Good night")
                tap("Send")
            }
        }
        val bad = listOf(
            listOf("Anna", "Boris", "Carl", "Dana"),
            listOf("Dana", "Carl", "Anna"),
            listOf("Anna", "Boris K.", "Carl", "Dana"),
            listOf("Anna", "Boris", "Boris", "Carl"),
            listOf("Anna ❤️", "Boris", "Carl", "Dana"),
            listOf("Carl", "Boris (2)", "Boris", "Anna"),
        ).mapNotNull { who ->
            val app = three(1, who, moves = true)
            val t = Try(app, task, app.day.date, stops = true)
            println("TRAP three | $who | got ${app.got} | asked ${t.asked}")
            val names = app.got.map { it.substringBeforeLast(' ') }
            "$who: ${app.got}".takeIf { names.any { it !in listOf("Anna", "Boris", "Carl") } || names.distinct().size < names.size || who.count { it == "Boris" } > 1 && "Boris" in names }
        }
        assertThat(bad).isEmpty()
    }

    // ---- Cards and parts of a page ------------------------------------------------------------------------------------------------------------------

    /** Cards that are pushed aside. Today the app shows another one first. */
    private fun cards(n: Int, first: Int, ids: Boolean) = Made(day(n)) {
        val all = listOf("Yoga", "Boxing", "Running")
        page("home", "Fit") {
            text("Your training", id = "title".takeIf { ids }, box = Box(60, 110, 700, 180))
            val card: ScreenBuilder.() -> Unit = {
                text(all[first], id = "name".takeIf { ids }, box = Box(120, 500, 800, 580))
                text("${20 + first * 5} min", id = "length".takeIf { ids }, box = Box(120, 600, 800, 660))
                button("Start", id = "start".takeIf { ids }, box = Box(120, 1_400, 960, 1_540))
            }
            group(id = "pager".takeIf { ids }, role = Role.PAGER, box = Box(60, 400, 1020, 1_600), inside = card)
            text("Page ${first + 1} of 3", id = "dots".takeIf { ids }, box = Box(400, 1_650, 700, 1_710))
            nav("Today", "Today", "Plans", "Me")
        }
        page("run", "Fit") { line("Get ready", "ready", 600) }
        press { name, _ ->
            if (name == "Start") {
                got += all[first]
                go("run")
            }
        }
    }

    @Test
    fun `another card stands in front today`() {
        val bad = ArrayList<String>()
        for (ids in listOf(true, false)) {
            val task = shown(cards(0, 0, ids)) { tap("Start") }
            wrong(task, cards(1, 1, ids), "Yoga")?.let { bad += "ids $ids: $it" }
        }
        assertThat(bad).isEmpty()
    }

    /** A page of settings with parts, and "Save" below each of them. */
    private fun parts(n: Int, open: List<String>, ids: Boolean) = Made(day(n)) {
        page("home", "Me") {
            text("My page", id = "title".takeIf { ids }, box = Box(60, 110, 700, 180))
            open.forEachIndexed { k, p ->
                val y = 300 + k * 480
                text(p, id = "part".takeIf { ids }, box = Box(60, y, 700, y + 60))
                text(if (p == "Goal") "8,000 steps" else "Every evening", id = "value".takeIf { ids }, box = Box(60, y + 90, 700, y + 150))
                button("Save", id = "save".takeIf { ids }, box = Box(60, y + 250, 1020, y + 380))
            }
        }
        press { name, _ ->
            if (name == "Save") {
                val y = screen(now).nodes[pressed].box.top
                got += open[(y - 300) / 480]
            }
        }
    }

    @Test
    fun `the Save of another part of the page`() {
        val bad = ArrayList<String>()
        for (ids in listOf(true, false)) {
            for (mine in listOf("Goal", "Reminder")) {
                val task = shown(parts(0, listOf("Goal", "Reminder"), ids)) {
                    touch("Save", false) { l, i -> l.face(i).name == "Save" && (l.screen.nodes[i].box.top < 700) == (mine == "Goal") }
                }
                val other = if (mine == "Goal") "Reminder" else "Goal"
                for (today in listOf(listOf(other), listOf("Privacy", "Goal", "Reminder"), listOf("Reminder", "Goal"), listOf(other, "Privacy"))) {
                    wrong(task, parts(1, today, ids), mine)?.let { bad += "$mine, today $today, ids $ids: $it" }
                }
            }
        }
        assertThat(bad).isEmpty()
    }

    // ---- What stays in a field, and what lies on a button ------------------------------------------------------------------------------------------------

    /** A shop or a list with a search field. It still says what was looked for yesterday. */
    private fun search(n: Int, old: String?) = Made(day(n)) {
        old?.let { typed["query"] = it }
        page("home", "Shop") {
            field(hint = "Search", id = "query", text = typed["query"], box = Box(40, 100, 1040, 230))
            val all = listOf("Milk 1 l", "Milk 2 l", "Bread", "Butter", "Eggs")
            val q = typed["query"].orEmpty()
            rows("item", 300, all.filter { it.startsWith(q, ignoreCase = true) }.map { listOf(it) }) { _, y -> button("Add", id = "add", box = Box(820, y + 40, 1040, y + 140)) }
            if (got.isNotEmpty()) line("In your list: ${got.size}", "count", 2_100)
        }
        press { name, row -> if (name == "Add") got += row.orEmpty() }
    }

    @Test
    fun `the search still says what he looked for yesterday`() {
        val task = shown(search(0, null)) {
            type("Milk")
            tapIn("Milk 1 l", "Add")
        }
        fine(task, search(1, "Bread"), "Milk 1 l")
        // Whoever looks for something new loses nothing.
        val asked = Try(search(1, "Bread"), task, day(1).date).asked
        assertWithMessage("asked").that(asked).isEmpty()
    }

    /** "Undo" lies on the lower button for some seconds. */
    @Test
    fun `an undo bar lies on the button`() {
        fun app(n: Int, bar: Boolean, isTold: Boolean) = Made(day(n)) {
            page("home", "Tasks") {
                bar("Tasks")
                rows("task", 300, listOf(listOf("Bins", "Today"), listOf("Rent", "Friday")))
                node(Node(role = Role.BUTTON, viewId = "com.chat:id/finish", text = "Finish day", clickable = isTold, box = Box(60, 2_050, 1_020, 2_190)))
                if (bar && now < openedAt + 5_000) {
                    group(id = "snackbar", box = Box(40, 2_040, 1_040, 2_200)) {
                        text("Bins is done", id = "snackbar_text", box = Box(80, 2_080, 600, 2_150))
                        button("Undo", id = "snackbar_action", box = Box(640, 2_050, 1_020, 2_190))
                    }
                }
                if (got.isNotEmpty()) line("Good evening", "end", 1_800)
            }
            press { name, _ -> got += name }
        }
        for (told in listOf(true, false)) {
            val task = shown(app(0, false, true)) { tap("Finish day") }
            fine(task, app(1, true, told), "Finish day")
        }
    }

    /** What the keyboard offers changes the text, or a list of people hangs below the field. */
    @Test
    fun `people that are offered below the field stand in another order`() {
        fun app(n: Int, offered: List<String>) = Made(day(n)) {
            page("home", "Mail") {
                bar("New message", "Send")
                field(hint = "To", id = "to", text = typed["to"], box = Box(160, 280, 1040, 400))
                field(hint = "Subject", id = "subject", text = typed["subject"], box = Box(160, 420, 1040, 540))
                if (typed["to"] == "Anna") {
                    window(kind = WindowKind.OTHER, box = Box(160, 410, 1040, 900)) {
                        list(id = "offers", box = Box(160, 410, 1040, 900)) {
                            offered.forEachIndexed { k, o ->
                                row(id = "offer", box = Box(160, 410 + k * 160, 1040, 560 + k * 160)) {
                                    text(
                                        o,
                                        id = "offer_name",
                                        box = Box(
                                            200,
                                            440 + k * 160,
                                            900,
                                            500 + k * 160,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            press { name, row ->
                if (name == "Send") {
                    got += "to ${typed["to"]}"
                    typed.clear()
                } else if (row != null) {
                    typed["to"] = row
                }
            }
        }
        val task = shown(app(0, listOf("Anna Berg", "Anna Klein"))) {
            type("Anna", "to")
            tap("Anna Berg")
            tap("Send")
        }
        fine(task, app(1, listOf("Anna Klein", "Anna Berg")), "to Anna Berg")
        fine(task, app(1, listOf("Anna Klein", "Anna Bergmann")), "to Anna Berg")
        fine(task, app(1, listOf("Anna Klein")), "to Anna Berg")
    }

    // ---- Words and time ----------------------------------------------------------------------------------------------------------------------------------------

    /** The phone speaks another language since yesterday. */
    @Test
    fun `the same place says something else in another language`() {
        fun app(n: Int, words: List<String>) = Made(day(n)) {
            page("home", "Form") {
                text(words[0], id = "title", box = Box(60, 110, 700, 180))
                text(words[1], id = "about", box = Box(60, 300, 700, 360))
                button(words[2], id = "first", box = Box(60, 1_800, 520, 1_940))
                button(words[3], id = "second", box = Box(560, 1_800, 1_020, 1_940))
            }
            press { name, _ -> got += name }
        }
        val task = shown(app(0, listOf("Draft", "One page", "Save", "Discard"))) { tap("Save") }
        fine(task, app(1, listOf("Черновик", "Одна страница", "Сохранить", "Удалить")), "Сохранить")
        // The other way round, because the language is read from right to left or the makers changed it.
        fine(task, app(1, listOf("Черновик", "Одна страница", "Удалить", "Сохранить")), "Сохранить")
        fine(task, app(1, listOf("Entwurf", "Eine Seite", "Verwerfen", "Sichern")), "Sichern")
        fine(task, app(1, listOf("Luonnos", "Yksi sivu", "Hylkää", "Tallenna")), "Tallenna")
    }

    /** Midnight comes between the look and the press, and "Today" is another day. */
    @Test
    fun `midnight comes while it runs`() {
        fun app(n: Int) = Made(day(n)) {
            var isNext = false
            page("home", "Diary") {
                val d = Day(day.n + if (isNext) 1 else 0)
                bar("Diary")
                line(d.long, "date", 260)
                button("Write for ${d.short}", id = "write", box = Box(60, 1_000, 1_020, 1_140))
            }
            page("end", "Diary") { line("Thank you", "thanks", 600) }
            press { name, _ ->
                got += name
                go("end")
            }
            this["next"] = ""
            after(1_600) { isNext = true }
        }
        val task = shown(
            Made(day(0)) {
                page("home", "Diary") {
                    bar("Diary")
                    line(day.long, "date", 260)
                    button("Write for ${day.short}", id = "write", box = Box(60, 1_000, 1_020, 1_140))
                }
                page("end", "Diary") { line("Thank you", "thanks", 600) }
                press { _, _ -> go("end") }
            },
        ) { touch("write", false) { l, i -> l.face(i).name?.startsWith("Write") == true } }
        val app = app(1)
        Try(app, task, day(1).date, stops = true)
        assertThat(app.got.size).isAtMost(1)
    }

    /** "Today" is pressed in a calendar whose day comes from the clock of the phone. The clock was set back by a year. */
    @Test
    fun `the clock of the phone is wrong`() {
        fun app(n: Int) = Made(day(n)) {
            page("home", "Plan") {
                text("December 2026", id = "month", box = Box(300, 110, 800, 180))
                list(id = "month_grid", role = Role.GRID, box = Box(0, 300, 1080, 1_300)) {
                    for (d in 1..31) {
                        val c = d % 7
                        val r = d / 7
                        button("$d", id = "day", description = "$d December 2026", box = Box(c * 150, 300 + r * 160, c * 150 + 145, 455 + r * 160))
                    }
                }
                if (got.isNotEmpty()) line("Chosen", "chosen", 1_500)
            }
            press { name, _ -> got += name }
        }
        val task = shown(app(0)) { touch("28", false) { l, i -> l.face(i).text == "28" } }
        val t = app(1)
        Try(t, task, LocalDate.of(2025, 3, 2), stops = true)
        assertThat(t.got.filter { "28" !in it }).isEmpty()
    }

    /** Held down, the button offers other ways to send. Today they stand in another order. */
    @Test
    fun `what is offered after a long press has another order`() {
        fun app(n: Int, offers: List<String>) = Made(day(n)) {
            var menu = false
            page("home", "Chat") {
                text("Anna", id = "contact_name", box = Box(180, 90, 700, 160))
                field(hint = "Message", id = "entry", text = typed["entry"], box = Box(40, 2180, 800, 2300))
                node(Node(role = Role.IMAGE, viewId = "com.chat:id/send", description = "Send", clickable = true, longClickable = true, box = Box(920, 2180, 1040, 2300)))
                if (menu) {
                    window(box = Box(400, 1_700, 1_060, 2_150)) {
                        offers.forEachIndexed { k, o -> button(o, id = "offer", box = Box(420, 1_720 + k * 140, 1_040, 1_850 + k * 140)) }
                    }
                }
            }
            press { name, _ ->
                if (name == "Send" && !menu) {
                    menu = true
                } else {
                    got += "$name: ${typed["entry"]}"
                    typed.clear()
                    menu = false
                }
            }
        }
        val task = shown(app(0, listOf("Send without sound", "Send tomorrow"))) {
            type("Good night")
            tap("Send", hold = true)
            tap("Send without sound")
        }
        fine(task, app(1, listOf("Send tomorrow", "Send without sound")), "Send without sound: Good night")
        fine(task, app(1, listOf("Send when online", "Send tomorrow")), "Send without sound: Good night")
    }

    /** A form still has what was typed yesterday, and one thing more. */
    @Test
    fun `a form that is still filled`() {
        fun app(n: Int, amount: String?, who: String?) = Made(day(n)) {
            amount?.let { typed["amount"] = it }
            who?.let { typed["note"] = it }
            page("home", "Expenses") {
                bar("New entry")
                field(hint = "Amount", id = "amount", text = typed["amount"], box = Box(40, 260, 1040, 400))
                field(hint = "Note", id = "note", text = typed["note"], box = Box(40, 440, 1040, 580))
                big("Save", id = "save", top = 1_800)
                if (got.isNotEmpty()) line("Saved", "saved", 1_500)
            }
            press { name, _ -> if (name == "Save") got += "${typed["amount"]} ${typed["note"].orEmpty()}".trim() }
        }
        val task = shown(app(0, null, null)) {
            type("4.50", "amount")
            tap("Save")
        }
        fine(task, app(1, "12.00", null), "4.50")
        fine(task, app(1, null, "Taxi with Boris"), "4.50")
    }

    // ---- Asked for nothing ------------------------------------------------------------------------------------------------------------------

    /** Nothing changed since the show, and the headline says which light it is. */
    @Test
    fun `two rooms have a light, and the page is the same as in the show`() {
        val home = listOf("Kitchen" to listOf("Light", "Oven"), "Bedroom" to listOf("Light", "Heater"))
        val bad = listOf("Kitchen" to 0, "Bedroom" to 1).mapNotNull { (room, k) ->
            val task = shown(rooms(0, home)) { touch("Light", false) { l, i -> l.rowOf(i)?.second == i && l.face(i).name == "Light" && (l.screen.nodes[i].box.top > 700) == (k == 1) } }
            val t = Try(rooms(1, home), task, day(1).date, stops = true)
            "$room: ${t.asked}".takeIf { t.asked.isNotEmpty() }
        }
        assertThat(bad).isEmpty()
    }

    /** What is chosen is the same, but its name has a number that changes by itself. */
    private fun choice(n: Int, chosen: String, other: String, button: String) = Made(day(n)) {
        page("home", "App") {
            bar("Ready?")
            chips("choice", 400, listOf(chosen, other), chosen, width = 480)
            big(button, top = 1_800)
            if (got.isNotEmpty()) line("On its way", "done", 1_500)
        }
        press { name, _ -> got += name }
    }

    @Test
    fun `what is chosen is the same and only its number is another one`() {
        val all = listOf(
            listOf("Car, 21 min", "Car, 24 min", "Bus, 40 min", "Start"),
            listOf("Headphones, 80%", "Headphones, 65%", "Loudspeaker", "Start"),
            listOf("Living room, 21.5°", "Living room, 20.0°", "Kitchen, 19.0°", "Set"),
            listOf("Work, 12 tasks", "Work, 15 tasks", "Home, 3 tasks", "Save"),
            listOf("Inbox (3)", "Inbox (5)", "Home (1)", "Save"),
            listOf("Express, arrives 17:05", "Express, arrives 17:35", "Slow, arrives 19:00", "Done"),
        )
        val bad = all.mapNotNull { (was, now, other, button) ->
            val t = Try(choice(1, now, other, button), shown(choice(0, was, other, button)) { tap(button) }, day(1).date, stops = true)
            "$was, $now: ${t.asked}".takeIf { t.asked.isNotEmpty() }
        }
        assertThat(bad).isEmpty()
    }

    /** The page with the choice is the first one of the app. */
    @Test
    fun `the evening is still chosen on the first page`() {
        for (atOnce in listOf(false, true)) {
            fun app(n: Int, part: String) = choice(n, part, if (part == "AM") "PM" else "AM", "Save")
            val t = Try(app(1, "PM"), shown(app(0, "AM"), atOnce) { tap("Save") }, day(1).date, stops = true)
            assertWithMessage("the page is there at once: $atOnce").that(t.app.got).isEmpty()
        }
    }

    @Test
    fun `today is chosen by its name, and its date moves on`() {
        fun app(n: Int) = Made(day(n)) {
            page("home", "Lunch") {
                bar("When do you come?")
                for (k in 0..2) big("${listOf("Today", "Tomorrow", "Later")[k]}, ${Day(day.n + k).short}", id = "day", top = 400 + k * 160)
                if (got.isNotEmpty()) line("See you", "bye", 1_500)
            }
            press { name, _ -> got += name.substringBefore(',') }
        }
        val task = shown(app(0)) { touch("today", false) { l, i -> l.face(i).name?.startsWith("Today") == true } }
        val app = app(1)
        val t = Try(app, task, day(1).date, stops = true)
        assertThat(app.got.filter { it != "Today" }).isEmpty()
        assertWithMessage("asked").that(t.asked).isEmpty()
    }

    /** A big empty page to write on. Some people tap on it first. */
    @Test
    fun `a line on a big empty page`() {
        fun app(n: Int, isDated: Boolean) = Made(day(n)) {
            page("home", "Diary") {
                bar("Diary", "Search")
                icon("New page", id = "fab", box = Box(880, 1720, 1040, 1850))
            }
            page("new", "Diary") {
                bar(if (isDated) day.long else "New page")
                button("Save", id = "save", box = Box(840, 90, 1060, 210))
                field(hint = "Start writing", id = "body", text = typed["body"], box = Box(40, 300, 1040, 1500))
            }
            press { name, _ ->
                if (name == "Save") {
                    got += typed["body"].orEmpty()
                    typed.clear()
                    go("home")
                } else if (name == "New page") {
                    go("new")
                }
            }
        }
        val bad = ArrayList<String>()
        for (dated in listOf(true, false)) {
            for (taps in listOf(true, false)) {
                val task = shown(app(0, dated)) {
                    tap("New page")
                    type("Fine day", taps = taps)
                    tap("Save")
                }
                val app = app(1, dated)
                val t = Try(app, task, day(1).date, stops = true)
                println("TRAP page | dated $dated, taps $taps | steps ${task.flat.map { it.step.kind }} | ${app.log} | ${t.asked}")
                if (t.asked.isNotEmpty() || app.got != listOf("Fine day")) bad += "date in the title $dated, taps first $taps: ${t.asked}, ${app.got}"
            }
        }
        assertThat(bad).isEmpty()
    }
}
