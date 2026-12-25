package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.Timetable
import com.zqh7y.showonce.tokens.TokenState
import org.junit.Test
import java.time.ZonedDateTime
import kotlin.random.Random

/**
 * Somebody who does anything at any time: half a show, old choices, strange words, the switch off in the middle of a run.
 * Whatever he does, the rules in [Phone] hold, and afterwards the app still can be used.
 */
class ConversationChaosTest {
    @Test
    fun `in no order of events anything goes out twice, runs without tokens or is deleted without a yes`() {
        for (seed in 1..200) {
            val s = Story(seed)
            try {
                s.tell()
            } catch (e: Throwable) {
                throw AssertionError("seed $seed: ${e.message}\n${s.log.takeLast(60).joinToString("\n")}", e)
            }
        }
    }

    /** A run that ends early by hand and a planned time a few minutes later are the easiest way to write to somebody twice. */
    @Test
    fun `the clock never sends again what a run by hand has sent, and the other way round`() {
        for (seed in 1..300) {
            val s = Story(seed)
            try {
                s.tellTimes()
            } catch (e: Throwable) {
                throw AssertionError("seed $seed: ${e.message}\n${s.log.takeLast(60).joinToString("\n")}", e)
            }
        }
    }

    private class Story(private val seed: Int) {
        private val r = Random(seed)
        private val people = listOf("Anna", "Ben", "Dana", "Mia", "Noa", "Oleg", "Pavel", "Rita", "Sasha", "Tom")
        private val texts = listOf("hi", "good morning", "streak")
        private val names = listOf("Morning", "Streaks", "Work", "Стрики", "Утро", "new", "Delete", "8")
        private val p = Phone(Lab(people), ZonedDateTime.parse("2026-12-24T07:00:00+02:00[Europe/Kyiv]").plusMinutes(r.nextLong(0, 1440)))
        val log: List<String> get() = p.log

        fun tell() {
            p.hours24 = r.nextBoolean()
            p.brand = Brand.entries.random(r)
            if (seed % 2 == 0) p.offers = Offers("3.99", "24.99")
            p.opens()
            if (r.nextInt(8) > 0) p.ready()
            if (p.on && r.nextInt(4) > 0) begin()
            repeat(EVENTS) { something() }
            calm()
        }

        /** Every day around the same time, by hand and by the clock, and many runs don't come to their end. */
        fun tellTimes() {
            p.on = true
            p.ready()
            begin()
            p.tasks = p.tasks.map { it.copy(hasRun = true) }
            p.tier = Tier.FOREVER
            p.types("every day at ${r.nextInt(24)}:30")
            var before = p.now
            repeat(EVENTS) {
                p.later(seconds = r.nextLong(1, 30))
                val next = p.todo.firstOrNull()
                when (if (next != null && r.nextInt(8) > 0) -1 else r.nextInt(12)) {
                    -1 -> if (next != null) carryOn(next)
                    in 0..3 -> clock()
                    in 4..6 -> beforeTheTime()
                    in 7..8 -> answer()
                    9 -> p.dies()
                    10 -> p.later(minutes = r.nextLong(5, 700))
                    else -> p.opens()
                }
                // Nobody's clock goes back here.
                if (p.now.isBefore(before)) p.now = before
                before = p.now
            }
        }

        private fun beforeTheTime() {
            val t = p.tasks.randomOrNull(r) ?: return
            val next = p.plans.mapNotNull { Timetable.next(it, p.now) }.minOrNull()
            if (next != null && r.nextBoolean()) p.now = maxOf(p.now, next.minusMinutes(r.nextLong(1, 60)))
            p.tell(Event.PressedTask(t.id))
        }

        /** Most people show something first that they need every day. */
        private fun begin() {
            p.tell(Event.Did(Act.Show)).shows { streaks() }
            repeat(4) { answer() }
        }

        /** With the word that gets on fastest. */
        private fun answer() {
            val m = p.chat.messages.lastOrNull { it.asks } ?: return
            p.tell(Event.Chose(m.id, m.choices.indexOfFirst { it.acts }.coerceAtLeast(0)))
        }

