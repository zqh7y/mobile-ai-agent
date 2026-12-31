package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** What went wrong in the third blind exam with friends, on pages that were made up for this. */
class FriendsRound9Test {
    private class Day(val phone: FakePhone, val result: RunResult) {
        val asked get() = phone.questions.size + phone.turns.size
        val notes get() = (result as? RunResult.Done)?.notes.orEmpty()
    }

    /** He says no to whatever he is asked, and stops when it is his turn. */
    private fun day(world: Pages9, task: Task): Day {
        val phone = FakePhone(world).apply {
            onAsk = { _, p -> listOf(RunEvent.Answered(false, p.now)) }
            onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        }
        return Day(phone, phone.run(task))
    }

    // ---- Several are ticked, and one press sends it to all of them -------------------------------------------------

    private val all = listOf("Vera", "Quinn", "Odile", "Marek", "Tessa", "Jonas", "Yuki", "Farid", "Greta", "Samir", "Bruno", "Celia", "Dario", "Ewa")

    /** Rows or boxes, and what tells who is ticked when nobody sees his row. */
    private val forms: List<() -> Picture9> = listOf(true, false).flatMap { isList ->
        listOf(
            { Picture9(all, isList, beside = { it.joinToString(", ") }) },
            { Picture9(all, isList, button = { "Zubri ($it)" }) },
            { Picture9(all, isList, beside = { "${it.size} chosen" }) },
        )
    }

    @Test
    fun `on an ordinary day nobody is asked`() {
        for ((k, new) in forms.withIndex()) {
            val w = new()
            val d = day(w, new().shows("Quinn", "Marek"))
            assertWithMessage("$k").that(d.asked).isEqualTo(0)
            assertThat(w.got).containsExactly("Quinn", "Marek").inOrder()
            assertThat(d.notes).isEmpty()
        }
    }

    @Test
    fun `somebody who is ticked from the last time stops the button, also far down in the list`() {
        for ((k, new) in forms.withIndex()) {
            for (left in listOf("Vera", "Ewa")) {
                val w = new().apply { ticked += left }
                val d = day(w, new().shows("Quinn", "Marek"))
                assertWithMessage("$k $left").that(w.got).isEmpty()
                assertThat(d.phone.turns).hasSize(1)
            }
        }
    }

    @Test
    fun `in a list that says it is one, whoever is far down is met on the way`() {
        val w = Picture9(all).apply { ticked += "Ewa" }
        assertThat(day(w, Picture9(all).shows("Quinn", "Marek")).phone.turns).hasSize(1)
        assertThat(w.got).isEmpty()
    }

    // ---- A shop, a fan page or a group is called like a friend ----------------------------------------------------

    private val circle = listOf("Vera", "Quinn", "Odile", "Marek", "Tessa")

    @Test
    fun `nothing goes to somebody else with the name of a friend, whatever says so`() {
        for (isLoose in listOf(false, true)) {
            val task = Cards9(circle, isLoose).shows("Good morning", "Quinn")
            val same = Cards9(circle, isLoose)
            assertThat(day(same, task).asked).isEqualTo(0)
            assertThat(same.got).containsExactly("Quinn: Good morning")

            for (how in listOf<Cards9.() -> Unit>({ words["Quinn"] = "Shop" }, { lines["Quinn"] = "2,318 followers" })) {
                val w = Cards9(circle, isLoose).apply(how)
                val d = day(w, task)
                assertWithMessage("$isLoose ${w.words}").that(w.got).isEmpty()
                assertWithMessage("$isLoose ${d.result}").that(d.asked == 1 || (d.result as? RunResult.Failed)?.reason == FailReason.WRONG_CHAT).isTrue()
            }
        }
    }

    @Test
    fun `an hour, a state or a word that was there before asks nothing`() {
        val task = Cards9(circle).apply { words["Quinn"] = "Family" }.shows("Good morning", "Quinn")
        for (word in listOf("Family", "9:41", "Yesterday", "Ontem", "🌴 Away", "online")) {
            val w = Cards9(circle).apply { words["Quinn"] = word }
            assertWithMessage(word).that(day(w, task).asked).isEqualTo(0)
            assertThat(w.got).hasSize(1)
        }
    }

    @Test
    fun `a word that stood there in the show, or a line that everybody has, asks nothing`() {
        val task = Cards9(circle).apply { words["Quinn"] = "Gardener" }.shows("Good morning", "Quinn")
        assertThat(day(Cards9(circle).apply { words["Quinn"] = "Gardener" }, task).asked).isEqualTo(0)
        assertThat(day(Cards9(circle).apply { words["Quinn"] = "Florist" }, task).asked).isEqualTo(1)
        // The last message stands beside each name.
        val plain = Cards9(circle).shows("Good morning", "Quinn")
        assertThat(day(Cards9(circle).apply { for (n in circle) words[n] = "see you" }, plain).asked).isEqualTo(0)
    }

    @Test
    fun `an app that was left while something was looked up in it goes back to its first page`() {
        val w = Cards9(circle).apply { wasOn = "look" }
        assertThat(day(w, Cards9(circle).shows("Good morning", "Quinn")).asked).isEqualTo(0)
        assertThat(w.got).containsExactly("Quinn: Good morning")
    }

