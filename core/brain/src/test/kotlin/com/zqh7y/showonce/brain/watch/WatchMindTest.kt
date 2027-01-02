package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

private const val HOME = "com.home"
private const val APP = "com.notes"

/** Whole shows in apps that tell their presses, and in apps that hide them. */
class WatchMindTest {
    private var now = 1_000L
    private val orders = ArrayList<Order>()
    private var glass = false

    private val home = screen(HOME, title = "Home") { button("Notes") }
    private var newNote = 0
    private var settings = 0
    private val list = screen(APP, title = "Notes") {
        text("All notes")
        newNote = button("New note", id = "add")
        settings = button("Settings", id = "settings")
        text("Shopping list")
        text("Things to fix")
    }
    private var save = 0
    private var field = 0
    private val editor = screen(APP, title = "New note") {
        text("Write something")
        field = field("Title", id = "title")
        save = button("Save", id = "save")
        text("Pinned")
        text("Colour")
    }
    private var cut = 0
    private val tools = screen(APP, title = "Tools") {
        cut = button("Cut", id = "cut")
        listOf("Copy", "Paste", "Bold", "Slanted", "Colour").forEach { button(it, id = it.lowercase()) }
    }
    private var anna = 0
    private val people = screen(APP, title = "Chats") {
        text("Chats")
        list(id = "list") {
            for (n in listOf("Anna", "Ben", "Mia")) {
                val r = row(id = "row") {
                    text(n, id = "name")
                    text("Hi there", id = "last")
                }
                if (n == "Anna") anna = r
            }
        }
    }
    private var message = 0

    /** What is written on the button that sends, what is read aloud, and what the makers of the app called it. */
    private var sender: Triple<String?, String?, String?> = Triple(null, "Send", "send")

    private fun chat(typed: String? = null, keyboard: Boolean = false, sent: String? = null) = screen(APP, title = "Chat") {
        text("Anna", id = "title")
        button("Call", id = "call")
        list(id = "messages") {
            for (t in listOfNotNull("Hi there", "How are you?", sent)) row(id = "bubble", clickable = false) { text(t, id = "body") }
        }
        message = field(hint = "Message", id = "entry", text = typed, box = Box(40, 1300, 900, 1420))
        val place = Box(920, 1300, 1040, 1420)
        if (typed == null) icon("Voice message", id = "voice", box = place) else sender.let { (t, d, id) -> button(t, id = id, description = d, role = Role.IMAGE, box = place) }
        if (keyboard) keyboard(top = 1440)
    }
    private val options = screen(APP, title = "Settings") {
        switchRow("Dark look", checked = false, id = "dark")
        text("Version 3")
        text("About this app")
        text("Licences")
    }

    private fun mind(way: Way = Way.BOTH, hiding: Set<String> = emptySet(), onlyOne: Boolean = false) =
        WatchMind(ShowContext("com.own", setOf(HOME), LocalDate.of(2026, 12, 25)), WordHash("x"), hiding, way, onlyOne)

    private fun WatchMind.tell(s: Sign) {
        on(s).forEach {
            orders += it
            if (it is Order.Glass) glass = it.on
        }
    }

    private fun WatchMind.see(s: Screen, after: Long = 500, hides: Boolean = false) {
        now += after
        tell(Sign.Seen(now, s, hides))
    }

    /** The app tells what was pressed. */
    private fun WatchMind.click(node: Int, then: Screen? = null) {
        now += 700
        tell(Sign.Down(now))
        now += 80
        tell(Sign.Clicked(now, APP, node))
        then?.let { see(it) }
    }

    /** A finger comes down, something changes, and nobody says why. */
    private fun WatchMind.silent(then: Screen, hides: Boolean = false) {
        now += 700
        tell(Sign.Down(now))
        see(then, 400, hides)
    }

