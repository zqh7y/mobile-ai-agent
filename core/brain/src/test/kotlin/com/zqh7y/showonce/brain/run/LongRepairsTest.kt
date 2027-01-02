package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.WaitProfile
import org.junit.Test

/** What went wrong in long tasks over several apps, one cause at a time. */
internal class LongRepairsTest {
    private fun phone(w: Weather, apps: List<(Weather) -> LongApp>) = LongPhone(w, apps.map { it(w) })

    private fun shown(vararg apps: (Weather) -> LongApp, show: LongHands.(LongPhone) -> Unit): Task {
        val p = phone(Weather(0, 1), apps.toList())
        return LongHands(p).run {
            begin()
            show(p)
            task()
        }
    }

    private fun today(n: Int, vararg apps: (Weather) -> LongApp, set: LongPhone.() -> Unit = {}): LongPhone = phone(Weather(n, 1), apps.toList()).apply(set)

    private fun LongPhone.leftOn(id: String, vararg pages: String, set: LongApp.() -> Unit = {}) = app(id).apply {
        isAlive = true
        stack.clear()
        stack += pages
        set()
    }

    private fun Task.kinds() = flat.map { it.step.kind }

    private fun LongPhone.did(what: String) = log.count { it.substringAfter(' ') == what }

    private val jotting: LongHands.(LongPhone) -> Unit = {
        open("jotter")
        tap("Ideas")
        home()
        open("ticker")
        tap("Today")
        flick("jotter")
        tap("Pin")
    }

    @Test
    fun `a quick swipe to another app is no way back`() {
        val task = shown(::notes, ::todo, show = jotting)
        assertThat(task.kinds()).doesNotContain(StepKind.BACK)
        assertThat(task.flat.filter { it.step.kind == StepKind.OPEN_APP }.map { it.step.values.appPackage }).containsExactly("com.jotter", "com.ticker", "com.jotter").inOrder()
        val p = today(1, ::notes, ::todo)
        assertThat(LongTry(p, task).asked).isEmpty()
        assertThat(p.got).containsExactly("Jotter: pinned Ideas")
    }

    @Test
    fun `back from a link to the app that opened it stays a way back`() {
        val task = shown(::mail, ::browser) {
            open("mailbox")
            tap("Weekly plan")
            tap("Open the plan")
            tap("I have read it")
            back()
            tap("Archive")
        }
        assertThat(task.kinds().takeLast(2)).containsExactly(StepKind.BACK, StepKind.PRESS).inOrder()
    }

    @Test
    fun `a slipped finger is one press, also in a task from before`() {
        val task = shown(::todo) {
            open("ticker")
            tapTwice("Add a task")
            type("Stamps", "what")
            tapAgain("Save the task")
            tapAgain("Stamps")
            tapAgain("Done with it")
        }
        assertThat(task.flat.map { name(it.step) }).containsExactly("ticker", "Add a task", "New task", "Save the task", "Stamps", "Done with it").inOrder()
        assertThat(task.steps.none { it.values.twice }).isTrue()
        val old = task.copy(
            steps = task.steps.flatMap { s ->
                when (name(s)) {
                    "Add a task" -> listOf(s.copy(values = s.values.copy(twice = true)))
                    "Stamps", "Done with it" -> listOf(s.copy(id = "${s.id}x", expected = Expected()), s.copy(wait = WaitProfile(0)))
                    else -> listOf(s)
                }
            },
        )
        for (t in listOf(task, old)) {
            val p = today(1, ::todo)
            assertThat(LongTry(p, t).asked).isEmpty()
            assertThat(p.got).containsExactly("Ticker: task Stamps", "Ticker: did Stamps").inOrder()
            assertThat(p.did("press Add a task")).isEqualTo(1)
        }
    }

    @Test
    fun `plus counts twice`() {
        val cups = { d: Weather ->
            LongApp("cups", "Cups", d) {
                page("home") {
                    line("${this@LongApp["n"].ifEmpty { "0" }} cups", 400)
                    big("Add a cup", 700, "plus")
                }
                press { _, _ -> this["n"] = "${(this["n"].toIntOrNull() ?: 0) + 1}" }
            }
        }
        val task = shown(cups) {
            open("cups")
            tapTwice("Add a cup")
        }
        val p = today(1, cups)
        LongTry(p, task)
        assertThat(p.app("cups")["n"]).isEqualTo("2")
    }

