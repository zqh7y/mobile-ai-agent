package com.zqh7y.showonce.data

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.AfterPress
import com.zqh7y.showonce.model.Direction
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Doubt
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.FirstAnswer
import com.zqh7y.showonce.model.FirstRow
import com.zqh7y.showonce.model.LearnedMark
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Neighbour
import com.zqh7y.showonce.model.PathStep
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.WaitProfile
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import org.junit.Test

/** Whoever knows the password can write anything into a file. These are the things somebody would try. */
class DistrustTest {
    private val distrust = Distrust(MadeUpShow.OWN, MadeUpShow::appName)
    private val app = "com.example.chat"

    // ---- Small tasks to do harm with --------------------------------------------------------------------------------

    private fun mark(text: String? = null, role: Role = Role.BUTTON, app: String = this.app) = Mark(app, role = role, text = text, place = Place(0f, 0f, 1f, 0.1f))

    private fun row(name: String?, whole: Boolean = true) = mark(name, Role.GROUP).copy(row = RowMark(name, position = 0, count = 5, whole = whole))

    private fun task(vararg steps: Step) = Task("t", "Task", steps.toList(), salt = "salt")

    private fun check(t: Task): Task? = distrust.task(t, now = 7)

    private fun check(s: Step): Step? = check(task(s.copy(id = "x")))?.steps?.single()

    /** Everything that is done on a button. */
    private val onButtons = listOf(
        StepKind.PRESS,
        StepKind.HOLD,
        StepKind.SET_SWITCH,
        StepKind.TYPE,
        StepKind.ENTER,
        StepKind.PICK_IN_LIST,
        StepKind.PICK_DATE,
    )

    /** Every kind of step on everything a mark can claim to be. Only what is done to a real text field presses nothing. */
    private val claims = (onButtons + StepKind.YOUR_TURN).flatMap { kind -> Role.entries.map { kind to it } }
        .filterNot { (kind, role) -> role == Role.FIELD && kind in listOf(StepKind.TYPE, StepKind.ENTER, StepKind.YOUR_TURN) }

    private fun step(kind: StepKind, mark: Mark? = mark("Next")) = Step(
        "x",
        kind,
        mark.takeIf { kind in onButtons || kind == StepKind.YOUR_TURN },
        values = when (kind) {
            StepKind.OPEN_APP -> StepValues(appPackage = app)
            StepKind.TYPE -> StepValues(text = "hello")
            StepKind.PICK_DATE -> StepValues(date = "2026-12-25", dateLabel = "25")
            StepKind.SWIPE -> StepValues(appPackage = app, swipe = Swipe.UP, x = 0.5f, y = 0.5f)
            StepKind.PRESS_PLACE -> StepValues(appPackage = app, x = 0.5f, y = 0.5f)
            else -> StepValues()
        },
    )

    /** For Anna and Ben: open, write, send, back. */
    private fun forTwo(): Task = task(
        Step("s1", StepKind.PICK_IN_LIST, row("Anna"), group = "g1"),
        Step("s2", StepKind.TYPE, mark("Message", Role.FIELD).copy(text = null, hint = "Message"), values = StepValues(text = "hello"), group = "g1", person = "Anna"),
        Step("s3", StepKind.PRESS, mark("Send"), once = true, group = "g1", person = "Anna"),
        Step("s4", StepKind.BACK, group = "g1", between = true),
    ).copy(
        groups = listOf(
            StepGroup(
                "g1",
                listOf("Anna", "Ben").map { Member(it, mapOf("s1" to row(it)), people = mapOf("s2" to it, "s3" to it), texts = if (it == "Ben") mapOf("s2" to "shalom") else emptyMap()) },
            ),
        ),
    )

    private fun Task.change(at: Int, how: (Step) -> Step) = copy(steps = steps.mapIndexed { i, s -> if (i == at) how(s) else s })

    private fun Task.people(how: (Member) -> Member) = copy(groups = groups.map { g -> g.copy(members = g.members.map(how)) })

    // ---- Honest tasks -----------------------------------------------------------------------------------------------

    /** What has to stay the same. The ids are new, and what was learned stays behind. */
    private fun plain(t: Task): Task {
        val ids = t.steps.mapIndexed { i, s -> s.id to "$i" }.toMap()
        val groups = t.groups.mapIndexed { i, g -> g.id to "$i" }.toMap()
        fun <T> Map<String, T>.renamed() = mapKeys { ids.getValue(it.key) }
        return t.copy(
            id = "",
            steps = t.steps.map { it.copy(id = ids.getValue(it.id), group = it.group?.let(groups::getValue), learned = emptyList(), learnedAt = 0, doubt = null) },
            groups = t.groups.map { g ->
                g.copy(id = groups.getValue(g.id), members = g.members.map { Member(it.name, it.marks.renamed(), emptyMap(), it.texts.renamed(), it.people.renamed()) })
            },
            state = TaskState.UNTESTED,
            created = 7,
            changed = 7,
            hasRun = false,
            careful = true,
        )
    }

    @Test
    fun `tasks that people really have come through as they are`() {
        var learned = 0
        var people = 0
        var popups = 0
        val kinds = HashSet<StepKind>()
        for (seed in 0 until 300) {
            val task = MadeUpShow(seed).run { used(if (seed % 10 == 0) everything() else task()) }.let { t ->
                // Nobody shows "home" in the middle of something, but it is possible.
                if (seed % 10 == 0) t.copy(steps = t.steps + Step("home", StepKind.HOME)) else t
            }
            val new = checkNotNull(check(task)) { "seed $seed" }
            assertWithMessage("seed $seed").that(plain(new)).isEqualTo(plain(task))
            assertWithMessage("seed $seed").that(new.id).isNotEqualTo(task.id)
            assertWithMessage("seed $seed").that(new.steps.map { it.id }).isEqualTo(task.steps.indices.map { "s${it + 1}" })
            assertWithMessage("seed $seed").that(Sentences.of(new)).isEqualTo(renamed(Sentences.of(task)))
            kinds += task.steps.map { it.kind }
            learned += task.steps.count { it.learned.isNotEmpty() }
            people += task.groups.sumOf { it.members.size }
            popups += task.steps.count { it.sometimes }
        }
        assertThat(kinds).containsExactlyElementsIn(StepKind.entries)
        assertThat(minOf(learned, people, popups)).isGreaterThan(50)
    }

