package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.brain.run.Mates8.Companion.yesterday
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What went wrong in the eighth blind exam with friends, on pages that were made up for this. */
class FriendsRound11Test {
    private val mates = listOf("Ines", "Tobias", "Ruth")

    private class Day(val world: Mates8, val phone: FakePhone, val result: RunResult) {
        val got get() = world.got.map { it.first }
        val asked get() = phone.turns.size + phone.questions.size
        val notes get() = (result as? RunResult.Done)?.notes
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

    private val forms = listOf(Form8(), Form8(isLoose = true), Form8(account = "@mia"), Form8(tab = "@mia"), Form8(foot = "Signed in as @mia"), Form8(searches = true))

    @Test
    fun `an ordinary day asks nothing`() {
        for (f in forms) day(f, "good night").isQuiet()
        day(Form8(tab = "@mia"), "[Whale]").isQuiet()
    }

    // ---- What hangs at the field ----------------------------------------------------------------------------------------

    @Test
    fun `pictures that hang at the field are asked about before anything goes out`() {
        for (sign in listOf(null, "Remove picture", "Zzz")) {
            for (form in listOf(Form8(), Form8(searches = true), Form8(address = "mates.example"))) {
                val d = day(form, "good night") {
                    hangs = "Tobias"
                    hangSign = sign
                }
                assertWithMessage("$sign").that(d.got).containsExactly("Ines")
                assertThat(d.phone.turns).hasSize(1)
                assertThat(d.phone.turns.single().node).isNotNull()
            }
        }
    }

    // ---- What is new around the chat ----------------------------------------------------------------------------------------

    @Test
    fun `whatever is new below the name is asked about once and his yes counts for it`() {
        for (line in listOf("Guest room", "@tobias.shop", "Bakery")) {
            for (what in listOf("good night", "[Whale]")) {
                val d = day(Form8(), what) { state = line }
                assertWithMessage("$line, $what").that(d.got).isEmpty()
                assertThat(d.asked).isEqualTo(1)
                val task = checkNotNull(d.phone.saved)
                val fine = task.copy(steps = task.steps.map { s -> s.copy(doubt = s.doubt?.let { Doubt(fine = it.fine + it.open) }) })
                assertWithMessage("$line, $what").that(day(Form8(), what, task = fine) { state = line }.got.firstOrNull()).isEqualTo("Ines")
            }
        }
        for (line in listOf("online", "last seen at 8:14", "3 new", "yesterday", "is typing…", "active 5 min ago")) day(Form8(), "good night") { state = line }.isQuiet()
    }

    @Test
    fun `how she is and what the app only offers is never asked about`() {
        for (line in listOf("на связи", "in linea", "Do not disturb", "ostatnio o 8:31 rano, tak")) day(Form8(), "good night") { below = line }.isQuiet()
        assertThat(day(Form8(), "good night") { below = "These go to the whole team" }.got).isEmpty()
        assertThat(day(Form8(), "good night") { below = "@tobias.shop" }.got).isEmpty()
        day(Form8(), "good night") { strip = "Translate all of these messages?" }.isQuiet()
        assertThat(day(Form8(), "good night") { strip = "The bakery reads along here" }.got).isEmpty()
    }

    @Test
    fun `in one piece with the name the small letter tells how she is from who this is`() {
        for (line in listOf("en línea", "at the seaside", "na wakacjach")) {
            day(Form8(), "good night") {
                state = line
                between = ", "
            }.isQuiet()
        }
        for (line in listOf("Bakes & Co", "@tobias.shop", "goes to everybody in the house and in the garden")) {
            val d = day(Form8(), "good night") {
                state = line
                between = " · "
            }
            assertWithMessage(line).that(d.got).isEmpty()
        }
    }

    @Test
    fun `a line with three dots in one piece with the name is waited for, and asked about only when it says what the chat does`() {
        day(Form8(), "good night") { state = "is choosing a hat…" }.isQuiet()
        assertThat(day(Form8(), "good night") { state = "Refreshing the messages…" }.got).isEmpty()
    }

    // ---- Which account ----------------------------------------------------------------------------------------------------

    @Test
    fun `another account on a tab or at the bottom is asked about before the first chat`() {
        val inTab = day(Form8(tab = "@mia"), "good night") { tab = "@mia.bakes" }
        assertThat(inTab.got).isEmpty()
        assertThat(inTab.phone.questions.single()).isInstanceOf(Question.OtherPlace::class.java)
        val named = day(Form8(tab = "Mia Holm"), "good night") { tab = "Bakes & Co" }
        assertThat(named.got).isEmpty()
        assertThat(named.asked).isEqualTo(1)
        val below = day(Form8(foot = "Signed in as @mia"), "good night") { foot = "Signed in as @mia.bakes" }
        assertThat(below.got).isEmpty()
        assertThat(below.asked).isEqualTo(1)
    }

