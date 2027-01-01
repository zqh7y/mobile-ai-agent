package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.FirstRows
import com.zqh7y.showonce.brain.Learner
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Say
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import org.junit.Test
import java.time.format.DateTimeFormatter
import java.util.Locale

/** He took the first one of the list whenever he was asked. When does the app know what he means, and when must it go on asking? */
internal class FirstRowTest {
    private val titles = listOf("Bees in winter", "Planting bulbs", "The first frost", "Snow in the garden", "Old apple trees", "A pond for frogs", "Seeds to keep")

    private class Item(val name: String, val note: String = "20 min", val isAd: Boolean = false)

    private fun days(n: Int) = (0..3).map { Item(Day(n - it).long) }

    /** @param button null when the row itself is pressed */
    private fun app(n: Int, items: List<Item> = days(n), button: String? = "Play", isLoading: Boolean = false, chat: Boolean = false) = Made(Day(n)) {
        page("home", "Radio") {
            bar("Morning news")
            list(id = "all", box = Box(0, 300, 1080, 300 + items.size * 200)) {
                items.forEachIndexed { k, x ->
                    val y = 300 + k * 200
                    row(id = "item", clickable = button == null || x.isAd, box = Box(0, y, 1080, y + 190)) {
                        if (x.isAd) text("Sponsored", id = "ad_label", box = Box(60, y + 5, 300, y + 25))
                        text(x.name, id = "name", box = Box(60, y + 30, 800, y + 90))
                        text(x.note, id = "note", box = Box(60, y + 100, 800, y + 150))
                        if (button != null && !x.isAd) icon(button, id = "go", box = Box(900, y + 30, 1040, y + 150))
                    }
                }
            }
            if (isLoading) node(Node(role = Role.PROGRESS, viewId = "com.chat:id/loading", box = Box(490, 1500, 590, 1600)))
        }
        page("item", "Radio") {
            text(this@Made["who"] ?: "", id = "contact_name", box = Box(180, 90, 900, 160))
            if (chat) field(hint = "Message", id = "entry", text = typed["entry"], box = Box(40, 2_180, 800, 2_300))
        }
        press { _, row ->
            got += row.orEmpty()
            this["who"] = row.orEmpty()
            if (button == null) go("item")
        }
    }

    private fun task(items: List<Item> = days(0), button: String? = "Play", chat: Boolean = false): Task = shown(app(0, items, button, chat = chat)) {
        touch("first", false) { l, i -> if (button == null) l.rowOf(i)?.second == i else l.face(i).name == button }
        if (chat) type("Hello")
    }

    private class Ran(val got: List<String>, val asked: Int, val task: Task)

    /** @param takes which of the rows he presses when he is asked. Null when he only stops */
    private fun run(app: Made, task: Task, takes: Int?): Ran {
        var asked = 0
        val t = Try(app, task, app.day.date) {
            onAsk = { q, p ->
                asked++
                p.now += 2_000
                if (takes == null || q !is Question.Show && q !is Question.Which) {
                    listOf(RunEvent.Stop(p.now))
                } else {
                    val s = app.screen(p.now)
                    val look = Look(s)
                    val row = look.rows(s.nodes.indexOfFirst { it.role.holdsRows })[takes].node
                    val n = if (s.nodes[row].clickable) row else s.below(row).first { s.nodes[it].clickable }
                    app.byUser = true
                    app.act(Action.Press(n, hold = false, byFinger = false), s, n, p.now)
                    app.byUser = false
                    listOf(RunEvent.UserPressed(look, n, p.now))
                }
            }
        }
        return Ran(app.got, asked, t.learned)
    }

    private fun Task.after(vararg days: Pair<Made, Int>): Task = days.fold(this) { t, (app, takes) -> run(app, t, takes).also { assertThat(it.asked).isEqualTo(1) }.task }

    private val Task.item: Step get() = steps.last { it.mark?.row != null }
    private val Task.isFirst: Boolean get() = item.values.byPosition

