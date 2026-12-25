package com.zqh7y.showonce.data

import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Learner
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import java.time.LocalDate
import kotlin.random.Random

/**
 * Somebody shows something on a made-up phone, and the real brain writes the steps down. So these tasks look like the ones
 * people will have. The same [seed] always shows the same thing.
 */
internal class MadeUpShow(private val seed: Int) {
    private val chance = Random(seed)
    private val salt = chance.nextBytes(16).toHexString()
    private val events = ArrayList<Raw>()
    private var now = 1_000L
    private var app = APPS.random(chance)

    private val actions: List<() -> Unit> = listOf(
        ::press, ::press, ::press, ::hold, ::flip, ::write, ::pick, ::pick, ::inRow, ::pickDay, ::search, ::swipe, ::touchPlace, ::goBack, ::otherApp, ::pay, ::password, ::everybody,
        ::inCard, ::namesake, ::nameless,
    )

    /** Does so many random things. */
    fun task(things: Int = chance.nextInt(1, 9)): Task {
        openApp()
        repeat(things) { actions.random(chance)() }
        return done()
    }

    /** Does everything there is, once. */
    fun everything(): Task {
        openApp()
        actions.distinct().forEach { it() }
        return done()
    }

    private fun done(): Task {
        see(page {})
        val context = ShowContext(OWN, setOf(HOME), LocalDate.of(2026, 12, 25), appName = ::appName, signer = { "signed by $it" })
        val steps = StepMaker(context, WordHash(salt)).apply { events.forEach(::add) }.finish().take(Task.MAX_STEPS)
        val (shared, groups) = Groups.group(steps)
        val state = TaskState.entries.random(chance)
        return Task("task-$seed", names(3), shared, groups, state, created = 5_000L + seed, changed = 6_000L + seed, salt = salt, hasRun = chance.nextBoolean())
    }

    // ---- What happens -----------------------------------------------------------------------------------------------

    private fun see(s: Screen) {
        now += chance.nextLong(200, 4_000)
        events += RawScreen(now, s)
    }

    private fun touch(s: Screen, node: Int, kind: TouchKind = TouchKind.TAP) {
        see(s)
        now += chance.nextLong(200, 2_000)
        val b = s.nodes[node].box
        events += RawTouch(now, kind, b.centerX, b.centerY)
    }

    private fun type(s: Screen, field: Int, text: String?, password: Boolean = false) {
        touch(s, field)
        now += 500
        events += RawTouch(now, TouchKind.OUTSIDE)
        now += 50
        events += RawText(now, app, field, text, password)
    }

    private fun key(key: Key) {
        now += 700
        events += RawKey(now, key)
    }

    private fun openApp() {
        var icon = -1
        val home = screen(HOME) { for (a in APPS) icon(appName(a)).let { if (a == app) icon = it } }
        touch(home, icon)
        see(page {})
    }

    private fun otherApp() {
        key(Key.HOME)
        app = (APPS - app).random(chance)
        openApp()
    }

    // ---- Pages ------------------------------------------------------------------------------------------------------

    private fun names(most: Int): String = List(chance.nextInt(1, most + 1)) { WORDS.random(chance) }.joinToString(" ")

    private fun id(): String? = if (chance.nextInt(3) == 0) null else IDS.random(chance)

    /** A page of the app with a title, a few other things, and the ones that count. */
    private fun page(title: String = names(2), what: ScreenBuilder.() -> Unit): Screen = screen(app, title.takeIf { chance.nextBoolean() }, rtl = chance.nextInt(6) == 0) {
        text(title, id = "title")
        repeat(chance.nextInt(5)) {
            when (chance.nextInt(4)) {
                0 -> text(names(8))
                1 -> button(names(2), id())
                2 -> icon(names(1), id())
                else -> switchRow(names(2), chance.nextBoolean())
            }
        }
        what()
    }

