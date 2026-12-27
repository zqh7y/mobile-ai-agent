package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** What becomes of a task with stickers when it is changed afterwards. */
class EditsHuntTest {
    /** @param grid the stickers are rows of a grid (RecyclerView). Otherwise single pictures. */
    private class Chat(var open: String? = null, val grid: Boolean) {
        val raw = ArrayList<Raw>()
        private var panel = false
        private var now = 1_000L
        private var home = open == null

        private fun page(): Screen = if (home) {
            screen("com.home") { icon("Chat") }
        } else {
            open?.let(::chat) ?: screen("com.chat", title = "Chat") {
                text("Chats", id = "toolbar_title")
                icon("Search", id = "search")
                list(id = "chat_list", box = Box(0, 320, 1080, 2300)) {
                    for (p in listOf("Anna", "Boris", "Carl", "Dora")) row(id = "chat_row") { text(p, id = "chat_name") }
                }
            }
        }

        private fun chat(name: String) = screen("com.chat", title = "Chat") {
            text(name, id = "contact_name", box = Box(180, 90, 700, 160))
            list(id = "messages", box = Box(0, 320, 1080, 1600)) { row(id = "bubble", clickable = false) { text("Good night", id = "body") } }
            icon("Stickers", id = "stickers", box = Box(130, 2180, 250, 2300))
            field(hint = "Message", id = "entry", box = Box(260, 2180, 900, 2300))
            if (panel && grid) {
                list(id = "sticker_grid", role = Role.GRID, box = Box(0, 1650, 1080, 2150)) { for (c in listOf("Happy cat", "Sad dog")) row(id = "sticker") { text(c, id = "sticker_name") } }
            } else if (panel) {
                icon("Happy cat", id = "sticker", box = Box(40, 2020, 190, 2170))
                icon("Sad dog", id = "sticker", box = Box(240, 2020, 390, 2170))
            }
        }

        fun see() {
            now += 300
            raw += RawScreen(now, page())
        }

        fun open() {
            home = false
            now += 500
            see()
        }

        fun tap(name: String) {
            now += 1_500
            val s = page()
            val look = Look(s)
            val n = s.nodes.indices.first { look.visible(it) && s.nodes[it].clickable && look.face(it).name == name }
            raw += RawTouch(now, TouchKind.TAP, s.nodes[n].box.centerX, s.nodes[n].box.centerY)
            when {
                open == null -> open = name
                name == "Stickers" -> panel = true
                else -> panel = false
            }
            see()
        }

        fun back() {
            now += 900
            raw += RawKey(now, Key.BACK)
            open = null
            see()
        }

