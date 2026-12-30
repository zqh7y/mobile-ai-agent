package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

private const val APP = "com.notes"

/**
 * The screen is read aloud. A double tap goes right to the button, also below the clear window. All we hear is a touch without a place,
 * and the press itself if the app tells it.
 */
class TalkBackTest {
    private var now = 1_000L
    private var explores = true
    private val orders = ArrayList<Order>()
    private val home = screen("com.home", title = "Home") { button("Notes") }
    private var newNote = 0
    private var settings = 0
    private val list = screen(APP, title = "Notes") {
        text("All notes")
        newNote = button("New note", id = "add")
        settings = button("Settings", id = "settings")
        text("Shopping list")
        text("Things to fix")
    }

    private fun editor(title: String? = null, keys: Boolean = false) = screen(APP, title = "New note") {
        text("Write something")
        field("Title", id = "title", text = title)
        button("Save", id = "save")
        text("Pinned")
        text("Colour")
        if (keys) keyboard(top = 1_440)
    }

    private fun mind(onlyOne: Boolean = false) = WatchMind(
        ShowContext("com.own", setOf("com.home"), LocalDate.of(2026, 12, 25)),
        WordHash("x"),
        hiding = setOf(APP),
        way = if (onlyOne) Way.GLASS else Way.BOTH,
        onlyOne = onlyOne,
        explores = { explores },
    )

    private fun WatchMind.tell(s: Sign) {
        orders += on(s)
    }

    private fun WatchMind.see(s: Screen, after: Long = 500) {
        now += after
        tell(Sign.Seen(now, s, hides = true))
    }

    /** The app is in front, and the clear window lies over it. */
    private fun covered(onlyOne: Boolean = false, page: Screen = list) = mind(onlyOne).apply {
        if (!onlyOne) see(home)
        see(page)
        tell(Sign.Covered(now))
        orders.clear()
    }

    private fun WatchMind.doubleTap(then: Screen, node: Int? = null) {
        now += 700
        tell(Sign.Down(now))
        now += 80
        if (node != null) tell(Sign.Clicked(now, APP, node))
        see(then, 400)
        see(then, 2_000)
    }

    private fun asked() = orders.filterIsInstance<Order.Which>().map { it.names }

    private fun pressed() = orders.filterIsInstance<Order.Pressed>().map { it.look.face(it.node).name }

    @Test
    fun `presses that an app hides are asked about, and none of them becomes the way back`() {
        val m = covered()
        m.doubleTap(editor())
        assertThat(asked()).containsExactly(listOf("New note", "Settings"))
        orders += m.answer(newNote)
        orders.clear()
        m.tell(Sign.Covered(now))
        m.doubleTap(list)
        assertThat(asked().singleOrNull().orEmpty().contains("Save") || Order.Missed in orders).isTrue()
        assertThat(m.finish().map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()
    }

    @Test
    fun `a press that is told counts, and so does the back button of the phone`() {
        val m = covered()
        m.doubleTap(editor(), newNote)
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.SystemKey(now + 80, Key.BACK))
        m.see(list)
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "New note", StepKind.BACK).inOrder()
        assertThat(orders.filter { it == Order.Missed || it is Order.Which }).isEmpty()
    }

    @Test
    fun `a hidden press above the open keyboard is told, a key of it isn't`() {
        val m = covered(page = editor(keys = true))
        m.doubleTap(editor(keys = true))
        assertThat(orders).isEmpty()
        m.doubleTap(list)
        assertThat(asked().size + orders.count { it == Order.Missed }).isEqualTo(1)
    }

    /** "Press it yourself." */
    @Test
    fun `the answer to a question can be a double tap below the clear window`() {
        val m = covered(onlyOne = true)
        m.doubleTap(editor(), settings)
        assertThat(pressed()).containsExactly("Settings")
        // The app says nothing: then at least that is known.
        orders.clear()
        covered(onlyOne = true).doubleTap(editor())
        assertThat(orders).contains(Order.Missed)
    }

    @Test
    fun `only a double tap makes a press the user's`() {
        val gaps = listOf("alone" to null, "it was before the double tap" to -50L, "long after it" to 4_000L)
        for ((name, gap) in gaps) {
            val m = covered(onlyOne = true)
            now += 700
            if (gap != null) m.tell(Sign.Down(now))
            m.tell(Sign.Clicked(now + (gap ?: 0), APP, settings))
            assertWithMessage(name).that(pressed()).isEmpty()
        }
        // Without a screen reader a touch beside the glass was on the keyboard or on a bar.
        explores = false
        val m = covered(onlyOne = true)
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Clicked(now + 80, APP, settings))
        assertThat(pressed()).isEmpty()
    }
}
