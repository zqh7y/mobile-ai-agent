package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Addressed
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.Mates8.Companion.yesterday
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What went wrong in the seventh blind exam with friends, on pages that were made up for this. */
class FriendsRound10Test {
    private val mates = listOf("Ines", "Tobias", "Ruth")

    private class Day(val world: Mates8, val phone: FakePhone, val result: RunResult) {
        val got get() = world.got.map { it.first }
        val asked get() = phone.turns.size + phone.questions.size
    }

    /** The next day. He says no to whatever he is asked, and does nothing where it is his turn. */
    private fun day(form: Form8, vararg what: String, task: Task = Mates8.show(mates, form, *what), change: Mates8.() -> Unit = {}): Day {
        val w = Mates8(mates, form).yesterday(*what).apply(change)
        val phone = FakePhone(w).apply { onAsk = { _, p -> listOf(RunEvent.Answered(false, p.now)) } }
        return Day(w, phone, phone.run(task))
    }

    private fun Day.isQuiet() = also {
        assertThat(phone.questions).isEmpty()
        assertThat(phone.turns).isEmpty()
        assertThat(got).containsExactlyElementsIn(mates).inOrder()
        assertThat((result as RunResult.Done).notes).isEmpty()
    }

    // ---- What the app itself says in the chat ---------------------------------------------------------------------------

    private val owner = "Someone new has been given this number"

    @Test
    fun `an ordinary day asks nothing`() {
        for (f in listOf(Form8(), Form8(isLoose = true), Form8(account = "@mia"), Form8(searches = true))) {
            day(f, "good night").isQuiet()
        }
        day(Form8(), "[Whale]").isQuiet()
    }

    @Test
    fun `a new line of the app in the chat or below the name is asked about before anything goes out`() {
        for (form in listOf(Form8(), Form8(searches = true), Form8(hasMic = true))) {
            for (what in listOf("good night", "[Whale]")) {
                val last = day(form, what) { lastLines["Tobias"] = owner }
                assertWithMessage("last line, $what").that(last.got).containsExactly("Ines")
                assertThat(last.asked).isEqualTo(1)
                val strip = day(form, what) { strips["Tobias"] = owner }
                assertWithMessage("strip, $what").that(strip.got).containsExactly("Ines")
                assertThat(strip.asked).isEqualTo(1)
            }
        }
    }

    @Test
    fun `his yes counts for this line and this friend`() {
        val seen = day(Form8(), "good night") { strips["Tobias"] = owner }
        val task = checkNotNull(seen.phone.saved)
        val fine = task.copy(steps = task.steps.map { s -> s.copy(doubt = s.doubt?.let { Doubt(fine = it.fine + it.open) }) })
        day(Form8(), "good night", task = fine) { strips["Tobias"] = owner }.isQuiet()
        assertThat(day(Form8(), "good night", task = fine) { strips["Tobias"] = "This account was closed by its owner" }.asked).isEqualTo(1)
        assertThat(day(Form8(), "good night", task = fine) { strips["Ruth"] = owner }.got).containsExactly("Ines", "Tobias")
    }

    @Test
    fun `days, states, counts and calls are no such lines`() {
        for (line in listOf("Yesterday", "12 March", "2 new messages", "Missed voice call", "typing…", "Tobias is typing")) day(Form8(), "good night") { lastLines["Tobias"] = line }.isQuiet()
    }

    @Test
    fun `where only his own messages have an hour, hers are still messages`() {
        for (what in listOf("good night", "[Whale]")) {
            day(Form8(hidesHerHours = true), what) {
                for (l in lines.values) l += listOf("are you up yet", "call me when you can").map { Mates8.Line(it, isMine = false, at = "6:20", isToday = true) }
            }.isQuiet()
            assertThat(day(Form8(hidesHerHours = true), what) { lastLines["Tobias"] = owner }.got).containsExactly("Ines")
        }
    }

    @Test
    fun `a day that is called like a friend and a message with its hour are about nobody`() {
        val hash = WordHash("mates")
        val known = ScreenPrint(texts = setOf("יום שני", "Mona 9:41 pm", "To: Mona").mapNotNull(hash::line).toSet())
        fun isForAnother(line: String, vararg all: String) =
            Addressed.isForAnother(Look(screen("com.mates") { text(line) }), listOf(all[0]), all.toList(), known, hash)
        assertThat(isForAnother("יום רביעי", "גילה", "שני")).isFalse()
        assertThat(isForAnother("fine 7:13 am", "Lars", "Mona")).isFalse()
        assertThat(isForAnother("To: Pavel", "Lars", "Mona")).isTrue()
        assertThat(SentText.isReadAloud("lars, 7:13 am, are you there?")).isTrue()
        assertThat(SentText.isReadAloud("this costs 7.13 a month")).isFalse()
    }

    // ---- Which account ----------------------------------------------------------------------------------------------

    @Test
    fun `another account below the title is noticed before the first chat is opened, whatever the tab counts`() {
        for (n in listOf(0, 3, 5)) {
            val d = day(Form8(account = "@mia"), "good night") {
                account = "@mia.bakes"
                news = n
            }
            assertWithMessage("$n new").that(d.got).isEmpty()
            assertThat(d.phone.questions.first()).isInstanceOf(Question.OtherPlace::class.java)
        }
        day(Form8(account = "@mia"), "good night") { news = 0 }.isQuiet()
    }

    // ---- Stickers without a name --------------------------------------------------------------------------------------

    @Test
    fun `stickers that are all called the same are asked about when they lie elsewhere`() {
        val d = day(Form8(hasSameStickers = true), "[Kite]") { trayStart = 260 }
        assertThat(d.got).isEmpty()
        assertThat(d.phone.questions.first()).isInstanceOf(Question.Which::class.java)
    }

    // ---- Round pictures above the list ----------------------------------------------------------------------------------

    @Test
    fun `a friend who stands in the list and as a picture above it is pressed where he was`() {
        day(Form8(hasHeads = true), "good night") {
            order = listOf("Ruth", "Ines", "Tobias")
            heads = listOf("Tobias", "Ruth", "Ines")
        }.isQuiet()
        // Nothing that he wrote stands in this chat, so it may be somebody else with this name.
        val d = day(Form8(hasHeads = true), "good night") {
            order = listOf("Ruth", "Ines", "Tobias")
            heads = listOf("Tobias", "Ruth", "Ines")
            lines.getValue("Ines").removeIf { it.isMine }
        }
        assertThat(d.asked).isGreaterThan(0)
        assertThat(d.got).doesNotContain("Ines")
    }

    // ---- Messages that come later ---------------------------------------------------------------------------------------

    @Test
    fun `a chat is waited for until its messages are there`() {
        day(Form8(), "good night") { loads = 4_000 }.isQuiet()
        val d = day(Form8(), "good night") {
            loads = 4_000
            lines.getValue("Tobias") += Mates8.Line("good night", isMine = true, at = "8:10", isToday = true, state = "Sent")
        }
        assertThat(d.phone.questions.single()).isInstanceOf(Question.SentToday::class.java)
        assertThat(d.got).containsExactly("Ines", "Ruth").inOrder()
        val never = day(Form8(), "good night") { loads = Long.MAX_VALUE }
        assertThat(never.got).isEmpty()
        assertThat(never.asked).isGreaterThan(0)
    }
}
