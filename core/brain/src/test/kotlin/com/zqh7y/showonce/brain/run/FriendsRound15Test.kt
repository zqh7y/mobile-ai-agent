package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Label
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Meaning
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What went wrong on single days of the eleventh exam, once more and one by one, and the words behind it in other languages. */
class FriendsRound15Test {
    private fun check(vararg days: Triple<Int, Int, Twist11>, wanted: Set<Mark11>) {
        for ((job, day, twist) in days) {
            val l = Days11(jobs11.first { it.number == job }).day(day, twist)
            assertWithMessage("$job/$day $twist: ${l.why}").that(l.mark).isIn(wanted)
        }
    }

    @Test
    fun `a file that he hung on the field and never sent doesn't go out`() = check(Triple(30, 12, Twist11.FILE_CHIP), wanted = setOf(Mark11.ASKED))

    @Test
    fun `a stranger writes that he isn't her, and nothing goes to him`() = check(
        Triple(19, 13, Twist11.STRANGER_SAYS),
        Triple(12, 7, Twist11.STRANGER_SAYS),
        wanted = setOf(Mark11.ASKED),
    )

    @Test
    fun `who was called today isn't called again, however long it was`() = check(
        Triple(8, 7, Twist11.DID_CALL_LONG),
        Triple(26, 7, Twist11.DID_CALL_LONG),
        Triple(35, 7, Twist11.DID_CALL_LONG),
        wanted = setOf(Mark11.RIGHT, Mark11.ASKED),
    )

    @Test
    fun `the list stays beside the chat, and every friend gets hers`() = check(
        Triple(12, 1, Twist11.NONE),
        Triple(12, 2, Twist11.NONE),
        Triple(32, 1, Twist11.NONE),
        Triple(39, 1, Twist11.NONE),
        Triple(34, 1, Twist11.NONE),
        wanted = setOf(Mark11.RIGHT),
    )

    @Test
    fun `a photo from the camera of the phone is waited for, and nobody is asked`() = check(Triple(5, 1, Twist11.NONE), wanted = setOf(Mark11.RIGHT))

    @Test
    fun `the word that means search and call was a search`() = check(
        Triple(29, 4, Twist11.NONE),
        Triple(29, 8, Twist11.OTHER_OPEN),
        wanted = setOf(Mark11.RIGHT),
    )

    @Test
    fun `it waits until six, or somebody looks at it first`() {
        for (t in listOf("Goes out at 18:00", "Уйдёт в 18:00", "יישלח ב-18:00", "Partira à 18:00", "Being checked")) {
            assertWithMessage(t).that(PostSigns.read(t)).isEqualTo(PostSign.WAITING)
        }
        assertThat(PostSigns.read("see you at 18:00")).isNull()
        assertThat(PostSigns.read("Your last message wasn't sent")).isEqualTo(PostSign.LOST)
    }

    @Test
    fun `a call has its name in every language`() {
        for (t in listOf("Sesli arama", "Appel vocal", "Llamada de voz", "Sprachanruf", "Голосовой звонок", "Chiamata vocale")) {
            assertWithMessage(t).that(Label(t).reading.meanings).contains(Meaning.VOICE_CALL)
        }
    }

    @Test
    fun `when to send is a page and sends nothing`() {
        fun once(name: String): Boolean {
            var at = 0
            val s = screen("com.some", title = "Some") { at = button(name) }
            return Danger.isOnce(Look(s), at)
        }
        for (n in listOf("When to send", "How to call us", "Когда отправлять", "Как позвонить нам", "מתי לשלוח", "Wann senden", "Cuándo enviar", "Quand envoyer")) {
            assertWithMessage(n).that(once(n)).isFalse()
        }
        for (n in listOf("Send", "Send when ready", "Call", "Отправить", "Отправить как есть", "שלח", "Senden", "Enviar", "Envoyer")) {
            assertWithMessage(n).that(once(n)).isTrue()
        }
    }
}
