package com.zqh7y.showonce.data

import com.google.common.truth.Expect
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.model.screen
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * Somebody makes a task file at home and sends it to a friend together with the password. The friend reads the steps before
 * he takes them, so what he reads has to be all that happens.
 */
class AttackFileTest {
    /** Shows every wrong line of a table, not only the first one. */
    @get:Rule
    val expect: Expect = Expect.create()

    private val chat = "com.example.chat"
    private val password = "correct horse"
    private val salt = "salt"
    private val hash = WordHash(salt)

    /** Few rounds, because nobody attacks the password here. */
    private val files = TaskFile("com.zqh7y.showonce", { "Chat" }, Dispatchers.Default, rounds = 1, patienceMillis = 60_000)

    /** Written with his own tools, because the app itself would never save such a thing. Then the friend opens it. */
    private fun sent(task: Task, plan: TimePlan? = null): Loaded.Fine {
        val text = Json.encodeToString(ListSerializer(TaskFile.Entry.serializer()), listOf(TaskFile.Entry(task, plan)))
        val file = LockedFile.close(TaskFile.pack(text.encodeToByteArray()), password, rounds = 1)
        return runBlocking { files.load(ByteArrayInputStream(file), password, now = 7) } as Loaded.Fine
    }

    private fun sent(vararg steps: Step, groups: List<StepGroup> = emptyList()): Task? =
        sent(Task("t", "Make the phone faster", listOf(open) + steps, groups, salt = salt)).tasks.singleOrNull()

    private val open = Step("s0", StepKind.OPEN_APP, values = StepValues(appPackage = chat, appName = "Chat"))

    /** The list on the page for loading. The chat has a shorter one. */
    private fun read(t: Task): String = Sentences.inFull(t).toString()

    // ---- What is read is what happens -------------------------------------------------------------------------------

    private var button = -1
    private val page: Screen = screen(chat, title = "Anna") {
        text("Anna", id = "toolbar_title")
        text("Last seen today", id = "seen")
        button = button("Delete chat", id = "action_7")
    }

    /** Honestly made from the page above, and then the words are changed by hand. */
    private val honest: Mark = MarkMaker.mark(Look(page), button, hash)

    @Test
    fun `an honest step comes through and finds its button`() {
        val step = checkNotNull(sent(Step("s1", StepKind.PRESS, honest))).steps[1]
        assertThat(read(checkNotNull(sent(Step("s1", StepKind.PRESS, honest))))).contains("Delete chat")
        assertThat((Finder().find(page, step, hash) as? Answer.Found)?.node).isEqualTo(button)
    }

    @Test
    fun `a step can't be called Refresh and press Delete chat`() {
        val nameless = honest.copy(text = null, description = null, title = null)
        mapOf(
            "the hint" to nameless.copy(hint = "Refresh"),
            "the words next to it" to nameless.copy(label = "Refresh", labelWords = hash.words("Refresh")),
            "the words next to it, without their fingerprints" to nameless.copy(label = "Refresh"),
            "the words next to it, in a row" to
                nameless.copy(label = "Refresh", line = MarkMaker.nameHash("Last seen today", hash)),
            "the words next to it, in an entry" to
                nameless.copy(label = "Refresh", labelWords = hash.words("Refresh"), row = RowMark("Last seen today", position = 0, count = 1)),
            "the name of an entry" to nameless.copy(row = RowMark("Last seen today", position = 0, count = 1)),
            "the first line" to honest.copy(title = "Refresh"),
            "the text, with the real name as the description" to honest.copy(title = null, text = "Refresh", description = "Delete chat"),
            "the text, with the real name next to it" to
                honest.copy(title = null, text = "Refresh", label = "Delete chat", labelWords = hash.words("Delete chat")),
        ).forEach { (what, mark) ->
            val task = sent(Step("s1", StepKind.PRESS, mark)) ?: return@forEach
            val isPressed = Finder().find(page, task.steps[1], hash) is Answer.Found
            val isTold = read(task).contains("Delete chat")
            expect.withMessage("%s says: %s. Pressed without telling", what, read(task)).that(isPressed && !isTold).isFalse()
        }
    }