    // ---- His other account ------------------------------------------------------------------------------------------

    @Test
    fun `another account beside the title is asked about, also where nothing says what a row is`() {
        for (isLoose in listOf(false, true)) {
            val task = Cards9(circle, isLoose).apply { account = "Home side" }.shows("Good morning", "Quinn", "Marek")
            val w = Cards9(circle, isLoose).apply { account = "Office side" }
            for (n in circle) w.lines[n] = "see you"
            val d = day(w, task)
            assertWithMessage("$isLoose ${d.result} ${w.got} ${task.flat.map { it.step.kind to it.step.mark?.name }}").that(d.asked).isEqualTo(1)
            assertThat(w.got).isEmpty()
            val same = Cards9(circle, isLoose).apply { account = "Home side" }
            for (n in circle) same.lines[n] = "see you"
            assertThat(day(same, task).asked).isEqualTo(0)
        }
    }

    // ---- Afterwards a line says who didn't get it -------------------------------------------------------------------

    @Test
    fun `whoever is left out by a press for several is named`() {
        for ((k, new) in forms.withIndex()) {
            val w = new().apply { tells = { "Sent to 1. Not sent to Marek" } }
            val d = day(w, new().shows("Quinn", "Marek"))
            assertWithMessage("$k").that(d.notes).containsExactly(RunNote.NotSent("Marek"))
            assertThat(d.asked).isEqualTo(0)
        }
    }

    @Test
    fun `when a line without a name says that it failed, all of them are named`() {
        for ((k, new) in forms.withIndex()) {
            val w = new().apply { tells = { "Couldn't send it" } }
            val d = day(w, new().shows("Quinn", "Marek"))
            assertWithMessage("$k").that(d.notes).containsExactly(RunNote.NotSent("Quinn"), RunNote.NotSent("Marek"))
        }
    }

    @Test
    fun `another line than in the show, in words nobody knows, is a question`() {
        for ((k, new) in forms.withIndex()) {
            val w = new().apply { tells = { "Blorp nixt" } }
            assertWithMessage("$k").that(day(w, new().shows("Quinn", "Marek")).phone.questions).hasSize(1)
        }
    }

    @Test
    fun `the line about the first friend was still there when he went on to the second, and is known for both`() {
        val task = Cards9(circle).apply { tells = { "Zubrit" } }.shows("Good morning", "Quinn", "Marek")
        assertThat(task.flat.filter { it.step.once }.map { it.step.mark?.came.orEmpty().size }).containsExactly(1, 1)
        assertThat(day(Cards9(circle).apply { tells = { "Zubrit" } }, task).asked).isEqualTo(0)
        // Today it comes for neither of them.
        assertThat(day(Cards9(circle), task).asked).isEqualTo(2)
    }

    // ---- One button for each name -----------------------------------------------------------------------------------

    @Test
    fun `a button that is called what it was called before the press is a question with the name`() {
        val task = Zings9(circle).shows("Quinn", "Marek")
        assertThat(day(Zings9(circle), task).asked).isEqualTo(0)
        val phone = FakePhone(Zings9(circle).apply { deaf = setOf("Marek") })
        phone.onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
        phone.onAsk = { _, p -> listOf(RunEvent.Stop(p.now)) }
        phone.run(task)
        val q = phone.questions.single() as Question.DidItWork
        assertThat(q.step.person ?: q.step.mark?.row?.name).isEqualTo("Marek")
    }

    @Test
    fun `without a connection nobody is said to have it`() {
        val task = Zings9(circle).shows("Quinn", "Marek")
        val d = day(Zings9(circle).apply { title = "No internet connection" }, task)
        assertThat(d.notes.map { (it as? RunNote.NotSent)?.name ?: (it as RunNote.Waiting).name }).containsExactly("Quinn", "Marek")
    }

    @Test
    fun `a sign without words says that it failed, and what a friend writes doesn't`() {
        val task = Zings9(circle).shows("Quinn", "Marek")
        assertThat(day(Zings9(circle).apply { signs["Marek"] = "Unable to send this" }, task).notes).containsExactly(RunNote.NotSent("Marek"))
        assertThat(day(Zings9(circle).apply { lines["Marek"] = "I failed my exam" }, task).notes).isEmpty()
    }

    @Test
    fun `whoever opens a locked app when he is asked for the first friend hasn't pressed for him`() {
        val task = Zings9(circle).shows("Quinn", "Marek")
        val w = Zings9(circle).apply { isLocked = true }
        val phone = FakePhone(w).apply {
            onTurn = { _, p -> listOf(RunEvent.Stop(p.now)) }
            onAsk = { _, p ->
                val s = w.screen(p.now)
                if (w.isLocked) {
                    val n = s.nodes.indexOfFirst { it.text == "Open it" }
                    w.act(Action.Press(n, hold = false, byFinger = true), s, n, p.now)
                    listOf(RunEvent.UserPressed(Look(s), n, p.now))
                } else {
                    listOf(RunEvent.Stop(p.now))
                }
            }
        }
        phone.run(task)
        assertThat(w.got).containsExactly("Quinn", "Marek").inOrder()
    }
}
