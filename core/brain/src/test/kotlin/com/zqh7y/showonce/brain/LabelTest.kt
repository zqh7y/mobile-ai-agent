package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What counts as the name next to a field or a picture, and what only happens to stand there. */
class LabelTest {
    private val hash = WordHash("label")
    private val finder = Finder()

    private class Chat(val page: Screen, val field: Int, val send: Int)

    /** The send button is a picture without any name. What stands next to it is all there is to know it by. */
    private fun chat(name: String, vararg messages: String, inside: ScreenBuilder.(ScreenBuilder.() -> Unit) -> Unit = { list(id = "messages", inside = it) }): Chat {
        var field = -1
        var send = -1
        val s = screen("com.chat", title = "Chat", height = 1400) {
            text(name, id = "title", box = Box(180, 40, 700, 110))
            inside {
                messages.forEachIndexed { i, m ->
                    val top = 1180 - (messages.size - i) * 160
                    group(id = "bubble", box = Box(0, top, 1080, top + 140)) { text(m, id = "body", box = Box(40, top + 20, 900, top + 80)) }
                }
            }
            field = field(hint = "Message", id = "entry", box = Box(40, 1200, 880, 1340))
            send = icon(id = "send", box = Box(920, 1210, 1040, 1330))
        }
        return Chat(s, field, send)
    }

    private fun press(c: Chat, node: Int, kind: StepKind) = Step("s1", kind, MarkMaker.mark(c.page, node, hash), values = StepValues(text = "hi"))

    @Test
    fun `the last message of a chat is not the name of the field below it`() {
        val anna = chat("Anna", "Hello", "Where are you?")
        val mark = MarkMaker.mark(anna.page, anna.field, hash)
        assertThat(mark.label).isNull()
        assertThat(mark.hint).isEqualTo("Message")
    }

    @Test
    fun `the field and the nameless send button are found below other messages`() {
        val anna = chat("Anna", "Hello", "Where are you?")
        val ben = chat("Ben", "The pizza was good", "See you at six")
        val field = finder.find(ben.page, press(anna, anna.field, StepKind.TYPE), hash)
        assertThat((field as Answer.Found).node).isEqualTo(ben.field)
        val send = finder.find(ben.page, press(anna, anna.send, StepKind.PRESS), hash)
        assertThat((send as Answer.Found).node).isEqualTo(ben.send)
    }

