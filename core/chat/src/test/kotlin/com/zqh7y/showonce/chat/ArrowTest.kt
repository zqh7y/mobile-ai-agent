package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** The way back is the arrow that the app draws, and not the gesture of the phone. For a task that is no difference. */
class ArrowTest {
    private val people = listOf("Anna", "Ben", "Cleo", "Dana")

    private fun lab() = Lab(people).also { it.arrow = true }

    private fun streaks(vararg names: String, leavesLast: Boolean = true) = Phone(lab()).ready().tell(Event.Did(Act.Show)).shows {
        open("Chat")
        for (n in names) {
            tap(n)
            send("hi")
            if (leavesLast || n != names.last()) back()
        }
    }

    private val Phone.t: Task get() = tasks.single()

    /** Who gets something in a run, without anybody helping. */
    private fun sent(t: Task): List<String> {
        val lab = lab()
        val r = lab.run(RunRequest(t))
        assertWithMessage("$r ${lab.asked}").that(r).isInstanceOf(RunResult.Done::class.java)
        return lab.got.map { "${it.first}: ${it.second}" }
    }

    @Test
    fun `the arrow is no step that anybody has to read, and no name`() {
        for (leaves in listOf(true, false)) {
            val p = streaks("Anna", "Ben", leavesLast = leaves)
            assertThat(p.heard[1]).isEqualTo("steps: open Chat, for Anna+Ben: type hi, press Send")
            p.presses(Text.SAME_TEXT)
            assertThat(p.heard.last()).isEqualTo("NAME_IT(Chat: Anna, Ben) [OK] [RENAME]")
            assertThat(p.t.steps.filter { it.onlyLeaves }.map { it.kind }).containsExactly(StepKind.PRESS)
            assertThat(sent(p.t)).containsExactly("Anna: hi", "Ben: hi").inOrder()
        }
        val one = streaks("Anna").presses(Text.ALWAYS).presses(Text.SAME_TEXT)
        assertThat(one.heard.last()).isEqualTo("NAME_IT(Chat: Anna) [OK] [RENAME]")
        // Nothing was sent, only looked at. The arrow isn't what it was all about.
        val look = Phone(lab()).ready().tell(Event.Did(Act.Show)).shows {
            open("Chat")
            tap("Anna")
            back()
        }
        assertThat(look.chat.messages.map { it.line }.filter { "Back" in it && "NAME" in it }).isEmpty()
    }

    @Test
    fun `one more friend joins the others`() {
        for (names in listOf(listOf("Anna"), listOf("Anna", "Ben"))) {
            for (leaves in listOf(true, false)) {
                for (leavesNew in listOf(true, false)) {
                    val p = streaks(*names.toTypedArray(), leavesLast = leaves)
                    p.tell(Event.Did(Act.AddAfter(p.t.id)))
                    while (p.find(Text.OK) != null) p.presses(Text.OK)
                    if (p.todo.first() is Effect.Run) p.runs()
                    p.shows {
                        if (isInChat) back()
                        tap("Cleo")
                        send("hi")
                        if (leavesNew) back()
                    }
                    val what = "$names $leaves $leavesNew"
                    assertWithMessage(what).that(p.t.groups.single().members.map { it.name }).isEqualTo(names + "Cleo")
                    assertWithMessage(what).that(sent(p.t)).isEqualTo((names + "Cleo").map { "$it: hi" })
                }
            }
        }
    }

    @Test
    fun `without the first or the last one`() {
        for (leaves in listOf(true, false)) {
            val t = streaks("Anna", "Ben", "Cleo", leavesLast = leaves).t
            for (gone in listOf("Anna", "Ben", "Cleo")) {
                val left = checkNotNull(Edits.removePerson(t, t.groups.single().id, gone, 5))
                assertThat(sent(left)).isEqualTo((listOf("Anna", "Ben", "Cleo") - gone).map { "$it: hi" })
            }
            assertThat(t.steps.filter { it.onlyLeaves }.any { Edits.canRemove(t, it.id) || Notes.canShowAgain(it) }).isFalse()
        }
    }

    @Test
    fun `something new behind the last message leaves the chat with the same arrow`() {
        val t = streaks("Anna", "Ben", leavesLast = false).t
        val last = t.steps.last { it.once }.id
        val new = lab().show(t.salt) {
            open("Chat")
            tap("Dana")
            send("bye")
        }.steps
        val more = checkNotNull(Edits.insert(t, last, new, walked = 1, now = 5))
        assertThat(more.steps.filter { it.onlyLeaves }.map { it.kind }.distinct()).containsExactly(StepKind.PRESS)
        assertThat(sent(more)).containsExactly("Anna: hi", "Ben: hi", "Dana: bye").inOrder()
    }

    @Test
    fun `going on after a stop, and nobody gets it twice`() {
        for (at in 0..11) {
            val p = streaks("Anna", "Ben", "Cleo").presses(Text.SAME_TEXT).presses(Text.OK).presses(Text.LATER)
            p.tasks = p.tasks.map { it.copy(hasRun = true) }
            p.at("2026-12-26T10:00:00").lab.got.clear()
            var left = at
            p.tell(Event.PressedTask(p.t.id)).runs { left-- == 0 }
            if (p.find(Text.GO_ON) != null) {
                p.presses(Text.GO_ON).runs()
            } else if (p.lab.got.isEmpty()) {
                p.pressesTask(p.t.name).runs()
            }
            assertWithMessage("$at").that(p.lab.got.map { it.first }).containsExactly("Anna", "Ben", "Cleo").inOrder()
        }
    }
}
