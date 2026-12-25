package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** The user didn't go back with the phone but with the arrow that the app draws at the top of a chat. */
class ArrowTest {
    private val people = listOf("Anna", "Ben", "Dana", "Mia", "Noa", "Oleg")
    private val friends = listOf("Anna", "Dana", "Mia", "Oleg")

    /** The chat app with an arrow in its corner. */
    private class WithArrow(val chat: ChatWorld, private val says: String?) : World() {
        private val arrow get() = Node(role = Role.IMAGE, description = says, viewId = "com.chat:id/up", box = Box(20, 80, 140, 200), clickable = true)

        override fun screen(now: Long): Screen = chat.screen(now).let { s -> if (s.nodes.any { it.editable }) s.copy(nodes = s.nodes + arrow) else s }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            val isArrow = a is Action.Press && on.nodes[checkNotNull(node)].viewId == arrow.viewId
            chat.act(if (isArrow) Action.Back else a, on, node, now)
        }
    }

    private fun task(says: String?): Task {
        val shown = ChatWorld.show(people, friends)
        val inside = checkNotNull(
            WithArrow(ChatWorld(people), says).let { w ->
                w.act(Action.Open("com.chat", atStart = false), w.screen(0), null, 0)
                val list = w.screen(5_000)
                w.act(Action.Press(list.nodes.indexOfFirst { it.text == "Anna" }, hold = false, byFinger = false), list, list.nodes.indexOfFirst { it.text == "Anna" }, 5_000)
                w.screen(9_000)
            },
        )
        val mark = MarkMaker.mark(inside, inside.nodes.lastIndex, WordHash(shown.salt))
        return shown.copy(steps = shown.steps.map { if (it.kind == StepKind.BACK) it.copy(kind = StepKind.PRESS, mark = mark) else it })
    }

    @Test
    fun `everybody gets the message once`() {
        for (says in listOf("Back", "Navigate up", "Назад", "חזרה", "Close", null)) {
            val w = WithArrow(ChatWorld(people), says)
            val r = FakePhone(w).run(task(says))
            assertWithMessage("$says: $r").that(w.chat.got.map { it.first }).containsExactlyElementsIn(friends).inOrder()
            assertThat(r).isInstanceOf(RunResult.Done::class.java)
        }
    }

    @Test
    fun `whoever is left out doesn't keep the others from their message`() {
        for (says in listOf("Back", null)) {
            val w = WithArrow(ChatWorld(people), says).apply { chat.drafts["Dana"] = "half a thought of the user" }
            val phone = FakePhone(w).apply { onAsk = { q, _ -> if (q is Question.FieldInUse) listOf(RunEvent.Answered(false, now)) else emptyList() } }
            val r = phone.run(task(says))
            assertWithMessage("$says: $r").that(w.chat.got.map { it.first }).containsExactly("Anna", "Mia", "Oleg").inOrder()
            assertThat(r.notes).containsExactly(RunNote.Occupied("Dana"))
            assertThat(w.chat.drafts["Dana"]).isEqualTo("half a thought of the user")
        }
    }
}