    @Test
    fun `the name of a field in a long form still counts`() {
        fun form(vararg names: String): Pair<Screen, List<Int>> {
            val fields = ArrayList<Int>()
            val s = screen("com.form", title = "Size") {
                group(id = "form", box = Box(0, 200, 1080, 1400)) {
                    names.forEachIndexed { i, n ->
                        text(n, box = Box(40, 220 + i * 300, 400, 280 + i * 300))
                        fields += field(hint = "0", id = "number", box = Box(40, 300 + i * 300, 1040, 440 + i * 300))
                    }
                }
            }
            val moves = s.copy(nodes = s.nodes.map { if (it.viewId?.endsWith("/form") == true) it.copy(scrollable = true) else it })
            return moves to fields
        }
        val (shown, fields) = form("Width", "Height")
        val height = Step("s1", StepKind.TYPE, MarkMaker.mark(shown, fields[1], hash), values = StepValues(text = "20"))
        assertThat(height.mark?.label).isEqualTo("Height")
        val (now, later) = form("Height", "Width")
        assertThat((finder.find(now, height, hash) as Answer.Found).node).isEqualTo(later[0])
        assertThat(finder.find(form("Width", "Depth").first, height, hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    @Test
    fun `what stood next to a field and was different for everybody is forgotten`() {
        val names = listOf("Anna", "Ben", "Mia")
        val rows = ArrayList<Int>()
        val people = screen("com.chat", title = "Chats") { list(id = "list") { for (n in names) rows += row(id = "row") { text(n, id = "name") } } }

        // This app doesn't say that its messages are a list.
        fun plain(name: String, message: String) = chat(name, message) { it() }
        val chats = listOf(plain("Anna", "Where are you?"), plain("Ben", "See you at six"), plain("Mia", "Good night"))
        var id = 0
        val steps = chats.flatMapIndexed { i, c ->
            listOf(
                Step("s${++id}", StepKind.PICK_IN_LIST, MarkMaker.mark(people, rows[i], hash)),
                Step("s${++id}", StepKind.TYPE, MarkMaker.mark(c.page, c.field, hash), values = StepValues(text = "hi"), person = names[i]),
                Step("s${++id}", StepKind.PRESS, MarkMaker.mark(c.page, c.send, hash), once = true, person = names[i]),
                Step("s${++id}", StepKind.BACK),
            )
        }
        assertThat(steps[1].mark?.label).isEqualTo("Where are you?")
        val (shared, groups) = Groups.group(steps)
        assertThat(groups.single().members.map { it.name }).containsExactlyElementsIn(names).inOrder()
        assertThat(shared[1].mark?.label).isNull()
        assertThat(shared[1].mark?.labelWords).isEmpty()
        val tomorrow = plain("Anna", "Are you there?")
        assertThat((finder.find(tomorrow.page, shared[1], hash) as Answer.Found).node).isEqualTo(tomorrow.field)
        // The nameless picture has the page, its id and its place. That is enough.
        assertThat((finder.find(tomorrow.page, shared[2], hash) as Answer.Found).node).isEqualTo(tomorrow.send)
    }

    @Test
    fun `the same words above every field of a group stay its name`() {
        val rows = ArrayList<Int>()
        val list = screen("com.shop", title = "List") { list(id = "list") { for (n in listOf("Milk", "Bread")) rows += row(id = "row") { text(n, id = "name") } } }
        fun page(name: String): Pair<Screen, Int> {
            var f = -1
            val s = screen("com.shop", title = "Thing") {
                text(name, id = "title")
                text("How many?")
                f = field(hint = "0", id = "number")
            }
            return s to f
        }
        var id = 0
        val steps = listOf("Milk", "Bread").flatMapIndexed { i, n ->
            val (s, f) = page(n)
            listOf(
                Step("s${++id}", StepKind.PICK_IN_LIST, MarkMaker.mark(list, rows[i], hash)),
                Step("s${++id}", StepKind.TYPE, MarkMaker.mark(s, f, hash), values = StepValues(text = "2")),
                Step("s${++id}", StepKind.BACK),
            )
        }
        val (shared, groups) = Groups.group(steps)
        assertThat(groups).hasSize(1)
        assertThat(shared[1].mark?.label).isEqualTo("How many?")
    }

    /** A shelf that is swiped sideways. The book begins at [left], and the shelf ends at 1040. */
    private fun shelf(left: Int, wordIsSeen: Boolean, isHidden: Boolean = false): Pair<Screen, Int> {
        var keep = -1
        val s = screen("com.books", title = "Books") {
            list(id = "shelf", box = Box(40, 400, 1_040, 960)) {
                group(box = Box(40, 400, 390, 960)) {
                    text("The last tram", id = "name", box = Box(40, 640, 390, 690))
                    text("$24.00", box = Box(40, 720, 390, 760))
                    group(id = "keep", clickable = true, box = Box(40, 800, 200, 930)) { text("Add", box = Box(80, 840, 160, 890)) }
                }
                group(box = Box(left, 400, left + 350, 960)) {
                    text("Two rivers", id = "name", box = Box(left, 640, left + 350, 690))
                    text("$25.00", box = Box(left, 720, left + 350, 760))
                    val word = if (isHidden) Box(left + 1, 840, left + 2, 890) else Box(left + 40, 840, left + 120, 890)
                    keep = group(id = "keep", clickable = true, box = Box(left, 800, left + 160, 930)) { text("Add", box = word, visible = wordIsSeen) }
                }
            }
        }
        return s to keep
    }

    @Test
    fun `a button that is half behind the edge of its list keeps its word`() {
        val (shown, node) = shelf(left = 500, wordIsSeen = true)
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(shown, node, hash))
        val (now, there) = shelf(left = 1_010, wordIsSeen = false)
        assertThat(Look(now).face(there).text).isEqualTo("Add")
        assertThat((Finder().find(now, step, hash) as? Answer.Found)?.node).isEqualTo(there)
        // A word that the app hides itself isn't on the button.
        val (hidden, same) = shelf(left = 500, wordIsSeen = false, isHidden = true)
        assertThat(Look(hidden).face(same).text).isNull()
    }
}