    @Test
    fun `his yes to another account counts for that one and for no other`() {
        val form = Form8(tab = "@mia")
        val w = Mates8(mates, form).yesterday("good night").apply { tab = "@mia.bakes" }
        val phone = FakePhone(w).apply { onAsk = { _, p -> listOf(RunEvent.Answered(true, p.now)) } }
        phone.run(Mates8.show(mates, form, "good night"))
        assertThat(w.got.map { it.first }).containsExactlyElementsIn(mates).inOrder()
        assertThat(phone.questions).hasSize(1)
        val task = checkNotNull(phone.saved)
        day(form, "good night", task = task) { tab = "@mia.bakes" }.isQuiet()
        assertThat(day(form, "good night", task = task) { tab = "@mia.garden" }.got).isEmpty()
    }

    @Test
    fun `the account is looked at again when it changes in the middle`() {
        lateinit var w: Mates8
        val d = day(Form8(tab = "@mia"), "good night") {
            w = this
            says = { _, _ ->
                w.tab = "@mia.bakes"
                "Sent"
            }
        }
        assertThat(d.got).containsExactly("Ines")
        assertThat(d.phone.questions.last()).isInstanceOf(Question.OtherPlace::class.java)
    }

    @Test
    fun `where both accounts stand in one list he is asked which one`() {
        val d = day(Form8(), "good night") { mates.forEachIndexed { k, n -> sides[n] = if (k == 1) "@mia" else "@mia.bakes" } }
        assertThat(d.got).isEmpty()
    }

    // ---- Is the chat settled? ------------------------------------------------------------------------------------------------

    @Test
    fun `while the chat still looks for news nothing goes out, and what comes then counts`() {
        for (what in listOf("good night", "[Whale]")) {
            for (long in listOf(1_000L, 2_000L, 5_000L)) {
                val d = day(Form8(), what) {
                    syncs = "Tobias"
                    syncMillis = long
                    synced = what
                }
                assertWithMessage("$what after $long").that(d.got).containsExactly("Ines", "Ruth")
                assertThat(d.phone.questions.single()).isInstanceOf(Question.SentToday::class.java)
            }
        }
        // Something else came, so that is no reason.
        day(Form8(), "good night") {
            syncs = "Tobias"
            synced = "are you there"
        }.isQuiet()
    }

    @Test
    fun `a chat that never stops looking for news is asked about`() {
        val d = day(Form8(), "good night") {
            syncs = "Tobias"
            syncMillis = 100_000
        }
        assertThat(d.got).containsExactly("Ines")
        assertThat(d.phone.questions).isNotEmpty()
    }

    // ---- Does it still stand there? --------------------------------------------------------------------------------------------

    @Test
    fun `a message that the app takes away again is never done`() {
        for (who in mates) {
            for (line in listOf(null, "This one broke the rules of the house")) {
                for (after in listOf(400L, 1_100L)) {
                    val d = day(Form8(), "good night") {
                        takesBack = who
                        takesAfter = after
                        takesLine = line
                        says = { _, _ -> null }
                    }
                    assertWithMessage("$who after $after").that(d.notes?.contains(RunNote.NotSent(who)) == true || d.asked > 0).isTrue()
                    assertThat(d.got.count { it == who }).isEqualTo(1)
                }
            }
        }
    }

    @Test
    fun `the same words every day still stand there when nothing tells one from the other`() {
        val chat = { n: Int ->
            Look(
                screen {
                    text("Ines", box = Box(160, 90, 800, 170))
                    list("talk", box = Box(0, 230, 1080, 2000)) { repeat(n) { text("good night", box = Box(480, 240 + it * 80, 1040, 300 + it * 80)) } }
                    field("Say something", "field", "", box = Box(40, 2160, 780, 2280))
                },
            )
        }
        for (days in 1..4) {
            val stand = checkNotNull(SentText.Stand.of(chat(days), chat(days + 1), "good night", isWhole = false))
            assertWithMessage("$days").that(stand.isThere(chat(days + 1))).isTrue()
            assertWithMessage("$days").that(stand.isThere(chat(days))).isFalse()
        }
    }
}
