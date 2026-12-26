package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Learner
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
import java.time.Duration
import java.time.LocalDate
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

    /** The same with somebody who plays a game in which the clock has to be set ahead, or whose phone has the wrong date for a while. */
    @Test
    fun `whatever somebody does with the clock, nobody gets anything twice, and the times go on when it is right again`() {
        for (seed in 1..300) {
            val s = Story(seed)
            try {
                s.tellClocks()
            } catch (e: Throwable) {
                throw AssertionError("seed $seed: ${e.message}\n${s.log.takeLast(60).joinToString("\n")}", e)
            }
        }
    }

    /** The same with somebody who has many chats, goes from one to the other, deletes them and brings them back. */
    @Test
    fun `whoever jumps between chats finds everything where it belongs, and what is gone is gone`() {
        for (seed in 1..300) {
            val s = Story(seed)
            try {
                s.tellChats()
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
        private val p = Phone(Lab(people).also { it.arrow = seed % 2 == 0 }, ZonedDateTime.parse("2026-12-24T07:00:00+02:00[Europe/Kyiv]").plusMinutes(r.nextLong(0, 1440)))
        val log: List<String> get() = p.log

        fun tell() {
            p.knowsConnected = seed % 3 > 0
            p.hours24 = r.nextBoolean()
            p.brand = Brand.entries.random(r)
            if (seed % 2 == 0) p.offers = Offers("3.99", "24.99")
            p.opens()
            if (r.nextInt(8) > 0) p.ready()
            if (p.on && r.nextInt(4) > 0) begin()
            repeat(EVENTS) { something() }
            calm()
        }

        fun tellChats() {
            p.knowsConnected = seed % 3 > 0
            p.ready()
            begin()
            p.withTaskOrNot()
            repeat(EVENTS) {
                if (r.nextInt(3) == 0) chats() else something()
                rules()
            }
            calm()
        }

        private fun Phone.withTaskOrNot() {
            tell(Event.NewChat).tell(Event.Did(Act.Show))
            if (todo.singleOrNull() is Effect.Show) shows { anything() }
        }

        private fun chats() {
            val some = p.chats.random(r).id
            when (r.nextInt(8)) {
                in 0..2 -> p.tell(Event.OpenedChat(some))
                3 -> p.tell(Event.NewChat)
                4 -> p.tell(Event.RenamedChat(some, names.random(r)))
                5 -> deletes(some)
                6 -> p.back?.let { p.tell(Event.TookBack(it)) }
                else -> p.tell(Event.DeletedForGood)
            }
        }

        /** And mostly he changes his mind. */
        private fun deletes(id: String) {
            fun mine() = listOf(p.chat.messages.filter { it.chat == id }, p.tasks.filter { it.id == id }, p.plans.filter { it.taskId == id }, p.runs.filter { it.taskId == id })
            // What was deleted before is forgotten for good now, and its name goes out of this chat, too.
            if (p.chat.memory.deleted != null) p.tell(Event.DeletedForGood)
            val before = mine()
            val order = p.tasks.map { it.id }
            p.tell(Event.DeletedChat(id))
            if (p.did.lastOrNull { it is Effect.Forget } != Effect.Forget(id) || p.chat.memory.deleted?.chat != id) return
            assertWithMessage("left of $id").that(mine().flatten()).isEmpty()
            if (r.nextInt(3) == 0) p.types(phrase())
            val back = p.back
            if (r.nextInt(3) == 0 || back?.chat != id) return
            p.tell(Event.TookBack(back))
            assertWithMessage("$id came back").that(mine()).isEqualTo(before)
            if (p.tasks.size == order.size) assertThat(p.tasks.map { it.id }).isEqualTo(order)
        }

        private fun rules() {
            val memory = p.chat.memory
            val ids = p.chats.map { it.id }
            assertWithMessage("chats").that(ids).containsNoDuplicates()
            assertWithMessage("the open chat").that(ids).contains(memory.open)
            assertWithMessage("an empty chat twice").that(p.chats.count { it.taskId == null && it.at == null && it.name == null && it.id != GENERAL }).isAtMost(1)
            assertThat(ids).containsAtLeastElementsIn(p.tasks.map { it.id })
            if (memory.deleted != null) assertThat(p.tasks.map { it.id }).doesNotContain(memory.deleted.chat)
            Chats.asks(p.chat, onTop = p.todo.isNotEmpty())?.let { assertWithMessage("$it").that(ids).contains(it.chat) }
            // What is said about one task never stands in the chat of another.
            for (m in p.chat.messages) {
                val about = (m.body as? Body.Steps)?.taskId ?: continue
                assertWithMessage(m.line).that(m.chat).isEqualTo(about)
            }
        }

        /** Every day around the same time, by hand and by the clock, and many runs don't come to their end. */
        fun tellTimes(turnsClock: Boolean = false) {
            p.knowsConnected = seed % 3 > 0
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
                when (if (next != null && r.nextInt(8) > 0) -1 else r.nextInt(if (turnsClock) 14 else 12)) {
                    -1 -> if (next != null) carryOn(next)
                    in 0..3 -> clock()
                    in 4..6 -> beforeTheTime()
                    in 7..8 -> answer()
                    9 -> dies()
                    10 -> p.later(minutes = r.nextLong(5, 700))
                    11 -> p.opens()
                    else -> before += turns()
                }
                // Nobody's clock goes back here.
                if (p.now.isBefore(before)) p.now = before
                before = p.now
            }
        }

        /** Ahead, back, or right again. */
        private fun turns(): Duration {
            val by = listOf(1L, 5, 20, 24, 24, 48, 72, 240, 720, 8_760).random(r).let { Duration.ofHours(if (r.nextBoolean()) it else -it) }
            return (if (r.nextInt(3) == 0) p.ahead.negated() else by).also(p::turns)
        }

        /** In the end the clock is right, and nobody stands in the way any more. */
        fun tellClocks() {
            p.tellsRuns = true
            tellTimes(turnsClock = true)
            p.log += "---- the clock is right"
            p.turns(p.ahead.negated())
            p.lab.help = Lab.Help.HELPS
            p.todo.clear()
            p.dies()
            p.tasks = p.tasks.map { it.copy(hasRun = true, careful = false) }
            p.types("cancel")
            if (seed % 3 == 0) p.types("every day at 8")
            val today = p.now.toLocalDate()
            val came = ArrayList<Pair<String, LocalDate>>()
            while (p.now.toLocalDate() < today.plusDays(9)) {
                p.now = p.plans.mapNotNull { Timetable.next(it, p.now, p.moment) }.minOrNull()?.plusSeconds(3) ?: return
                p.page = null
                p.looksAtTheClock()
                while (p.todo.isNotEmpty()) {
                    val e = p.todo.first()
                    val ids = (e as? Effect.AskTime)?.taskIds ?: listOfNotNull((e as? Effect.CountDown)?.taskId)
                    ids.mapTo(came) { it to p.now.toLocalDate() }
                    if (e is Effect.Run) p.runs() else p.answers(run = true)
                }
            }
            for (plan in p.plans.filter { it.repeat == Repeat.DAILY }) {
                val days = came.filter { it.first == plan.taskId }.map { it.second }
                assertWithMessage("$plan came up on").that(days).containsNoDuplicates()
                assertWithMessage("$plan came up only on $days").that((1L..6L).filter { n -> (n..n + 2).none { today.plusDays(it) in days } }).isEmpty()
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
                90 -> dies()
                91 -> shop()
                92 -> p.tell(Event.Loaded(p.tasks.shuffled(r).take(2), p.plans))
                93 -> p.tell(listOf(Event.FileFailed(FileProblem.entries.random(r)), Event.FileSaved(r.nextInt(3))).random(r))
                94 -> p.tell(Event.Practised)
                95 -> p.tell(Event.Decided(r.nextInt(3) > 0))
                96 -> p.tokens = TokenState(r.nextInt(80, 101), p.moment.clock)
                97 -> manyRuns()
                98 -> p.lab.people = people.filter { r.nextInt(5) > 0 }
                99 -> p.breaksOff(r.nextInt(100)).tell(loses()).comesBack()
                100 -> p.tell(Event.NotSaved)
                101 -> p.restarts(r.nextInt(100))
                else -> p.lab.people = p.lab.people.shuffled(r)
            }
        }

        /** At any moment, and sometimes the whole phone. After that not always the service is the first one to speak. */
        private fun dies() {
            val runs = p.todo.any { it is Effect.Run }
            p.breaksOff(if (r.nextInt(4) == 0) Int.MAX_VALUE else r.nextInt(150))
            when (r.nextInt(6)) {
                0 -> p.forgets()
                1 -> if (runs) p.goesBack()
            }
            p.later(seconds = r.nextLong(1, 60))
            // A phone that was off can't know that its clock was set just before. Only a few stories go that far.
            if (r.nextInt(3) == 0 && (seed % 5 == 0 || !p.wasTurned)) p.starts()
            p.later(seconds = r.nextLong(1, 20)).connects()
            repeat(r.nextInt(4)) {
                if (p.todo.isNotEmpty()) return@repeat
                // If the app doesn't know since when the service is there, the service cuts off whatever has begun before.
                when (r.nextInt(if (p.knowsConnected) 4 else 2)) {
                    0 -> p.opens()
                    1 -> p.looksAtTheClock()
                    2 -> answer()
                    else -> p.tell(Event.PressedTask(p.tasks.randomOrNull(r)?.id ?: "t1"))
                }
            }
            if (p.on) p.tell(Event.SwitchedOn)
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
                Act.Unlearn(id, t?.let(Learner::last)?.learnedAt ?: 1),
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