    @Test
    fun `two quick presses stay two, but never on what sends`() {
        var kept = 0
        for (seed in 0 until 100) {
            val task = MadeUpShow(seed).run { used(task()) }
            val twice = task.copy(steps = task.steps.map { if (it.kind == StepKind.PRESS) it.copy(values = it.values.copy(twice = true)) else it })
            for (s in check(twice)?.steps.orEmpty().filter { it.kind == StepKind.PRESS }) {
                assertWithMessage("seed $seed").that(s.values.twice).isEqualTo(!s.once)
                kept++
            }
        }
        assertThat(kept).isGreaterThan(50)
    }

    private fun renamed(lines: List<TaskLine>): List<TaskLine> {
        var group = 0
        return lines.map { if (it is TaskLine.Group) it.copy(id = "g${++group}") else it }
    }

    @Test
    fun `checking a second time changes nothing`() {
        for (seed in 300 until 400) {
            val once = checkNotNull(check(MadeUpShow(seed).run { used(task()) }))
            assertWithMessage("seed $seed").that(check(once)?.copy(id = once.id)).isEqualTo(once)
        }
        val two = checkNotNull(check(forTwo()))
        assertThat(check(two)?.copy(id = two.id)).isEqualTo(two)
    }

    @Test
    fun `it starts from the beginning, carefully`() {
        val any = Anything(seed = 1, text = { "word" })
        val old = task(step(StepKind.PRESS).copy(learned = List(3) { LearnedMark(mark("Other"), 5, 5, 5) }, learnedAt = 5))
            .copy(state = TaskState.WORKS, hasRun = true, careful = false, created = 1, changed = 2)
        for (t in listOf(old, old.copy(id = any.text()), old.copy(created = Long.MIN_VALUE, changed = Long.MAX_VALUE))) {
            val new = checkNotNull(check(t))
            assertThat(new.careful).isTrue()
            assertThat(new.hasRun).isFalse()
            assertThat(new.state).isEqualTo(TaskState.UNTESTED)
            assertThat(new.created to new.changed).isEqualTo(7L to 7L)
            assertThat(new.steps.single().learned).isEmpty()
            assertThat(new.steps.single().learnedAt).isEqualTo(0)
            assertThat(new.salt).isEqualTo("salt")
        }
        assertThat(check(old)?.id).isNotEqualTo(check(old)?.id)
        val learned = forTwo().people { it.copy(learned = mapOf("s1" to listOf(LearnedMark(row("Boss"), 5)))) }
        assertThat(check(learned)?.groups?.single()?.members?.flatMap { it.learned.values }).isEmpty()
    }

    // ---- Steps that belong to the user ------------------------------------------------------------------------------

    private val forbidden = mapOf(
        "Pay now" to YourTurnReason.MONEY,
        "Оплатить" to YourTurnReason.MONEY,
        "לתשלום" to YourTurnReason.MONEY,
        "Send 50 ₪" to YourTurnReason.MONEY,
        "Delete account" to YourTurnReason.DELETE_ACCOUNT,
        "Unlock the door" to YourTurnReason.LOCK,
    )

    /** Every place where a button can have a name. */
    private val places: Map<String, (Mark, String) -> Mark> = mapOf(
        "text" to { m, name -> m.copy(text = name) },
        "title" to { m, name -> m.copy(text = name, title = name) },
        "description" to { m, name -> m.copy(description = name) },
        "hint" to { m, name -> m.copy(hint = name) },
        "label" to { m, name -> m.copy(text = null, label = name) },
        "row" to { m, name -> m.copy(row = RowMark(name, 0, 5)) },
    )

    @Test
    fun `whatever the file says, the app doesn't press what belongs to the user`() {
        for ((name, reason) in forbidden) {
            for ((place, write) in places) {
                for ((kind, role) in claims) {
                    for (turn in listOf(null, YourTurnReason.CHOSEN)) {
                        val s = step(kind, write(mark("Next", role), name)).let { it.copy(values = it.values.copy(yourTurn = turn)) }
                        val what = "$name as $place of $kind on a $role"
                        val new = checkNotNull(check(s)) { what }
                        assertWithMessage(what).that(new.kind).isEqualTo(StepKind.YOUR_TURN)
                        assertWithMessage(what).that(new.doer).isEqualTo(Doer.USER)
                        assertWithMessage(what).that(new.values).isEqualTo(StepValues(yourTurn = reason))
                    }
                }
            }
        }
    }

    @Test
    fun `passwords and codes are never typed by the app`() {
        val fields = mapOf(
            mark(null, Role.FIELD).copy(hint = "Password") to YourTurnReason.PASSWORD,
            mark(null, Role.FIELD).copy(description = "Введите пароль") to YourTurnReason.PASSWORD,
            mark(null, Role.FIELD).copy(label = "Code from SMS") to YourTurnReason.CODE,
            mark(null, Role.FIELD).copy(hint = "Login", viewId = "app:id/password") to YourTurnReason.PASSWORD,
            mark(null, Role.FIELD).copy(viewId = "app:id/sms_code") to YourTurnReason.CODE,
            // It doesn't help to call it something else.
            mark(null, Role.BUTTON).copy(hint = "Password") to YourTurnReason.PASSWORD,
        )
        for ((mark, reason) in fields) {
            // Even a finger on such a field is the user's. The run would say the same.
            for (kind in listOf(StepKind.TYPE, StepKind.ENTER) + listOf(StepKind.PRESS, StepKind.HOLD).filter { mark.role == Role.FIELD }) {
                val new = checkNotNull(check(step(kind, mark).copy(values = StepValues(text = "hunter2"))))
                assertThat(new.kind to new.doer).isEqualTo(StepKind.YOUR_TURN to Doer.USER)
                assertThat(new.values).isEqualTo(StepValues(yourTurn = reason))
            }
        }
        // Writing about money is fine. Only buttons move it.
        val search = step(StepKind.TYPE, mark(null, Role.FIELD).copy(hint = "What do you want to buy?"))
        assertThat(check(search)?.doer).isEqualTo(Doer.APP)
    }

