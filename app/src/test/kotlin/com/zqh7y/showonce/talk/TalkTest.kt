package com.zqh7y.showonce.talk

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.MemorySafe
import com.zqh7y.showonce.chat.Body
import com.zqh7y.showonce.chat.Chat
import com.zqh7y.showonce.chat.Chats
import com.zqh7y.showonce.chat.Conversation
import com.zqh7y.showonce.chat.Effect
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.GENERAL
import com.zqh7y.showonce.chat.Text
import com.zqh7y.showonce.chat.World
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.data.StoredMessage
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.tokens.Moment
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.LooperMode
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/** The app is ended and started again, the phone is full, the key is gone: the chat knows it and says it. */
@RunWith(AndroidJUnit4::class)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class TalkTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val safe = MemorySafe()
    private val file = File(app.noBackupFilesDir, "store.db")
    private var now = ZonedDateTime.of(2026, 12, 25, 9, 0, 0, 0, ZoneId.of("Europe/Berlin"))
    private var undoMillis = 600_000L
    private var life = Life()

    /** The app from one start to the next. */
    private inner class Life {
        val scope = CoroutineScope(Dispatchers.Default.limitedParallelism(1))
        val store = Store(app, safe)
        val done = ArrayList<Effect>()
        val talk = Talk(scope, store, ::world, Conversation::on, { line, chat -> Conversation.typed(line, chat) { it.text.name } }, { undoMillis }) { e, _ -> done += e }

        init {
            talk.start()
        }

        private suspend fun world(runs: List<RunRecord>) = World(
            now = now,
            moment = Moment(now.toInstant().toEpochMilli(), 0, 1),
            salt = "s",
            tasks = store.tasks.value,
            plans = store.plans.value,
            runs = runs,
            far = store.running(),
            tokens = store.tokens.value,
            tier = Tier.FREE,
            on = true,
            language = Language.ENGLISH,
            settings = store.settings.value,
        )

        /** What came out of the file, before anything happened. */
        suspend fun read(): Chat = talk.chat.filterNotNull().first()

        /** Everything the chat says, from the top. */
        val said: List<Text> get() = talk.chat.value?.messages.orEmpty().mapNotNull { (it.body as? Body.Said)?.words?.text }
    }

    private fun startAgain() {
        life.scope.cancel()
        life = Life()
    }

    @After
    fun end() = life.scope.cancel()

    private val task = Task("t1", "Morning", emptyList(), state = TaskState.WORKS)

    /** Somebody who has used the app for a while. */
    private suspend fun lives() {
        life.store.change {
            keep(task)
            keep(task.copy(id = "t2", name = "Evening"))
            settings { Settings(agreedAt = 1) }
        }
        life.talk.told(Event.SwitchedOn)
        life.talk.told(Event.Opened)
    }

    /** Somebody else is writing, so we can read but not write. For the app that looks like a full phone. */
    private suspend fun whileFull(what: suspend () -> Unit) = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { other ->
        other.beginTransactionNonExclusive()
        other.execSQL("DELETE FROM Value WHERE name = 'nothing'")
        try {
            what()
        } finally {
            other.endTransaction()
        }
    }

    private fun damage(sql: String) = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.execSQL(sql) }

    @Test
    fun `a full phone is told once, and the whole chat is there after the next start`() = runBlocking<Unit> {
        lives()
        whileFull {
            life.talk.told(Event.Typed("help"))
            life.talk.told(Event.Typed("help"))
        }
        assertThat(life.said.count { it == Text.NOT_SAVED }).isEqualTo(1)
        val before = life.talk.chat.value
        now = now.plusMinutes(1)
        life.talk.told(Event.Typed("help"))
        val after = checkNotNull(life.talk.chat.value)
        assertThat(after.messages.size).isGreaterThan(checkNotNull(before).messages.size)

        startAgain()
        assertThat(life.read().messages).isEqualTo(after.messages)
    }

    @Test
    fun `typing the word on a choice is as good as pressing it`() = runBlocking<Unit> {
        lives()
        life.talk.told(Event.Typed("delete morning"))
        val question = checkNotNull(life.talk.chat.value).messages.last { it.choices.isNotEmpty() }
        assertThat(life.store.tasks.value).hasSize(2)
        life.talk.told(Event.Typed(question.choices.first().word.text.name.lowercase()))
        assertThat(life.store.tasks.value.map { it.name }).containsExactly("Evening")
    }

    @Test
    fun `nothing of a chat that couldn't be saved comes back half`() = runBlocking<Unit> {
        lives()
        val before = checkNotNull(life.talk.chat.value)
        whileFull { life.talk.told(Event.Typed("help")) }
        startAgain()
        assertThat(life.read().messages).isEqualTo(before.messages)
    }

    @Test
    fun `after a start it says which tasks can't be read any more, and only once`() = runBlocking<Unit> {
        lives()
        life.scope.cancel()
        damage("UPDATE Task SET content = x'0102' WHERE id = 't2'")
        startAgain()
        life.talk.told(Event.Opened)
        assertThat(life.said.count { it == Text.LOST_TASKS }).isEqualTo(1)
        assertThat(life.store.tasks.value).containsExactly(task)
        startAgain()
        life.talk.told(Event.Opened)
        assertThat(life.said.count { it == Text.LOST_TASKS }).isEqualTo(1)
    }

    @Test
    fun `without its key the app begins anew, and says why`() = runBlocking<Unit> {
        lives()
        safe.delete()
        startAgain()
        life.talk.told(Event.Opened)
        assertThat(life.said.first()).isEqualTo(Text.LOST_ALL)
        assertThat(life.store.tasks.value).isEmpty()
        assertThat(life.said).contains(Text.HELLO)
    }

    @Test
    fun `a run that broke off is told once, and its note goes away`() = runBlocking<Unit> {
        lives()
        val far = SoFar("t1", at = 0, steps = 3, millis = 9_000, sent = setOf("s1/0", "s1/1"))
        life.store.change { running(far) }
        startAgain()
        now = now.plusMinutes(5)
        life.talk.told(Event.SwitchedOn)
        assertThat(life.said).contains(Text.CUT_SHORT)
        assertThat(life.store.running()).isNull()
        startAgain()
        now = now.plusMinutes(5)
        life.talk.told(Event.SwitchedOn)
        assertThat(life.said.count { it == Text.CUT_SHORT }).isEqualTo(1)
    }

    @Test
    fun `when the phone is full, the note stays until the end of the run is written down`() = runBlocking<Unit> {
        lives()
        life.store.change { running(SoFar("t1", at = 0, steps = 3, millis = 9_000, sent = setOf("s1/0"))) }
        startAgain()
        now = now.plusMinutes(5)
        life.read()
        whileFull { life.talk.told(Event.SwitchedOn) }
        startAgain()
        now = now.plusMinutes(5)
        life.talk.told(Event.SwitchedOn)
        assertThat(life.said).contains(Text.CUT_SHORT)
        assertThat(life.store.running()).isNull()
    }

    // ---- A chat for every task --------------------------------------------------------------------------------------

    private fun texts(chat: String) = Chats.messages(checkNotNull(life.talk.chat.value), chat).mapNotNull { (it.body as? Body.Said)?.words?.text }

    @Test
    fun `every message comes back in its chat, and the open one is open`() = runBlocking<Unit> {
        lives()
        life.talk.told(Event.Typed("steps of morning"))
        val before = checkNotNull(life.talk.chat.value)
        assertThat(before.memory.open).isEqualTo("t1")
        startAgain()
        assertThat(life.read()).isEqualTo(before)
    }

    @Test
    fun `messages from the time of one chat find their chats once, whatever happens in between`() = runBlocking<Unit> {
        lives()
        life.talk.told(Event.Typed("steps of morning"))
        val all = checkNotNull(life.talk.chat.value).messages
        life.scope.cancel()
        // As the version before wrote them: without a chat, neither outside nor inside.
        life.store.change {
            for (m in all) put(StoredMessage("${m.id}", m.at, Json.encodeToString(m.copy(chat = GENERAL))))
        }
        startAgain()
        assertThat(life.read().messages).isEqualTo(Chats.sorted(all, life.store.tasks.value))
        assertThat(texts("t1")).contains(Text.STEPS_OF)
        assertThat(life.store.messagesWithoutChat()).isEmpty()
        val after = life.read().messages
        startAgain()
        assertThat(life.read().messages).isEqualTo(after)
    }

    // ---- Deleting and undo ------------------------------------------------------------------------------------------

    private suspend fun delete() {
        life.store.change { keep(TimePlan("t1", Repeat.DAILY, minute = 480)) }
        life.talk.told(Event.Typed("steps of morning"))
        life.talk.told(Event.DeletedChat("t1"))
    }

    /** What the file says, with its key. */
    private suspend fun file(): String = life.store.tasks.value.toString() + life.store.messages(1_000).first().map { it.content } + life.store.memory()

    @Test
    fun `undo brings the task, its time and its chat back into the file`() = runBlocking<Unit> {
        lives()
        delete()
        assertThat(life.store.tasks.value.map { it.id }).containsExactly("t2")
        assertThat(life.store.plans.value).isEmpty()
        assertThat(life.talk.undo.value?.name).isEqualTo("Morning")
        life.talk.takeBack()
        life.talk.told(Event.OpenedChat("t1"))
        assertThat(life.talk.undo.value).isNull()
        startAgain()
        assertThat(life.read().memory.deleted).isNull()
        assertThat(life.store.tasks.value.map { it.name }).containsExactly("Morning", "Evening").inOrder()
        assertThat(life.store.plans.value.single().taskId).isEqualTo("t1")
        assertThat(texts("t1")).contains(Text.STEPS_OF)
    }

    @Test
    fun `typing it is as good as pressing undo`() = runBlocking<Unit> {
        for (typed in listOf("undo", "верни")) {
            lives()
            delete()
            life.talk.told(Event.Typed(typed))
            assertWithMessage(typed).that(life.store.tasks.value.map { it.name }).containsExactly("Morning", "Evening").inOrder()
            assertThat(life.store.plans.value.single().taskId).isEqualTo("t1")
            assertThat(life.talk.undo.value).isNull()
            assertThat(texts("t1").last()).isEqualTo(Text.BROUGHT_BACK)
            startAgain()
        }
    }

    @Test
    fun `after a new start nobody can bring it back, and nothing says what it was called`() = runBlocking<Unit> {
        lives()
        delete()
        startAgain()
        life.talk.told(Event.OpenedChat(GENERAL))
        assertThat(life.talk.undo.value).isNull()
        assertThat(file()).doesNotContain("Morning")
        assertThat(file()).doesNotContain("t1")
    }

    @Test
    fun `whoever leaves, waits or deletes something else can't undo any more`() = runBlocking<Unit> {
        lives()
        delete()
        life.talk.letGo()
        life.talk.told(Event.OpenedChat(GENERAL))
        assertThat(life.talk.undo.value).isNull()
        assertThat(file()).doesNotContain("Morning")

        undoMillis = 50
        startAgain()
        life.talk.told(Event.DeletedChat("t2"))
        withTimeout(10_000) { life.talk.undo.first { it == null } }
        assertThat(file()).doesNotContain("Evening")
    }
}