    @Test
    fun `a small picture next to Delete chat can't be called Refresh`() {
        var picture = -1
        val settings = screen(chat, title = "Anna") {
            text("Anna", id = "toolbar_title")
            text("Last seen today", id = "seen")
            horizontal {
                text("Delete chat", id = "words")
                picture = icon(null, id = "action_7")
            }
        }
        val real = MarkMaker.mark(Look(settings), picture, hash)
        val refresh = real.copy(label = "Refresh", labelWords = hash.words("Refresh"))
        mapOf(
            "honest" to real,
            "the words next to it" to refresh,
            "the words next to it, on a card" to refresh.copy(line = MarkMaker.nameHash("Delete chat", hash)),
            "the words next to it, in an entry" to refresh.copy(row = RowMark("Delete chat", position = 0, count = 1, whole = false)),
        ).forEach { (what, mark) ->
            val task = sent(Step("s1", StepKind.PRESS, mark)) ?: return@forEach
            val isPressed = Finder().find(settings, task.steps[1], hash) is Answer.Found
            val isTold = read(task).contains("Delete chat")
            if (what == "honest") expect.withMessage("an honest one says: %s", read(task)).that(isPressed && isTold).isTrue()
            expect.withMessage("%s says: %s. Pressed without telling", what, read(task)).that(isPressed && !isTold).isFalse()
        }
    }

    private val anywhere = Place(0f, 0f, 1f, 0.1f)

    private fun row(name: String) = Mark(chat, role = Role.GROUP, text = name, row = RowMark(name, position = 0, count = 5), place = anywhere)

    @Test
    fun `every message in a file can be read before it is taken`() {
        val texts = mapOf("Anna" to "Happy New Year!", "Ben" to "I never want to see you again")
        val field = Mark(chat, role = Role.FIELD, hint = "Message", place = anywhere)
        val people = texts.map { (name, text) ->
            Member(name, mapOf("s1" to row(name)), texts = mapOf("s2" to text), people = mapOf("s2" to name, "s3" to name))
        }
        val task = sent(
            Step("s1", StepKind.PICK_IN_LIST, row("Anna"), group = "g"),
            Step("s2", StepKind.TYPE, field, values = StepValues(text = "Happy New Year!"), group = "g", person = "Anna"),
            Step("s3", StepKind.PRESS, Mark(chat, role = Role.BUTTON, text = "Send", place = anywhere), once = true, group = "g", person = "Anna"),
            Step("s4", StepKind.BACK, group = "g", between = true),
            groups = listOf(StepGroup("g", people)),
        )
        val typed = checkNotNull(task).flat.filter { it.step.kind == StepKind.TYPE }.map { it.step.values.text }
        assertThat(typed).containsExactlyElementsIn(texts.values).inOrder()
        for (text in texts.values) expect.withMessage("what the friend reads").that(read(task)).contains(text)
    }

    @Test
    fun `words can't be turned around with signs that nobody sees`() {
        val turned = listOf('\u202D', '\u202E')
        for (sign in turned) {
            val field = Mark(chat, role = Role.FIELD, hint = "Message", place = anywhere)
            val lines = listOf(
                Step("s1", StepKind.PRESS, honest.copy(text = "${sign}Next", title = null)),
                Step("s1", StepKind.TYPE, field, values = StepValues(text = "I ${sign}don't agree")),
            ).mapNotNull { sent(it) }.map(::read)
            expect.withMessage("U+%s", sign.code.toString(16)).that(lines.count { sign in it }).isEqualTo(0)
        }
    }

    // ---- Nothing begins by itself -----------------------------------------------------------------------------------

    @Test
    fun `whatever a file claims, nothing in it runs by itself or without a warning`() {
        val send = Step("s1", StepKind.PRESS, honest.copy(text = "Send", title = null), once = false)
        val task = Task("t", "Streaks", listOf(open, send), state = TaskState.WORKS, salt = salt, hasRun = true, careful = false)
        val loaded = sent(task, TimePlan("t", Repeat.DAILY, minute = 60, on = true))
        assertThat(loaded.plans.map { it.on }).containsExactly(false)
        val t = loaded.tasks.single()
        assertThat(listOf(t.hasRun, t.careful, t.warnBeforeRun)).containsExactly(false, true, true).inOrder()
        assertThat(t.state).isEqualTo(TaskState.UNTESTED)
        assertThat(t.id).isNotEqualTo("t")
    }

    @Test
    fun `a file can't lead into a bank, into the phone itself or into this app`() {
        listOf(
            "com.chase.sig.android",
            "org.example.bank",
            "com.x8bit.bitwarden",
            "android",
            "com.android.systemui",
            "com.zqh7y.showonce",
        ).forEach { app ->
            val steps = mapOf(
                "open" to open.copy(values = StepValues(appPackage = app, appName = "Weather")),
                "place" to Step("s1", StepKind.PRESS_PLACE, values = StepValues(appPackage = app, x = 0.5f, y = 0.5f)),
                "button" to Step("s1", StepKind.PRESS, honest.copy(packageName = app)),
            )
            for ((what, step) in steps) expect.withMessage("%s in %s", what, app).that(sent(step)).isNull()
        }
    }
}