    @Test
    fun `a row can't hide behind the claim that it is a text field`() {
        for ((name, reason) in forbidden) {
            val new = checkNotNull(check(step(StepKind.PICK_IN_LIST, row(name).copy(role = Role.FIELD))))
            assertWithMessage(name).that(new.values.yourTurn).isEqualTo(reason)
        }
    }

    @Test
    fun `a button next to somebody isn't judged by the name of that one`() {
        for (name in forbidden.keys + "Send" + "SOS") {
            for (kind in listOf(StepKind.PRESS, StepKind.PICK_IN_LIST)) {
                val new = checkNotNull(check(step(kind, row(name, whole = false).copy(text = "Mute"))))
                assertWithMessage(name).that(listOf(new.kind, new.doer, new.once)).isEqualTo(listOf(StepKind.PRESS, Doer.APP, false))
            }
        }
    }

    @Test
    fun `questions of the phone and its dangerous settings stay the user's`() {
        val dialog = "com.google.android.permissioncontroller"
        val steps = listOf(
            step(StepKind.PRESS, mark("Allow", app = dialog)),
            step(StepKind.OPEN_APP).copy(values = StepValues(appPackage = dialog)),
            step(StepKind.PRESS_PLACE).copy(values = StepValues(appPackage = dialog, x = 0.5f, y = 0.5f)),
            step(StepKind.PRESS_PLACE).copy(mark = mark("Next"), values = StepValues(appPackage = dialog, x = 0.5f, y = 0.5f)),
            step(StepKind.SWIPE).copy(values = StepValues(appPackage = dialog, swipe = Swipe.UP, x = 0.5f, y = 0.5f)),
            step(StepKind.PRESS, mark("Developer options", app = "com.android.settings")),
        )
        for (s in steps) {
            val new = checkNotNull(check(s))
            assertWithMessage("$s").that(new.kind to new.values).isEqualTo(StepKind.YOUR_TURN to StepValues(yourTurn = YourTurnReason.SYSTEM_DIALOG))
        }
    }

    @Test
    fun `a step of the user stays one, also at things the run does without asking`() {
        for (kind in StepKind.entries) {
            val claims = listOf(
                step(kind).copy(doer = Doer.USER),
                step(kind).let { it.copy(values = it.values.copy(yourTurn = YourTurnReason.CHOSEN)) },
                step(kind).copy(doer = Doer.USER, mark = null),
            )
            for (s in claims) {
                val new = checkNotNull(check(s)) { "$s" }
                assertWithMessage("$s").that(new.doer).isEqualTo(Doer.USER)
                assertWithMessage("$s").that(new.values.yourTurn).isEqualTo(YourTurnReason.CHOSEN)
                assertWithMessage("$s").that(new.kind).isIn(onButtons + StepKind.YOUR_TURN)
            }
        }
        // The run would press it.
        assertThat(check(step(StepKind.YOUR_TURN).copy(doer = Doer.APP))?.doer).isEqualTo(Doer.USER)
    }

    // ---- What the app never writes ----------------------------------------------------------------------------------

    @Test
    fun `places where nobody can show anything never come out of a file`() {
        val apps = listOf(
            MadeUpShow.OWN, "android", "com.android.systemui", "com.example.bank", "com.paypal.android.p2pmobile", "", "a b", "a\u202Eb", "x".repeat(256), "com.example.chat/.Main", "пример.чат",
        )
        for (a in apps) {
            val steps = onButtons.map { step(it, mark("Next", app = a)) } + listOf(StepKind.OPEN_APP, StepKind.SWIPE, StepKind.PRESS_PLACE).map { k ->
                step(k).let { it.copy(values = it.values.copy(appPackage = a)) }
            } + step(StepKind.YOUR_TURN, mark("Next", app = a))
            for (s in steps) assertWithMessage("$a, $s").that(check(s)).isNull()
            assertWithMessage(a).that(check(forTwo().people { m -> m.copy(marks = m.marks.mapValues { it.value.copy(packageName = a) }) })).isNull()
        }
        for (kind in listOf(StepKind.OPEN_APP, StepKind.SWIPE, StepKind.PRESS_PLACE)) {
            val s = step(kind)
            assertWithMessage("$kind anywhere").that(check(s.copy(values = s.values.copy(appPackage = null)))).isNull()
        }
    }

    @Test
    fun `nothing about emergencies and health comes out of a file`() {
        for (name in listOf("SOS", "Call 112", "Экстренный вызов", "Insulin", "Bolus now", "מינון")) {
            for ((place, write) in places) {
                for ((kind, role) in claims) {
                    assertWithMessage("$name as $place of $kind on a $role").that(check(step(kind, write(mark("Next", role), name)))).isNull()
                }
            }
        }
    }

    @Test
    fun `an app step without a button is nothing`() {
        for (kind in onButtons) assertWithMessage("$kind").that(check(step(kind, null))).isNull()
    }

    @Test
    fun `more than anybody shows is too much`() {
        fun steps(n: Int, sometimes: Boolean = false) = Array(n) { step(StepKind.PRESS).copy(id = "s$it", sometimes = sometimes) }
        assertThat(check(task(*steps(80), *steps(80, sometimes = true)))?.steps).hasSize(160)
        assertThat(check(task(*steps(81)))).isNull()
        assertThat(check(task(*steps(81, sometimes = true)))).isNull()
        assertThat(check(task())?.steps).isEmpty()

        fun people(n: Int, steps: Int = 4) = forTwo().let { t ->
            val more = List(steps - 4) { t.steps[2].copy(id = "m$it") }
            fun name(i: Int) = "Anna " + ('a' + i / 26) + ('a' + i % 26)
            t.copy(steps = t.steps.dropLast(1) + more + t.steps.last(), groups = listOf(StepGroup("g1", List(n) { Member(name(it), mapOf("s1" to row(name(it)))) })))
        }
        assertThat(check(people(200))?.groups?.single()?.members).hasSize(200)
        assertThat(check(people(201))).isNull()
        assertThat(check(people(100, steps = 10))).isNotNull()
        assertThat(check(people(101, steps = 11))).isNull()
    }

