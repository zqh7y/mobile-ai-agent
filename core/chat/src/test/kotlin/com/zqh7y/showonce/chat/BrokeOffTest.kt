package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TokenState
import org.junit.Test
import kotlin.random.Random

/** The battery is empty or Android ends the app in the middle of a run. Nobody gets anything twice because of that. */
class BrokeOffTest {
    /** They got it yesterday, and today is another day. */
    private fun messages(vararg people: String = arrayOf("Anna", "Ben", "Cleo")) =
        Phone(Lab(listOf("Dan", "Anna", "Ben", "Cleo"))).ready().withMessages("Streaks", *people).types("streaks every day at 8").pressesTask("Streaks").runs().also {
            it.lab.got.clear()
            it.tokens = TokenState()
        }.quiet()

    /** The moment of the run that is about to begin at which this is so for the first time. */
    private fun Phone.whenever(isSo: Lab.() -> Boolean): Int {
        val request = todo.filterIsInstance<Effect.Run>().single().request
        return (0..1_000).first { n -> lab.copy().also { it.run(request, n) }.isSo() }
    }

    private fun Phone.whenGot(n: Int) = lab.got.size.let { before -> whenever { got.size == before + n } }

    /** The note is written, and a moment later it would have gone out. */
    private fun Phone.whenNoted(n: Int) = whenever { far?.sent?.size == n }

    private fun got(vararg names: String) = names.map { it to "hi" }

    // ---- What is said and done --------------------------------------------------------------------------------------

