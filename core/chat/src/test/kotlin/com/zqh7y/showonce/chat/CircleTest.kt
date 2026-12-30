package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** After the answer the chosen word keeps its circle, and the others lose theirs. */
class CircleTest {
    @Test
    fun `whoever shows something by the black dot hasn't taken one of the ideas`() {
        val dot = Phone().ready().tell(Event.Did(Act.Show))
        assertThat(dot.todo).hasSize(1)
        assertThat(dot.circled).containsExactly("ON_FIRST: SHOW_NEW")

        // In the chat it is the word that was pressed.
        assertThat(Phone().ready().presses(Text.IDEA_MESSAGE).circled).containsExactly("ON_FIRST: IDEA_MESSAGE")

        // "Shall I watch once more?" That is what the dot does then.
        val again = Phone().ready().presses(Text.IDEA_ALARM).shows {}
        assertThat(again.heard).containsExactly("NOTHING_SEEN [YES] [NO]")
        assertThat(again.tell(Event.Did(Act.Show)).circled).containsExactly("ON_FIRST: IDEA_ALARM", "NOTHING_SEEN: YES").inOrder()
    }

    @Test
    fun `the word for the practice can be pressed until the practice is done, and then it is marked`() {
        val p = Phone().opens().presses(Text.TRY_IT)
        // The user left that page too early.
        assertThat(p.circled).isEmpty()
        p.later(minutes = 1).quiet().opens().presses(Text.TRY_IT)
        assertThat(p.did).containsExactly(Effect.Open(Page.PRACTICE))
        assertThat(p.circled).isEmpty()

        p.tell(Event.Practised)
        assertThat(p.circled).containsExactly("HELLO: TRY_IT")
        assertThat(p.heard).containsExactly("PRACTICE_DONE [IN_MY_APPS] [AGAIN]")
        assertThat(p.open).containsExactly("PRACTICE_DONE [IN_MY_APPS] [AGAIN]")
    }

    @Test
    fun `once more on the page itself isn't a word in the chat`() {
        val p = Phone().opens().presses(Text.TRY_IT).quiet()
        repeat(3) { p.tell(Event.Practised) }
        assertThat(p.heard).containsExactly("PRACTICE_DONE [IN_MY_APPS] [AGAIN]")
        assertThat(p.circled).containsExactly("HELLO: TRY_IT")

        p.presses(Text.AGAIN).tell(Event.Practised)
        assertThat(p.circled).containsExactly("HELLO: TRY_IT", "PRACTICE_DONE: AGAIN").inOrder()
        assertThat(p.open).containsExactly("PRACTICE_DONE [IN_MY_APPS] [AGAIN]")

        // On that page the other word is the same as in the chat.
        p.tell(Event.Did(Act.GoReal))
        assertThat(p.circled).containsExactly("HELLO: TRY_IT", "PRACTICE_DONE: AGAIN", "PRACTICE_DONE: IN_MY_APPS").inOrder()
    }

    @Test
    fun `whoever skips the practice and then says no can still practise`() {
        val p = Phone().opens().presses(Text.IN_MY_APPS).tell(Event.Decided(agreed = false))
        assertThat(p.circled).containsExactly("HELLO: IN_MY_APPS")
        assertThat(p.open).containsExactly("DECLINED [TURN_ON] [PRACTISE]")
        assertThat(p.presses(Text.PRACTISE).page).isEqualTo(Page.PRACTICE)
    }

    @Test
    fun `two words lead to the practice, and only the one that was pressed is marked`() {
        fun both() = Phone().opens().tell(Event.Did(Act.TurnOn)).tell(Event.Decided(agreed = false))
        assertThat(both().open).containsExactly("HELLO [TRY_IT] [IN_MY_APPS]", "DECLINED [TURN_ON] [PRACTISE]").inOrder()

        val done = "PRACTICE_DONE [IN_MY_APPS] [AGAIN]"
        for ((word, circled) in listOf(Text.TRY_IT to "HELLO: TRY_IT", Text.PRACTISE to "DECLINED: PRACTISE")) {
            val p = both().presses(word).tell(Event.Practised)
            assertThat(p.circled).containsExactly(circled)
            assertThat(p.open).containsExactly(done)
        }
        // First the one, then the other. The last one led there.
        val twice = both().presses(Text.PRACTISE).opens().presses(Text.TRY_IT).tell(Event.Practised)
        assertThat(twice.circled).containsExactly("HELLO: TRY_IT")
        // The user's own words led there, and they stand in the chat.
        val typed = both().types("practice").tell(Event.Practised)
        assertThat(typed.circled).isEmpty()
        assertThat(typed.open).containsExactly(done)
        // What was answered with something else in the meantime stays answered like that.
        val other = Phone().opens().tell(Event.Practised).presses(Text.AGAIN).presses(Text.IN_MY_APPS).types("practice").tell(Event.Practised)
        assertThat(other.circled).containsExactly("PRACTICE_DONE: IN_MY_APPS")
    }
}
