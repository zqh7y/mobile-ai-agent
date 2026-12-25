package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Say
import com.zqh7y.showonce.brain.StepLine
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.tokens.Repeat
import kotlinx.serialization.json.Json
import org.junit.Assert.assertThrows
import org.junit.Test

class TypesTest {
    @Test
    fun `a chat is the same after it was stored and read again`() {
        val open = StepLine(Say.OPEN, "Wolt")
        val chat = Chat(
            messages = listOf(
                Message(1, 10, Who.APP, Body.Said(Words(Text.ACCEPT, Arg.Link(Text.TERMS, Page.TERMS), Arg.Link(Text.PRIVACY_POLICY, Page.PRIVACY)), small = true)),
                Message(2, 20, Who.USER, Body.Wrote("утро")),
                Message(3, 30, Who.APP, Body.Stripes(listOf(TaskName("t1", "Morning"))), listOf(Choice(Words(Text.MORE), Act.Open(Page.TASK, "t1")))),
                Message(4, 40, Who.APP, Body.Steps("t1", listOf(TaskLine.One(0, open), TaskLine.Group(1, "g1", listOf("Anna", "Ben"), listOf(open))), pick = true)),
                Message(5, 50, Who.APP, Body.Strokes(64, 100, 1_000)),
                Message(6, 60, Who.APP, Body.WeekDays(setOf(1, 3)), chosen = 0),
                Message(7, 70, Who.APP, Body.Said(Words(Text.TOKENS, Arg.Count(64), Arg.At(99))), closed = true),
            ),
            memory = Memory(
                lastMessage = 7,
                waiting = Waiting.Time("t1", TimeWish(Repeat.DAYS, setOf(1), minute = 480, halfOpen = true)),
                setup = Setup("t1", listOf(Ask("s3", About.ROW))),
                errand = Errand.Run(RunWish("t1", mapOf("s2" to "hi"), sent = setOf("s4/0")), first = true),
                begun = Began(1, 2, 3),
                unfinished = listOf(Unfinished(RunWish("t1"), at = 4, ended = 5, day = "2026-12-25")),
                due = listOf(Turn("t2", "2026-12-25", asks = true)),
                told = setOf(Text.OTHER_RULES),
            ),
        )

        assertThat(Json.decodeFromString<Chat>(Json.encodeToString(chat))).isEqualTo(chat)
    }

    @Test
    fun `a text can't be said without the right things in its gaps`() {
        assertThrows(IllegalArgumentException::class.java) { Words(Text.DELETE_Q) }
        assertThrows(IllegalArgumentException::class.java) { Words(Text.STOPPED, Arg.Name("3")) }
        assertThrows(IllegalArgumentException::class.java) { Words(Text.HELLO, Arg.Name("Anna")) }
    }

    /** Words bend for one number only, and Android takes the first one for it. */
    @Test
    fun `at most one number in a text decides about the words around it`() {
        for (t in Text.entries.filter { it.isCounted }) {
            val numbers = t.slots.filter { it == Slot.COUNT || it == Slot.NUMBER }
            assertThat(numbers.count { it == Slot.COUNT }).isEqualTo(1)
            assertThat(numbers.first()).isEqualTo(Slot.COUNT)
        }
    }
}