        private fun something() {
            if (r.nextInt(3) == 0) p.later(minutes = listOf(0L, 1, 2, 5, 31, 90, 400, 1440).random(r))
            p.later(seconds = r.nextLong(1, 30))
            val next = p.todo.firstOrNull()
            if (next != null && r.nextInt(6) > 0) return carryOn(next)
            when (r.nextInt(103)) {
                in 0..6 -> p.opens()
                in 7..26 -> p.types(phrase())
                in 27..46 -> answer()
                in 47..56 -> choose(p.chat.messages.lastOrNull { it.asks })
                in 57..59 -> choose(p.chat.messages.filter { it.choices.isNotEmpty() }.randomOrNull(r))
                in 60..67 -> p.tell(Event.PressedTask(p.tasks.randomOrNull(r)?.id ?: "t1"))
                in 68..69 -> p.chat.messages.lastOrNull { it.body is Body.Steps }?.let { p.tell(Event.PressedLine(it.id, r.nextInt(-1, 6))) }
                70 -> p.chat.messages.lastOrNull { it.body is Body.WeekDays }?.let { p.tell(Event.PressedDay(it.id, r.nextInt(0, 9))) }
                in 71..77 -> p.tell(Event.Did(act()))
                in 78..87 -> clock()
                in 88..89 -> switch()
                90 -> p.dies()
                91 -> shop()
                92 -> p.tell(Event.Loaded(p.tasks.shuffled(r).take(2), p.plans))
                93 -> p.tell(listOf(Event.FileFailed(FileProblem.entries.random(r)), Event.FileSaved(r.nextInt(3))).random(r))
                94 -> p.tell(Event.Practised)
                95 -> p.tell(Event.Decided(r.nextInt(3) > 0))
                96 -> p.tokens = TokenState(r.nextInt(80, 101), p.moment.clock)
                97 -> manyRuns()
                98 -> p.lab.people = people.filter { r.nextInt(5) > 0 }
                99 -> p.dies(::loses)
                100 -> p.tell(Event.NotSaved)
                101 -> p.restarts()
                else -> p.lab.people = p.lab.people.shuffled(r)
            }
        }

        /** Mostly right when something is due, sometimes later or while the phone is locked. */
        private fun clock() {
            val next = p.plans.mapNotNull { Timetable.next(it, p.now) }.minOrNull()
            if (next != null && r.nextInt(4) > 0) p.now = next.plusSeconds(listOf(0L, 5, 40, 300, 2_400, 12_000).random(r))
            p.looksAtTheClock(if (r.nextInt(3) > 0) PhoneNow.FREE else PhoneNow.entries.random(r))
        }

        /** Some tasks, some times and the settings. What the chat remembers is kept in another place. */
        private fun loses(): Event.Lost {
            val (kept, lost) = p.tasks.partition { r.nextInt(4) > 0 }
            val plans = p.plans.filter { it.taskId in kept.map { t -> t.id } && r.nextInt(4) > 0 }
            val settings = r.nextInt(3) == 0
            if (settings) p.settings = Settings()
            return Event.Lost(all = kept.isEmpty() && settings, lost.size, plans.size < p.plans.size, settings).also {
                p.tasks = kept
                p.plans = plans
            }
        }

        private fun manyRuns() {
            val t = p.tasks.randomOrNull(r) ?: return
            p.runs = List(r.nextInt(45, 51)) { RunRecord(t.id, p.moment.clock, p.moment.clock + 1, RunEnd.STOPPED, 1, 0) } + p.runs
        }

        // ---- What the app is waiting for ----------------------------------------------------------------------------

        private fun carryOn(e: Effect) {
            when (e) {
                is Effect.Show -> p.shows(if (r.nextInt(6) == 0) ShowEnd.entries.random(r) else ShowEnd.DONE) { anything() }

                is Effect.Run -> run()

                // Sometimes nobody looks, and it goes away again.
                else -> if (r.nextInt(4) == 0) p.todo.removeFirst() else p.answers(run = r.nextInt(5) > 0)
            }
        }