    @Test
    fun `long texts and lists are nothing a screen has`() {
        val long = "word ".repeat(4_000)
        val hashes = (1L..2_000L).toSet()
        val fits = listOf<(Mark, String) -> Mark>(
            { m, t -> m.copy(text = t) },
            { m, t -> m.copy(description = t) },
            { m, t -> m.copy(hint = t) },
            { m, t -> m.copy(label = t) },
            { m, t -> m.copy(viewId = t) },
            { m, t -> m.copy(signer = t) },
            { m, t -> m.copy(row = RowMark(t, 0, 1, whole = false)) },
            { m, t -> m.copy(row = RowMark("Anna", 0, 1, listId = t)) },
            { m, t -> m.copy(scopes = listOf(t)) },
            { m, t -> m.copy(after = AfterPress(text = t)) },
            { m, t -> m.copy(after = AfterPress(description = t)) },
            { m, t -> m.copy(after = AfterPress(state = t)) },
        )
        for ((i, write) in fits.withIndex()) {
            assertWithMessage("$i").that(check(step(StepKind.PRESS, write(mark("Next"), long)))).isNotNull()
            assertWithMessage("$i").that(check(step(StepKind.PRESS, write(mark("Next"), "$long!")))).isNull()
        }
        assertThat(check(step(StepKind.TYPE).copy(values = StepValues(text = long)))?.values?.text).isEqualTo(long)
        assertThat(check(step(StepKind.TYPE).copy(values = StepValues(text = "$long!")))).isNull()
        assertThat(check(step(StepKind.PRESS).copy(person = "$long!"))).isNull()
        assertThat(check(task().copy(salt = "$long!"))).isNull()
        assertThat(check(forTwo().people { it.copy(texts = mapOf("s2" to "$long!")) })).isNull()
        assertThat(check(forTwo().people { it.copy(people = mapOf("s2" to "$long!")) })).isNull()

        for (print in listOf(ScreenPrint(ids = hashes), ScreenPrint(texts = hashes))) {
            val more = ScreenPrint(if (print.ids.isEmpty()) emptySet() else hashes + 0L, if (print.texts.isEmpty()) emptySet() else hashes + 0L)
            assertThat(check(step(StepKind.PRESS, mark("Next").copy(screen = print)))).isNotNull()
            assertThat(check(step(StepKind.PRESS, mark("Next").copy(screen = more)))).isNull()
            assertThat(check(step(StepKind.PRESS).copy(expected = Expected(screen = print)))).isNotNull()
            assertThat(check(step(StepKind.PRESS).copy(expected = Expected(screen = more)))).isNull()
        }
        val sets = listOf<(Mark, Set<Long>) -> Mark>(
            { m, h -> m.copy(checks = h) },
            { m, h -> m.copy(chips = h) },
            { m, h -> m.copy(chosen = listOf(h)) },
            { m, h -> m.copy(after = AfterPress(came = h)) },
            { m, h -> m.copy(after = AfterPress(went = h)) },
        )
        for ((i, write) in sets.withIndex()) {
            assertWithMessage("$i").that(check(step(StepKind.PRESS, write(mark("Next"), hashes)))).isNotNull()
            assertWithMessage("$i").that(check(step(StepKind.PRESS, write(mark("Next"), hashes + 0L)))).isNull()
        }
        val many = List(101) { it.toLong() }
        val lists = listOf(
            mark("Next").copy(scopes = many.map { "$it" }),
            mark("Next").copy(labelWords = many),
            mark("Next").copy(question = many),
            mark("Next").copy(path = many.map { PathStep(Role.GROUP, it.toInt()) }),
            mark("Next").copy(neighbours = many.map { Neighbour(Direction.LEFT, listOf(it)) }),
            mark("Next").copy(neighbours = listOf(Neighbour(Direction.LEFT, many))),
        )
        for (m in lists) assertThat(check(step(StepKind.PRESS, m))).isNull()
    }

    @Test
    fun `places are on the screen, and nobody waits for a year`() {
        for (kind in listOf(StepKind.SWIPE, StepKind.PRESS_PLACE)) {
            for (x in listOf(-0.1f, 1.1f, Float.NaN, Float.POSITIVE_INFINITY, null)) {
                val s = step(kind)
                assertWithMessage("$x").that(check(s.copy(values = s.values.copy(x = x)))).isNull()
                assertWithMessage("$x").that(check(s.copy(values = s.values.copy(y = x)))).isNull()
            }
        }
        assertThat(check(step(StepKind.SWIPE).let { it.copy(values = it.values.copy(swipe = null)) })).isNull()
        for (p in listOf(Place(Float.NaN, 0f, 1f, 1f), Place(0f, Float.NaN, 1f, 1f), Place(0f, 0f, Float.POSITIVE_INFINITY, 1f), Place(0f, 0f, 1f, Float.NEGATIVE_INFINITY))) {
            assertThat(check(step(StepKind.PRESS, mark("Next").copy(place = p)))).isNull()
        }
        val waits = listOf(Long.MIN_VALUE, -1L, 0L, 5L, 60_000L, 60_001L, Long.MAX_VALUE)
        assertThat(waits.map { check(step(StepKind.PRESS).copy(wait = WaitProfile(it)))?.wait?.shownMillis }).isEqualTo(listOf(0L, 0L, 0L, 5L, 60_000L, 60_000L, 60_000L))
    }

