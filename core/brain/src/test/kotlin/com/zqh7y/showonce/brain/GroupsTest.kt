package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

class GroupsTest {
    private val hash = WordHash("g")
    private var id = 0

    private fun step(kind: StepKind, s: Screen? = null, node: Int = 0, text: String? = null, person: String? = null, once: Boolean = false, app: String? = null) =
        Step("s${++id}", kind, s?.let { MarkMaker.mark(it, node, hash) }, values = StepValues(text = text, appPackage = app), once = once, person = person)

    private val names = listOf("Anna", "Ben", "Dana", "Mia")
    private val rows = ArrayList<Int>()
    private val list = screen("com.chat", title = "Chats") {
        list(id = "list") { for (n in names) rows += row(id = "row") { text(n, id = "name") } }
    }

    private fun chat(name: String): Triple<Screen, Int, Int> {
        var field = -1
        var send = -1
        val s = screen("com.chat", title = "Chat") {
            text(name, id = "title")
            field = field(hint = "Message", id = "entry")
            send = icon("Send", id = "send")
        }
        return Triple(s, field, send)
    }

    private fun open() = step(StepKind.OPEN_APP, app = "com.chat")
    private fun person(name: String, text: String = "hi", back: Boolean = true): List<Step> {
        val (c, field, send) = chat(name)
        return listOfNotNull(
            step(StepKind.PICK_IN_LIST, list, rows[names.indexOf(name)]),
            step(StepKind.TYPE, c, field, text = text, person = name),
            step(StepKind.PRESS, c, send, once = true, person = name),
            if (back) step(StepKind.BACK) else null,
        )
    }

    private fun Task.line() = flat.joinToString(" ") { f ->
        val s = f.step
        when (s.kind) {
            StepKind.PICK_IN_LIST -> s.mark?.row?.name.toString()
            StepKind.TYPE -> "'${s.values.text}'>${s.person}"
            else -> s.kind.name.lowercase()
        }
    }

    private fun task(steps: List<Step>): Task = Groups.group(steps).let { (s, g) -> Task("t", "Streaks", s, g) }

    @Test
    fun `the same steps for three people become one group`() {
        val steps = listOf(open()) + person("Anna") + person("Ben") + person("Dana", back = false)
        val t = task(steps)
        assertThat(t.groups.single().members.map { it.name }).containsExactly("Anna", "Ben", "Dana").inOrder()
        assertThat(t.steps).hasSize(5)
        // And played back it is exactly what was shown.
        assertThat(t.line()).isEqualTo("open_app Anna 'hi'>Anna press back Ben 'hi'>Ben press back Dana 'hi'>Dana press")
    }

    /** The arrow of the app instead of the gesture of the phone. */
    private fun arrow(description: String?, box: Box = Box(20, 80, 140, 200), role: Role = Role.IMAGE): Step {
        var node = -1
        val s = screen("com.chat", title = "Chat") {
            text("Anna", id = "title", box = Box(180, 90, 700, 160))
            node = node(Node(role = role, description = description, box = box, clickable = true))
            field(hint = "Message", id = "entry")
        }
        return step(StepKind.PRESS, s, node)
    }

    @Test
    fun `the arrow of the app leads back as well as the gesture of the phone`() {
        for (says in listOf("Back", "Navigate up", "Назад", "Перейти вверх", "חזרה", "Close", "Закрыть", null)) {
            val steps = listOf(open()) + person("Anna", back = false) + arrow(says) + person("Ben", back = false) + arrow(says) + person("Dana", back = false)
            val t = task(steps)
            assertWithMessage("$says").that(t.groups.map { g -> g.members.map { it.name } }).containsExactly(listOf("Anna", "Ben", "Dana"))
            assertThat(t.line()).isEqualTo("open_app Anna 'hi'>Anna press press Ben 'hi'>Ben press press Dana 'hi'>Dana press")
            val more = Groups.join(t, listOf(open()) + person("Mia", back = false) + arrow(says))
            assertWithMessage("$says, one more").that(more?.groups?.single()?.members?.map { it.name }).containsExactly("Anna", "Ben", "Dana", "Mia").inOrder()
        }
    }