    private fun WatchMind.tap(s: Screen, node: Int, then: Screen? = null, hides: Boolean = true) {
        now += 700
        val b = s.nodes[node].box
        tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, b.centerX, b.centerY)))
        then?.let { see(it, hides = hides) }
    }

    private fun WatchMind.kinds() = finish().map { it.kind }

    @Test
    fun `an app that tells its presses needs no glass`() {
        val m = mind()
        m.see(home)
        m.silent(list)
        m.click(newNote, editor)
        m.click(save, list)
        assertThat(glass).isFalse()
        assertThat(m.steps.map { it.mark?.name ?: it.values.appPackage }).containsExactly(APP, "New note", "Save").inOrder()
        assertThat(orders.filterIsInstance<Order.Count>().map { it.steps }).containsExactly(1, 2, 3).inOrder()
        assertThat(orders).doesNotContain(Order.Missed)
    }

    @Test
    fun `an app that hides its presses gets the glass, and says so once`() {
        val m = mind()
        m.see(home)
        m.see(list, hides = true)
        assertThat(glass).isTrue()
        m.tap(list, newNote, editor)
        m.tap(editor, save, list)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS, StepKind.PRESS).inOrder()
        assertThat(orders.filterIsInstance<Order.Hides>()).containsExactly(Order.Hides(APP))
    }

    private fun views(vararg chosen: String) = screen(APP, title = "Track") {
        button("Open drawer", id = "drawer", box = Box(0, 128, 147, 272))
        chosen.forEachIndexed { k, c ->
            val box = Box(189, 137 + k * 400, 727, 263 + k * 400)
            group(role = Role.PICKER, clickable = true, box = box) { text(c, id = "text1", box = box) }
        }
        text("Speed", box = Box(40, 1200, 400, 1260))
        text("Height", box = Box(40, 1300, 400, 1360))
        button("Begin", id = "begin", box = Box(40, 1500, 1040, 1640))
    }

    private fun choices(vararg lines: String, top: Int = 137) = screen(APP, title = "Popup") {
        lines.forEachIndexed { k, l -> text(l, id = "text1", box = Box(189, top + k * 126, 601, top + 126 + k * 126)) }
    }

    private fun opens(page: Screen, then: Screen): List<String?> {
        val m = mind()
        m.see(home)
        m.silent(list)
        m.click(settings, page)
        m.silent(then)
        m.see(then, 1_200)
        return m.steps.drop(2).map { it.mark?.name }
    }

    @Test
    fun `a drop-down list that doesn't tell its press is known by the list that opens at it`() {
        assertThat(opens(views("Simple view"), choices("Simple view", "Big view", "Log view"))).containsExactly("Simple view")
        assertThat(orders).doesNotContain(Order.Missed)
    }

    @Test
    fun `a list that doesn't say what stood there, lies elsewhere or fits two of them is still asked about`() {
        for ((page, then) in listOf(
            views("Simple view") to choices("Red", "Green", "Blue"),
            views("Simple view") to choices("Simple view", "Big view", "Log view", top = 1500),
            views("Metres", "Metres") to choices("Metres", "Feet", "Miles"),
        )) {
            orders.clear()
            assertThat(opens(page, then)).isEmpty()
            assertThat(orders.count { it == Order.Missed || it is Order.Which }).isEqualTo(1)
        }
    }

    @Test
    fun `a page that was read during the press doesn't count`() {
        // "New note" became "Discard" while the page was being read. That it was once called so must not end up in the step.
        val pressed = screen(APP, title = "Notes") {
            text("All notes")
            button("Discard", id = "add")
            button("Settings", id = "settings")
            text("Shopping list")
            text("Things to fix")
        }
        val m = mind()
        m.see(home)
        m.silent(list)
        now += 700
        m.tell(Sign.Down(now))
        // Began before the finger came down, was over long after it.
        m.tell(Sign.Seen(now - 30, pressed, until = now + 400))
        assertThat(orders.last()).isInstanceOf(Order.Again::class.java)
        m.tell(Sign.Clicked(now + 90, APP, newNote))
        // Began before the app said so, was over after it.
        m.tell(Sign.Seen(now + 85, editor, until = now + 450))
        assertThat(orders.last()).isInstanceOf(Order.Again::class.java)
        m.see(pressed, 1_500)
        assertThat(m.steps.mapNotNull { it.mark?.name }).containsExactly("New note")
    }

    @Test
    fun `a page that was read with the finger still down is the one that was pressed`() {
        val renamed = screen(APP, title = "Notes") {
            text("All notes")
            button("Write a note", id = "add")
            button("Settings", id = "settings")
            text("Shopping list")
            text("Things to fix")
        }
        val m = mind()
        m.see(home)
        m.silent(list)
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Seen(now + 5, renamed, until = now + 50))
        m.tell(Sign.Clicked(now + 90, APP, newNote))
        m.see(editor)
        assertThat(m.steps.mapNotNull { it.mark?.name }).containsExactly("Write a note")
    }

    @Test
    fun `a press that nobody told is missed once, never twice`() {
        val m = mind()
        m.see(tools)
        assertThat(glass).isFalse()
        m.silent(editor)
        // Too many buttons to ask which one it was.
        assertThat(orders).contains(Order.Missed)
        assertThat(orders).contains(Order.Hides(APP))
        assertThat(glass).isTrue()
        m.tell(Sign.Covered(now))
        // The user goes back and presses it again. The way back isn't a step.
        now += 700
        m.tell(Sign.Taken(now))
        m.see(tools)
        m.tap(tools, cut, editor, hides = false)
        m.tap(editor, save, tools, hides = false)
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Cut", "Save").inOrder()
        assertThat(orders.count { it == Order.Missed }).isEqualTo(1)
    }

    @Test
    fun `the way back after a missed press can also be a button`() {
        val m = mind()
        m.see(tools)
        m.silent(editor)
        assertThat(orders).contains(Order.Missed)
        m.click(save, tools)
        m.click(cut, editor)
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Cut").inOrder()
    }

    @Test
    fun `whoever goes on after a missed press goes on`() {
        val m = mind()
        m.see(tools)
        m.silent(editor)
        m.click(field)
        m.tell(Sign.Typed(now + 40, APP, field, "Milk"))
        m.click(save, list)
        m.click(settings, options)
        assertThat(m.finish().map { it.kind })
            .containsExactly(StepKind.OPEN_APP, StepKind.TYPE, StepKind.PRESS, StepKind.PRESS).inOrder()
    }

    @Test
    fun `with only a few buttons it asks which one it was`() {
        val m = mind()
        m.see(list)
        m.silent(editor)
        val q = orders.filterIsInstance<Order.Which>().single()
        assertThat(q.names).containsExactly("New note", "Settings").inOrder()
        assertThat(orders).doesNotContain(Order.Missed)
        // Whatever happens before the answer comes after it.
        m.tell(Sign.Covered(now))
        m.tap(editor, save, options, hides = false)
        assertThat(m.steps.map { it.kind }).containsExactly(StepKind.OPEN_APP)
        orders += m.answer(newNote)
        assertThat(orders.last()).isEqualTo(Order.Count(3))
        val steps = m.finish()
        assertThat(steps.map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "New note", "Save").inOrder()
        assertThat(steps[1].expected.newScreen).isTrue()
    }

    @Test
    fun `it was none of them`() {
        val m = mind()
        m.see(list)
        m.silent(editor)
        assertThat(m.answer(null)).contains(Order.Missed)
        now += 700
        m.tell(Sign.Down(now))
        m.see(list)
        m.click(settings, options)
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Settings").inOrder()
    }

    @Test
    fun `nobody answers, and the show ends`() {
        val m = mind()
        m.see(list)
        m.silent(editor)
        m.tell(Sign.Covered(now))
        m.tap(editor, save, options, hides = false)
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Save").inOrder()
    }

    /** A "Send" that makes room for a microphone is never told: it is gone before anybody could tell. */
    @Test
    fun `send that turns into a microphone`() {
        val m = mind()
        m.see(people)
        m.click(anna, chat())
        m.tell(Sign.Down(now + 300))
        m.see(chat(keyboard = true), 900)
        now += 300
        m.tell(Sign.Down(now))
        m.tell(Sign.Typed(now + 40, APP, message, "Hi Anna"))
        m.see(chat("Hi Anna", keyboard = true))
        val typed = m.steps.size
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Typed(now + 90, APP, message, ""))
        m.tell(Sign.Scrolled(now + 110))
        m.see(chat(keyboard = true, sent = "Hi Anna"))
        // It is clear what happened, so nobody is asked.
        assertThat(orders.filterIsInstance<Order.Which>()).isEmpty()
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(m.steps).hasSize(typed + 1)
        val steps = m.finish()
        assertThat(steps.map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Anna", "Message", "Send").inOrder()
        assertThat(steps[2].values.text).isEqualTo("Hi Anna")
        assertThat(steps[3].once).isTrue()
        assertThat(steps[3].person).isEqualTo("Anna")
    }

    /** Anna's chat, and [text] is typed there and sent with the button that makes room for a microphone. */
    private fun WatchMind.sendsToAnna(text: String, page: (String?, String?) -> Screen = { typed, sent -> chat(typed, keyboard = true, sent = sent) }) {
        see(people)
        click(anna, page(null, null))
        now += 300
        tell(Sign.Down(now))
        tell(Sign.Typed(now + 40, APP, message, text))
        see(page(text, null))
        now += 700
        tell(Sign.Down(now))
        tell(Sign.Typed(now + 90, APP, message, ""))
        see(page(null, text))
    }

    /** "SMS" for the eye, "OK" for the ear: only the id says that it sends. And whoever writes the same every day finds it on the page before. */
    @Test
    fun `it is clear what sent it, whatever is written on it, and also when it is the same as yesterday`() {
        for (s in listOf(Triple("SMS", "OK", "thread_send_message"), Triple(null, "Send", "send"), Triple("Post", null, null), Triple("→", null, "btnSend"))) {
            for (text in listOf("Hi Anna", "Hi there")) {
                orders.clear()
                sender = s
                val m = mind()
                m.sendsToAnna(text)
                assertWithMessage("$s, $text").that(orders.filter { it is Order.Which || it == Order.Missed }).isEmpty()
                val last = m.finish().last()
                assertThat(last.mark?.viewId).isEqualTo(s.third?.let { "$APP:id/$it" })
                assertWithMessage("$s, $text").that(last.once).isTrue()
                assertThat(last.person).isEqualTo("Anna")
            }
        }
    }

    /** Neither word nor id. He is asked which one it was, and then the page shows what it did. */
    @Test
    fun `a button without a word is asked about, and it sent all the same`() {
        sender = Triple("→", null, null)
        val m = mind()
        m.sendsToAnna("Hi Anna")
        val q = orders.filterIsInstance<Order.Which>().single()
        assertThat(q.names).containsExactly("→")
        m.answer(q.nodes.single())
        m.see(chat(keyboard = true, sent = "Hi Anna"))
        val last = m.finish().last()
        assertThat(last.mark?.name).isEqualTo("→")
        assertThat(last.once).isTrue()
        assertThat(last.person).isEqualTo("Anna")
    }

    @Test
    fun `whoever empties a field with the keyboard didn't press send`() {
        val m = mind()
        m.see(people)
        m.click(anna, chat(keyboard = true))
        now += 300
        m.tell(Sign.Down(now))
        m.tell(Sign.Typed(now + 40, APP, message, "Hi Ana"))
        m.see(chat("Hi Ana", keyboard = true))
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Typed(now + 90, APP, message, ""))
        m.see(chat(keyboard = true))
        // "Send" is gone, and the text isn't on the page. Better ask.
        assertThat(orders.filterIsInstance<Order.Which>().single().names).containsExactly("Send")
        m.answer(null)
        now += 300
        m.tell(Sign.Down(now))
        m.tell(Sign.Typed(now + 40, APP, message, "Hi Anna"))
        m.see(chat("Hi Anna", keyboard = true))
        assertThat(m.finish().map { it.values.text ?: it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PICK_IN_LIST, "Hi Anna").inOrder()
    }

    @Test
    fun `the first finger on a text field brings the keyboard and nothing else`() {
        val keys = WindowInfo(WindowKind.KEYBOARD, "com.keys", null, Box(0, 1500, 1080, 2400), layer = 5)
        val m = mind()
        m.see(editor)
        m.silent(editor.copy(windows = editor.windows + keys))
        assertThat(orders.filter { it is Order.Which || it == Order.Missed || it is Order.Glass }).isEmpty()
    }

    @Test
    fun `an app that usually tells changes by itself`() {
        val m = mind()
        m.see(list)
        m.click(settings, options)
        // A finger on nothing. Two seconds later something disappears.
        now += 700
        m.tell(Sign.Down(now))
        m.see(options, 500)
        m.see(screen(APP, title = "Settings") { listOf("Version 3", "About this app", "Licences").forEach { text(it) } }, 1_500)
        assertThat(orders.filter { it is Order.Which || it == Order.Missed || it is Order.Glass }).isEmpty()
    }

    /** Whatever is pressed in a dialog closes it, and then the app can't tell any more. */
    @Test
    fun `the glass covers every dialog and goes with it`() {
        var no = 0
        val ask = screen(APP, title = "Notes") {
            listOf("All notes", "New note", "Settings").forEach { text(it) }
            window(title = "Delete it?", box = Box(100, 900, 980, 1500)) {
                text("Delete this note?")
                button("Delete", id = "yes")
                no = button("Keep", id = "no")
            }
        }
        val m = mind()
        m.see(list)
        m.click(newNote, ask)
        assertThat(glass).isTrue()
        m.tell(Sign.Covered(now))
        m.tap(ask, no, list, hides = false)
        assertThat(glass).isFalse()
        // This app doesn't hide anything. It is not slower than others either.
        assertThat(orders.filterIsInstance<Order.Hides>()).isEmpty()
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "New note", "Keep").inOrder()
    }

    @Test
    fun `an empty page doesn't take the glass away`() {
        val m = mind()
        m.see(list, hides = true)
        m.see(screen(APP) {}, hides = false)
        assertThat(glass).isTrue()
    }

    /** Games and some other apps draw everything themselves and tell nothing at all. */
    @Test
    fun `a page that is one big drawing gets the glass, and a page with buttons takes it away`() {
        val drawing = screen(APP) { repeat(3) { text("") } }
        val m = mind()
        m.see(home)
        m.see(drawing)
        assertThat(glass).isTrue()
        m.tell(Sign.Covered(now))
        now += 700
        m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, 540, 900)))
        m.see(drawing)
        assertThat(glass).isTrue()
        // It may only have been loading.
        m.see(list)
        assertThat(glass).isFalse()
        assertThat(orders.filterIsInstance<Order.Hides>()).isEmpty()
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS_PLACE).inOrder()
    }

    /** The menu is made of real buttons, the board is a drawing. */
    @Test
    fun `a game that tells the presses in its menu says nothing about its board`() {
        val drawing = screen(APP) { group(box = Box(0, 0, 1080, 2400)) {} }
        val m = mind()
        m.see(list)
        m.click(newNote, drawing)
        // It may still be loading.
        assertThat(glass).isFalse()
        assertThat(m.wantsLook).isTrue()
        m.see(drawing, after = 1_000)
        assertThat(glass).isTrue()
        assertThat(m.wantsLook).isFalse()
        m.tell(Sign.Covered(now))
        now += 700
        m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, 540, 900)))
        m.see(drawing)
        m.see(list)
        assertThat(glass).isFalse()
        assertThat(orders.filterIsInstance<Order.Hides>()).isEmpty()
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS, StepKind.PRESS_PLACE).inOrder()
    }

    @Test
    fun `a page that loads for a moment gets no glass`() {
        val m = mind()
        m.see(list)
        m.click(newNote, screen(APP) { group(box = Box(0, 0, 1080, 2400)) {} })
        m.see(editor, after = 300)
        m.see(editor, after = 3_000)
        assertThat(orders).doesNotContain(Order.Glass(true))
        assertThat(m.wantsLook).isFalse()
    }

    @Test
    fun `a board between two rows of buttons gets the glass, and paper below the last row doesn't`() {
        fun game(below: Boolean) = screen(APP, title = "Game") {
            newNote = button("Leave", id = "leave", box = Box(20, 140, 160, 260))
            text("Free the pink arrow", box = Box(20, 300, 1060, 420))
            text("Time 00:30", box = Box(600, 140, 1060, 260))
            text("No lives", box = Box(200, 140, 500, 260))
            if (below) button("Undo", id = "undo", box = Box(700, 2150, 850, 2280))
        }
        for (below in listOf(true, false)) {
            glass = false
            val m = mind()
            m.see(list)
            m.click(settings, game(below))
            m.see(game(below), after = 1_000)
            assertThat(glass).isEqualTo(below)
        }
    }

    @Test
    fun `an empty list is no board`() {
        val empty = screen(APP, title = "Notes") {
            text("Notes", box = Box(20, 140, 1060, 260))
            list(id = "list", box = Box(0, 300, 1080, 2100)) {}
            button("New", id = "add", box = Box(100, 2150, 400, 2280))
            button("Search", id = "find", box = Box(600, 2150, 900, 2280))
        }
        val m = mind()
        m.see(list)
        m.click(settings, empty)
        m.see(empty, after = 2_000)
        assertThat(glass).isFalse()
    }

    @Test
    fun `an app that hid something before gets the glass right away`() {
        val m = mind(hiding = setOf(APP))
        m.see(list)
        assertThat(glass).isTrue()
        // It was said the last time.
        assertThat(orders.filterIsInstance<Order.Hides>()).isEmpty()
    }

    @Test
    fun `the glass is only there where it is needed`() {
        val m = mind()
        m.see(list, hides = true)
        assertThat(glass).isTrue()
        m.tap(list, settings, options, hides = false)
        // Hiding belongs to the page here, not to the app.
        assertThat(glass).isFalse()
        m.see(home)
        assertThat(glass).isFalse()
    }

    @Test
    fun `back with a gesture is back`() {
        val m = mind()
        m.see(list)
        m.click(settings, options)
        m.silent(list)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS, StepKind.BACK).inOrder()
        assertThat(orders).doesNotContain(Order.Missed)
    }

    @Test
    fun `the page below shines through between two pages`() {
        val m = mind()
        m.see(list)
        m.click(settings, options)
        // Something on the second page was pressed in silence. It closed, and the next one took its time.
        m.silent(list)
        assertThat(orders).doesNotContain(Order.Missed)
        now += 900
        m.see(tools)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()
        assertThat(orders).contains(Order.Missed)
    }

    @Test
    fun `gone back, and much later another page came by itself`() {
        val m = mind()
        m.see(list)
        m.click(settings, options)
        m.silent(list)
        now += 5_000
        m.see(tools)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS, StepKind.BACK).inOrder()
    }

    @Test
    fun `back with a gesture on the glass`() {
        val m = mind(hiding = setOf(APP))
        m.see(list)
        m.tap(list, settings, options)
        now += 500
        m.tell(Sign.Taken(now))
        m.see(list)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS, StepKind.BACK).inOrder()
    }

    @Test
    fun `back with the button of the system bar counts once`() {
        val m = mind()
        m.see(list)
        m.click(settings, options)
        now += 700
        m.tell(Sign.Down(now))
        now += 90
        m.tell(Sign.SystemKey(now, Key.BACK))
        m.see(list)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS, StepKind.BACK).inOrder()
    }

    @Test
    fun `home and into another app`() {
        val other = screen("com.lamp", title = "Lamp") { button("On", id = "on") }
        val m = mind()
        m.see(list)
        m.click(settings, options)
        m.silent(home)
        m.silent(other)
        assertThat(m.finish().map { it.values.appPackage ?: it.kind }).containsExactly(APP, StepKind.PRESS, "com.lamp").inOrder()
        assertThat(orders).doesNotContain(Order.Missed)
    }

    @Test
    fun `a switch that moves without a word was pressed too`() {
        val on = screen(APP, title = "Settings") {
            switchRow("Dark look", checked = true, id = "dark")
            text("Version 3")
            text("About this app")
            text("Licences")
        }
        val m = mind()
        m.see(options)
        m.silent(on)
        val q = orders.filterIsInstance<Order.Which>().single()
        assertThat(q.names).containsExactly("Dark look")
        m.answer(q.nodes.single())
        assertThat(m.finish().last().values.switchOn).isTrue()
        assertThat(glass).isTrue()
    }

    @Test
    fun `a page that only scrolls or loads was not pressed`() {
        val m = mind()
        m.see(list)
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Scrolled(now + 60))
        m.see(editor)
        // A touch on an empty place, and nothing happens.
        m.silent(editor)
        // Much later something new comes by itself.
        m.see(options, 5_000)
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `a finger that is still down shows the page before the press`() {
        val m = mind()
        m.see(home)
        m.silent(list)
        now += 700
        m.tell(Sign.Down(now))
        m.see(list, 10)
        now += 60
        m.tell(Sign.Clicked(now, APP, newNote))
        m.see(editor, 150)
        assertThat(m.steps.last().mark?.name).isEqualTo("New note")
        assertThat(m.steps.last().expected.newScreen).isTrue()
    }

    @Test
    fun `too early to say anything`() {
        val m = mind()
        m.see(list)
        now += 700
        m.tell(Sign.Down(now))
        m.see(editor, 200)
        assertThat(orders).contains(Order.Again(150))
        assertThat(orders).doesNotContain(Order.Missed)
        now += 20
        m.tell(Sign.Clicked(now, APP, newNote))
        m.see(editor)
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(m.steps.last().mark?.name).isEqualTo("New note")
    }

    @Test
    fun `keys of the keyboard are no missed presses`() {
        val keys = WindowInfo(WindowKind.KEYBOARD, "com.keys", null, Box(0, 1500, 1080, 2400), layer = 5)
        val typing = editor.copy(windows = editor.windows + keys)
        val m = mind()
        m.see(editor)
        m.click(field, typing)
        now += 300
        m.tell(Sign.Down(now))
        m.tell(Sign.Typed(now + 40, APP, field, "Milk"))
        m.see(typing.copy(nodes = typing.nodes.mapIndexed { i, n -> if (i == field) n.copy(text = "Milk") else n }))
        m.silent(editor.copy(nodes = editor.nodes.mapIndexed { i, n -> if (i == field) n.copy(text = "Milk") else n }))
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(m.finish().last().values.text).isEqualTo("Milk")
    }

    @Test
    fun `one press only`() {
        val m = mind(onlyOne = true)
        m.see(list)
        m.click(settings)
        val p = orders.filterIsInstance<Order.Pressed>().single()
        assertThat(p.node).isEqualTo(settings)
        assertThat(m.steps).isEmpty()

        orders.clear()
        val g = mind(onlyOne = true, hiding = setOf(APP))
        g.see(list)
        g.tap(list, newNote)
        assertThat(orders.filterIsInstance<Order.Pressed>().single().node).isEqualTo(newNote)
    }

    /** "You are offline" lay on "Maybe later". The finger went through, and the message was learned as the button. */
    @Test
    fun `a message lets the finger through to the button below it`() {
        var later = -1
        val page = screen(APP, title = "Note") {
            text("Shopping")
            later = button("Maybe later", id = "no", box = Box(42, 2095, 529, 2221))
            group(id = "bar", box = Box(42, 2000, 1038, 2232)) { text("You are offline", id = "message", box = Box(84, 2063, 836, 2169)) }
        }
        val m = mind(onlyOne = true, hiding = setOf(APP))
        m.see(page)
        now += 700
        m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, 285, 2158, 285, 2158, 70)))
        assertThat(orders.filterIsInstance<Order.Pressed>()).isEmpty()
        m.tell(Sign.Covered(now + 20, on = false))
        m.tell(Sign.Clicked(now + 90, APP, later))
        assertThat(orders.filterIsInstance<Order.Pressed>().single().node).isEqualTo(later)
    }

    @Test
    fun `the bank ends the show`() {
        val m = mind()
        m.see(list)
        m.see(screen("com.leumi.leumiwallet") { button("Accounts") })
        assertThat(orders.last { it !is Order.Count }).isInstanceOf(Order.Stop::class.java)
        val before = orders.size
        m.see(list)
        assertThat(orders).hasSize(before)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `undo takes back one step`() {
        val m = mind()
        m.see(list)
        m.click(settings, options)
        assertThat(m.undo()).containsExactly(Order.Count(1))
    }

    @Test
    fun `the role of a drawing doesn't matter`() {
        val game = screen("com.game") { node(com.zqh7y.showonce.model.Node(role = Role.GROUP, box = Box(0, 0, 1080, 2400))) }
        val m = mind()
        m.see(game, hides = true)
        now += 500
        m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, 540, 1200)))
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP, StepKind.PRESS_PLACE).inOrder()
    }

    // ---- An app that is still starting ------------------------------------------------------------------------------

    /** What Android tells about an app that is too busy to answer. */
    private val nothingYet = Screen(APP, width = 1080, height = 2400, cut = true)

    @Test
    fun `a press on a page that doesn't answer yet is missed, and never becomes a place on the screen`() {
        val m = mind()
        m.see(home)
        m.see(nothingYet)
        assertThat(glass).isTrue()
        now += 700
        m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, 540, 1000)))
        assertThat(orders.count { it == Order.Missed }).isEqualTo(1)
        m.see(list)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `a swipe there is no press`() {
        val m = mind()
        m.see(home)
        m.see(nothingYet)
        now += 700
        m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.MOVE, 540, 1000, 540, 300, 200)))
        assertThat(orders).doesNotContain(Order.Missed)
    }

    /** The app says that something was pressed, but the page was never seen with it. */
    private fun WatchMind.clickSomething() {
        now += 700
        tell(Sign.Down(now))
        now += 80
        tell(Sign.Clicked(now, APP, null))
    }

    @Test
    fun `when an app says that something was pressed and nobody can say what, the user hears of it`() {
        val m = mind()
        m.see(home)
        m.see(nothingYet)
        m.clickSomething()
        m.see(editor)
        assertThat(orders.count { it == Order.Missed }).isEqualTo(1)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `also when the app came to the front since the last look`() {
        val m = mind()
        m.see(home)
        m.clickSomething()
        m.see(editor)
        assertThat(orders.count { it == Order.Missed }).isEqualTo(1)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `and also when the page stays as it is`() {
        val m = mind()
        m.see(home)
        m.see(list)
        m.clickSomething()
        m.see(list)
        assertThat(orders.count { it == Order.Missed }).isEqualTo(1)
    }

    @Test
    fun `a page that was read just before the finger came helps to find out what it was`() {
        val m = mind()
        m.see(home)
        m.see(nothingYet)
        now += 700
        m.tell(Sign.Down(now))
        // The reading began before the finger and ended after it.
        m.tell(Sign.Seen(now - 20, tools, until = now + 400))
        now += 80
        m.tell(Sign.Clicked(now, APP, null))
        m.see(screen(APP, title = "Tools") { listOf("Copy", "Paste", "Bold", "Slanted", "Colour").forEach { button(it, id = it.lowercase()) } }, 1_000)
        val q = orders.filterIsInstance<Order.Which>().single()
        assertThat(q.names).containsExactly("Cut")
        assertThat(orders).doesNotContain(Order.Missed)
        m.answer(q.nodes.single())
        assertThat(m.steps.last().mark?.name).isEqualTo("Cut")
    }

    @Test
    fun `whoever opens an app from the home screen hears nothing`() {
        val m = mind()
        m.see(home)
        now += 700
        m.tell(Sign.Down(now))
        now += 80
        m.tell(Sign.Clicked(now, HOME, null))
        m.see(list)
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    // ---- A finger that is quicker than the phone ----------------------------------------------------------------------

    /** The same page after "Cut" was pressed. */
    private val withoutCut = screen(APP, title = "Tools") { listOf("Copy", "Paste", "Bold", "Slanted", "Colour").forEach { button(it, id = it.lowercase()) } }

    /** A press before the clear window is up. The phone is so slow that it looks again only seconds later. */
    private fun WatchMind.pressTooEarly(changedAfter: Long) {
        see(home)
        see(tools, hides = true)
        now += 700
        val finger = now
        tell(Sign.Down(finger))
        now += 7_000
        tell(Sign.Covered(now))
        now += 100
        tell(Sign.Seen(now, withoutCut, hides = true, changed = finger + changedAfter))
    }

    @Test
    fun `a press before the clear window is up isn't forgotten, however late the phone looks`() {
        val m = mind()
        m.pressTooEarly(changedAfter = 200)
        assertThat(orders.filterIsInstance<Order.Which>().single().names).containsExactly("Cut")
    }

    @Test
    fun `what changes long after the finger has its own reasons, however late the phone looks`() {
        val m = mind()
        m.pressTooEarly(changedAfter = 6_900)
        assertThat(orders.none { it is Order.Which || it == Order.Missed }).isTrue()
    }

    @Test
    fun `a press in an app that was never looked at is told when the app hides it`() {
        val m = mind()
        m.see(home)
        now += 1_000
        m.tell(Sign.Opened(now, APP))
        now += 300
        m.tell(Sign.Down(now))
        now += 100
        // Pages that come up because of the press say nothing about when the app came up.
        m.tell(Sign.Opened(now, APP))
        m.see(list, 1_000, hides = true)
        assertThat(orders.count { it == Order.Missed }).isEqualTo(1)
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `the finger that opened the app is no missed press, and an app that tells its presses needs no word`() {
        for (hides in listOf(true, false)) {
            val m = mind()
            m.see(home)
            now += 1_000
            if (!hides) m.tell(Sign.Opened(now - 500, APP))
            m.tell(Sign.Down(now))
            now += 400
            m.tell(Sign.Opened(now, APP))
            m.see(list, 1_000, hides)
            assertThat(orders).doesNotContain(Order.Missed)
        }
    }

    /** A quick phone only says that the list scrolled. That the field is empty and the button is another one, the page has to tell. */
    @Test
    fun `send that turns into a microphone, and nobody says that the field is empty`() {
        for (told in listOf(true, false)) {
            orders.clear()
            val m = mind()
            m.see(people)
            m.click(anna, chat())
            m.tell(Sign.Down(now + 300))
            m.see(chat(keyboard = true), 900)
            now += 300
            if (told) m.tell(Sign.Down(now))
            m.tell(Sign.Typed(now + 40, APP, message, "Hi Anna"))
            m.see(chat("Hi Anna", keyboard = true))
            now += 700
            m.tell(Sign.Down(now))
            m.tell(Sign.Scrolled(now + 110, moved = false))
            m.see(chat(keyboard = true, sent = "Hi Anna"))
            m.see(chat(keyboard = true, sent = "Hi Anna"))
            assertThat(orders.filter { it is Order.Which || it == Order.Missed }).isEmpty()
            val steps = m.finish()
            assertThat(steps.map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Anna", "Message", "Send").inOrder()
            assertThat(steps.last().kind).isEqualTo(StepKind.PRESS)
            assertThat(steps.last().once).isTrue()
            assertThat(steps.last().person).isEqualTo("Anna")
        }
    }

    // ---- A press that nobody noticed --------------------------------------------------------------------------------

    /** An app that hides its presses, and "Hi Anna" stands in her chat. The clear window is on the page. */
    private fun WatchMind.writesUnderTheGlass(text: String = "Hi Anna") {
        see(people, hides = true)
        tap(people, anna, chat(keyboard = true))
        for (n in 1..text.length) tell(Sign.Typed(now + n * 150, APP, message, text.take(n)))
        now += text.length * 150
        see(chat(text, keyboard = true), hides = true)
    }

    private fun WatchMind.empties(then: Screen, clicked: Boolean = false) {
        now += 900
        tell(Sign.Scrolled(now))
        tell(Sign.Typed(now + 60, APP, null, ""))
        now += 60
        val before = orders.size
        see(then, 100, hides = true)
        if (clicked) tell(Sign.Clicked(now + 50, APP, null))
        // Whoever wants to look again gets another look.
        if (orders.drop(before).any { it is Order.Again }) see(then, 400, hides = true)
    }

    private fun missed() = orders.count { it == Order.Missed }

    @Test
    fun `a message that went out without a press is said to be missed`() {
        for (blind in listOf(false, true)) {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.writesUnderTheGlass()
            // A slow phone sometimes sees only half a page.
            if (blind) m.see(screen(APP, title = "Chat") { text("Anna", id = "title") }, hides = true)
            m.empties(chat(sent = "Hi Anna", keyboard = true))
            assertWithMessage("blind $blind").that(missed()).isEqualTo(1)
            m.see(chat(sent = "Hi Anna", keyboard = true), hides = true)
            assertWithMessage("only once").that(missed()).isEqualTo(1)
            assertThat(m.finish().map { it.values.text ?: it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PICK_IN_LIST, "Hi Anna").inOrder()
        }
    }

    @Test
    fun `the next finger is no answer to the lost press`() {
        val m = mind(hiding = setOf(APP))
        m.writesUnderTheGlass()
        now += 900
        m.tell(Sign.Typed(now, APP, null, ""))
        val sent = chat(sent = "Hi Anna", keyboard = true)
        m.see(sent, 100, hides = true)
        m.tap(sent, 2)
        m.tell(Sign.Clicked(now + 50, APP, null))
        assertThat(missed()).isEqualTo(1)
    }

    @Test
    fun `it is quiet when the press came, also when it came late`() {
        val pressed = mind(hiding = setOf(APP))
        pressed.writesUnderTheGlass()
        val page = chat("Hi Anna", keyboard = true)
        pressed.tap(page, page.nodes.indexOfLast { it.viewId == "$APP:id/send" })
        pressed.empties(chat(sent = "Hi Anna", keyboard = true))
        assertThat(missed()).isEqualTo(0)
        assertThat(pressed.finish().last().once).isTrue()

        val late = mind(hiding = setOf(APP))
        late.writesUnderTheGlass()
        late.empties(chat(sent = "Hi Anna", keyboard = true), clicked = true)
        assertThat(missed()).isEqualTo(0)
    }

    @Test
    fun `letters that go one by one were taken out by the user`() {
        val m = mind(hiding = setOf(APP))
        m.writesUnderTheGlass("Hi")
        m.tell(Sign.Typed(now + 100, APP, message, "H"))
        m.empties(chat(keyboard = true))
        assertThat(missed()).isEqualTo(0)
    }

    @Test
    fun `what was typed before the field could be seen is found when the page is there`() {
        val half = screen(APP, title = "Chat") { text("Anna", id = "title") }
        for (comes in listOf(true, false)) {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.see(people, hides = true)
            m.tap(people, anna, half)
            now += 1_500
            for (n in 1..7) m.tell(Sign.Typed(now + n * 150, APP, null, "Hi Anna".take(n)))
            now += 1_100
            if (comes) m.see(chat("Hi Anna", keyboard = true), hides = true)
            val page = chat("Hi Anna", keyboard = true)
            m.tap(page, page.nodes.indexOfLast { it.viewId == "$APP:id/send" }, chat(sent = "Hi Anna", keyboard = true))
            assertWithMessage("the page comes: $comes").that(missed() > 0).isEqualTo(!comes)
            if (!comes) continue
            val typed = m.finish().single { it.kind == StepKind.TYPE }
            assertThat(typed.values.text).isEqualTo("Hi Anna")
            assertThat(typed.values.intoEmpty).isTrue()
        }
    }

    @Test
    fun `Save that closes its page at once is not the way back`() {
        fun notes(milk: Boolean) = screen(APP, title = "Notes") {
            text("All notes")
            newNote = button("New note", id = "add")
            for (t in listOfNotNull("Shopping list", "Things to fix", "Books to read", "Milk".takeIf { milk })) text(t)
        }
        for (kept in listOf(true, false)) {
            for (keys in listOf(true, false)) {
                orders.clear()
                val m = mind()
                m.see(notes(milk = false))
                m.click(newNote, editor)
                val typing = screen(APP, title = "New note") {
                    text("Write something")
                    field = field("Title", id = "title", text = "Milk")
                    save = button("Save", id = "save")
                    text("Pinned")
                    text("Colour")
                    if (keys) keyboard()
                }
                m.click(field)
                m.tell(Sign.Typed(now + 40, APP, field, "Milk"))
                m.see(typing)
                m.silent(notes(milk = kept))
                val isAsked = orders.any { it is Order.Which || it == Order.Missed }
                assertWithMessage("kept $kept, keyboard $keys").that(isAsked).isEqualTo(kept)
                // Back by hand saves it in some apps, too. The edge of the page tells.
                if (kept || !keys) assertThat(StepKind.BACK in m.kinds()).isEqualTo(!kept)
            }
        }
    }

    @Test
    fun `whoever writes after a missed press isn't on the way back`() {
        val m = mind()
        m.see(tools)
        m.silent(editor)
        assertThat(orders).contains(Order.Missed)
        m.click(field)
        m.tell(Sign.Typed(now + 40, APP, field, "Milk"))
        m.click(save, tools)
        assertThat(m.finish().map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.TYPE, StepKind.PRESS).inOrder()
    }

    /** The app opens slowly. Before we have looked at it even once, a finger is on it. */
    private fun WatchMind.pressBeforeTheFirstLook(then: Screen, meanwhile: () -> Unit = {}) {
        see(home)
        now += 1_000
        tell(Sign.Down(now))
        now += 300
        tell(Sign.Opened(now, APP))
        now += 2_000
        tell(Sign.Down(now))
        now += 100
        tell(Sign.Clicked(now, APP, null))
        meanwhile()
        see(then, 1_500)
    }

    @Test
    fun `a press before the first look at an app is never forgotten, whatever comes after it`() {
        val meanwhile = listOf<Pair<String, (WatchMind) -> Unit>>(
            "nothing" to {},
            "the page slides to another tab" to { it.tell(Sign.Scrolled(now + 200)) },
            "a list has new rows" to { it.tell(Sign.Scrolled(now + 200, moved = false)) },
            "one more finger" to { it.tell(Sign.Down(now + 300)) },
            "one more finger that scrolls" to {
                it.tell(Sign.Down(now + 300))
                it.tell(Sign.Scrolled(now + 400))
            },
            "the user types" to { it.tell(Sign.Typed(now + 500, APP, null, "Milk")) },
        )
        for ((what, happens) in meanwhile) {
            now = 1_000
            orders.clear()
            val m = mind()
            m.pressBeforeTheFirstLook(editor) { happens(m) }
            m.see(editor, 1_000)
            assertWithMessage(what).that(orders.count { it == Order.Missed }).isEqualTo(1)
        }
    }

    @Test
    fun `whoever goes back after that and presses again has a task without the way back`() {
        for (byArrow in listOf(false, true)) {
            now = 1_000
            orders.clear()
            var arrow = 0
            val chat = screen(APP, title = "Chat") {
                arrow = icon("Back", id = "up", box = Box(0, 80, 140, 220))
                text("Anna", id = "title")
                text("How are you?")
                text("Hi there")
                field(hint = "Message", id = "entry")
            }
            val m = mind()
            m.pressBeforeTheFirstLook(chat)
            assertThat(orders).contains(Order.Missed)
            if (byArrow) {
                m.click(arrow, people)
            } else {
                now += 700
                m.tell(Sign.Taken(now))
                m.see(people)
            }
            m.click(anna, chat)
            assertWithMessage("arrow: $byArrow").that(m.finish().map { it.mark?.row?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Anna").inOrder()
            assertThat(orders.count { it == Order.Missed }).isEqualTo(1)
        }
    }

    @Test
    fun `whoever presses the same tab again after that has it in the task`() {
        var timer = 0
        val clock = screen(APP, title = "Clock") {
            text("05:00")
            button("Start", id = "start")
            for (t in listOf("Clock", "Alarm", "Timer")) group(clickable = t != "Timer", role = Role.TAB) { text(t, id = "tab") }.also { if (t == "Timer") timer = it }
        }
        val m = mind()
        m.pressBeforeTheFirstLook(clock) { m.tell(Sign.Scrolled(now + 300)) }
        m.click(timer, clock)
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Timer").inOrder()
    }

    @Test
    fun `a finger that only scrolls is still no press`() {
        val m = mind()
        m.see(home)
        m.silent(list)
        for (k in 1..3) {
            now += 700
            m.tell(Sign.Down(now))
            now += 80
            m.tell(Sign.Scrolled(now))
            m.see(if (k % 2 == 0) list else editor)
        }
        assertThat(orders.none { it is Order.Which || it == Order.Missed }).isTrue()
        assertThat(m.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `a press that a slow phone tells late is a step, or it is missed, but never forgotten`() {
        for ((slow, wait) in listOf(1_500L to 2_709L, 0L to 2_709L, 1_500L to 7_000L)) {
            orders.clear()
            val m = mind()
            m.see(home)
            now += 3_000
            m.tell(Sign.Seen(now, list, lag = slow))
            now += 5_000
            m.tell(Sign.Down(now))
            now += wait
            m.tell(Sign.Clicked(now, APP, newNote))
            m.see(editor, 900)
            val isStep = slow > 0 && wait < 5_000
            assertWithMessage("lag $slow, after $wait").that(m.kinds()).isEqualTo(listOfNotNull(StepKind.OPEN_APP, StepKind.PRESS.takeIf { isStep }))
            assertWithMessage("lag $slow, after $wait").that(missed()).isEqualTo(if (isStep) 0 else 1)
        }
    }

    @Test
    fun `a press that is told after we stopped waiting is missed`() {
        for (node in listOf(true, false)) {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(list)
            now += 1_000
            m.tell(Sign.Down(now))
            m.see(list, 1_000)
            m.see(editor, 4_000)
            m.tell(Sign.Clicked(now + 100, APP, newNote.takeIf { node }))
            assertWithMessage("found: $node").that(missed()).isEqualTo(1)
        }
    }

    @Test
    fun `a press before the first page of the show was read is missed`() {
        val m = mind()
        m.tell(Sign.Down(now))
        m.tell(Sign.Clicked(now + 100, APP, null))
        assertThat(missed()).isEqualTo(1)
    }

    @Test
    fun `text that was typed while the page could only be read in part is in the task`() {
        val m = mind(hiding = setOf(APP))
        m.see(home)
        m.see(editor, hides = true)
        m.tap(editor, field)
        m.see(editor, hides = true)
        // Slow phone: nothing changed, but now there is no field.
        now += 4_000
        val part = editor.copy(nodes = editor.nodes.take(1), cut = true)
        m.see(part, hides = true)
        assertThat(orders.last()).isInstanceOf(Order.Again::class.java)
        assertThat(m.page?.screen?.cut).isFalse()
        // The watcher still knows the field then. Even if it doesn't, the page shows where it was typed.
        for (n in 1..8) m.tell(Sign.Typed(now + n * 200, APP, null, "Buy milk".take(n)))
        now += 1_600
        val typed = screen(APP, title = "New note") {
            text("Write something")
            field = field("Title", id = "title", text = "Buy milk")
            save = button("Save", id = "save")
            text("Pinned")
            text("Colour")
        }
        m.see(typed, 2_300, hides = true)
        m.tap(typed, save, list)
        assertThat(missed()).isEqualTo(0)
        assertThat(m.finish().map { it.values.text ?: it.mark?.name ?: it.kind }).containsAtLeast("Buy milk", "Save").inOrder()
    }

    @Test
    fun `a page that never can be read whole is taken as it is`() {
        val m = mind()
        m.see(home)
        m.see(list)
        repeat(6) { m.see(list.copy(cut = true)) }
        assertThat(m.page?.screen?.cut).isTrue()
    }

    @Test
    fun `text that stands in two fields or in none is missed, and a password is never read`() {
        fun form(vararg texts: String?, secret: Boolean = false) = screen(APP, title = "Form") {
            texts.forEachIndexed { k, t -> field("Field $k", id = "f$k", text = t, password = secret) }
        }
        for ((what, after) in listOf("two" to form("Milk", "Milk"), "none" to form("Bread", null))) {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(screen(APP, title = "Form") { text("Loading") })
            m.tell(Sign.Typed(now + 100, APP, null, "Milk"))
            m.see(after, 2_000)
            assertWithMessage(what).that(missed()).isEqualTo(1)
        }
        for (known in listOf(true, false)) {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(screen(APP, title = "Form") { text("Loading") })
            m.tell(Sign.Typed(now + 100, APP, null, "hunter2".takeIf { !known }, password = known))
            // The eye was open while he typed. Now it is closed, and the field says what it is.
            m.see(if (known) form(null, secret = true) else screen(APP, title = "Form") { field("Password", id = "f0", text = "hunter2") }, 2_000)
            val steps = m.finish()
            assertWithMessage("known: $known").that(steps.last().kind).isEqualTo(StepKind.YOUR_TURN)
            assertWithMessage("known: $known").that(steps.toString()).doesNotContain("hunter2")
        }
    }

    /** The rule behind all of this: whatever the app told of is in the task, or the user hears that it was missed. */
    @Test
    fun `nothing the phone tells of disappears without a word`() {
        val part = screen(APP, title = "New note") { text("Write something") }.copy(cut = true)
        val pages = mapOf("no page yet" to emptyList(), "only a part" to listOf(home, part), "the whole page" to listOf(home, editor), "whole, then a part" to listOf(home, editor, part))
        val written = editor.copy(nodes = editor.nodes.map { if (it.editable) it.copy(text = "Milk") else it })
        val finger = { m: WatchMind -> m.tell(Sign.Down(now)) }
        val signs = mapOf<String, (WatchMind, Boolean) -> Screen>(
            "a press that was found" to { m, whole ->
                finger(m)
                m.tell(Sign.Clicked(now + 90, APP, save.takeIf { whole }))
                list
            },
            "a press that was not found" to { m, _ ->
                finger(m)
                m.tell(Sign.Clicked(now + 90, APP, null))
                list
            },
            "a press that comes late" to { m, whole ->
                finger(m)
                now += 2_800
                m.tell(Sign.Clicked(now, APP, save.takeIf { whole }))
                list
            },
            "a press that comes much too late" to { m, whole ->
                finger(m)
                now += 9_000
                m.tell(Sign.Clicked(now, APP, save.takeIf { whole }))
                list
            },
            "a long press" to { m, whole ->
                finger(m)
                m.tell(Sign.Clicked(now + 600, APP, save.takeIf { whole }, hold = true))
                list
            },
            "a finger on the glass" to { m, _ ->
                val b = editor.nodes[save].box
                m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, b.centerX, b.centerY)))
                list
            },
            "a text" to { m, whole ->
                m.tell(Sign.Typed(now, APP, field.takeIf { whole }, "Milk"))
                written
            },
            "a text that nobody sees" to { m, _ ->
                m.tell(Sign.Typed(now, APP, null, "Milk"))
                editor
            },
            "a password that nobody sees" to { m, _ ->
                m.tell(Sign.Typed(now, APP, null, null, password = true))
                editor
            },
            "the way back" to { m, _ ->
                m.tell(Sign.SystemKey(now, Key.BACK))
                list
            },
        )
        for ((where, seen) in pages) {
            for ((what, sign) in signs) {
                // Before the first page there is nothing to go back from.
                if (seen.isEmpty() && what == "the way back") continue
                now = 1_000
                orders.clear()
                val m = mind()
                for (p in seen) m.see(p)
                now += 1_000
                val steps = m.steps.size
                val next = sign(m, where.startsWith("whole") || where.startsWith("the whole"))
                m.see(next, 1_500)
                m.see(next, 1_500)
                val isTold = m.steps.size > steps && m.steps.last().kind != StepKind.OPEN_APP || orders.any { it is Order.Which || it == Order.Missed }
                assertWithMessage("$what, $where").that(isTold).isTrue()
            }
        }
    }

    // ---- A button that answers before the app tells of the press -----------------------------------------------------

    private var cards = emptyList<Int>()
    private var start = 0
    private var rows = emptyList<Int>()

    /** Four things to send, each with its own button, and a clock at the top. */
    private fun places(said: List<String>, names: List<String> = listOf("My photo", "My place", "My number", "My file"), clock: String = "09:41") =
        screen(APP, title = "Share") {
            text(clock, id = "clock")
            list(id = "cards") {
                cards = emptyList()
                names.forEachIndexed { k, n ->
                    row(id = "card") {
                        text(n, id = "card_title")
                        cards = cards + button(said[k], id = "btn_send")
                    }
                }
            }
        }

    /** The finger is on [pressed] of [old], and when the app tells of it, [new] is on the screen. */
    private fun WatchMind.answers(old: Screen, pressed: Int, new: Screen, said: List<String>, guess: Int? = null) {
        see(home)
        see(old)
        now += 700
        tell(Sign.Down(now))
        now += 190
        tell(Sign.Clicked(now, APP, guess, other = pressed, said = said))
        see(new, 300)
    }

    private fun isAsked() = orders.any { it is Order.Which || it == Order.Missed }

    @Test
    fun `Send that says Sent before the app tells of the press`() {
        val old = places(listOf("Sent", "Send", "Send", "Send"))
        val m = mind()
        // The first one was sent before. Its words fit, too, but it is another button.
        m.answers(old, cards[1], places(listOf("Sent", "Sent", "Send", "Send"), clock = "09:42"), listOf("Sent"), guess = cards[0])
        assertThat(isAsked()).isFalse()
        val step = m.finish().last()
        assertThat(step.mark?.name).isEqualTo("Send")
        assertThat(step.mark?.row?.name).isEqualTo("My place")
    }

    @Test
    fun `Pay that says Paid was Pay, and nobody has to be asked which it was`() {
        fun bill(said: String) = screen(APP, title = "Bill") {
            text("Total 43.99 $")
            cards = listOf(button(said, id = "go"))
        }
        val old = bill("Pay")
        val m = mind()
        m.answers(old, cards[0], bill("Paid"), listOf("Paid"))
        assertThat(isAsked()).isFalse()
        assertThat(m.finish().last().doer).isEqualTo(Doer.USER)
    }

    @Test
    fun `whatever isn't sure about such a button is asked`() {
        val one = listOf("Send", "Sent", "Send", "Send")
        val others = listOf("My photo", "Bens place", "My number", "My file")
        val old = places(List(4) { "Send" })
        for ((what, new, said) in listOf(
            Triple("the row is somebody else's now", places(one, others), "Sent"),
            Triple("two buttons answer", places(listOf("Sent", "Sent", "Send", "Send")), "Sent"),
            Triple("the app says something else", places(one), "Saved"),
            Triple("another button changed", places(listOf("Send", "Send", "Sent", "Send")), "Sent"),
            Triple("a word at the top changed, too", places(one, clock = "Anna"), "Sent"),
            Triple("it costs money now", places(listOf("Send", "Pay 5 $", "Send", "Send")), "Pay 5 $"),
        )) {
            orders.clear()
            val m = mind()
            m.answers(old, cards[1], new, listOf(said))
            assertWithMessage(what).that(isAsked()).isTrue()
            assertWithMessage(what).that(m.kinds()).containsExactly(StepKind.OPEN_APP)
        }
    }

    @Test
    fun `a row that shows somebody else by now is that person, or a question`() {
        fun chats(vararg names: String) = screen(APP, title = "Chats") {
            list(id = "people") { rows = names.map { n -> row(id = "row") { text(n, id = "name") } } }
        }
        val old = chats("Anna", "Ben", "Carl")
        val moved = mind()
        moved.answers(old, rows[0], chats("Ben", "Anna", "Carl"), listOf("Ben"), guess = rows[1])
        assertThat(moved.finish().last().mark?.row?.name).isEqualTo("Ben")
        orders.clear()
        val new = mind()
        new.answers(old, rows[0], chats("Dana", "Ben", "Carl"), listOf("Dana"))
        assertThat(isAsked()).isTrue()
        assertThat(new.kinds()).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `a switch that is on before the app tells of the press`() {
        var row = -1
        fun wifi(on: Boolean, clock: String) = screen(APP, title = "Settings") {
            text(clock, id = "clock")
            list(id = "settings") {
                for (n in listOf("Bluetooth", "Wi-Fi")) {
                    row = row(id = "row") {
                        text(n, id = "title")
                        switch(checked = on && n == "Wi-Fi", id = "row_switch")
                    }
                }
            }
        }
        val m = mind()
        m.answers(wifi(false, "10:00:01"), row, wifi(true, "10:00:02"), listOf("Wi-Fi"))
        assertThat(isAsked()).isFalse()
        val step = m.finish().last()
        assertThat(step.kind to step.values.switchOn).isEqualTo(StepKind.SET_SWITCH to true)
        assertThat(step.mark?.name ?: step.mark?.row?.name).isEqualTo("Wi-Fi")
    }

    @Test
    fun `whoever is done right after Send has it in the task`() {
        val m = mind()
        m.see(people)
        m.click(anna, chat())
        m.tell(Sign.Down(now + 300))
        m.see(chat(keyboard = true), 900)
        now += 300
        m.tell(Sign.Typed(now + 40, APP, message, "Hi Anna"))
        m.see(chat("Hi Anna", keyboard = true))
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Typed(now + 120, APP, message, ""))
        m.see(chat(keyboard = true, sent = "Hi Anna"), 200)
        assertThat(orders.last()).isInstanceOf(Order.Again::class.java)
        assertThat(m.finish().map { it.values.text ?: it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Anna", "Hi Anna", "Send").inOrder()
        assertThat(m.isEndLost).isFalse()
    }

    /** Seen on a slow phone: the app told about the press on "Send" five seconds later, and the task was learned without it. */
    @Test
    fun `whoever is told to press again and presses Done hears that the end may be missing`() {
        for (again in listOf(false, true)) {
            val m = mind()
            m.see(tools)
            now += 700
            m.tell(Sign.Down(now))
            now += 5_100
            m.tell(Sign.Clicked(now, APP, 1))
            assertThat(orders).contains(Order.Missed)
            m.see(tools, 300)
            if (again) {
                m.tell(Sign.Down(now + 10))
                m.tell(Sign.Clicked(now + 80, APP, 1))
                m.see(tools, 900)
            }
            m.finish()
            assertWithMessage("pressed again: $again").that(m.isEndLost).isEqualTo(!again)
        }
    }

    @Test
    fun `a press at the very end that nobody understands is told`() {
        val m = mind()
        m.see(tools)
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Clicked(now + 80, APP, null))
        m.finish()
        assertThat(m.isEndLost).isTrue()
    }

    @Test
    fun `nobody is asked to choose from a page that was only read in part`() {
        val part = screen(APP, title = "Notes") { button("Search", id = "search") }
        val m = mind()
        m.see(home)
        m.see(part.copy(cut = true))
        now += 700
        m.tell(Sign.Down(now))
        now += 100
        m.tell(Sign.Clicked(now, APP, null))
        m.see(screen(APP) { field("Title", id = "title") }, 900)
        assertThat(orders.none { it is Order.Which }).isTrue()
        assertThat(missed()).isEqualTo(1)
    }

    @Test
    fun `what could not be read isn't gone`() {
        for (pressed in listOf(true, false)) {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(list)
            val rest = list.nodes.filterIndexed { i, _ -> i != newNote }.map { n -> n.copy(parent = if (n.parent > newNote) n.parent - 1 else n.parent) }
            m.silent(list.copy(nodes = rest, cut = true))
            assertThat(orders.none { it is Order.Which || it == Order.Missed }).isTrue()
            m.see(if (pressed) editor else list, 1_200)
            assertWithMessage("pressed: $pressed").that(orders.any { it is Order.Which || it == Order.Missed }).isEqualTo(pressed)
        }
    }

    private var inTheMiddle = 0

    private fun messages(button: String, names: List<String>) = screen(APP, title = "Messages") {
        text("Messages", box = Box(40, 80, 600, 160))
        button("Search", id = "search")
        button("More options", id = "options")
        if (names.isEmpty()) {
            text("Nothing here yet", id = "empty", box = Box(200, 900, 900, 980))
            inTheMiddle = button(button, id = "start")
        } else {
            list(id = "conversations") { for (n in names) row(id = "row") { text(n, id = "name") } }
        }
    }

    @Test
    fun `a page that gets its rows while the finger swipes isn't a press`() {
        val names = listOf("Anna", "Ben", "Carl")
        for ((button, wait, isAsked) in listOf(
            Triple("Start a conversation", 1_000L, false),
            // These bring the rows themselves.
            Triple("Try again", 1_000L, true),
            Triple("Обновить", 1_000L, true),
            // The page was there for a long time.
            Triple("Start a conversation", 60_000L, true),
        )) {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(messages(button, emptyList()))
            now += wait
            m.silent(messages(button, names))
            assertWithMessage("$button after $wait").that(orders.any { it is Order.Which || it == Order.Missed }).isEqualTo(isAsked)
        }
    }

    @Test
    fun `Send that stays where it is was pressed, unless the finger was on the keyboard`() {
        fun page(typed: String?, keyboard: Boolean, sent: String? = null, twice: Boolean = false, glass: Int? = null) = screen(APP, title = "Chat") {
            text("Anna", id = "title")
            list(id = "messages") { for (t in listOfNotNull("Hi there", "How are you?", sent)) row(id = "bubble", clickable = false) { text(t, id = "body") } }
            message = field(id = "entry", text = typed, box = Box(40, 1_300, 700, 1_420))
            // Compose: the word stands in the button and not on it.
            group(id = "send", clickable = true, box = Box(720, 1_300, 860, 1_420)) { text("Send", box = Box(730, 1_330, 850, 1_390)) }
            if (twice) button("Send later", id = "later", box = Box(880, 1_300, 1_040, 1_420))
            if (keyboard) keyboard(top = 1_440)
            if (glass != null) window(WindowKind.OURS, "com.own", box = Box(0, 0, 1_080, glass))
        }

        // On Android 13 the glass ended as high above the keyboard as the status bar is high, and "Send" lay in between.
        data class Case(val fitted: Boolean, val twice: Boolean, val end: String, val glass: Int? = null)
        for ((fitted, twice, end, glass) in listOf(
            Case(false, false, "Send"),
            Case(true, false, "enter"),
            Case(false, true, "asked"),
            Case(true, false, "Send", glass = 1_312),
            Case(true, true, "asked", glass = 1_312),
            Case(true, false, "enter", glass = 1_440),
        )) {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.see(people, hides = true)
            m.tell(Sign.Covered(now))
            m.tap(people, anna, page(null, keyboard = false, twice = twice))
            m.see(page(null, keyboard = true, twice = twice), hides = true)
            if (fitted) m.tell(Sign.Covered(now + 50))
            for (n in 1..7) m.tell(Sign.Typed(now + n * 100, APP, message, "Hi Anna".take(n)))
            now += 800
            m.see(page("Hi Anna", keyboard = true, twice = twice, glass = glass), hides = true)
            now += 700
            m.tell(Sign.Down(now))
            m.tell(Sign.Typed(now + 200, APP, message, ""))
            m.see(page(null, keyboard = true, sent = "Hi Anna", twice = twice), 700, hides = true)
            assertWithMessage(end).that(orders.any { it is Order.Which }).isEqualTo(end == "asked")
            if (end == "asked") continue
            val step = m.finish().last()
            assertWithMessage(end).that(if (step.kind == StepKind.ENTER) "enter" else step.mark?.name).isEqualTo(end)
            assertWithMessage(end).that(step.once to step.person).isEqualTo(true to "Anna")
        }
    }

    @Test
    fun `the list may scroll to the new message before the field is empty`() {
        val m = mind(hiding = setOf(APP))
        m.see(people, hides = true)
        m.tap(people, anna, chat(keyboard = true))
        m.tell(Sign.Typed(now + 100, APP, message, "Hi Anna"))
        m.see(chat("Hi Anna", keyboard = true), hides = true)
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Scrolled(now + 400))
        m.tell(Sign.Typed(now + 440, APP, message, ""))
        m.see(chat(keyboard = true, sent = "Hi Anna"), 900, hides = true)
        assertThat(missed()).isEqualTo(0)
        assertThat(m.finish().last().let { it.kind to it.mark?.name }).isEqualTo(StepKind.PRESS to "Send")
    }

    @Test
    fun `text that is pasted into a page we haven't seen yet is in the task`() {
        val m = mind()
        m.see(people)
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Clicked(now + 80, APP, anna))
        m.tell(Sign.Down(now + 900))
        m.tell(Sign.Typed(now + 1_000, APP, null, "Hi Anna"))
        now += 1_000
        m.see(chat("Hi Anna", keyboard = true), 800)
        assertThat(missed()).isEqualTo(0)
        assertThat(m.finish().last().let { it.kind to it.values.text }).isEqualTo(StepKind.TYPE to "Hi Anna")
    }

    @Test
    fun `undo says what it took back, also behind an open question`() {
        val m = mind()
        m.see(list)
        m.silent(editor)
        assertThat(orders.filterIsInstance<Order.Which>()).hasSize(1)
        // This one waits behind the question, so nobody has counted it yet.
        m.tell(Sign.Covered(now))
        m.tap(editor, save, options, hides = false)
        assertThat(m.steps.map { it.kind }).containsExactly(StepKind.OPEN_APP)
        m.undo()
        assertThat(m.undone?.mark?.name).isEqualTo("Save")
        assertThat(m.steps.map { it.kind }).containsExactly(StepKind.OPEN_APP)
    }

    @Test
    fun `a swipe that did something is said to be missed`() {
        var row = 0
        fun inbox(vararg names: String) = screen(APP, title = "Mail") {
            list(id = "mails") { for (n in names) row(id = "mail") { text(n, id = "sender") }.also { if (n == "Shop") row = it } }
        }
        fun sound(value: String) = screen(APP, title = "Sound") {
            text("Ringtone")
            node(Node(role = Role.SLIDER, viewId = "volume", state = value, box = Box(40, 800, 1_040, 900)))
        }
        fun over(page: Screen, y: Int, toX: Int, toY: Int, then: Screen): Int {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.see(home)
            m.see(page, hides = true)
            now += 700
            m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.MOVE, 800, y, toX, toY, 200)))
            m.see(then, 700, hides = true)
            return missed()
        }
        val mails = inbox("Anna", "Shop", "Ben", "Carl")
        val y = mails.nodes[row].box.centerY
        assertWithMessage("pushed away").that(over(mails, y, 100, y, inbox("Anna", "Ben", "Carl"))).isEqualTo(1)
        assertWithMessage("nothing happened").that(over(mails, y, 100, y, mails)).isEqualTo(0)
        assertWithMessage("scrolled").that(over(mails, y, 800, y - 600, inbox("Ben", "Carl", "Dana", "Eli"))).isEqualTo(0)
        fun clock(name: String, time: String) = screen(APP, title = "Clock") {
            text(name, box = Box(400, 1_000, 680, 1_070))
            button(time, box = Box(100, 1_090, 980, 1_400))
        }
        assertWithMessage("turned over").that(over(clock("Focus", "24:20"), 1_200, 216, 1_200, clock("Break", "04:59"))).isEqualTo(1)
        assertWithMessage("only counts").that(over(clock("Focus", "24:20"), 1_200, 216, 1_200, clock("Focus", "24:19"))).isEqualTo(0)
        assertWithMessage("slider").that(over(sound("20 percent"), 850, 200, 850, sound("60 percent"))).isEqualTo(0)
        assertWithMessage("slider not moved").that(over(sound("20 percent"), 850, 200, 850, sound("20 percent"))).isEqualTo(0)
    }

    /** Many apps take it as a press when the finger slides a little and stays on the button. */
    @Test
    fun `a finger that slipped on a button pressed it, and one that led back or pushed the page aside didn't`() {
        val lines = screen(APP, title = "Metro") {
            text("All lines")
            button("Line 1", box = Box(40, 400, 1_040, 560))
            button("Line 2", box = Box(40, 600, 1_040, 760))
        }
        fun choice() = screen(APP, title = "") {
            text("Which way")
            button("To the north", box = Box(200, 1_000, 880, 1_180))
            button("To the south", box = Box(200, 1_250, 880, 1_430))
        }
        fun stops(title: String = "Metro") = screen(APP, title = title) {
            text("Stops")
            button("Old market", box = Box(40, 400, 1_040, 560))
            button("Harbour", box = Box(40, 600, 1_040, 760))
        }
        fun after(toX: Int, toY: Int, then: Screen): List<StepKind> {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.see(home)
            m.see(lines, hides = true)
            m.see(choice(), hides = true)
            now += 700
            m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.MOVE, 800, 1_090, toX, toY, 200)))
            m.see(then, 700, hides = true)
            return m.steps.drop(1).map { it.kind }
        }
        assertWithMessage("slipped").that(after(300, 1_100, stops())).containsExactly(StepKind.PRESS)
        assertWithMessage("left the button").that(after(300, 1_400, stops())).isEmpty()
        assertWithMessage("led back").that(after(300, 1_100, lines)).isEmpty()
        assertWithMessage("the same window").that(after(300, 1_100, stops(title = ""))).isEmpty()
        assertWithMessage("nothing happened").that(after(300, 1_100, choice())).isEmpty()
    }

    /** Three pages in one window with the same bar at the bottom. */
    private fun tabbed(vararg lines: String, button: String? = null) = screen(APP, title = "Beat") {
        lines.forEachIndexed { k, t -> text(t, box = Box(40, 150 + k * 90, 1_040, 220 + k * 90)) }
        button?.let { list(role = Role.GROUP, box = Box(0, 600, 1_080, 2_150)) { button(it, box = Box(40, 1_100, 1_040, 1_280)) } }
        listOf("Play", "Sounds", "Options").forEachIndexed { k, t -> button(t, box = Box(k * 360, 2_200, k * 360 + 360, 2_350)) }
    }

    @Test
    fun `a finger that slipped on a button of an app with one window pressed it when the page is called like it`() {
        fun after(then: Screen): List<String?> {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.see(home)
            m.see(tabbed("Options", "How it looks", "How loud it is", button = "Language"), hides = true)
            now += 700
            m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.MOVE, 860, 1_200, 216, 1_200, 200)))
            m.see(then, 700, hides = true)
            return m.steps.drop(1).map { it.mark?.name }
        }
        assertThat(after(tabbed("Language", "English", "Polski"))).containsExactly("Language")
        val inList = screen(APP, title = "Beat") {
            text("Language", box = Box(40, 150, 1_040, 220))
            list(box = Box(0, 300, 1_080, 2_150)) { for (n in listOf("English", "Polski", "Deutsch")) row { text(n) } }
        }
        assertWithMessage("a list").that(after(inList)).containsExactly("Language")
        assertWithMessage("another page").that(after(tabbed("Sounds", "Wood", "Metal"))).isEmpty()
        assertWithMessage("something of the old page is left").that(after(tabbed("Language", "How it looks"))).isEmpty()
    }

    @Test
    fun `a page that was scrolled after the press is no new page`() {
        val games = listOf("Towers", "Slant", "Notan", "Akari", "Balance", "Weaves", "Loops", "Ships", "Stars", "Tents")
        fun page(top: Int, hint: String?) = screen(APP, title = "Games") {
            list(role = Role.GROUP, box = Box(0, 128, 1_080, 2_300)) {
                games.forEachIndexed { k, t ->
                    val y = 150 + k * 500 - top
                    if (y in 128..1_880) button(t, box = Box(40, y, 1_040, y + 400))
                }
            }
            hint?.let { text(it, box = Box(0, 2_310, 1_080, 2_390)) }
        }
        fun after(then: List<Screen>): Boolean {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.see(home)
            val first = page(0, null)
            m.see(first, hides = true)
            m.tap(first, first.nodes.indexOfFirst { it.text == "Slant" }, page(0, "One line in every square"))
            now += 700
            m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.MOVE, 500, 2_000, 500, 400, 200)))
            then.forEach { m.see(it, 700, hides = true) }
            return m.steps.last().expected.newScreen
        }
        assertThat(after(listOf(page(900, "One line in every square"), page(1_800, "One line in every square"), page(3_000, null)))).isFalse()
        val other = screen(APP, title = "Games") {
            text("The rules")
            text("One line in every square")
            button("Begin")
        }
        assertWithMessage("another page").that(after(listOf(other))).isTrue()
    }

    @Test
    fun `a button without a name that brought a field is no finger on a field`() {
        fun songs(isOpen: Boolean) = screen(APP, title = "Songs") {
            text("Songs")
            listOf("Blue", "Green", "Red").forEach { text(it) }
            if (isOpen) {
                field("Find a song", box = Box(0, 2_000, 1_080, 2_120))
                keyboard()
            }
        }
        val m = mind(hiding = setOf(APP))
        m.see(home)
        m.see(songs(false), hides = true)
        m.silent(songs(true), hides = true)
        now += 2_000
        m.see(songs(true), hides = true)
        assertThat(missed() + orders.count { it is Order.Which }).isEqualTo(1)
    }

    /** Half as loud is somewhere else than quite loud. */
    @Test
    fun `a slider is learned with the place in it, pressed or pulled`() {
        fun sound(value: String) = screen(APP, title = "Sound") {
            text("Ringtone")
            node(Node(role = Role.SLIDER, viewId = "volume", state = value, box = Box(40, 800, 1_040, 900)))
        }
        val pressed = RawTouch(0, TouchKind.TAP, 290, 850)
        val pulled = RawTouch(0, TouchKind.MOVE, 900, 850, 290, 860, 200)
        for (t in listOf(pressed, pulled)) {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.see(home)
            m.see(sound("90 percent"), hides = true)
            now += 700
            m.tell(Sign.OnGlass(now, t.copy(at = now)))
            m.see(sound("25 percent"), 700, hides = true)
            val s = m.steps.last()
            assertWithMessage("${t.kind}").that(missed()).isEqualTo(0)
            assertWithMessage("${t.kind}").that(s.kind).isEqualTo(StepKind.PRESS)
            assertWithMessage("${t.kind}").that(s.values.x).isWithin(0.01f).of(0.25f)
            assertWithMessage("${t.kind}").that(s.mark?.after?.state).isEqualTo("25 percent")
        }
    }

    @Test
    fun `another tab after a swipe that only scrolled is said to be missed`() {
        fun tabs(open: String) = screen(APP, title = "Clock") {
            for (t in listOf("Alarm", "Timer", "Stopwatch")) node(Node(role = Role.TAB, text = t, clickable = t != open, selected = t == open, box = Box(0, 0, 300, 100)))
            text("Page of $open")
        }
        for ((then, count) in listOf("Timer" to 1, "Alarm" to 0)) {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(tabs("Alarm"))
            now += 700
            m.tell(Sign.Down(now))
            m.tell(Sign.Scrolled(now + 100))
            m.see(tabs(then), 700)
            assertWithMessage(then).that(missed()).isEqualTo(count)
        }
    }

    /** One real button between advertisements that look like it, and it says something else as soon as it was pressed. */
    private fun ads(kit: String, loaded: Boolean): Pair<Screen, Int> {
        var real = 0
        val inside: ScreenBuilder.() -> Unit = {
            fun word(t: String, id: String): Int =
                if (kit == "compose") group(clickable = true) { text(t) } else button(t, id = id.takeIf { kit == "views" })
            for ((words, press) in listOf("You have won!" to "Open", "" to "", "Make your phone faster" to "Download", "Only today" to "Download now")) {
                if (words.isEmpty()) {
                    text("Washing machine WM-7, manual")
                    real = word(if (loaded) "Delete download" else "Download", "btn_download")
                } else {
                    group(id = "ad_card".takeIf { kit == "views" }) {
                        text("Ad")
                        text(words)
                        word(press, "ad_button")
                    }
                }
            }
        }
        val page = screen(APP, title = "Free manuals") { if (kit == "web") group(role = Role.WEB, inside = inside) else inside() }
        return page to real
    }

    @Test
    fun `a button that says something else as soon as it was pressed, and the user is done at once`() {
        for (kit in listOf("views", "compose", "web")) {
            val (old, button) = ads(kit, loaded = false)
            val new = ads(kit, loaded = true).first
            fun shown(looks: List<Long>): WatchMind {
                orders.clear()
                val m = mind()
                m.see(home)
                m.see(old)
                now += 700
                m.tell(Sign.Down(now))
                m.tell(Sign.Clicked(now + 260, APP, null, other = button, said = listOf("Delete download")))
                assertWithMessage(kit).that(m.isWaiting).isTrue()
                now += 260
                for (l in looks) m.see(new, l)
                return m
            }
            // Two seconds later, and with the one look that comes with "Done".
            for (looks in listOf(listOf(300L, 1_000L), listOf(5L))) {
                val m = shown(looks)
                val steps = m.finish()
                assertWithMessage("$kit, $looks").that(isAsked()).isFalse()
                assertWithMessage("$kit, $looks").that(steps.map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Download").inOrder()
                assertWithMessage("$kit, $looks").that(m.isEndLost).isFalse()
            }
            // Without any look nobody knows it, and that is said.
            val m = shown(emptyList())
            assertWithMessage(kit).that(m.finish()).hasSize(1)
            assertWithMessage(kit).that(m.isEndLost).isTrue()
        }
    }

    @Test
    fun `an app that keeps its presses for itself loses nothing at the end either`() {
        val (old, button) = ads("compose", loaded = false)
        val m = mind(hiding = setOf(APP))
        m.see(home)
        m.see(old, hides = true)
        m.tap(old, button)
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Download").inOrder()
        assertThat(m.isEndLost).isFalse()
    }

    @Test
    fun `a question that nobody answered, or with something else, is a lost end`() {
        for (answers in listOf(false, true)) {
            orders.clear()
            val m = mind()
            m.see(list)
            m.silent(editor)
            assertThat(orders.filterIsInstance<Order.Which>()).hasSize(1)
            if (answers) m.answer(null)
            m.finish()
            assertWithMessage("$answers").that(m.isEndLost).isTrue()
        }
        val m = mind()
        m.see(list)
        m.silent(editor)
        m.answer(newNote)
        m.finish()
        assertThat(m.isEndLost).isFalse()
    }

    @Test
    fun `done before the app could tell of the last finger`() {
        val m = mind()
        m.see(tools)
        now += 700
        m.tell(Sign.Down(now))
        m.finish()
        assertThat(m.isEndLost).isTrue()
        // But a page that nothing came of for a long time was only touched somewhere.
        val n = mind()
        n.see(tools)
        now += 700
        n.tell(Sign.Down(now))
        n.see(tools, 1_500)
        n.finish()
        assertThat(n.isEndLost).isFalse()
    }

    @Test
    fun `the line above the button changes together with it`() {
        fun shift(line: String, word: String) = screen(APP, title = "Shift") {
            text(line, id = "status")
            start = button(word, id = "btn_shift")
            button("Help", id = "help")
        }
        val old = shift("You are offline", "Go online")
        val new = shift("You are online. Looking for orders…", "Go offline")

        /** @param changed so long after the finger, or before it, the page changed for the first time. */
        fun shown(changed: Long?, then: Screen = new): WatchMind {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(old)
            now += 700
            val finger = now
            m.tell(Sign.Down(finger))
            m.tell(Sign.Clicked(finger + 190, APP, null, other = start, said = listOf("Go offline")))
            now += 700
            m.tell(Sign.Seen(now, then, changed = changed?.let { finger + it }))
            return m
        }
        val m = shown(120)
        assertThat(isAsked()).isFalse()
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Go online").inOrder()
        assertThat(m.isEndLost).isFalse()
        // On Android 17 the page moved by a few dots 28 and 52 ms before the finger. Nobody reacts that fast.
        for (changed in listOf(-28L, -52L)) {
            val quick = shown(changed)
            assertWithMessage("$changed").that(isAsked()).isFalse()
            assertWithMessage("$changed").that(quick.finish().last().mark?.name).isEqualTo("Go online")
        }
        // Here the finger may have met another page than the one we saw.
        for (changed in listOf(-100L, null)) {
            shown(changed)
            assertWithMessage("$changed").that(isAsked()).isTrue()
        }
        shown(120, shift("You are online", "Pay 5 $"))
        assertThat(isAsked()).isTrue()
    }

    /** On Android 13 something nobody can see changed 88 ms before the finger, and the button said "Go offline" before the press was told. */
    @Test
    fun `a page that still says the same after the finger is the one the finger met`() {
        fun shift(line: String, word: String) = screen(APP, title = "Shift") {
            text(line, id = "status")
            start = button(word, id = "btn_shift")
            button("Help", id = "help")
        }
        val old = shift("You are offline", "Go online")
        val new = shift("You are online. Looking for orders…", "Go offline")

        fun shown(between: Screen): WatchMind {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(old)
            now += 700
            val finger = now
            m.tell(Sign.Down(finger))
            m.tell(Sign.Clicked(finger + 337, APP, null, other = start, said = listOf("Go offline")))
            m.tell(Sign.Seen(finger + 112, between, lag = 316, until = finger + 619, changed = finger - 88))
            now = finger + 1_600
            m.tell(Sign.Seen(finger + 885, new, lag = 316, until = finger + 1_046, changed = finger - 88))
            m.tell(Sign.Seen(finger + 1_484, new, lag = 316, until = now, changed = finger - 88))
            return m
        }
        val m = shown(old)
        assertThat(isAsked()).isFalse()
        assertThat(m.finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Go online").inOrder()
        assertThat(m.isEndLost).isFalse()
        // Here it said something else already, and that may have been before the finger.
        shown(shift("You are offline", "Go home"))
        assertThat(isAsked()).isTrue()
    }

    /** The phone counts on our own page then, or on the page below our question, and the numbers mean something else on the page before. */
    @Test
    fun `numbers of our own page say nothing about the page before it`() {
        var save = 0
        val page = screen(APP, title = "Notes") {
            save = button("Save", id = "save")
            button("Delete", id = "delete")
        }
        val ours = screen("com.own", title = "Do It For Me") { repeat(40) { button("Choice $it", id = "c$it") } }
        fun after(sign: (Long) -> Sign): WatchMind {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(page)
            m.see(ours)
            now += 700
            m.tell(Sign.Down(now))
            m.tell(sign(now + 50))
            now += 700
            m.see(screen(APP, title = "Notes") { text("Saved") })
            return m
        }
        // With the number of a thing that isn't there at all, and with one that would be "Save" there.
        for (n in listOf(41, save)) {
            for (sign in listOf<(Long) -> Sign>(
                { Sign.Clicked(it, APP, null, other = n, said = listOf("Saved")) },
                { Sign.Clicked(it, APP, n) },
                { Sign.Typed(it, APP, n, "hello") },
                { Sign.OnGlass(it, RawTouch(it, TouchKind.TAP, 100, 100, 100, 100, 60)) },
            )) {
                assertWithMessage("$n").that(after(sign).finish().map { it.kind }).containsNoneOf(StepKind.PRESS, StepKind.TYPE)
            }
        }
    }

    /** A look gives such a page other ids. Its numbers stay the same. */
    @Test
    fun `a finger on the glass counts on a page that hides its ids`() {
        val list = screen(APP, title = "Chats") {
            button("Anna", id = "0_resource_name_obfuscated", box = Box(0, 300, 1_080, 440))
            button("Ben", id = "0_resource_name_obfuscated", box = Box(0, 440, 1_080, 580))
        }
        assertThat(Look(list).screen).isNotSameInstanceAs(list)
        val m = mind(hiding = setOf(APP))
        m.see(home, hides = true)
        m.see(list, hides = true)
        m.tell(Sign.Covered(now))
        m.see(list, hides = true)
        now += 700
        m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, 500, 370, 500, 370, 60)))
        m.see(screen(APP, title = "Anna") { text("Hi there") }, 900, hides = true)
        assertThat(m.finish().last().mark?.name).isEqualTo("Anna")
    }

    /** From a clock app: the page ticks all the time, and a line with the next alarm comes together with the switch. */
    @Test
    fun `a switch on a page that never stands still`() {
        var second = 0
        fun page(vararg alarms: Pair<String, Boolean>, next: Boolean = false) = screen(APP, title = "Alarm") {
            text("5:26:${40 + second++} PM", id = "clock_time")
            if (next) text("Mon 7:00 AM", id = "clock_alarm")
            list(id = "alarms") {
                for ((time, on) in alarms) {
                    row(id = "alarm") {
                        text(time, id = "alarm_time")
                        switch(on, id = "alarm_switch")
                    }
                }
            }
        }
        val old = page("7:00" to false, "9:00" to false)
        val (first, last) = old.nodes.indices.filter { old.nodes[it].role == Role.SWITCH }
        fun shown(pressed: Int, new: Screen, before: Screen = old): WatchMind {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(before)
            now += 700
            val finger = now
            m.tell(Sign.Down(finger))
            m.tell(Sign.Clicked(finger + 90, APP, null, other = pressed, said = listOf("on")))
            now += 900
            // The clock ticked between the look and the finger.
            m.tell(Sign.Seen(now, new, changed = finger - 300))
            return m
        }
        for ((pressed, time) in listOf(first to "7:00", last to "9:00")) {
            val m = shown(pressed, page("7:00" to (pressed == first), "9:00" to (pressed == last), next = true))
            assertWithMessage(time).that(isAsked()).isFalse()
            assertWithMessage(time).that(m.finish().last().let { it.kind to it.mark?.row?.name }).isEqualTo(StepKind.SET_SWITCH to time)
        }
        // Nothing was switched, or the row shows another alarm by now, or there are two of them: nobody knows for sure.
        for ((new, before) in listOf(
            page("7:00" to false, "9:00" to false, next = true) to old,
            page("8:00" to true, "9:00" to false, next = true) to old,
            page("7:00" to true, "7:00" to false, next = true) to page("7:00" to false, "7:00" to false),
        )) {
            assertThat(shown(first, new, before).finish().map { it.kind }).doesNotContain(StepKind.SET_SWITCH)
        }
    }

    /** On a slow phone the app was in front again long before anybody told. From a recording: the press was lost without a word. */
    @Test
    fun `a finger that only seemed to meet our own page isn't lost`() {
        val page = screen(APP, title = "Calendar") {
            button("Monday", id = "day", box = Box(0, 300, 1_080, 440))
            button("Tuesday", id = "day", box = Box(0, 440, 1_080, 580))
        }
        val ours = screen("com.own", title = "Do It For Me") { button("Choice", id = "c", box = Box(0, 300, 1_080, 440)) }
        fun shown(inFront: Long, between: Boolean = false): WatchMind {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(page)
            m.see(ours)
            now += 2_000
            val finger = now
            m.tell(Sign.OnGlass(finger, RawTouch(finger, TouchKind.TAP, 500, 370, 500, 370, 60)))
            now += 700
            if (between) m.see(screen(APP, title = "Monday") { text("Nothing planned") })
            m.tell(Sign.Opened(finger + inFront, APP))
            now += 700
            m.see(screen(APP, title = "Monday") { text("Nothing planned") })
            return m
        }
        assertThat(shown(-900).finish().map { it.mark?.name ?: it.kind }).containsExactly(StepKind.OPEN_APP, "Monday").inOrder()
        assertThat(orders).doesNotContain(Order.Missed)
        // Another page is there by now, so the press has no place any more. But the user hears of it.
        assertThat(shown(-900, between = true).finish().map { it.kind }).containsExactly(StepKind.OPEN_APP)
        assertThat(orders).contains(Order.Missed)
        // It really was our page. Nobody hears anything, and nothing is learned.
        for (between in listOf(false, true)) {
            assertThat(shown(300, between).finish().map { it.kind }).containsExactly(StepKind.OPEN_APP)
            assertThat(orders).doesNotContain(Order.Missed)
        }
        // The app was in front before our page came.
        assertThat(shown(-2_600).finish().map { it.kind }).containsExactly(StepKind.OPEN_APP)
    }

    /** From a recording on Android 8: neither the press on "Send" nor the empty field was told, only that the chat scrolled. */
    @Test
    fun `a message that went out while the chat scrolled was sent with the button`() {
        var anna = 0
        val chats = screen(APP, title = "Chats") { anna = button("Anna", id = "row") }
        fun chat(written: String?, vararg said: String, empty: String = "Voice message") = screen(APP, title = "Anna") {
            list { for (s in said) row { text(s) } }
            field(id = "entry", text = written, box = Box(150, 1_365, 900, 1_512))
            button(if (written == null) empty else "Send", id = "send", box = Box(920, 1_375, 1_046, 1_501))
        }
        val written = chat("Good morning", "Where are you?")
        val field = written.nodes.indexOfFirst { it.editable }
        fun shown(tellsEmpty: Boolean, empty: String): List<Step> {
            orders.clear()
            val m = mind()
            m.see(home)
            m.see(chats)
            now += 700
            m.tell(Sign.Down(now))
            m.tell(Sign.Clicked(now + 60, APP, anna))
            m.see(chat(null, "Where are you?"))
            now += 700
            m.tell(Sign.Typed(now, APP, field, "Good morning"))
            m.see(written)
            now += 700
            m.tell(Sign.Down(now))
            if (tellsEmpty) m.tell(Sign.Typed(now + 60, APP, field, ""))
            m.tell(Sign.Scrolled(now + 200))
            now += 700
            m.see(chat(null, "Where are you?", "Good morning", empty = empty))
            return m.finish()
        }
        for (empty in listOf("Voice message", "Send")) assertThat(shown(tellsEmpty = false, empty).last().mark?.name).isEqualTo("Send")
        // The app tells its presses, and it told that the field is empty, but of no press: that was Enter.
        assertThat(shown(tellsEmpty = true, "Send").last().kind).isEqualTo(StepKind.ENTER)
    }

    // ---- The app is too busy to be read, or doesn't say what was pressed -----------------------------------------------

    /** The glass caught the finger, and the page couldn't be read. */
    private fun WatchMind.caught(x: Int, y: Int) {
        now += 3_000
        tell(Sign.Down(now, caught = RawTouch(now - 2_800, TouchKind.TAP, x, y)))
    }

    private fun WatchMind.caught(s: Screen, node: Int) = s.nodes[node].box.let { caught(it.centerX, it.centerY) }

    private fun busy() = mind(hiding = setOf(APP)).apply {
        see(home)
        tell(Sign.Opened(now + 400, APP))
        see(list)
        tell(Sign.Covered(now))
    }

    private fun WatchMind.learnt() = finish().map { it.kind to it.mark?.name }

    @Test
    fun `a finger on a page that couldn't be read counts when the app says the same`() {
        val m = busy()
        m.caught(list, newNote)
        now += 100
        m.tell(Sign.Clicked(now, APP, newNote))
        m.see(editor, 1_000)
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(m.learnt()).containsExactly(StepKind.OPEN_APP to null, StepKind.PRESS to "New note").inOrder()
    }

    @Test
    fun `a finger on a page that couldn't be read is missed when the app means something else`() {
        val m = busy()
        m.caught(list, newNote)
        now += 100
        m.tell(Sign.Clicked(now, APP, settings))
        m.see(options, 1_000)
        assertThat(orders).contains(Order.Missed)
        assertThat(m.learnt()).containsExactly(StepKind.OPEN_APP to null)
    }

    @Test
    fun `a finger on a page that couldn't be read is missed when nobody says anything`() {
        for (then in listOf(editor, list, home)) {
            orders.clear()
            val m = busy()
            m.caught(list, newNote)
            m.see(then, 1_000)
            assertThat(orders).contains(Order.Missed)
            assertThat(m.learnt()).containsExactly(StepKind.OPEN_APP to null)
        }
    }

    private val mail = List(3) { Triple(listOf("Summer in Rome", "Winter in Oslo", "Autumn in Wien")[it], "2$it MB", "Episode $it") }
    private var rome = 0
    private val shelf = screen(APP, title = "Talks") {
        text("All talks")
        button("Something new", id = "add")
        list(id = "list") {
            for ((a, b, c) in mail) {
                val i = row(id = "row") {
                    text(a, id = "name")
                    text(b, id = "size")
                    text(c, id = "number")
                }
                if (a == "Summer in Rome") rome = i
            }
        }
    }

    private fun about(vararg words: String) = screen(APP, title = "Talk") {
        button("Play", id = "play", box = Box(700, 150, 900, 250))
        words.forEachIndexed { i, w -> text(w, id = "w$i", box = Box(40, 300 + i * 70, 600, 360 + i * 70)) }
        text("Stream")
        text("Download")
        text("Read more about it")
    }

    private fun unnamed(then: Screen, said: List<String> = emptyList(), description: String? = null): List<Pair<StepKind, String?>> {
        orders.clear()
        val m = mind()
        m.see(home)
        m.tell(Sign.Opened(now + 400, APP))
        m.see(shelf)
        now += 700
        m.tell(Sign.Down(now))
        now += 80
        m.tell(Sign.Clicked(now, APP, null, said = said, description = description))
        m.see(then, 600)
        return m.learnt()
    }

    @Test
    fun `the page that came is about one row, so that row was pressed`() {
        val steps = unnamed(about("Summer in Rome", "Episode 0"))
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(steps).hasSize(2)
        assertThat(steps.last().second).contains("Summer in Rome")
        assertThat(unnamed(about("Summer in Rome"), said = listOf("Summer in Rome", "20 MB", "Episode 0")).last().second).contains("Summer in Rome")
    }

    @Test
    fun `a button that is there five times is missed once, and then the finger says which one it was`() {
        fun sounds(playing: Boolean) = screen(APP) {
            for (i in 0 until 5) {
                text("Sound $i", box = Box(40, 300 + i * 200, 600, 400 + i * 200))
                button(null, description = "Play", box = Box(800, 300 + i * 200, 1000, 400 + i * 200))
            }
            if (playing) text("1 sound is playing", box = Box(40, 1900, 600, 2000))
        }
        val m = mind()
        m.see(home)
        m.tell(Sign.Opened(now + 400, APP))
        m.see(sounds(false))
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Clicked(now + 80, APP, null, description = "Play"))
        m.see(sounds(true), 1_500)
        assertThat(orders).contains(Order.Missed)
        assertThat(orders.last { it is Order.Glass }).isEqualTo(Order.Glass(true))
        orders.clear()
        m.tell(Sign.Covered(now))
        now += 3_000
        m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.TAP, 900, 750, 900, 750)))
        m.tell(Sign.Clicked(now + 80, APP, null, description = "Play"))
        m.see(sounds(true), 900)
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(m.finish().last().mark?.description).isEqualTo("Play")
    }

    @Test
    fun `a page that only mentions a row, or two of them, says nothing about the press`() {
        val pages = listOf(
            about("Summer in Rome") to null,
            about("Summer in Rome", "Episode 0", "Winter in Oslo") to null,
            about("Summer in Rome", "Episode 0") to "Something new",
        )
        for ((then, name) in pages) {
            assertThat(unnamed(then, description = name)).containsExactly(StepKind.OPEN_APP to null)
            assertThat(orders.any { it is Order.Missed || it is Order.Which }).isTrue()
        }
    }

    @Test
    fun `where the finger was and what the page is about have to fit`() {
        for ((at, isRight) in listOf(rome to true, rome + 4 to false)) {
            orders.clear()
            val m = mind(hiding = setOf(APP))
            m.see(home)
            m.tell(Sign.Opened(now + 400, APP))
            m.see(shelf)
            m.tell(Sign.Covered(now))
            m.caught(shelf, at)
            now += 100
            m.tell(Sign.Clicked(now, APP, null))
            m.see(about("Summer in Rome"), 1_000)
            assertThat(m.steps).hasSize(if (isRight) 2 else 1)
            assertThat(Order.Missed in orders).isEqualTo(!isRight)
        }
    }

    @Test
    fun `the glass stays while there is nothing between two pages but the bars of the system`() {
        val m = busy()
        assertThat(glass).isTrue()
        m.tap(list, newNote, hides = true)
        m.see(screen("com.android.systemui") {}.copy(nodes = emptyList()), 300)
        assertThat(glass).isTrue()
        m.see(editor, 300, hides = true)
        assertThat(glass).isTrue()
        m.see(screen("com.android.systemui") { text("Notifications") }, 300)
        assertThat(glass).isFalse()
    }

    private fun Screen.under(system: Box) = copy(windows = windows + WindowInfo(WindowKind.SYSTEM, "com.android.systemui", box = system, layer = 90))

    /** Android may name the app below as the one in front, or nobody at all. The clear window lies above the panel. */
    @Test
    fun `under the quick settings no button of the app is pressed, and he hears it once`() {
        for (isNamed in listOf(true, false)) {
            orders.clear()
            val m = busy()
            val steps = m.steps.size
            val panel = list.under(Box(0, 0, list.width, list.height)).let { if (isNamed) it else it.copy(packageName = "com.android.systemui", nodes = emptyList()) }
            m.see(panel, 300, hides = true)
            assertThat(m.isOnPanel(200, 900)).isTrue()
            assertThat(glass).isFalse()
            now += 700
            m.tell(Sign.Down(now))
            m.see(panel, 600, hides = true)
            m.see(list, 600, hides = true)
            assertThat(glass).isTrue()
            m.see(panel, 600, hides = true)
            assertThat(orders.count { it == Order.Panel }).isEqualTo(2)
            assertThat(orders).doesNotContain(Order.Missed)
            assertThat(m.steps).hasSize(steps)
        }
    }

    @Test
    fun `a message that slid in over a button gets the finger, and the bar with the clock doesn't count`() {
        val m = busy()
        val b = list.nodes[newNote].box
        assertThat(m.isOnPanel(b.centerX, b.centerY)).isFalse()
        m.see(list.under(Box(0, 0, list.width, list.height / 20)), hides = true)
        assertThat(m.isOnPanel(b.centerX, 5)).isFalse()
        m.see(list.under(Box(20, 60, list.width - 20, list.height / 3)), hides = true)
        assertThat(m.isOnPanel(list.width / 2, 200)).isTrue()
        assertThat(glass).isTrue()
    }

    @Test
    fun `when only a finger helps, the presses before it were one, and a run knows it from the start`() {
        val m = busy()
        m.tap(list, newNote, hides = true)
        val steps = m.steps.size
        repeat(2) { m.tap(list, newNote, hides = true) }
        assertThat(m.steps).hasSize(steps + 2)
        m.hearsOnlyFingers(APP, steps)
        m.see(editor, hides = true)
        m.tap(editor, save, list)
        val all = m.finish()
        assertThat(all.mapNotNull { it.mark?.name }).containsExactly("New note", "Save").inOrder()
        assertThat(all.filter { it.mark != null }.all { it.byFinger }).isTrue()
    }

    @Test
    fun `a last press the app never got makes the end unsure`() {
        for (again in listOf(false, true)) {
            val m = busy()
            m.neverArrived()
            if (again) m.tap(list, newNote, editor)
            m.finish()
            assertThat(m.isEndLost).isEqualTo(!again)
        }
    }

    @Test
    fun `a page that never stands still is known where the same button still is`() {
        val m = busy()
        val b = list.nodes[newNote].box
        assertThat(m.stillKnows(b.centerX, b.centerY, list.copy(cut = true))).isTrue()
        assertThat(m.stillKnows(b.centerX, b.centerY, list.copy(cut = true, nodes = list.nodes.take(1)))).isFalse()
        val other = list.copy(nodes = list.nodes.mapIndexed { i, n -> if (i == newNote) n.copy(text = "Delete all") else n })
        assertThat(m.stillKnows(b.centerX, b.centerY, other)).isFalse()
        assertThat(m.stillKnows(b.centerX, b.centerY, home)).isFalse()
    }

    /** A magnifying glass that makes room for a field. Android never tells that it was pressed, because it is gone by then. */
    @Test
    fun `an icon that turns into a field was pressed`() {
        fun recipes(opened: Boolean) = screen(APP, title = "Recipes") {
            button("Menu", id = "menu", box = Box(20, 80, 120, 200))
            if (opened) {
                field(id = "query", box = Box(140, 80, 800, 200))
                icon("Clear", id = "clear", box = Box(820, 80, 920, 200))
                keyboard(top = 1440)
            } else {
                text("Recipes", id = "title")
                icon("Search", id = "search", box = Box(820, 80, 920, 200))
            }
            button("More options", id = "more", box = Box(960, 80, 1060, 200))
            text("Nothing here yet")
            button("New recipe", id = "new")
        }
        val m = mind()
        m.see(home)
        m.silent(recipes(opened = false))
        m.silent(recipes(opened = true))
        val steps = m.finish()
        assertThat(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()
        assertThat(steps[1].mark?.name).isEqualTo("Search")
        assertThat(orders).doesNotContain(Order.Missed)
    }

    /** A question closes when it is answered, and then nobody tells which answer it was. A long one is nearly as high as the page. */
    @Test
    fun `a dialog with a long list gets the glass`() {
        val m = mind()
        m.see(home)
        m.silent(list)
        assertThat(glass).isFalse()
        m.see(options.copy(windows = listOf(WindowInfo(WindowKind.APP, APP, null, Box(28, 128, 1_052, 2_337), layer = 1))))
        assertThat(glass).isTrue()
    }

    private var cancel = 0

    /** As wide as the screen, and the keyboard is open. */
    private fun wideDialog(typed: String, keys: Boolean = true): Screen {
        val s = screen(APP, title = "New feed") {
            text("New feed", box = Box(84, 611, 241, 662))
            field = field(hint = "Address", id = "url", text = typed, box = Box(84, 760, 996, 907))
            cancel = button("Cancel", id = "no", box = Box(524, 949, 765, 1075))
            button("Add", id = "yes", box = Box(786, 949, 1017, 1075))
            if (keys) keyboard(top = 1517)
        }
        return s.copy(windows = s.windows.map { if (it.kind == WindowKind.APP) it.copy(box = Box(0, 527, 1080, 1117)) else it })
    }

    @Test
    fun `a dialog as wide as the screen gets the glass and keeps it`() {
        val m = mind()
        m.see(home)
        m.silent(list)
        m.click(newNote, wideDialog("milk", keys = false))
        assertThat(glass).isTrue()
        m.see(wideDialog("milk"))
        assertThat(glass).isTrue()
    }

    @Test
    fun `a dialog with a text that closes before the app can tell was Cancel, Add or Enter, and never just Enter`() {
        for (answer in listOf("Cancel", null)) {
            orders.clear()
            val m = mind()
            m.see(home)
            m.silent(list)
            m.click(newNote, wideDialog("", keys = false))
            m.see(wideDialog(""))
            m.tell(Sign.Typed(++now, APP, field, "milk"))
            m.see(wideDialog("milk"))
            // The glass isn't there yet.
            m.silent(list)
            m.see(list, 1_200)
            assertThat(orders.filterIsInstance<Order.Which>().single().names).containsExactly("Cancel", "Add").inOrder()
            orders += m.answer(cancel.takeIf { answer != null })
            m.see(list)
            assertThat(orders).doesNotContain(Order.Missed)
            val last = m.finish().last()
            assertThat(last.mark?.name.takeIf { last.kind == StepKind.PRESS } ?: last.kind).isEqualTo(answer ?: StepKind.ENTER)
        }
    }

    @Test
    fun `a quick press on a page that slid in over nothing is said to be missed`() {
        val m = mind(hiding = setOf(APP))
        m.see(home)
        m.silent(list, hides = true)
        m.tap(list, settings)
        val bars = screen("com.android.systemui") {}
        m.see(bars, 200)
        m.tell(Sign.Opened(now + 50, APP))
        m.see(bars, 300)
        m.silent(options, hides = true)
        m.see(options, 1_200, hides = true)
        assertThat(missed()).isEqualTo(1)
    }

    @Test
    fun `an app that tells the words in another order means the same thing`() {
        var code = 0
        val page = screen(APP, title = "Settings") {
            code = group(clickable = true, box = Box(32, 338, 1048, 498)) {
                text("unset", box = Box(40, 340, 900, 400))
                text("Event code", box = Box(40, 410, 900, 490))
            }
            button("Save")
        }
        val m = mind()
        m.see(home)
        m.silent(page)
        now += 700
        m.tell(Sign.Down(now))
        m.tell(Sign.Clicked(now + 80, APP, null, other = code, said = listOf("Event code", "unset")))
        m.see(editor)
        assertThat(orders).doesNotContain(Order.Missed)
        assertThat(m.finish()).hasSize(2)
        assertThat(Spoken.says(page, code, listOf("Event code", "unset", "unset"))).isFalse()
    }

    @Test
    fun `a pager that was turned without a word is said to be missed, and then the glass comes`() {
        fun game(mode: String, height: Int = 1300) = screen(APP, title = "Game") {
            group(role = Role.PAGER, id = "modes", box = Box(34, 300, 1046, height)) { text(mode, box = Box(300, 310, 700, 360)) }
            icon(null, id = if (mode == "One player") "right" else "left", box = Box(880, 1310, 1010, 1440))
            button("Play", id = "play")
        }
        for ((height, count) in listOf(1300 to 1, 700 to 0)) {
            orders.clear()
            val m = mind()
            m.see(home)
            m.silent(game("One player", height))
            val before = glass
            now += 700
            m.tell(Sign.Down(now))
            m.tell(Sign.Scrolled(now + 100))
            m.see(game("Two players", height), 700)
            assertThat(missed()).isEqualTo(count)
            if (count == 1) assertThat(before to glass).isEqualTo(false to true)
        }
    }

    @Test
    fun `a drop-down list behind the empty part of a side menu is known by the list that opens at it`() {
        val menu = screen(APP, title = "Track") {
            listOf("Coffee", "Help", "About").forEachIndexed { k, t -> button(t, box = Box(0, 800 + k * 200, 900, 1000 + k * 200)) }
        }
        val m = mind()
        m.see(home)
        m.silent(views("Simple view"))
        m.click(views("Simple view").nodes.indexOfFirst { it.viewId == "drawer" || it.text == "Open drawer" }, menu)
        val lines = choices("Simple view", "Big view", "Log view")
        m.silent(lines)
        m.see(lines, 1_200)
        assertThat(orders.none { it is Order.Which || it == Order.Missed }).isTrue()
        assertThat(m.steps.last().mark?.name).isEqualTo("Simple view")
    }

    /** Without the swipe a run would start the game for one player. */
    @Test
    fun `the pages that were turned before the same button belong to the task`() {
        var play = 0
        fun game(mode: String) = screen(APP, title = "Game") {
            group(role = Role.PAGER, id = "modes", box = Box(34, 300, 1046, 1300)) { text(mode, box = Box(300, 310, 700, 360)) }
            play = button("Play", id = "play")
            if (mode == "Two players") button("Names", id = "names")
        }
        for ((to, press, kinds) in listOf(
            Triple("Two players", "Play", listOf(StepKind.OPEN_APP, StepKind.SWIPE, StepKind.PRESS)),
            Triple("Two players", "Names", listOf(StepKind.OPEN_APP, StepKind.PRESS)),
            Triple("One player", "Play", listOf(StepKind.OPEN_APP, StepKind.PRESS)),
        )) {
            val m = mind(hiding = setOf(APP))
            m.see(home)
            m.silent(game("One player"), hides = true)
            now += 700
            m.tell(Sign.OnGlass(now, RawTouch(now, TouchKind.MOVE, 900, 700, 200, 700, 300)))
            val then = game(to)
            m.see(then, 700, hides = true)
            m.tap(then, if (press == "Play") play else play + 1, editor)
            assertWithMessage("$to $press").that(m.kinds()).isEqualTo(kinds)
        }
    }
}