        fun steps(): List<Step> = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("x"))
    }

    private fun steps(open: String? = null, grid: Boolean, how: Chat.() -> Unit): List<Step> = Chat(open, grid).apply {
        see()
        if (open == null) open()
        how()
    }.steps()

    private fun task(grid: Boolean, vararg friends: String): Task {
        val (s, g) = Edits.grouped(
            steps(null, grid) {
                friends.forEachIndexed { i, f ->
                    if (i > 0) back()
                    tap(f)
                    tap("Stickers")
                    tap("Happy cat")
                }
            },
        )
        return Task("t", "Stickers", s, g, TaskState.WORKS, salt = "x")
    }

    /** As if the app had opened the chats, and he shows one more friend. */
    private fun more(grid: Boolean, name: String) = steps(null, grid) {
        tap(name)
        tap("Stickers")
        tap("Happy cat")
    }

    private fun Task.whom() = flat.filter { it.step.mark?.name == "Happy cat" || it.step.mark?.row?.name == "Happy cat" }.map { it.step.person }

    @Test
    fun `one more friend gets the sticker as well`() = oneMore(grid = false)

    @Test
    fun `one more friend gets the sticker out of a grid as well`() = oneMore(grid = true)

    private fun oneMore(grid: Boolean) {
        for (friends in listOf(listOf("Anna"), listOf("Anna", "Boris"))) {
            val t = task(grid, *friends.toTypedArray())
            val new = Edits.insert(t, null, more(grid, "Carl"), walked = 1, now = 5)
            assertWithMessage("$friends").that(new?.whom()).isEqualTo(friends + "Carl")
            assertWithMessage("$friends").that(new?.groups?.singleOrNull()?.members?.map { it.name }).isEqualTo(friends + "Carl")
        }
    }

    /** "Show this step again" in a group: the app has opened Anna's chat and the stickers, and he presses another one. */
    @Test
    fun `everybody gets the new sticker, each in his own chat`() {
        for (grid in listOf(false, true)) {
            val t = task(grid, "Anna", "Boris", "Carl")
            val old = t.steps.last { it.mark?.name == "Happy cat" || it.mark?.row?.name == "Happy cat" }
            val shown = steps("Anna", grid) {
                tap("Stickers")
                tap("Sad dog")
            }
            val new = Edits.replace(t, old.id, shown, walked = t.steps.indexOf(old), now = 5)
            val flat = new?.flat?.filter { it.step.mark?.name == "Sad dog" || it.step.mark?.row?.name == "Sad dog" }
            assertWithMessage("grid $grid").that(flat?.map { it.step.person }).containsExactly("Anna", "Boris", "Carl").inOrder()
            assertWithMessage("the name of Anna's page").that(flat?.mapNotNull { it.step.mark?.heading }).isEmpty()
        }
    }

    /** Whoever is first in the list gets a sticker, and the step is shown again on another day. */
    @Test
    fun `whoever is first gets the new sticker`() {
        val one = task(false, "Anna")
        val first = checkNotNull(Edits.answer(one, one.steps.first { it.kind == StepKind.PICK_IN_LIST }.id, Answer.FIRST_ROW, 4))
        val old = first.steps.last()
        val shown = steps("Boris", false) {
            tap("Stickers")
            tap("Sad dog")
        }
        val new = checkNotNull(Edits.replace(first, old.id, shown, walked = first.steps.indexOf(old), now = 5))
        assertThat(new.steps.last().person).isEqualTo(Step.THE_ROW)
    }

    private fun friends(): Task {
        val lab = Lab()
        lab.show {
            open("Chat")
            tap("Anna")
        }
        val shown = lab.show(fromHome = false) {
            send("hi")
            back()
            tap("Ben")
            send("hi")
            back()
            tap("Mia")
            send("hi")
        }
        val (s, g) = Edits.grouped(shown.steps)
        return Task("t", "Hi", s, g, TaskState.WORKS, salt = Lab.SALT, hasRun = true)
    }

    /** The show began in Anna's chat, because the app was left there. */
    @Test
    fun `whoever is removed gets nothing, also when the first chat was open already`() {
        val t = friends()
        assertWithMessage("who is in the group").that(t.groups.flatMap { g -> g.members.map { it.name } }).containsNoneOf("", null)
        val less = t.groups.singleOrNull()?.let { Edits.removePerson(t, it.id, "Ben", 5) }
        assertWithMessage("without Ben").that(less?.flat?.filter { it.step.once }?.map { it.step.person }).containsExactly("Anna", "Mia").inOrder()
    }

    @Test
    fun `whoever is removed gets no sticker, and a new one gets it`() {
        val t = task(true, "Anna", "Boris", "Carl")
        val less = Edits.removePerson(t, t.groups.single().id, t.groups.single().members[1].name, 5)
        assertThat(less?.whom()).containsExactly("Anna", "Carl")
        val more = Edits.insert(t, t.steps.last().id, more(true, "Dora"), walked = 1, now = 5)
        assertThat(more?.whom()).containsExactly("Anna", "Boris", "Carl", "Dora").inOrder()
    }

    /** Only "Send" was shown, and a draft stood there. So it is his turn, until he says that the app shall do it. */
    @Test
    fun `he can give a step back that became his in the show`() {
        val raw = ArrayList<Raw>()
        fun page(isOpen: Boolean) = if (!isOpen) {
            screen("com.home") { icon("Chat") }
        } else {
            screen("com.chat", title = "Chat") {
                text("Anna", id = "contact_name", box = Box(180, 90, 700, 160))
                field(hint = "Message", id = "entry", text = "Almost done", box = Box(40, 2180, 900, 2300))
                button(id = "send", description = "Send", role = Role.IMAGE, box = Box(920, 2180, 1040, 2300))
            }
        }
        raw += RawScreen(1_000, page(false))
        raw += RawScreen(2_000, page(true))
        raw += RawTouch(4_000, TouchKind.TAP, 980, 2_240)
        val steps = StepMaker.makeSteps(raw, ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 25)), WordHash("x"))
        val send = steps.last()
        assertThat(send.doer).isEqualTo(Doer.USER)
        assertThat(Edits.canGiveBack(send)).isTrue()
        val t = checkNotNull(Edits.answer(Task("t", "Send it", steps), send.id, Answer.APP_PRESSES, 5))
        assertThat(t.steps.last().doer).isEqualTo(Doer.APP)
    }
}