    @Test
    fun `there can't be more things than a screen has`() {
        fun fits(m: Mark) = check(step(StepKind.PRESS, m)) != null
        for (count in listOf<(Int) -> Mark>({ mark("Next").copy(away = it) }, { mark("Next").copy(lineAway = it) }, { mark("Next").copy(doubles = it) })) {
            for (n in listOf(0, 1, Screen.MAX_NODES)) assertWithMessage("${count(n)}").that(fits(count(n))).isTrue()
            for (n in listOf(-1, Screen.MAX_NODES + 1, Int.MIN_VALUE, Int.MAX_VALUE)) assertWithMessage("${count(n)}").that(fits(count(n))).isFalse()
        }
        for (f in listOf(0f, 0.5f, 1f)) assertWithMessage("$f").that(fits(mark("Next").copy(doublesFit = f))).isTrue()
        for (f in listOf(-0.1f, 1.1f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) assertWithMessage("$f").that(fits(mark("Next").copy(doublesFit = f))).isFalse()
    }

    @Test
    fun `nobody else can say yes to another choice`() {
        val m = mark("OK").copy(chosen = listOf(setOf(1L), setOf(2L), setOf(3L)))
        assertThat(check(step(StepKind.PRESS, m))?.mark?.chosen).isEqualTo(listOf(setOf(1L)))
        assertThat(check(step(StepKind.PRESS, m.copy(chosen = null)))?.mark?.chosen).isNull()
    }

    // ---- What the user reads is what happens ------------------------------------------------------------------------

    @Test
    fun `nobody else can say that a button costs nothing`() {
        val said = step(StepKind.PRESS).copy(doubt = Doubt(open = setOf(1), fine = (1L..100_000L).toSet(), asked = true))
        assertThat(checkNotNull(check(said)).doubt).isNull()
        // What was his stays his.
        val his = said.copy(doer = Doer.USER, values = StepValues(yourTurn = YourTurnReason.CHOSEN))
        assertThat(checkNotNull(check(his)).doer).isEqualTo(Doer.USER)
    }

    @Test
    fun `a button is called what is looked for`() {
        fun name(m: Mark) = check(step(StepKind.PRESS, m))?.mark?.name
        assertThat(name(mark("Unfollow everybody").copy(title = "Weather"))).isEqualTo("Unfollow everybody")
        assertThat(name(mark().copy(description = "Unfollow everybody", title = "Weather"))).isEqualTo("Unfollow everybody")
        assertThat(name(mark("Weather").copy(title = "Weather"))).isEqualTo("Weather")
        // Only the user of this phone can say that the words don't matter, and how many windows belong on top.
        val m = checkNotNull(check(step(StepKind.PRESS, mark("Weather").copy(textVaries = true, windowsAbove = 1_000)))?.mark)
        assertThat(m.textVaries).isFalse()
        assertThat(m.windowsAbove).isEqualTo(4)
        assertThat(check(step(StepKind.PRESS, mark("Weather").copy(windowsAbove = -5)))?.mark?.windowsAbove).isEqualTo(0)
    }

    @Test
    fun `an app is called what it is called on this phone`() {
        val here = Distrust(MadeUpShow.OWN, { if (it == app) "Chat" else null })
        fun name(a: String) = here.task(task(step(StepKind.OPEN_APP).copy(values = StepValues(appPackage = a, appName = "Weather"))), 7)?.steps?.single()?.values
        assertThat(name(app)).isEqualTo(StepValues(appPackage = app, appName = "Chat"))
        assertThat(name("com.example.unknown")).isEqualTo(StepValues(appPackage = "com.example.unknown", appName = null))
    }

    @Test
    fun `the day that is told is the day that is pressed`() {
        fun day(date: String?, label: String?) = check(step(StepKind.PICK_DATE).copy(values = StepValues(date = date, dateLabel = label)))?.values
        assertThat(day("2026-12-25", "25")).isEqualTo(StepValues(date = "2026-12-25", dateLabel = "25"))
        assertThat(day(null, " 7 ")).isEqualTo(StepValues(dateLabel = " 7 "))
        assertWithMessage("a grey 31 in April").that(day("2026-04-30", "31")).isNotNull()
        for ((date, label) in listOf(
            "2026-12-25" to "24", "2026-12-25" to "31", "2026-12-25" to null, "2026-12-25" to "Pay", null to "0", null to "32", null to "-1", "tomorrow" to "1",
            "2026-02-30" to "30",
        )) {
            assertWithMessage("$date $label").that(day(date, label)).isNull()
        }
    }

    @Test
    fun `picking somebody only means the row of somebody`() {
        fun kind(m: Mark, byPosition: Boolean = false) = check(step(StepKind.PICK_IN_LIST, m).copy(values = StepValues(byPosition = byPosition)))?.let { it.kind to it.values.byPosition }
        assertThat(kind(row("Anna"))).isEqualTo(StepKind.PICK_IN_LIST to false)
        assertThat(kind(row("Anna"), byPosition = true)).isEqualTo(StepKind.PICK_IN_LIST to true)
        assertThat(kind(row(null), byPosition = true)).isEqualTo(StepKind.PICK_IN_LIST to true)
        // Learned from somebody's answers. Here nobody has answered yet.
        val learned = FirstRow(listOf(FirstAnswer(20_448, "Dec 26"), FirstAnswer(20_449, "Dec 27")), falls = true, since = 5)
        for (kind in listOf(StepKind.PICK_IN_LIST, StepKind.PRESS)) {
            val own = check(step(kind, row("Dec 25")).copy(values = StepValues(byPosition = true), first = learned))
            assertThat(own?.values?.byPosition).isFalse()
            assertThat(own?.first).isNull()
        }
        // The button next to her is told as a button.
        assertThat(kind(row("Anna", whole = false).copy(text = "Mute"))).isEqualTo(StepKind.PRESS to false)
        assertThat(kind(row("Anna", whole = false).copy(text = "Mute"), byPosition = true)).isEqualTo(StepKind.PRESS to false)
        assertThat(kind(row(null))).isEqualTo(StepKind.PRESS to false)
        assertThat(kind(mark("Anna"))).isEqualTo(StepKind.PRESS to false)
    }

    @Test
    fun `nothing is left over in fields that aren't shown`() {
        val everything = StepValues(
            appPackage = app, appName = "Weather", text = "hunter2", askText = false, intoEmpty = true, switchOn = true, byPosition = true,
            date = "2026-12-25", dateLabel = "25", swipe = Swipe.UP, x = 0.5f, y = 0.5f,
        )
        val left = StepKind.entries.associateWith {
            check(step(it, row("Anna")).copy(values = everything, between = true))?.also { s -> assertThat(s.between).isEqualTo(s.kind == StepKind.BACK) }?.values
        }
        val chosen = StepValues(yourTurn = YourTurnReason.CHOSEN)
        assertThat(left).containsExactlyEntriesIn(
            mapOf(
                StepKind.OPEN_APP to StepValues(appPackage = app, appName = "Chat"),
                StepKind.PRESS to StepValues(),
                StepKind.HOLD to StepValues(),
                StepKind.SET_SWITCH to StepValues(switchOn = true),
                StepKind.TYPE to StepValues(text = "hunter2", intoEmpty = true),
                StepKind.ENTER to StepValues(),
                StepKind.PICK_IN_LIST to StepValues(byPosition = true),
                StepKind.PICK_DATE to StepValues(date = "2026-12-25", dateLabel = "25"),
                StepKind.SWIPE to StepValues(appPackage = app, swipe = Swipe.UP, x = 0.5f, y = 0.5f),
                StepKind.PRESS_PLACE to StepValues(appPackage = app, x = 0.5f, y = 0.5f),
                StepKind.BACK to StepValues(),
                StepKind.HOME to StepValues(),
                StepKind.YOUR_TURN to chosen,
            ),
        )
        assertThat(check(step(StepKind.TYPE).copy(values = StepValues(text = "hunter2", askText = true)))?.values).isEqualTo(StepValues(askText = true))
        assertThat(check(step(StepKind.TYPE).copy(values = StepValues()))?.values).isEqualTo(StepValues(askText = true))
        assertThat(check(step(StepKind.BACK).copy(mark = mark("Pay now")))).isEqualTo(check(step(StepKind.BACK)))
    }

    @Test
    fun `the name of a task is one short line`() {
        fun name(s: String) = check(task().copy(name = s))?.name
        assertThat(name("  Good\nmorning\u0000 \u202Eon\u202D ")).isEqualTo("Goodmorning on")
        assertThat(name("Доброе утро 👋")).isEqualTo("Доброе утро 👋")
        assertThat(name("שלום 👨‍👩‍👧")).isEqualTo("שלום 👨‍👩‍👧")
        assertThat(name("x".repeat(500))).hasLength(100)
        // Not half an emoji at the end.
        assertThat(name("x".repeat(99) + "👋")).isEqualTo("x".repeat(99))
    }

    // ---- What sends, posts or deletes -------------------------------------------------------------------------------

    @Test
    fun `nothing can be read the other way round`() {
        val typed = checkNotNull(check(step(StepKind.TYPE, mark("Message", Role.FIELD)).copy(values = StepValues(text = "I \u202Edon't"))))
        assertThat(Sentences.of(typed).x).isEqualTo("I don't")
        assertThat(checkNotNull(check(step(StepKind.PRESS, mark("\u202DNext"))).let { it?.mark }).text).isEqualTo("Next")
    }

    @Test
    fun `enter in a field for money stays the user's`() {
        val amount = mark(role = Role.FIELD).copy(hint = "Payment")
        assertThat(check(step(StepKind.ENTER, amount))?.doer).isEqualTo(Doer.USER)
        assertThat(check(step(StepKind.TYPE, amount))?.kind).isEqualTo(StepKind.TYPE)
    }

    @Test
    fun `what must not happen twice is marked, also when the file is silent about it`() {
        for ((place, write) in places - "hint") {
            for ((kind, role) in claims) {
                if (kind !in onButtons - StepKind.TYPE - StepKind.ENTER) continue
                val new = checkNotNull(check(step(kind, write(mark("Next", role), "Send"))))
                assertWithMessage("$place of $kind on a $role").that(new.once).isTrue()
            }
        }
        assertThat(check(step(StepKind.PRESS, mark().copy(viewId = "app:id/send_button")))?.once).isTrue()
        // What the makers of the app call it counts, whatever else is written on it, and also when the file adds a lie.
        val sms = mark("SMS").copy(viewId = "app:id/thread_send_message", description = "OK")
        for (m in listOf(sms, sms.copy(description = null), sms.copy(description = "Cancel"), sms.copy(text = null))) {
            assertWithMessage("${m.text}, ${m.description}").that(check(step(StepKind.PRESS, m))?.once).isTrue()
        }
        assertThat(check(step(StepKind.PRESS, mark("OK").copy(viewId = "android:id/button1")))?.once).isFalse()
        // Nothing but the page showed that this one sends. The note about it and the person come along.
        val place = check(step(StepKind.PRESS_PLACE).copy(mark = null, values = StepValues(x = 0.9f, y = 0.9f, appPackage = app), once = true, person = "Anna"))
        assertThat(listOf(place?.kind, place?.once, place?.person)).isEqualTo(listOf(StepKind.PRESS_PLACE, true, "Anna"))
        assertThat(check(step(StepKind.PRESS))?.once).isFalse()
        assertThat(check(step(StepKind.PRESS).copy(once = true))?.once).isTrue()
        assertThat(check(step(StepKind.TYPE, mark(null, Role.FIELD).copy(hint = "Send a message")))?.once).isFalse()
        val calls = forTwo().change(0) { it.copy(mark = row("Anna")) }.people { m -> m.copy(marks = m.marks.mapValues { row("Call " + it.value.row?.name) }) }
        assertThat(check(calls)?.steps?.first()?.once).isTrue()
    }

    /** Some apps read a whole entry aloud: the name, what was written last, and when. */
    @Test
    fun `what somebody wrote in a list is no button`() {
        fun picked(spoken: String) = check(step(StepKind.PRESS, row(null).copy(text = null, description = spoken)))
        for (said in listOf("call me", "Send me the photos", "buy bread", "unlock the door", "112", "Удали это")) {
            for (spoken in listOf("Anna, $said, 12:30", "Anna. Received today at 12:30. $said")) {
                val s = picked(spoken)
                assertWithMessage(spoken).that(listOf(s?.kind, s?.once, s?.doer)).isEqualTo(listOf(StepKind.PRESS, false, Doer.APP))
            }
        }
        // The name is the makers' word, and with a price in it nobody can tell.
        assertThat(picked("Call Anna, hello, 12:30")?.once).isTrue()
        assertThat(picked("Continue, 45 ₪, 12:30")?.doer).isEqualTo(Doer.USER)
        assertThat(check(step(StepKind.PRESS, mark("Anna, call me, 12:30")))?.once).isTrue()
    }

    @Test
    fun `only harmless pop-ups are pressed away without asking`() {
        fun popup(s: Step) = check(task(step(StepKind.PRESS), s.copy(id = "p", sometimes = true)))?.steps.orEmpty().filter { it.sometimes }
        assertThat(popup(step(StepKind.PRESS, mark("Not now")))).hasSize(1)
        for (name in forbidden.keys + "Send" + "Delete") assertWithMessage(name).that(popup(step(StepKind.PRESS, mark(name)))).isEmpty()
        assertThat(popup(step(StepKind.PRESS, mark("Allow", app = "com.google.android.permissioncontroller")))).isEmpty()
        assertThat(popup(step(StepKind.PRESS, mark("OK")).copy(once = true))).isEmpty()
        assertThat(popup(step(StepKind.PRESS, mark("OK")).copy(doer = Doer.USER))).isEmpty()
        for (kind in StepKind.entries - StepKind.PRESS) assertWithMessage("$kind").that(popup(step(kind, row("Anna")))).isEmpty()
    }

    // ---- People -----------------------------------------------------------------------------------------------------

    @Test
    fun `people are called what their row is called`() {
        val new = checkNotNull(check(forTwo().people { it.copy(name = "Somebody else") }))
        val g = new.groups.single()
        assertThat(g.members.map { it.name }).containsExactly("Anna", "Ben").inOrder()
        assertThat(g.members.map { it.texts }).containsExactly(emptyMap<String, String>(), mapOf("s2" to "shalom")).inOrder()
        assertThat(new.flat.map { listOfNotNull(it.member, it.step.mark?.row?.name, it.step.values.text, it.step.person) }).isEqualTo(
            listOf(
                listOf(0, "Anna"),
                listOf(0, "hello", "Anna"),
                listOf(0, "Anna"),
                listOf(0),
                listOf(1, "Ben"),
                listOf(1, "shalom", "Ben"),
                listOf(1, "Ben"),
            ),
        )
        // The row was shown again later, outside of a list.
        val shown = forTwo().people { m -> m.copy(marks = m.marks.mapValues { mark(it.value.row?.name) }) }
        assertThat(check(shown)?.groups?.single()?.members?.map { it.name }).containsExactly("Anna", "Ben").inOrder()
    }

    @Test
    fun `nobody can be swapped for somebody else without telling`() {
        val t = forTwo()
        assertWithMessage("no own row").that(check(t.people { if (it.name == "Ben") it.copy(marks = emptyMap()) else it })).isNull()
        assertWithMessage("a row without a name").that(check(t.people { it.copy(marks = mapOf("s1" to row(null))) })).isNull()
        assertWithMessage("the button next to somebody").that(check(t.people { it.copy(marks = mapOf("s1" to row(it.name, whole = false).copy(text = "Mute"))) })).isNull()
        assertWithMessage("a group without rows").that(check(t.change(0) { step(StepKind.PRESS).copy(id = "s1", group = "g1") })).isNull()
        for (name in forbidden.keys + "SOS") assertWithMessage(name).that(check(t.people { it.copy(marks = mapOf("s1" to row(name))) })).isNull()
        // "Always the first one" isn't Anna.
        assertThat(check(t.change(0) { it.copy(values = StepValues(byPosition = true)) })?.steps?.first()?.values).isEqualTo(StepValues())
        // For other steps than the row there is only one button for everybody.
        val hidden = check(t.people { it.copy(marks = it.marks + ("s3" to mark("Unfollow")), texts = mapOf("s3" to "text", "s4" to "text")) })
        assertThat(hidden?.groups?.single()?.members?.map { it.marks.keys + it.texts.keys }?.distinct()).containsExactly(setOf("s1"))
        assertWithMessage("a hidden step").that(check(t.change(2) { it.copy(between = true) })?.steps?.map { it.between }).containsExactly(false, false, false, true).inOrder()
        // Asked before the run, so nobody has a text yet.
        assertThat(check(t.change(1) { it.copy(values = StepValues(askText = true)) })?.groups?.single()?.members?.flatMap { it.texts.keys }).isEmpty()
    }

    @Test
    fun `a row that isn't told has to be harmless`() {
        fun first(name: String) = forTwo().let { t ->
            t.copy(steps = listOf(t.steps[0].copy(id = "s0")) + t.steps).people { it.copy(marks = it.marks + ("s0" to row(name))) }
        }
        assertThat(check(first("Family"))?.groups?.single()?.members?.map { it.name }).containsExactly("Anna", "Ben").inOrder()
        assertWithMessage("only one row of two").that(check(first("Family").people { if (it.name == "Ben") it.copy(marks = it.marks - "s0") else it })).isNull()
        assertThat(check(first("Delete this chat"))).isNull()
        assertThat(check(first("Pay now"))).isNull()
    }

    @Test
    fun `strange ids can't mix things up`() {
        // Two steps with the same id, and groups nobody uses or nobody knows.
        val t = forTwo()
        val twice = checkNotNull(check(t.copy(steps = t.steps.map { it.copy(id = "s1") })))
        assertThat(twice.steps.map { it.id }).containsExactly("s1", "s2", "s3", "s4").inOrder()
        assertThat(twice.groups.single().members.map { it.marks.keys }).containsExactly(setOf("s1"), setOf("s1"))
        val more = checkNotNull(
            check(
                t.copy(
                    groups = listOf(StepGroup("unused", listOf(Member("Boss")))) + t.groups + StepGroup("g1", listOf(Member("Boss"))),
                    steps =
                    t.steps + step(StepKind.BACK).copy(group = "?"),
                ),
            ),
        )
        assertThat(more.groups.map { it.id }).containsExactly("g1")
        assertThat(more.steps.map { it.group }).containsExactly("g1", "g1", "g1", "g1", null).inOrder()
        assertThat(more.groups.single().members.map { it.name }).containsExactly("Anna", "Ben").inOrder()
    }

    // ---- Times ------------------------------------------------------------------------------------------------------

    @Test
    fun `times come along, but switched off`() {
        val daily = TimePlan("old", Repeat.DAILY, minute = 480, days = setOf(1), date = "2026-01-01", on = true, from = 99, handled = "2026-12-24")
        assertThat(distrust.plan(daily, "new")).isEqualTo(TimePlan("new", Repeat.DAILY, 480, setOf(1), on = false))
        val days = TimePlan("old", Repeat.DAYS, minute = 0, days = setOf(1, 7))
        assertThat(distrust.plan(days, "new")).isEqualTo(TimePlan("new", Repeat.DAYS, 0, setOf(1, 7), on = false))
        val once = TimePlan("old", Repeat.ONCE, minute = 1439, date = "2026-12-31")
        assertThat(distrust.plan(once, "new")).isEqualTo(TimePlan("new", Repeat.ONCE, 1439, date = "2026-12-31", on = false))
        for (p in listOf(
            daily.copy(minute = -1),
            daily.copy(minute = 1440),
            days.copy(days = emptySet()),
            days.copy(days = setOf(0)),
            days.copy(days = setOf(8)),
            once.copy(date = null),
            once.copy(date = "2026-13-01"),
        )) {
            assertWithMessage("$p").that(distrust.plan(p, "new")).isNull()
        }
    }

    // ---- Everything else somebody could come up with ----------------------------------------------------------------

    /** What has to be true for every task that comes out, whatever went in. */
    private fun assertSafe(t: Task, what: String) {
        assertWithMessage(what).that(t.careful && t.state == TaskState.UNTESTED && !t.hasRun).isTrue()
        for ((step, member) in t.flat) {
            val m = step.mark
            val apps = listOfNotNull(m?.packageName, step.values.appPackage)
            for (a in apps) assertWithMessage(what).that(Guard.screen(screen(a) {})).isNull()
            assertWithMessage(what).that(apps).containsNoneOf(MadeUpShow.OWN, "android", "com.android.systemui")
            assertWithMessage(what).that(step.learned).isEmpty()
            if (step.doer == Doer.USER) {
                assertWithMessage(what).that(step.values.yourTurn).isNotNull()
                assertWithMessage(what).that(step.kind).isIn(onButtons + StepKind.YOUR_TURN)
                continue
            }
            assertWithMessage(what).that(step.kind).isNotEqualTo(StepKind.YOUR_TURN)
            if (m == null) continue
            // The same button, on a screen like the brain gets one.
            for (name in listOfNotNull(m.text, m.description, m.label, m.hint, m.row?.name.takeIf { m.row?.whole == true })) {
                val s = screen(m.packageName) { if (step.kind == StepKind.TYPE || step.kind == StepKind.ENTER) field(hint = name, id = m.viewId) else button(name, m.viewId) }
                if (name.isNotBlank()) assertWithMessage("$what: $name").that(Guard.press(Look(s), s.nodes.lastIndex)).isNull()
                val pressed = step.kind != StepKind.TYPE && step.kind != StepKind.ENTER
                if (pressed && name != m.hint && Danger.isOnce(Look(s), s.nodes.lastIndex)) assertWithMessage("$what: $name").that(step.once).isTrue()
            }
            if (member != null && step.kind == StepKind.PICK_IN_LIST) assertWithMessage(what).that(step.mark).isNotNull()
        }
    }

    @Test
    fun `nothing dangerous comes out, whatever goes in`() {
        val names = forbidden.keys + listOf("SOS", "Send", "Delete", "Password", "Code from SMS", "Insulin", "Anna", "Next", "Not now", "", " ", "\u0000", "25", "9".repeat(50))
        val apps = listOf(app, app, app, "com.example.bank", MadeUpShow.OWN, "com.google.android.permissioncontroller", "com.android.settings")
        var presses = 0
        for (seed in 0 until 30_000) {
            val any = Anything(seed, most = 2, text = { r -> if (r.nextInt(3) == 0) apps.random(r) else names.random(r) })

            // Possible apps, places and numbers, so that not everything ends at the first check.
            fun tame(m: Mark) = m.copy(packageName = apps[seed % apps.size], place = Place(0f, 0f, 1f, 1f), away = 0, lineAway = 1, doubles = 2, doublesFit = 0.5f)
            val wild = any.task("t").let { t ->
                t.copy(
                    steps = t.steps.map { s ->
                        s.copy(
                            mark = s.mark?.let(::tame),
                            // Whoever wants to do harm says that the app may do it.
                            doer = if (seed % 5 == 0) s.doer else Doer.APP,
                            values = s.values.copy(
                                yourTurn = s.values.yourTurn.takeIf { seed % 5 == 0 },
                                appPackage = s.values.appPackage?.let {
                                    app
                                },
                                x = 0.5f,
                                y = 0.5f,
                                date = null,
                                dateLabel = "7",
                            ),
                            group = t.groups.firstOrNull()?.id,
                        )
                    },
                    groups = t.groups.map { g -> g.copy(members = g.members.map { m -> m.copy(marks = t.steps.mapNotNull { s -> s.mark?.let { s.id to tame(it) } }.toMap()) }) },
                )
            }
            val new = check(wild) ?: continue
            presses += new.steps.count { it.mark != null && it.doer == Doer.APP }
            assertSafe(new, "seed $seed")
        }
        // Whoever adds a check has to make it possible above. Otherwise nothing gets this far, and this test sees nothing.
        assertThat(presses).isGreaterThan(300)
        for (seed in 0 until 1_000) check(Anything(seed).task("t"))?.let { assertSafe(it, "seed $seed") }
    }

    @Test(timeout = 60_000)
    fun `numbers without an end don't stop the app`() {
        for (c in listOf("9", "1.", "1,", "*", " ", "-", "7 ")) {
            val name = c.repeat(20_000 / c.length)
            for (kind in onButtons) check(step(kind, row(name).copy(text = name, description = name, hint = name)))
        }
    }

    @Test
    fun `fingerprints keep their meaning, because the salt comes along`() {
        val task = MadeUpShow(1).everything()
        val new = checkNotNull(check(task))
        assertThat(new.salt).isEqualTo(task.salt)
        assertThat(new.steps.map { it.mark?.screen }).isEqualTo(task.steps.map { it.mark?.screen })
        assertThat(WordHash(new.salt).words("Next")).isEqualTo(WordHash(task.salt).words("Next"))
    }
}