    @Test
    fun `on a slow phone nobody goes back twice from one page`() {
        val task = shown(::maps) {
            open("wayfinder")
            tap("Saved places")
        }
        // A page takes more than two seconds to close on this day.
        val p = today(6, ::maps) { leftOn("wayfinder", "home", "search", "place") }
        assertThat(LongTry(p, task).asked).isEmpty()
        assertThat(p.did("back")).isEqualTo(2)
    }

    @Test
    fun `an app is fetched again after back has led out of it, and nothing is started anew`() {
        val task = shown(::counter) {
            open("tally")
            tap("Write something down")
            tap("Water")
            tap("A lot")
            tap("Keep it")
            tap("Week")
        }
        // Another app came up over this one in the middle, and nobody brought it back.
        val p = today(1, ::counter, ::todo)
        val app = p.app("tally")
        val press = app.onPress
        app.onPress = { what, row ->
            press(what, row)
            if (what == "Keep it") p.after(300) { p.front = null }
        }
        assertThat(LongTry(p, task).asked).isEmpty()
        assertThat(p.got).containsExactly("Tally: Water A lot")
        assertThat(p.did("open com.tally")).isEqualTo(2)
        assertThat(p.did("open com.tally anew")).isEqualTo(0)
    }

    @Test
    fun `after saving the page behind the row is over`() {
        val task = shown(::counter) {
            open("tally")
            tap("Write something down")
            tap("Walk")
            tap("Keep it")
            tap("Write something down")
            tap("Reading")
            tap("Little")
            tap("Keep it")
        }
        val p = today(1, ::counter)
        assertThat(LongTry(p, task).asked).isEmpty()
        assertThat(p.got).containsExactly("Tally: Walk Normal", "Tally: Reading Little").inOrder()
    }

    private fun answering() = shown(::talky) {
        notification("talky", "chat") { this["who"] = "Anna" }
        type("I take care of it", "message")
        tap("Send")
    }

    @Test
    fun `the chat behind a notification is found in the list`() {
        val task = answering()
        for (n in 1..6) {
            val p = today(n, ::talky) { if (n == 2) leftOn("talky", "home", "chat") { this["who"] = "Ben" } }
            assertThat(LongTry(p, task).asked).isEmpty()
            assertThat(p.got).containsExactly("Talky: Anna: I take care of it")
        }
    }

    @Test
    fun `in a list of calls no row is pressed on the way to a chat`() {
        val task = answering()
        val dialer = { d: Weather ->
            LongApp("talky", "Talky", d) {
                page("home") {
                    bar("Calls", back = false)
                    rows("log", 260, listOf("Anna", "Ben", "Mum", "Leo").map { listOf(it, "Yesterday, 18:04") })
                }
                press { what, _ -> phone.got += "called $what" }
            }
        }
        val p = today(1, dialer)
        assertThat(LongTry(p, task).asked).isNotEmpty()
        assertThat(p.log.filter { "press" in it && "user" !in it }).isEmpty()
    }

    @Test
    fun `the button of a question isn't looked for among the tabs`() {
        val task = shown(::todo) {
            open("ticker")
            tap("Feed the cat")
            tap("Done with it")
        }
        val asks = today(1, ::todo) { over = LongPhone.Over("ticker", "home", setOf("Later")) { question("Do you like Ticker?", "Later", "Rate it") } }
        val learned = LongTry(asks, task).learned
        assertThat(learned.steps.any { it.sometimes }).isTrue()
        // On some days the thing is gone. Then that button is no way out, and the tab with the same name is none either.
        fun other(m: Mark) = m.copy(row = m.row?.copy(name = "Paint the fence"), title = m.title?.let { "Paint the fence" }, text = m.text?.takeIf { it != "Feed the cat" })
        val gone = learned.copy(steps = learned.steps.map { x -> x.copy(mark = x.mark?.let(::other)) })
        for (n in 2..6) {
            val p = today(n, ::todo)
            LongTry(p, gone)
            assertThat(p.did("press Later")).isEqualTo(0)
        }
        val again = today(3, ::todo) { over = LongPhone.Over("ticker", "home", setOf("Later")) { question("Do you like Ticker?", "Later", "Rate it") } }
        assertThat(LongTry(again, learned).asked).isEmpty()
        assertThat(again.did("press Later")).isEqualTo(1)
    }

