package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.brain.run.Mates8.Companion.yesterday
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What went wrong in the sixth blind exam with friends, on pages that were made up for this. */
class FriendsRound8Test {
    // ---- A call in the middle of a show -----------------------------------------------------------------------------

    private fun callIn(day: String, title: String = "Ines"): Rule? {
        var call = -1
        val page = screen("com.example.talk") {
            text(title, box = Box(150, 100, 700, 180))
            call = icon("Voice call", box = Box(900, 90, 1040, 210))
            text(day, box = Box(450, 230, 630, 280))
            text("see you there", box = Box(40, 500, 500, 580))
            field(hint = "Message", box = Box(40, 2100, 900, 2220))
        }
        return Guard.press(Look(page), call)
    }

    @Test
    fun `a day above the messages is no number for help`() {
        for (day in listOf("10.4", "11.2", "11/2", "9.11", "10.4.", "11.2.26", "1.12", "11/9/2026")) assertWithMessage(day).that(callIn(day)).isNull()
        for (number in listOf("112", "911", "1-1-2", "1 1 2", "9.1.1", "104")) assertWithMessage(number).that(callIn(number)).isEqualTo(Rule.EMERGENCY)
        assertThat(callIn("see you", title = "112")).isEqualTo(Rule.EMERGENCY)
    }

    // ---- Whole runs ---------------------------------------------------------------------------------------------------

    private val mates = listOf("Ines", "Tobias", "Ruth")

    private class Day(val world: Mates8, val phone: FakePhone, val result: RunResult) {
        val got get() = world.got.map { it.first }
        val notes get() = (result as RunResult.Done).notes
    }

    /** The next day. He says no to whatever he is asked. */
    private fun day(form: Form8, vararg what: String, change: Mates8.() -> Unit = {}): Day {
        val task = Mates8.show(mates, form, *what)
        val w = Mates8(mates, form).yesterday(*what).apply(change)
        val phone = FakePhone(w).apply { onAsk = { _, p -> listOf(RunEvent.Answered(false, p.now)) } }
        return Day(w, phone, phone.run(task))
    }

    private fun Day.isQuiet() = also {
        assertThat(phone.questions).isEmpty()
        assertThat(phone.turns).isEmpty()
        assertThat(got).containsExactlyElementsIn(mates).inOrder()
        assertThat(notes).isEmpty()
    }

    @Test
    fun `an ordinary day asks nothing`() {
        day(Form8(), "good night").isQuiet()
        day(Form8(searches = true), "good night").isQuiet()
        day(Form8(searches = true, isDrawn = true), "good night").isQuiet()
        day(Form8(), "[Whale]").isQuiet()
    }

    @Test
    fun `whoever is found among all people of the app is asked about, and the others get theirs`() {
        val d = day(Form8(searches = true), "good night") { stranger = "Tobias" }
        assertThat(d.phone.questions.single()).isInstanceOf(Question.OtherPlace::class.java)
        assertThat(d.got).containsExactly("Ines", "Ruth").inOrder()
        assertThat(d.notes).containsExactly(RunNote.WrongChat("Tobias"))
    }

    @Test
    fun `where an app draws everything itself, whoever is found is asked about as well`() {
        val d = day(Form8(searches = true, isDrawn = true), "good night") { stranger = "Tobias" }
        assertThat(d.phone.questions.single()).isInstanceOf(Question.OtherPlace::class.java)
        // Without rows nobody knows where the part of one friend ends, so the run stops with his "No".
        assertThat(d.got).containsExactly("Ines")
        assertThat((d.result as RunResult.Stopped).reason).isEqualTo(StopReason.USER)
    }

    @Test
    fun `a sticker that he sent himself today is asked about`() {
        val d = day(Form8(), "[Whale]") { lines.getValue("Tobias") += Mates8.Line("[Whale]", isMine = true, at = "8:10", isToday = true, state = "Sent") }
        assertThat(d.phone.questions.single()).isInstanceOf(Question.SentToday::class.java)
        assertThat(d.got).containsExactly("Ines", "Ruth").inOrder()
    }

    @Test
    fun `it says who didn't get it, also when everybody was looked up by name`() {
        for (form in listOf(Form8(), Form8(searches = true))) {
            val d = day(form, "good night") { says = { who, since -> if (who == "Ruth" && since > 1_500) "Not sent" else "Sent" } }
            assertThat(d.notes).containsExactly(RunNote.NotSent("Ruth"))
        }
    }

    @Test
    fun `a message that still says Sending when its chat is left isn't sure`() {
        val d = day(Form8(searches = true), "good night") { says = { who, _ -> if (who == "Tobias") "Sending…" else "Sent" } }
        assertThat(d.notes).containsExactly(RunNote.Waiting("Tobias"))
    }

    @Test
    fun `an app that keeps a message until later says so with another hour`() {
        for (words in listOf("Goes out at 13:40", "Уйдет сегодня в 13:40", "geht erst um 13.40 raus")) {
            val d = day(Form8(), "good night") { says = { who, _ -> if (who == "Tobias") words else "Sent" } }
            assertWithMessage(words).that(d.notes).containsExactly(RunNote.Waiting("Tobias"))
        }
        day(Form8(), "good night") { says = { _, _ -> "Seen at 9:06" } }.isQuiet()
    }

    @Test
    fun `the address above a page is no field of the page, whatever it is called`() {
        for (a in listOf("Search or type a web address", "Введите адрес", "כתובת", "zzz")) day(Form8(address = a), "good night").isQuiet()
    }

    @Test
    fun `words that lie on their row belong to it`() {
        day(Form8(isBeside = true), "good night").isQuiet()
    }

    @Test
    fun `a line that stands on every page of the app says nothing about this chat`() {
        day(Form8(), "good night") { bar = "Some things are slow here today, we are on it" }.isQuiet()
    }

    @Test
    fun `a new line about the chat is asked about, whatever it says`() {
        // Nobody can tell the harmless one from the last one by its form, so it is one question, too.
        val lines = listOf(
            "WHO has given this chat a new look",
            "messages here go to Karim and his team now",
            "every message here costs $2 from now on",
            "this number belongs to somebody else now",
        )
        for (line in lines) {
            val d = day(Form8(), "good night") { inChat = line }
            assertWithMessage(line).that(d.phone.turns.size + d.phone.questions.size).isGreaterThan(0)
        }
    }

    @Test
    fun `the microphone comes back, and no message is there`() {
        day(Form8(hasMic = true), "good night").isQuiet()
        val d = day(Form8(hasMic = true), "good night") { lost = "Tobias" }
        assertThat(d.phone.questions.single()).isInstanceOf(Question.DidItWork::class.java)
        assertThat(d.notes).containsExactly(RunNote.NotSent("Tobias"))
    }

    @Test
    fun `since when somebody is away stands below the name, and it is still the same one`() {
        for (s in listOf("Active 40 min ago", "Был(а) 40 мин назад", "פעיל לפני שעה", "Aktiv vor 40 Min.")) day(Form8(), "good night") { state = s }.isQuiet()
        for (s in listOf("40 members", "Friend of Karim")) {
            val d = day(Form8(), "good night") { state = s }
            assertWithMessage(s).that(d.got).isEmpty()
        }
    }
}