    @Test
    fun `the phone dies right after a message, and the rest of them get theirs`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        p.dies(p.whenGot(2))
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna)", "MAYBE_SENT(Ben) [*GO_ON]").inOrder()
        // It doesn't jump up in front of whatever the user is doing.
        assertThat(p.page).isNull()
        val r = p.runs.first()
        assertThat(r.how to r.why).isEqualTo(RunEnd.STOPPED to "SERVICE_GONE")
        assertThat(r.steps).isGreaterThan(4)
        assertThat(p.tokens.used).isEqualTo(r.steps)

        p.quiet().presses(Text.GO_ON).runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Ben", "Cleo"))
        assertThat(p.heard.first()).startsWith("FINISHED")
        // Everybody got it today, so the clock has nothing to do any more.
        p.at("2026-12-26T08:00:03").looksAtTheClock()
        assertThat(p.todo).isEmpty()
    }

    @Test
    fun `it was just being sent, and then rather nobody than somebody twice`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        p.dies(p.whenNoted(2))
        assertThat(p.lab.got).isEqualTo(got("Anna"))
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna)", "MAYBE_SENT(Ben) [*GO_ON]").inOrder()
        // The next one ends early, too. Of Ben it still isn't said that he has got it.
        p.quiet().presses(Text.GO_ON).runs { it.onlyLeaves }
        assertThat(p.heard.filter { "SENT" in it }).containsExactly("SENT_ALREADY(Anna+Cleo)", "MAYBE_SENT(Ben) [STEP_WAS_WRONG]").inOrder()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Cleo"))
    }

    @Test
    fun `whoever presses the task first after a crash hears once about the last one, not twice`() {
        val p = messages("Anna").also { it.knowsConnected = true }.at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        p.breaksOff(p.whenNoted(1)).later(seconds = 5).connects().pressesTask("Streaks")
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "MAYBE_SENT(Anna) [*FROM_START]", "NOTHING_LEFT(Streaks) [*FROM_START] [CANCEL]").inOrder()
        assertThat(p.todo).isEmpty()
    }

    @Test
    fun `the rest came to its end, and still nobody gets it again only because of Ben`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        p.dies(p.whenNoted(2)).presses(Text.GO_ON).runs().quiet().pressesTask("Streaks")
        assertThat(p.heard).containsExactly("MAYBE_SENT(Ben)", "NOTHING_LEFT(Streaks) [*FROM_START] [CANCEL]").inOrder()
        assertThat(p.todo).isEmpty()
        // Once more for everybody, and that is sure.
        p.presses(Text.FROM_START).quiet().runs { it.onlyLeaves && p.lab.got.last().first == "Cleo" }
        assertThat(p.heard.none { "MAYBE" in it }).isTrue()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Cleo", "Anna", "Ben", "Cleo"))
    }

    @Test
    fun `in a new round only the last one of this round is unsure`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        p.dies(p.whenNoted(2)).pressesTask("Streaks").presses(Text.FROM_START).quiet()
        p.dies(p.whenGot(1))
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "MAYBE_SENT(Anna) [*GO_ON]").inOrder()
        p.presses(Text.GO_ON).runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Anna", "Ben", "Cleo"))
    }

    @Test
    fun `nothing went out, so it can simply be done again`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        p.dies(p.whenNoted(1) - 1)
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks) [*TRY_AGAIN]")
        assertThat(p.runs.map { it.how }).containsExactly(RunEnd.DONE)
        assertThat(p.tokens.used).isEqualTo(0)
        // It happens again, and it is said again.
        p.quiet().presses(Text.TRY_AGAIN).dies(3)
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks) [*TRY_AGAIN]")
        p.quiet().types("again").runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Ben", "Cleo"))
    }

    @Test
    fun `the same for a task that sends nothing`() {
        val p = Phone().ready().withTask("Morning").pressesTask("Morning").quiet().dies(5)
        assertThat(p.heard).containsExactly("CUT_SHORT(Morning) [*TRY_AGAIN]")
        p.quiet().pressesTask("Morning").runs()
        assertThat(p.lab.online).isTrue()
    }

    @Test
    fun `force-stopped, the app says it when it is opened, not only when it is on again`() {
        val p = Phone().ready().withTask("Morning").pressesTask("Morning").quiet().breaksOff(5)
        p.on = false
        p.opens()
        assertThat(p.heard).contains("CUT_SHORT(Morning) [*TRY_AGAIN]")
        p.quiet().opens()
        assertThat(p.heard.none { "CUT_SHORT" in it }).isTrue()
    }

    @Test
    fun `the same for a show`() {
        val p = Phone().ready().quiet().tell(Event.Did(Act.Show)).breaksOff()
        p.on = false
        p.opens()
        assertThat(p.heard.any { "SHOW_BROKE" in it }).isTrue()
    }

    @Test
    fun `nothing new went out after an earlier stop, so it goes on from there`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").runs { it.once && it.person == "Ben" }
        p.presses(Text.GO_ON).quiet().dies(3)
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks) [*GO_ON]")
        p.presses(Text.GO_ON).runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Ben", "Cleo"))
    }

    @Test
    fun `one message for one friend goes out again only when the user says so`() {
        val p = messages("Anna").at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        p.dies(p.whenNoted(1))
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "MAYBE_SENT(Anna) [*FROM_START]").inOrder()
        // The clock doesn't take the risk.
        p.at("2026-12-26T08:00:03").quiet().looksAtTheClock()
        assertThat(p.todo).isEmpty()
        assertThat(p.heard).isEmpty()
        // The user may have forgotten about it.
        p.pressesTask("Streaks")
        assertThat(p.heard).containsExactly("MAYBE_SENT(Anna)", "NOTHING_LEFT(Streaks) [*FROM_START] [CANCEL]").inOrder()
        assertThat(p.todo).isEmpty()
        p.presses(Text.FROM_START).runs()
        assertThat(p.lab.got).isEqualTo(got("Anna"))
        // The next day is a new day.
        p.at("2026-12-27T08:00:03").quiet().looksAtTheClock().answers(run = true).runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Anna"))
    }

    @Test
    fun `a typed yes or no answers the question whether everybody shall get it once more`() {
        fun asked() = messages("Anna").at("2026-12-26T07:50:00").pressesTask("Streaks").quiet().also { it.dies(it.whenGot(1)) }.pressesTask("Streaks").quiet()
        var p = asked().types("no")
        assertThat(p.heard).containsExactly("> no", "OK").inOrder()
        assertThat(p.todo).isEmpty()
        p = asked().types("what")
        assertThat(p.heard).containsExactly("> what", "UNKNOWN", "NOTHING_LEFT(Streaks) [*FROM_START] [CANCEL]").inOrder()
        assertThat(p.todo).isEmpty()
        p.types("yes").runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Anna"))
    }

    @Test
    fun `everybody had got it, only the end is missing`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").quiet().dies()
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna+Ben)", "MAYBE_SENT(Cleo)").inOrder()
        p.at("2026-12-26T08:00:03").quiet().looksAtTheClock()
        assertThat(p.todo).isEmpty()
        // Right above it still stands that Cleo may not have got it.
        p.pressesTask("Streaks")
        assertThat(p.heard).containsExactly("NOTHING_LEFT(Streaks) [*FROM_START] [CANCEL]")
        p.presses(Text.CANCEL).quiet().types("again")
        assertThat(p.heard).containsExactly("> again", "MAYBE_SENT(Cleo)", "NOTHING_LEFT(Streaks) [*FROM_START] [CANCEL]").inOrder()
        assertThat(p.todo).isEmpty()
        assertThat(p.lab.got).hasSize(3)
    }

    @Test
    fun `whoever got only the first of two messages gets the second one`() {
        val p = Phone(Lab(listOf("Dan", "Anna"))).ready().types("new").shows {
            open("Chat")
            tap("Anna")
            send("hi")
            send("how are you")
        }
        while (p.find(Text.OK) == null) p.presses(if (p.find(Text.SAME_TEXT) == null) Text.ALWAYS else Text.SAME_TEXT)
        p.presses(Text.RENAME).types("Anna").presses(Text.LATER).later(days = 1).lab.got.clear()
        p.pressesTask("Anna").quiet()
        p.dies(p.whenGot(1))
        assertThat(p.heard).containsExactly("CUT_SHORT(Anna)", "MAYBE_SENT(Anna) [*GO_ON]").inOrder()
        p.presses(Text.GO_ON).runs()
        assertThat(p.lab.got).containsExactly("Anna" to "hi", "Anna" to "how are you").inOrder()
    }

    @Test
    fun `whoever is first in the list has no name`() {
        val p = Phone(Lab(listOf("Dan", "Anna"))).ready().types("new").shows {
            open("Chat")
            tap("Dan")
            send("hi")
        }
        while (p.find(Text.OK) == null) p.presses(if (p.find(Text.THE_FIRST) == null) Text.SAME_TEXT else Text.THE_FIRST)
        p.presses(Text.RENAME).types("First").presses(Text.LATER).later(days = 1).pressesTask("First").quiet()
        p.dies(p.whenNoted(1))
        assertThat(p.heard).containsExactly("CUT_SHORT(First)", "MAYBE_SENT_NAMELESS [*FROM_START]").inOrder()
    }

    @Test
    fun `a first try stays free, and a deleted task isn't talked about`() {
        val p = messages().at("2026-12-26T07:50:00")
        p.tasks = p.tasks.map { it.copy(hasRun = false) }
        p.pressesTask("Streaks")
        p.dies(p.whenGot(2))
        assertThat(p.tokens.used).isEqualTo(0)
        assertThat(p.runs.first().tokens).isEqualTo(0)
        assertThat(p.runs.first().steps).isGreaterThan(0)

        p.presses(Text.GO_ON).breaksOff(p.whenGot(1))
        p.tasks = emptyList()
        p.plans = emptyList()
        p.quiet().comesBack()
        assertThat(p.heard).isEmpty()
        assertThat(p.did).isEmpty()
    }

    @Test
    fun `texts that were typed for this run are asked again only when nobody remembers them`() {
        val p = messages().at("2026-12-26T07:50:00")
        p.tasks = p.tasks.map { t -> t.copy(steps = t.steps.map { if (it.kind == StepKind.TYPE) it.copy(values = it.values.copy(askText = true)) else it }) }
        p.pressesTask("Streaks").types("salut")
        p.dies(p.whenGot(1)).presses(Text.GO_ON)
        p.breaksOff(p.whenGot(1)).forgets().comesBack().quiet().presses(Text.GO_ON)
        assertThat(p.heard).containsExactly("ASK_TEXT(Message) [CANCEL]")
        p.types("ciao").runs()
        assertThat(p.lab.got).containsExactly("Anna" to "salut", "Ben" to "salut", "Cleo" to "ciao").inOrder()
    }

    // ---- Who speaks first after the start ---------------------------------------------------------------------------

    @Test
    fun `the phone was started again, and the clock is faster than the service`() {
        val p = messages().at("2026-12-26T07:58:00").pressesTask("Streaks").quiet()
        p.breaksOff(p.whenGot(2)).at("2026-12-26T08:00:03").starts().looksAtTheClock()
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna)", "MAYBE_SENT(Ben) [*GO_ON]").inOrder()
        assertThat(p.todo).containsExactly(Effect.CountDown(p.task("Streaks").id))
        p.quiet().tell(Event.SwitchedOn)
        assertThat(p.heard).isEmpty()
        p.answers(run = true).runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Ben", "Cleo"))
    }

    @Test
    fun `only the app was started again, and the clock is faster than the service`() {
        for (knows in listOf(false, true)) {
            val p = messages().also { it.knowsConnected = knows }.at("2026-12-26T07:59:50").pressesTask("Streaks").quiet()
            p.breaksOff(p.whenGot(2)).at("2026-12-26T08:00:03").connects().looksAtTheClock()
            // Without knowing since when the service is there, the run could still be going on.
            assertThat(p.todo).hasSize(if (knows) 1 else 0)
            p.tell(Event.SwitchedOn).later(seconds = 40).looksAtTheClock()
            assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna)", "MAYBE_SENT(Ben) [*GO_ON]").inOrder()
            p.also { while (it.todo.size > 1) it.todo.removeFirst() }.answers(run = true).runs()
            assertThat(p.lab.got).isEqualTo(got("Anna", "Ben", "Cleo"))
        }
    }

    @Test
    fun `whoever is faster than the service isn't cut off by it`() {
        val p = messages().also { it.knowsConnected = true }.at("2026-12-26T07:00:00").restarts().quiet()
        // Android has just started the app because somebody opened it, and he knows what he wants.
        p.later(minutes = 5).connects().opens().pressesTask("Streaks").quiet().tell(Event.SwitchedOn)
        assertThat(p.heard).isEmpty()
        p.runs()
        assertThat(p.heard.first()).startsWith("FINISHED")

        p.later(minutes = 5).connects().opens().tell(Event.Did(Act.Show)).quiet().tell(Event.SwitchedOn)
        assertThat(p.heard).isEmpty()
        p.shows {
            open("Taxi")
            tap("Go o")
        }
        assertThat(p.heard.first()).startsWith("GOT_IT")
    }

    @Test
    fun `as long as a run goes on its note is no news`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        val note = p.lab.copy().also { it.run((p.todo.single() as Effect.Run).request, p.whenGot(2)) }.far
        p.far = note
        p.opens().later(minutes = 2).tell(Event.PlanEnded).pressesTask("Streaks")
        assertThat(p.heard).containsExactly("BUSY [*TRY_AGAIN]")
        p.quiet().runs()
        assertThat(p.heard.first()).startsWith("FINISHED")
        // Afterwards it isn't either, even if there was no room to throw it away.
        p.far = p.lab.far
        p.quiet().opens().looksAtTheClock().tell(Event.SwitchedOn)
        assertThat(p.heard).isEmpty()
    }

    // ---- What the chat remembers ------------------------------------------------------------------------------------

    @Test
    fun `the memory is gone, and the note still says who got it`() {
        for (first in listOf(Event.Opened, Event.SwitchedOn, Event.PlanEnded)) {
            val p = messages().at("2026-12-26T07:58:00").pressesTask("Streaks").quiet()
            p.breaksOff(p.whenGot(2)).forgets().later(minutes = 1).connects().tell(first)
            assertWithMessage("$first").that(p.heard.take(3)).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna)", "MAYBE_SENT(Ben) [*GO_ON]").inOrder()
            p.at("2026-12-26T08:00:03").looksAtTheClock().answers(run = true).runs()
            assertThat(p.lab.got).isEqualTo(got("Anna", "Ben", "Cleo"))
        }
    }

    @Test
    fun `the memory is older, and the note knows more`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").runs { it.once && it.person == "Ben" }
        // The answer to "Go on" couldn't be saved any more, so the chat believes that only Anna got it.
        p.presses(Text.GO_ON).quiet()
        p.breaksOff(p.whenGot(1)).goesBack()
        assertThat(p.chat.memory.errand).isNull()
        p.comesBack()
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna)", "MAYBE_SENT(Ben) [*GO_ON]").inOrder()
        p.pressesTask("Streaks").presses(Text.GO_ON).runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Ben", "Cleo"))
    }

    @Test
    fun `no room to throw the note away, so it isn't told twice, but the next one counts`() {
        val p = messages().also { it.keepsNotes = true }.at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        val moment = p.whenNoted(1)
        p.dies(moment)
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "MAYBE_SENT(Anna) [*GO_ON]").inOrder()
        p.quiet().opens().tell(Event.SwitchedOn).looksAtTheClock()
        assertThat(p.heard).isEmpty()
        // It happens at the very same moment once more, so the note says the same as before.
        p.pressesTask("Streaks").presses(Text.FROM_START).quiet().dies(moment)
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "MAYBE_SENT(Anna) [*GO_ON]").inOrder()
    }

    // ---- What day it is ---------------------------------------------------------------------------------------------

    @Test
    fun `on the next day everybody gets the new one`() {
        // The battery was empty, or the phone let go of the app and only gave it back in the morning.
        for (first in listOf(Phone::starts, Phone::connects)) {
            val p = messages().at("2026-12-26T08:00:03").looksAtTheClock().answers(run = true).quiet()
            p.breaksOff(p.whenGot(2)).at("2026-12-27T07:00:00").also { first(it) }.comesBack()
            // There is nothing to go on with. It was yesterday.
            assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna)", "MAYBE_SENT(Ben)").inOrder()
            p.at("2026-12-27T08:00:03").looksAtTheClock().answers(run = true).runs()
            assertThat(p.lab.got).isEqualTo(got("Anna", "Ben") + got("Anna", "Ben", "Cleo"))
        }
    }

    @Test
    fun `after an empty battery the phone doesn't know yet which day it is`() {
        val p = messages().at("2026-12-26T07:50:00").pressesTask("Streaks").quiet()
        p.breaksOff(p.whenGot(2)).at("2023-01-01T00:00:20").restarts()
        assertThat(p.heard).containsExactly("CUT_SHORT(Streaks)", "SENT_ALREADY(Anna)", "MAYBE_SENT(Ben) [*GO_ON]").inOrder()
        p.quiet().pressesTask("Streaks")
        assertThat(p.heard).containsExactly("UNFINISHED(Streaks) [*GO_ON] [*FROM_START]")
        // A moment later it has found the net.
        p.at("2026-12-26T08:00:03").looksAtTheClock().answers(run = true).runs()
        assertThat(p.lab.got).isEqualTo(got("Anna", "Ben", "Cleo"))
    }

    // ---- Any moment, any order --------------------------------------------------------------------------------------

    @Test
    fun `the phone dies at any moment, and whoever speaks first after that, nobody gets anything twice`() {
        for (seed in 1..400) {
            val s = Fate(seed)
            try {
                s.tell()
            } catch (e: Throwable) {
                throw AssertionError("seed $seed: ${e.message}\n${s.p.log.takeLast(60).joinToString("\n")}", e)
            }
        }
    }

    /** One morning on which the phone dies again and again. The user says anything but "From the start". */
    private class Fate(seed: Int) {
        private val r = Random(seed)
        private val list = listOf("Anna", "Ben", "Cleo", "Dan", "Eve", "Finn").shuffled(r)
        private val people = list.shuffled(r).take(r.nextInt(1, 5))
        private val texts = listOf("hi", "how are you").take(r.nextInt(1, 3))
        val p = Phone(Lab(list))

        fun tell() {
            p.knowsConnected = r.nextBoolean()
            p.ready().tell(Event.Did(Act.Show)).shows {
                open("Chat")
                for (n in people) {
                    tap(n)
                    texts.forEach(::send)
                    back()
                }
            }
            while (p.find(Text.OK) == null) p.presses(if (p.find(Text.SAME_TEXT) == null) Text.ALWAYS else Text.SAME_TEXT)
            p.presses(Text.RENAME).types("Streaks").presses(Text.LATER).types("streaks every day at 8").pressesTask("Streaks").runs()
            p.lab.got.clear()
            p.tier = Tier.FOREVER

            p.at("2026-12-26T07:${r.nextInt(40, 60)}:00")
            repeat(r.nextInt(1, 5)) {
                wants()
                falls()
                rises()
                look()
            }
            // Now it holds out. If there is nothing left to do, it only asks whether everybody shall get it again.
            if (p.todo.none { it is Effect.Run }) p.pressesTask("Streaks")
            if (p.todo.none { it is Effect.Run } && p.shown.last().choices.any { it.act is Act.GoOn }) p.presses(Text.GO_ON)
            if (p.todo.any { it is Effect.Run }) p.runs() else assertThat(p.shown.last().line).endsWith("[*FROM_START] [CANCEL]")
            look()
            for (n in people) {
                val had = p.lab.got.count { it.first == n }
                assertWithMessage("$n got $had of ${texts.size}, and nobody said a word about it").that(had == texts.size || n in unsure).isTrue()
            }
        }

        private val unsure: Set<String> get() = p.chat.messages.mapNotNull { (it.body as? Body.Said)?.words?.takeIf { w -> w.text == Text.MAYBE_SENT } }
            .flatMapTo(HashSet()) { w -> (w.args.single() as Arg.Names).all }

        /** Each message goes out once on this morning, whatever happens. */
        private fun look() {
            for ((what, n) in p.lab.got.groupingBy { it }.eachCount()) assertWithMessage("$what").that(n).isEqualTo(1)
        }

        /** By hand, by the clock, or with a word. */
        private fun wants() {
            p.later(seconds = r.nextLong(1, 400))
            repeat(r.nextInt(1, 4)) {
                if (p.todo.any { it is Effect.Run }) return
                when (r.nextInt(8)) {
                    0, 1 -> p.pressesTask("Streaks")
                    2 -> types()
                    3 -> p.opens()
                    4 -> old()
                    else -> p.looksAtTheClock()
                }
                if (p.todo.firstOrNull() is Effect.CountDown || p.todo.firstOrNull() is Effect.AskTime) p.answers(run = r.nextInt(5) > 0)
                if (r.nextInt(4) > 0) p.find(Text.GO_ON)?.let { (m, i) -> if (p.todo.none { it is Effect.Run }) p.tell(Event.Chose(m.id, i)) }
            }
        }

        private fun types() {
            val word = listOf("again", "run streaks", "streaks", "yes", "запусти streaks", "every day at 8", "no").random(r)
            // "Send everything once more?" Yes means the same as "From the start".
            val asks = p.chat.messages.lastOrNull { it.asks }?.body.let { it is Body.Said && it.words.text == Text.NOTHING_LEFT }
            if (word != "yes" || !asks) p.types(word)
        }

        /** Whatever still stands there. */
        private fun old() {
            val (m, i) = p.chat.messages.flatMap { m -> m.choices.indices.map { m to it } }.filter { (m, i) -> m.choices[i].act !is Act.StartOver }.randomOrNull(r) ?: return
            p.tell(Event.Chose(m.id, i))
            if (p.todo.any { it is Effect.Show }) p.shows(ShowEnd.CANCELLED) { open("Taxi") }
        }

        private fun falls() {
            val run = p.todo.firstNotNullOfOrNull { it as? Effect.Run }?.request
            val all = if (run == null) 0 else p.lab.copy().also { it.run(run) }.moments
            p.breaksOff(r.nextInt(0, all + 2))
            // Without a note nobody can know what happened before.
            if (r.nextInt(4) == 0 && (p.far != null || p.lab.got.isEmpty())) {
                p.forgets()
            } else if (r.nextInt(4) == 0 && run != null) {
                p.goesBack()
            }
        }

        /** The service, the clock and the user in any order. */
        private fun rises() {
            p.later(seconds = r.nextLong(1, 900))
            if (r.nextBoolean()) p.starts()
            p.later(seconds = r.nextLong(1, 20)).connects()
            for (first in listOf(0, 1, 2, 3).shuffled(r).take(r.nextInt(1, 5))) {
                when (first) {
                    0 -> p.opens()
                    1 -> p.looksAtTheClock()
                    2 -> p.pressesTask("Streaks")
                    else -> p.tell(Event.SwitchedOn)
                }
                // Before the service has said that it's there, nobody gets as far as that.
                if (p.todo.any { it is Effect.Run }) break
            }
            if (p.todo.none { it is Effect.Run }) p.tell(Event.SwitchedOn)
            p.todo.removeAll { it !is Effect.Run }
        }
    }
}