        private fun run() {
            p.lab.help = Lab.Help.entries.random(r)
            var left = if (r.nextInt(3) == 0) r.nextInt(0, 12) else Int.MAX_VALUE
            val fails = r.nextInt(3) == 0
            p.runs(
                problem = if (r.nextInt(12) == 0) StartProblem.entries.random(r) else null,
                reason = StopReason.entries.random(r),
                turn = { if (fails && it is RunResult.Stopped) failed(it) else it },
                stopBefore = { left-- <= 0 },
            )
        }

        private fun failed(x: RunResult.Stopped): RunResult.Failed = RunResult.Failed((FailReason.entries - FailReason.CANT_START).random(r), null, x.at, null, x.steps, x.notes, x.millis, x.sent)

        private fun Lab.User.anything() {
            if (r.nextInt(3) == 0) return streaks()
            repeat(r.nextInt(0, 6)) {
                when {
                    isHome -> open(listOf("Chat", "Chat", "Taxi", "Clock", "Mail").random(r))

                    isInChat -> when (r.nextInt(4)) {
                        0 -> back()
                        1 -> type(texts.random(r))
                        else -> send(texts.random(r))
                    }

                    r.nextInt(6) == 0 -> back()

                    else -> here().randomOrNull(r)?.let(::tap) ?: back()
                }
            }
        }

        private fun Lab.User.streaks() {
            if (isInChat) back()
            if (!isInChats) open("Chat")
            val all = texts.shuffled(r).take(r.nextInt(1, 3))
            for (f in p.lab.people.shuffled(r).take(r.nextInt(1, 5))) {
                tap(f)
                all.forEach(::send)
                back()
            }
        }

        // ---- What the user does -------------------------------------------------------------------------------------

        private fun choose(m: Message?) {
            if (m != null) p.tell(Event.Chose(m.id, r.nextInt(-1, m.choices.size + 1)))
        }

        private fun name() = p.tasks.randomOrNull(r)?.name ?: names.random(r)

        private fun phrase(): String {
            val n = name()
            return listOf(
                "new", "новая", n, "run $n", "запусти $n", n.dropLast(1), n.lowercase(), "add to $n", "add someone", "добавь в $n", "delete $n", "delete",
                "удали $n", "удалить", "rename $n to ${names.random(r)}", "переименуй $n в ${names.random(r)}", "rename", "$n every day at 8", "every day at 8",
                "каждый день в 9", "in 20 minutes", "через 2 минуты", "tomorrow at 7:30", "mon wed 7:30", "по будням в 8", "when", "don't run $n", "cancel",
                "отмена", "yes", "да", "no", "нет", "ok", "1", "2", "3", "9", "what's planned", "что завтра", "tokens", "сколько осталось", "plans", "price",
                "help", "are you an ai", "privacy", "pause all", "turn on", "report", "that was wrong", "steps of $n", "tasks", "clear chat",
                "delete everything", "settings", "russian", "dark", "hello", "wrong step", "again", "asdf qwer", "8", "at 8", "в 8", "утром", "evening",
                "today", "monday", "once", "Good morning to you", "🙂", "   ", "x".repeat(300),
            ).random(r)
        }