    @Test
    fun `whatever the last one didn't get isn't thought away`() {
        val low = Box(20, 2_200, 140, 2_320)
        for (other in listOf(arrow("Like"), arrow("Delete chat"), arrow("Close account"), arrow("Back", low), arrow(null, low), arrow(null, Box(940, 80, 1060, 200)))) {
            val t = task(listOf(open()) + person("Anna", back = false) + other + person("Ben", back = false) + other + person("Dana", back = false))
            assertThat(t.groups.flatMap { g -> g.members.map { it.name } }).doesNotContain("Dana")
        }
    }

    @Test
    fun `different texts stay with their person`() {
        val t = task(listOf(open()) + person("Anna", "one") + person("Ben", "two"))
        assertThat(t.line()).isEqualTo("open_app Anna 'one'>Anna press back Ben 'two'>Ben press back")
    }

    @Test
    fun `two messages to the same person are not a group`() {
        val steps = listOf(open()) + person("Anna", "one") + person("Anna", "two")
        assertThat(task(steps).groups).isEmpty()
        assertThat(task(steps).steps).isEqualTo(steps)
    }

    @Test
    fun `something else in between is not a group`() {
        val steps = listOf(open()) + person("Anna") + step(StepKind.SWIPE) + person("Ben")
        assertThat(task(steps).groups).isEmpty()
    }

    @Test
    fun `three rows picked, then one send`() {
        val picks = names.take(3).indices.map { step(StepKind.PICK_IN_LIST, list, rows[it]) }
        val (c, _, send) = chat("Anna")
        val t = task(listOf(open()) + picks + step(StepKind.PRESS, c, send, once = true))
        assertThat(t.line()).isEqualTo("open_app Anna Ben Dana press")
        assertThat(t.groups.single().members).hasSize(3)
    }

    @Test
    fun `one more person is added to the group`() {
        val t = task(listOf(open()) + person("Anna") + person("Ben", back = false))
        val more = Groups.join(t, listOf(open()) + person("Mia"))
        assertThat(more?.line()).isEqualTo("open_app Anna 'hi'>Anna press back Ben 'hi'>Ben press back Mia 'hi'>Mia press")
    }

    @Test
    fun `the same person is not added twice, and other steps are not a person`() {
        val t = task(listOf(open()) + person("Anna") + person("Ben", back = false))
        assertThat(Groups.join(t, listOf(open()) + person("Ben"))).isNull()
        assertThat(Groups.join(t, listOf(open(), step(StepKind.PICK_IN_LIST, list, rows[3])))).isNull()
    }

    /** A page of one kind of food. Every row has the same button, or a plus without a word beside each name. */
    private fun food(kind: String, names: List<String>, chosen: String, nameless: Boolean): List<Step> {
        val kinds = ArrayList<Int>()
        val all = screen("com.food", title = "Food") { list(id = "kinds") { for (k in listOf("Dairy", "Bakery")) kinds += row(id = "kind") { text(k, id = "name") } } }
        var add = -1
        val page = screen("com.food", title = kind) {
            text(kind, id = "title")
            if (nameless) {
                names.forEachIndexed { k, n ->
                    text(n, box = Box(40, 400 + k * 200, 600, 480 + k * 200))
                    icon(id = "plus", box = Box(700, 380 + k * 200, 820, 500 + k * 200)).also { if (n == chosen) add = it }
                }
            } else {
                list(id = "list") {
                    for (n in names) {
                        row(id = "row", clickable = false) {
                            text(n, id = "name")
                            button("Add", id = "do").also { if (n == chosen) add = it }
                        }
                    }
                }
            }
        }
        return listOf(step(StepKind.PICK_IN_LIST, all, kinds[listOf("Dairy", "Bakery").indexOf(kind)]), step(StepKind.PRESS, page, add), step(StepKind.BACK))
    }

    @Test
    fun `the same button beside another word is another thing`() {
        for (nameless in listOf(false, true)) {
            val steps = food("Dairy", listOf("Milk", "Butter"), "Milk", nameless) + food("Bakery", listOf("Rolls", "Rye bread"), "Rye bread", nameless)
            assertThat(task(steps).groups).isEmpty()
        }
    }

    @Test
    fun `a page inside a page is no second person`() {
        fun picks(newPage: Boolean) = listOf("Anna", "Ben").map { n ->
            step(StepKind.PICK_IN_LIST, list, rows[names.indexOf(n)]).copy(expected = Expected(newScreen = newPage))
        }
        assertThat(task(picks(newPage = true)).groups).isEmpty()
        // People that are only ticked in one list stay a group.
        assertThat(task(picks(newPage = false)).groups).hasSize(1)
    }
}