    /** Every episode has a title, and its day stands in a line of its own. */
    private fun titled(n: Int) = (0..3).map { k ->
        Item(titles[(n - k + 10) % titles.size], Day(n - k).date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)))
    }

    @Test
    fun `a newer one with a title came on top`() {
        for (button in listOf("Play", null)) {
            val shown = task(titled(0), button)
            // The same list again: nothing to ask.
            run(app(0, titled(0), button), shown, 0).let { r ->
                assertThat(r.asked).isEqualTo(0)
                assertThat(r.got).containsExactly(titled(0)[0].name)
            }
            // He takes the newest one twice.
            val one = run(app(1, titled(1), button), shown, 0)
            assertThat(one.asked).isEqualTo(1)
            assertThat(one.got).containsExactly(titled(1)[0].name)
            val two = run(app(2, titled(2), button), one.task, 0)
            assertThat(two.asked).isEqualTo(1)
            assertThat(two.task.isFirst).isTrue()
            run(app(3, titled(3), button), two.task, null).let { r ->
                assertThat(r.asked).isEqualTo(0)
                assertThat(r.got).containsExactly(titled(3)[0].name)
            }
            // Something older on top is not the newest one.
            run(app(3, titled(3).reversed(), button), two.task, null).let { r ->
                assertThat(r.asked).isEqualTo(1)
                assertThat(r.got).isEmpty()
            }
        }
    }

    @Test
    fun `this one and not the newest one`() {
        val shown = task(titled(0))
        val one = run(app(1, titled(1)), shown, 1)
        assertThat(one.asked).isEqualTo(1)
        assertThat(one.got).containsExactly(titled(0)[0].name)
        assertThat(one.task.isFirst).isFalse()
        // He has said it. The next new one is no reason to ask again.
        val two = run(app(2, titled(2)), one.task, null)
        assertThat(two.asked).isEqualTo(0)
        assertThat(two.got).containsExactly(titled(0)[0].name)
    }

    @Test
    fun `without a day at every row a title is a title`() {
        val none = titled(1).map { Item(it.name) }
        run(app(1, none), task(titled(0).map { Item(it.name) }), null).let { r ->
            assertThat(r.asked).isEqualTo(0)
            assertThat(r.got).containsExactly(titled(0)[0].name)
        }
    }

    @Test
    fun `after two days with the first one it is the first one`() {
        for (button in listOf("Play", null)) {
            val shown = task(button = button)
            assertThat(shown.item.values.byPosition).isFalse()
            val one = shown.after(app(1, button = button) to 0)
            assertWithMessage("$button, one day").that(one.isFirst).isFalse()
            val two = one.after(app(2, button = button) to 0)
            assertWithMessage("$button, two days").that(two.isFirst).isTrue()
            var t = two
            for (n in listOf(3, 4, 8, 20)) {
                val r = run(app(n, button = button), t, null)
                assertWithMessage("$button, day $n").that(r.asked).isEqualTo(0)
                assertWithMessage("$button, day $n").that(r.got).containsExactly(Day(n).long)
                t = r.task
            }
        }
    }

    @Test
    fun `the steps say so, and it can be taken back`() {
        val button = task().after(app(1) to 0, app(2) to 0)
        assertThat(Sentences.of(button.item).say).isEqualTo(Say.PRESS_IN_FIRST)
        assertThat(Sentences.of(button.item).x).isEqualTo("Play")
        val row = task(button = null).after(app(1, button = null) to 0, app(2, button = null) to 0)
        assertThat(Sentences.of(row.item).say).isEqualTo(Say.PICK_FIRST)
        for (t in listOf(button, row)) {
            assertThat(Learner.last(t)?.id).isEqualTo(t.item.id)
            val back = checkNotNull(Learner.undoLast(t, 99))
            assertThat(back.isFirst).isFalse()
            assertThat(back.item.first).isNull()
        }
        assertThat(run(app(3), checkNotNull(Learner.undoLast(button, 99)), null).asked).isEqualTo(1)
    }

    /** A list of episodes as some apps show it: the title is only read aloud, and beside the day stands how big the file is. */
    private fun files(n: Int, titles: Map<Int, String>, isAloud: Boolean = false) = Made(Day(n)) {
        page("home", "Radio") {
            bar("Garden radio")
            list(id = "all", box = Box(0, 300, 1080, 300 + titles.size * 200)) {
                titles.entries.sortedByDescending { it.key }.forEachIndexed { k, (day, title) ->
                    val y = 300 + k * 200
                    row(id = "item", clickable = true, box = Box(0, y, 1080, y + 190)) {
                        if (isAloud) node(Node(viewId = "com.chat:id/padding", description = title, box = Box(32, y + 5, 43, y + 185)))
                        text("Dec $day", id = "published", box = Box(230, y + 60, 330, y + 100))
                        text("1.4 MB", id = "size", box = Box(360, y + 60, 460, y + 100))
                        icon("Play", id = "go", box = Box(900, y + 30, 1040, y + 150))
                    }
                }
            }
        }
        press { _, row -> got += row.orEmpty() }
    }

    @Test
    fun `how big a file is doesn't say which one it is, so a newer one above it is asked about`() {
        val old = mapOf(21 to "Bees in winter", 14 to "Planting bulbs", 7 to "The first frost")
        val t = shown(files(0, old)) { touch("newest", false) { l, i -> l.face(i).name == "Play" } }
        assertThat(t.item.mark?.row?.name).isEqualTo("Dec 21")
        assertThat(run(files(1, old), t, null).asked).isEqualTo(0)
        val now = run(files(1, old + (22 to "Snow in the garden")), t, null)
        assertThat(now.got).isEmpty()
        assertThat(now.asked).isEqualTo(1)
    }

    @Test
    fun `a title that is only read aloud says which one it is, but a newer one on top may be meant`() {
        val old = mapOf(21 to "Bees in winter", 14 to "Planting bulbs", 7 to "The first frost")
        val t = shown(files(0, old, isAloud = true)) { touch("newest", false) { l, i -> l.face(i).name == "Play" } }
        assertThat(t.item.mark?.row?.name).isEqualTo("Bees in winter")
        // On a real phone this was wrong: he meant the newest one, and the app took the one of the show without asking.
        val newer = run(files(1, old + (22 to "Snow in the garden"), isAloud = true), t, null)
        assertThat(newer.asked).isEqualTo(1)
        assertThat(newer.got).isEmpty()
        assertThat(run(files(1, old, isAloud = true), t, null).got).containsExactly("Bees in winter")
        // It is gone, and the one on top is another one.
        val gone = run(files(1, old - 21 + (22 to "Snow in the garden"), isAloud = true), t, null)
        assertThat(gone.got).isEmpty()
        assertThat(gone.asked).isEqualTo(1)
    }

    @Test
    fun `the same day twice is one day`() {
        val later = listOf(Item("Saturday, December 26, 18:00"), Item("Saturday, December 26, 9:00"), Item("Friday, December 25, 9:00"))
        val t = task(listOf(Item("Friday, December 25, 9:00"), Item("Thursday, December 24, 9:00"), Item("Wednesday, December 23, 9:00")))
        val twice = t.after(app(1, later.drop(1)) to 0, app(1, later) to 0)
        assertThat(twice.isFirst).isFalse()
        assertThat(twice.item.first?.answers).hasSize(1)
    }

    @Test
    fun `the second one clears what was learned`() {
        val other = task().after(app(1) to 0, app(2) to 1)
        assertThat(other.item.first).isNull()
        assertThat(other.isFirst).isFalse()
        assertThat(other.after(app(4) to 0).isFirst).isFalse()
    }

    @Test
    fun `one press on another one takes it back`() {
        val t = task().after(app(1) to 0, app(2) to 0)
        // The oldest is on top, so he is asked.
        val r = run(app(5, days(5).reversed()), t, 1)
        assertThat(r.asked).isEqualTo(1)
        assertThat(r.task.isFirst).isFalse()
        assertThat(r.task.item.first).isNull()
    }

    @Test
    fun `when the first place isn't clear, he is asked`() {
        val t = task().after(app(1) to 0, app(2) to 0)
        val old = Item(Day(-20).long, note = "Pinned")
        val pages = mapOf(
            "pinned" to app(4, listOf(old) + days(4)),
            "pinned, and it is the newest" to app(4, listOf(Item(Day(4).long, note = "Pinned")) + days(3)),
            "the oldest first" to app(4, days(4).reversed()),
            "only older ones" to app(4, days(-3)),
            "something else on top" to app(4, listOf(Item("The best of the year")) + days(4)),
            "only one" to app(4, days(4).take(1)),
            "still loading" to app(4, isLoading = true),
            "another button" to app(4, button = "Delete"),
        )
        for ((what, app) in pages) {
            val r = run(app, t, null)
            assertWithMessage(what).that(r.got).isEmpty()
            assertWithMessage(what).that(r.asked).isEqualTo(1)
            assertWithMessage(what).that(r.task.isFirst).isTrue()
        }
    }

    @Test
    fun `an ad on top is never pressed`() {
        val t = task().after(app(1) to 0, app(2) to 0)
        val r = run(app(4, listOf(Item(Day(9).long, isAd = true)) + days(4)), t, null)
        assertThat(r.got - Day(4).long).isEmpty()
    }

    @Test
    fun `nothing is learned from a pinned one, or from a list that isn't in order`() {
        val pinned = { n: Int -> listOf(Item(Day(n).long, note = "Pinned")) + days(n - 1) }
        val mixed = { n: Int -> listOf(Day(n), Day(n - 3), Day(n - 1), Day(n - 2)).map { Item(it.long) } }
        for (items in listOf(pinned, mixed)) {
            val t = task().after(app(1, items(1)) to 0, app(2, items(2)) to 0)
            assertThat(t.isFirst).isFalse()
        }
    }

    @Test
    fun `somebody is never the first one`() {
        val people = { n: Int -> List(4) { Item(listOf("Anna", "Boris", "Carl", "Dana", "Emil", "Fay")[(n + it) % 6]) } }
        val dated = { n: Int -> List(4) { Item(listOf("Anna", "Boris", "Carl", "Dana", "Emil", "Fay")[(n + it) % 6] + ", ${Day(n - it).long}") } }
        val phones = { n: Int -> List(4) { Item("+49 170 55512${40 + n - it}") } }
        val short = { n: Int -> List(4) { Item("050-555-12${40 + n - it}") } }
        for ((what, items) in mapOf("people" to people, "with a day" to dated, "phones" to phones, "short phones" to short)) {
            for (button in listOf("Play", null)) {
                var t = task(items(0), button)
                for (n in listOf(1, 2, 3, 4)) {
                    val r = run(app(n, items(n), button), t, 0)
                    t = r.task
                    assertWithMessage("$what, $button, day $n").that(t.steps.any { it.values.byPosition || it.first != null }).isFalse()
                }
            }
        }
    }

    @Test
    fun `a chat behind the row, or a button that deletes, is never the first one`() {
        val chat = task(button = null, chat = true)
        assertThat(FirstRows.mayMean(chat, chat.flat.first { it.step.mark?.row != null })).isFalse()
        for (button in listOf("Delete", "Call", "Send", "Remove")) {
            var t = task(button = button)
            for (n in 1..3) t = run(app(n, button = button), t, 0).task
            assertWithMessage(button).that(t.steps.any { it.values.byPosition || it.first != null }).isFalse()
        }
    }

    @Test
    fun `which one is newer`() {
        fun isNewer(a: String, b: String) = FirstRows.compare(a, b)?.let { it > 0 && checkNotNull(FirstRows.compare(b, a)) < 0 } == true
        assertThat(isNewer("Friday, January 1", "Thursday, December 31")).isTrue()
        assertThat(isNewer("1 января", "31 декабря")).isTrue()
        assertThat(isNewer("December 25, 2026, 1:05 pm", "December 25, 2026, 9:40 am")).isTrue()
        assertThat(isNewer("Photo taken on Saturday, December 26, 9:40", "Photo taken on Friday, December 25, 9:41")).isTrue()
        assertThat(isNewer("Episode 100", "Episode 99")).isTrue()
        assertThat(FirstRows.compare("5/6/2026", "6/6/2026")).isNull()
        assertThat(FirstRows.compare("9:40", "9:50")).isNull()
        assertThat(FirstRows.compare("Today", "Episode 5")).isNull()
    }
}