    private fun press() {
        var node = -1
        val s = page {
            node = when (chance.nextInt(4)) {
                0 -> icon(names(2).takeIf { chance.nextBoolean() }, id())

                1 -> group(clickable = true) {
                    text(names(3))
                    text(names(9))
                }

                else -> button(names(3), id())
            }
        }
        touch(s, node)
    }

    private fun hold() {
        var node = -1
        val s = page { node = button(names(3), id()) }
        touch(s, node, TouchKind.HOLD)
    }

    private fun flip() {
        val title = names(1)
        val name = names(3)
        val on = chance.nextBoolean()
        var node = -1
        fun settings(on: Boolean) = screen(app, title) { node = switchRow(name, on) }
        touch(settings(on), node)
        see(settings(!on))
    }

    private fun write() {
        var field = -1
        val s = page { field = field(hint = names(2), id = id()) }
        type(s, field, names(6))
    }

    /** The key with the magnifying glass on the keyboard. Nobody can see that it is pressed, only the new page tells. */
    private fun search() {
        var field = -1
        val s = page { field = field(hint = names(2), id = "search") }
        type(s, field, names(2))
        now += 700
        events += RawTouch(now, TouchKind.OUTSIDE)
        now += 500
        events += RawScreen(now, screen(app, "Results") { repeat(9) { text("${names(3)} $it") } })
    }

    private fun people(): List<String> = List(chance.nextInt(2, 7)) { PEOPLE.random(chance) + " " + it }

    private class Rows(val screen: Screen, val rows: List<Int>, val inside: List<Int>)

    private fun rows(names: List<String>): Rows {
        val rows = ArrayList<Int>()
        val inside = ArrayList<Int>()
        val last = List(names.size) { names(5) }
        val s = screen(app, "Chats") {
            list(id = "list") {
                names.forEachIndexed { i, name ->
                    rows += row(id = "row") {
                        text(name, id = "name")
                        text(last[i], id = "last")
                        inside += button("Mute", id = "mute")
                    }
                }
            }
        }
        return Rows(s, rows, inside)
    }

    /** One finger on the name, not on the button inside the row. */
    private fun touchRow(r: Rows, i: Int) = touch(r.screen, r.screen.children(r.rows[i]).first())

    private fun pick() {
        val names = people()
        touchRow(rows(names), chance.nextInt(names.size))
    }

    private fun inRow() {
        val names = people()
        val r = rows(names)
        touch(r.screen, r.inside.random(chance))
    }

    /** The same button in every card. Only what stands above it says which one is meant. */
    private fun inCard() {
        val buttons = ArrayList<Int>()
        val s = page {
            for (name in people()) {
                group {
                    text(name, id = "product")
                    text(names(4))
                    buttons += button("One more", id = "add")
                }
            }
        }
        touch(s, buttons.random(chance))
    }

    /** Two people with the same name. Nothing tells them apart. */
    private fun namesake() {
        val name = PEOPLE.random(chance)
        touchRow(rows(listOf(name, "Lea", name)), listOf(0, 2).random(chance))
    }

    /** Pictures without a name, one like the other. */
    private fun nameless() {
        val pictures = ArrayList<Int>()
        val s = page { repeat(3) { pictures += icon() } }
        touch(s, pictures.random(chance))
    }

    private fun pickDay() {
        val days = ArrayList<Int>()
        val s = screen(app, "December 2026") {
            text("December 2026")
            for (d in 1..31) days += button("$d", box = Box(20 + d % 7 * 140, 400 + d / 7 * 140, 140 + d % 7 * 140, 520 + d / 7 * 140))
        }
        touch(s, days.random(chance))
    }

    private fun swipe() {
        val s = screen(app) { group(role = Role.PAGER, box = Box(0, 100, 1080, 2300)) { text(names(4)) } }
        see(s)
        // A swipe only counts when something is pressed on the way or the show ends with it.
        now += 500
        events += RawTouch(now, TouchKind.MOVE, 500, 1500, 500, 400, 200)
    }

    private fun touchPlace() {
        val s = screen("com.example.game") {}
        see(s)
        now += 500
        events += RawTouch(now, TouchKind.TAP, chance.nextInt(1080), chance.nextInt(2400))
    }