        /** Also of tasks and steps that are gone. */
        private fun act(): Act {
            val t = p.tasks.randomOrNull(r)
            val id = if (r.nextInt(8) == 0) "t${r.nextInt(1, 9)}" else t?.id ?: "t1"
            val s = t?.steps?.randomOrNull(r)?.id ?: "s1"
            val g = t?.groups?.randomOrNull(r)
            val whom = g?.members?.random(r)?.name ?: people.random(r)
            return listOf(
                Act.Nothing, Act.Open(Page.entries.random(r), id), Act.GoReal, Act.TurnOn, Act.WontTurnOn, Act.OpenAppInfo, Act.PauseAll, Act.ClearChat, Act.Help,
                Act.Show, Act.ShowAgain(id, s), Act.ShowAgain(id, s), Act.AddAfter(id, s), Act.AddAfter(id), Act.AddAfter(id),
                Act.Settle(id, s, Answer.entries.random(r)), Act.Settle(id, s, Answer.entries.random(r)), Act.KeepSoFar(id), Act.KeepName(id), Act.AskName(id),
                Act.Rename(id, names.random(r)), Act.Run(id), Act.GoOn(id), Act.StartOver(id), Act.Worked(id, r.nextBoolean()), Act.AskStep(id), Act.Steps(id),
                Act.AskRemove(id, s), Act.Remove(id, s), Act.AskRemovePerson(id, g?.id ?: "g1", whom), Act.RemovePerson(id, g?.id ?: "g1", whom),
                Act.AskText(id, s), Act.AskDelete(id), Act.Delete(id), Act.AskWhen(id), Act.SetTime(id, wish()), Act.RemoveTime(id), Act.Buy(Tier.PLUS),
                Act.Restore, Act.OpenSubscriptions,
            ).random(r)
        }

        private fun wish() = TimeWish(
            repeat = (Repeat.entries + null).random(r),
            days = (1..7).filter { r.nextInt(4) == 0 }.toSet(),
            date = if (r.nextInt(4) == 0) "2026-12-${r.nextInt(20, 32)}" else null,
            minute = if (r.nextInt(3) > 0) p.now.toLocalTime().let { it.hour * 60 + it.minute + r.nextInt(-3, 6) }.coerceIn(0, 1439) else null,
            halfOpen = false,
        )

        private fun switch() {
            if (p.on) {
                // The service says how a run ended before it is gone.
                when (p.todo.firstOrNull()) {
                    is Effect.Run -> p.runs(reason = StopReason.SERVICE_GONE, stopBefore = { true })
                    is Effect.Show -> p.shows(ShowEnd.SERVICE_GONE) { if (isHome) open("Taxi") }
                    else -> Unit
                }
                p.todo.clear()
            }
            p.on = !p.on
            p.blocked = (Blocked.entries + null + null).random(r)
            p.tell(if (p.on) Event.SwitchedOn else Event.SwitchedOff)
        }

        private fun shop() {
            if (p.offers == null) return
            when (r.nextInt(5)) {
                0 -> p.tell(Event.PaymentPending)

                1 -> p.tell(Event.StoreOff)

                2 -> p.tell(Event.NothingBought)

                3 -> {
                    p.tier = Tier.FREE
                    p.tell(Event.PlanEnded)
                }

                else -> {
                    p.tier = Tier.entries.random(r)
                    p.tell(Event.Bought(p.tier, plusRenews = r.nextBoolean()))
                }
            }
        }

        // ---- Afterwards ---------------------------------------------------------------------------------------------

        /** However it went, two days later the app works as on the first day. */
        private fun calm() {
            p.log += "---- two days later"
            p.lab.help = Lab.Help.HELPS
            p.todo.clear()
            p.settings = p.settings.copy(agreedAt = 1)
            p.on = true
            p.dies()
            // Not typed: a task may be called "new" by now.
            p.later(days = 2).opens().types("cancel").tell(Event.Did(Act.Show))
            assertWithMessage("something new can be shown").that(p.todo.singleOrNull()).isInstanceOf(Effect.Show::class.java)
            p.shows(ShowEnd.CANCELLED) { open("Taxi") }
            for (t in p.tasks.filter { t -> t.steps.any { !it.sometimes } }) starts(t)
        }

        /** Every task can be started, if need be after a few answers. */
        private fun starts(t: Task) {
            p.later(days = 1).opens().types("cancel").tell(Event.PressedTask(t.id))
            repeat(8) {
                if (p.todo.any { it is Effect.Run }) {
                    p.runs()
                    return
                }
                if (p.chat.memory.waiting is Waiting.RunTexts) {
                    p.types("hello")
                } else {
                    val m = p.chat.messages.last { it.asks }
                    p.tell(Event.Chose(m.id, m.choices.indexOfFirst { it.acts }))
                }
            }
            error("${t.name} never starts: ${t.steps.map { it.kind }}")
        }
    }

    private companion object {
        const val EVENTS = 80
    }
}