    /** The dishes on the first page are others every day. */
    private fun kitchen(vararg missing: String) = { d: Weather ->
        LongApp("ladle", "Ladle", d) {
            page("home") {
                bar("Ladle", back = false)
                rows("dishes", 260, (listOf("Onion soup", "Apple cake", "Rice bowl", "Potato pan") - missing.toSet()).map { listOf(it, "20 minutes") })
            }
            page("dish", "Dish") {
                bar(this@LongApp["dish"], back = true)
                big(if (this@LongApp["liked"] == this@LongApp["dish"]) "You like it" else "Like it", 900, "like")
            }
            press { what, row ->
                if (what == "Like it") {
                    done("liked ${this["dish"]}")
                    this["liked"] = this["dish"]
                } else if (row != null) {
                    this["dish"] = row
                    go("dish")
                }
            }
        }
    }

    @Test
    fun `a look at something that is gone today stops nobody`() {
        val task = shown(kitchen()) {
            open("ladle")
            tap("Apple cake")
            back()
            tap("Onion soup")
            tap("Like it")
        }
        val p = today(1, kitchen("Apple cake"))
        val t = LongTry(p, task)
        assertThat(t.asked).isEmpty()
        assertThat(p.got).containsExactly("Ladle: liked Onion soup")
        // He hears about it.
        assertThat(t.result.notes).containsExactly(RunNote.Skipped("Apple cake"))
    }

    /** Every folder looks like the one before. */
    private val shelves = { d: Weather ->
        LongApp("drawers", "Drawers", d) {
            val inside = mapOf(
                "Drawers" to listOf("House", "Trips"),
                "House" to listOf("Bills", "Plans"),
                "Trips" to listOf("Bills", "Maps"),
                "Plans" to listOf("Garden"),
                "Maps" to listOf("North", "South"),
            )
            fun folder(page: String, name: () -> String) = page(page) {
                bar(name(), back = page != "home")
                rows("files", 260, inside[name()].orEmpty().map { listOf(it, "Folder") })
                big("Star this folder", 1900, "star")
            }
            folder("home") { "Drawers" }
            folder("one") { this["one"] }
            folder("two") { this["two"] }
            press { what, row ->
                if (row == null) {
                    done("star $what ${if (at == "home") "" else this[at]}")
                } else {
                    val to = if (at == "home") "one" else "two"
                    this[to] = row
                    go(to)
                }
            }
        }
    }

    @Test
    fun `a folder in a folder is one way and not the same for several rows`() {
        val task = shown(shelves) {
            open("drawers")
            tap("House")
            tap("Plans")
            tap("Star this folder")
        }
        // Yesterday he was in another folder that also has one with bills.
        val p = today(1, shelves) {
            leftOn("drawers", "home", "one", "two") {
                this["one"] = "Trips"
                this["two"] = "Maps"
            }
        }
        val t = LongTry(p, task)
        assertThat(t.asked).isEmpty()
        assertThat(p.got).containsExactly("Drawers: star Star this folder Plans")
        assertThat(t.result.notes.filterIsInstance<RunNote.Skipped>()).isEmpty()
    }

    @Test
    fun `one of two dishes is gone, and the other one is done`() {
        val task = shown(kitchen()) {
            open("ladle")
            tap("Apple cake")
            tap("Like it")
            back()
            tap("Onion soup")
            tap("Like it")
        }
        val p = today(1, kitchen("Apple cake"))
        val t = LongTry(p, task)
        // One thing for two dishes. Then he hears that one of them isn't there, and the other one is done.
        assertThat(t.asked).isEmpty()
        assertThat(t.result.notes).containsExactly(RunNote.Skipped("Apple cake"))
        assertThat(p.got).containsExactly("Ladle: liked Onion soup")
    }

    @Test
    fun `an app isn't left before its page has closed`() {
        val task = shown(::todo, ::notes) {
            open("ticker")
            tap("Add a task")
            type("Stamps", "what")
            tap("Save the task")
            open("jotter")
            tap("Ideas")
            recent("ticker")
            tap("Stamps")
            tap("Done with it")
        }
        val p = today(6, ::todo, ::notes)
        assertThat(LongTry(p, task).asked).isEmpty()
        assertThat(p.did("back")).isEqualTo(0)
        assertThat(p.got).containsExactly("Ticker: task Stamps", "Ticker: did Stamps").inOrder()
    }
}