    private fun goBack() {
        see(page {})
        key(Key.BACK)
    }

    private fun pay() {
        var node = -1
        val s = page { node = button("Pay now", id()) }
        touch(s, node)
    }

    private fun password() {
        var field = -1
        val s = page { field = field(hint = "Password", id = "password", password = true) }
        type(s, field, null, password = true)
    }

    /** The same for several people: open the chat, write, send, back. */
    private fun everybody() {
        val names = people()
        val text = names(4).takeIf { chance.nextBoolean() }
        val r = rows(names)
        for (i in names.indices.take(3)) {
            var field = -1
            var send = -1
            fun chat(typed: String?) = screen(app, names[i]) {
                text(names[i], id = "title")
                horizontal {
                    field = field(hint = "Message", id = "entry", text = typed)
                    send = icon("Send", id = "send", box = Box(940, 200, 1060, 320))
                }
            }
            touchRow(r, i)
            val say = text ?: names(4)
            type(chat(null), field, say)
            touch(chat(say), send)
            see(chat(null))
            key(Key.BACK)
        }
        see(r.screen)
    }

    // ---- What happens to a task later -------------------------------------------------------------------------------

    /** Runs and questions leave something behind: other marks, pop-ups, steps the user wants to do himself. */
    fun used(t: Task): Task {
        var task = t
        val marks = t.steps.mapNotNull { it.mark }
        repeat(chance.nextInt(4)) {
            val at = task.flat.randomOrNull(chance)?.takeIf { it.step.mark != null } ?: return@repeat
            task = Learner.learn(task, at, marks.random(chance), now++)
        }
        popup()?.let { mark -> task = Learner.popup(task, FlatStep(task.steps.random(chance)), Step("p1-$now", StepKind.PRESS, mark), now++) }
        return task.copy(
            steps = task.steps.map { s ->
                when {
                    chance.nextInt(3) > 0 || s.sometimes || s.doer == Doer.USER -> s
                    s.kind == StepKind.TYPE && s.group == null -> s.copy(values = s.values.copy(text = null, askText = true))
                    s.kind == StepKind.PICK_IN_LIST && s.group == null -> s.copy(values = s.values.copy(byPosition = true))
                    s.kind == StepKind.PICK_DATE -> s.copy(values = s.values.copy(date = null))
                    s.kind == StepKind.PRESS -> s.copy(doer = Doer.USER, values = s.values.copy(yourTurn = YourTurnReason.CHOSEN))
                    else -> s
                }
            },
        )
    }

    private fun popup(): Mark? {
        if (chance.nextBoolean()) return null
        val steps = MadeUpShow(seed + 1_000_000).apply {
            openApp()
            var node = -1
            val s = page { node = button("Not now") }
            touch(s, node)
        }.done().steps
        return steps.last().mark
    }

    companion object {
        const val OWN = "com.zqh7y.showonce"
        private const val HOME = "com.example.home"
        private val APPS = listOf("com.example.chat", "org.example.notes", "com.example.weather", "net.example.music")

        /** What the apps are called on this phone. */
        fun appName(app: String): String = app.substringAfterLast('.').replaceFirstChar { it.uppercase() }

        private val IDS = listOf("open", "more", "next", "item", "toolbar", "fab", "menu")
        private val PEOPLE = listOf("Anna", "Ben", "Мария", "דנה", "Family 👨‍👩‍👧", "José", "Иван Петров", "O'Neil")
        private val WORDS = listOf(
            "Next", "Weather", "Morning", "Send", "Open", "Settings", "Photos", "Далее", "Погода", "Отправить", "Настройки", "הבא", "שלח", "הגדרות", "مرحبا", "天気", "Übersicht", "☀️", "7:30",
            "(3)", "Share", "Playlist", "Wi-Fi", "OK", "+", "Notes", "Удалить", "home", "today", "Water the flowers",
        )
    }
}
