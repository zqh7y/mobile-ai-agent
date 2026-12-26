package com.zqh7y.showonce.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.data.Bench.Companion.blobForQuery
import com.zqh7y.showonce.data.Bench.Companion.longForQuery
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.crypto.spec.SecretKeySpec

/**
 * Files that another version of the app has written.
 *
 * [Old] has a real file of every version, with its key and with what was in it. When [StoreDatabase.VERSION] is raised, the
 * first test writes the one of the new version and says where to put it.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class OtherVersionsTest {
    @get:Rule
    internal val bench = Bench()

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), StoreDatabase::class.java)

    /** All that can be in a file. */
    @Serializable
    private class Everything(
        val tasks: List<Task>,
        val plans: List<TimePlan>,
        val settings: Settings,
        val tokens: TokenState,
        val runs: List<RunRecord>,
        val messages: Map<String, String>,
        val memory: String?,
    )

    private suspend fun everything(): JsonElement {
        val s = bench.store
        val all = Everything(s.tasks.value, s.plans.value, s.settings.value, s.tokens.value, bench.runs(), bench.messages().associate { "${it.id} at ${it.at}" to it.content }, s.memory())
        return Old.json.encodeToJsonElement(Everything.serializer(), all)
    }

    @Test
    fun `there is a file of every version`() = runBlocking<Unit> {
        val missing = (1..StoreDatabase.VERSION).filter { v -> listOf("db", "key", "json", "words").any { Old.file("$v.$it") == null } }
        assertWithMessage("files of old versions can't be made any more").that(missing - StoreDatabase.VERSION).isEmpty()
        if (missing.isEmpty()) return@runBlocking
        val any = Anything(seed = 10, most = 2, text = { listOf("Send", "Отправить", "שלח", "Anna \"A\"\n", "👋", "").random(it) })
        bench.store.change {
            val tasks = List(3) { n -> generateSequence { any.task("task-$n") }.first(::isFull) }
            tasks.forEach(::keep)
            keep(any.plan("task-1"))
            tasks.forEachIndexed { i, t -> add(any.run(t.id, start = i.toLong())) }
            repeat(3) { put(StoredMessage("message-$it", at = 5, content = "{\"kind\":\"$it\"}", chat = "task-1".takeIf { _ -> it > 0 })) }
            settings { any.settings().copy(noTouch = setOf("com.example.diary"), hiding = setOf("com.example.shy")) }
            tokens { any.tokens() }
            memory("{\"question\":\"which one?\"}")
        }
        val meaning = everything()
        bench.store.close()
        val v = StoreDatabase.VERSION
        val key = checkNotNull(bench.safe.key).encoded.toHexString().encodeToByteArray()
        Old.missing("$v.db" to bench.file.readBytes(), "$v.key" to key, "$v.json" to Old.text(meaning), "$v.words" to Old.text(words))
    }

    @Test
    fun `the file of every version can still be read`() = runBlocking<Unit> {
        for (version in 1..StoreDatabase.VERSION) {
            bench.store.deleteEverything()
            bench.store.close()
            bench.file.parentFile?.mkdirs()
            bench.file.writeBytes(checkNotNull(Old.file("$version.db")))
            bench.safe.key = SecretKeySpec(checkNotNull(Old.file("$version.key")).decodeToString().hexToByteArray(), "AES")
            // Compares the tables with the plan in schemas/ after every way that was taken.
            helper.runMigrationsAndValidate(bench.file.path, StoreDatabase.VERSION, true, *StoreDatabase.ways.toTypedArray()).close()
            assertWithMessage("version $version").that(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
            assertWithMessage("what was in version $version and is different now").that(Old.different("$version.json", everything())).isEmpty()
            assertThat(bench.store.tasks.value.count(::isFull)).isEqualTo(3)
            for (table in Bench.tables) assertWithMessage("$table in version $version").that(bench.count(table)).isGreaterThan(0)
        }
    }

    private val words = Old.words(
        Task.serializer().descriptor,
        TimePlan.serializer().descriptor,
        Settings.serializer().descriptor,
        TokenState.serializer().descriptor,
        RunRecord.serializer().descriptor,
    )

    /** New ones may join, because a new app has a value for them. */
    @Test
    fun `nothing that can stand in an old file was renamed or taken away`() {
        for (version in 1..StoreDatabase.VERSION) assertWithMessage("version $version").that(words).containsAtLeastElementsIn(Old.words("$version.words"))
    }

    private fun isFull(t: Task): Boolean = t.steps.any { it.learned.isNotEmpty() } && t.groups.any { it.members.isNotEmpty() }

    @Test
    fun `an older app doesn't touch the file of a newer one`() = runBlocking<Unit> {
        val task = Task("t", "Task", listOf(Step("s1", StepKind.HOME)))
        bench.keep(task)
        bench.store.close()
        bench.tables { version = StoreDatabase.VERSION + 1 }
        val before = bench.file.readBytes()
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.NOT_NOW))
        assertThat(bench.store.change { keep(task) }).isFalse()
        assertThat(bench.store.tasks.value).isEmpty()
        assertThat(bench.file.readBytes()).isEqualTo(before)
        bench.store.close()
        bench.tables { version = StoreDatabase.VERSION }
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).containsExactly(task)
    }

    @Test
    fun `a task this version doesn't understand is told once and comes back with a version that does`() = runBlocking<Unit> {
        val tasks = List(3) { Task("t$it", "Task $it", listOf(Step("s1", StepKind.HOME))) }
        bench.keep(*tasks.toTypedArray())
        bench.store.change { settings { it.copy(agreedAt = 5) } }
        val good = bench.tables { blobForQuery("SELECT content FROM Step WHERE task = 't1'") }
        write("Step", "content = ? WHERE task = 't1'", StepRow.spot("t1", 0), """{"id":"s1","kind":"FLY"}""")
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE, lostTasks = 1))
        assertThat(bench.store.tasks.value).containsExactly(tasks[0], tasks[2]).inOrder()
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).hasSize(2)
        assertThat(bench.count("Task")).isEqualTo(3)
        bench.store.close()
        bench.tables { execSQL("UPDATE Step SET content = ? WHERE task = 't1'", arrayOf(good)) }
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value).isEqualTo(tasks)
        assertThat(bench.tables { longForQuery("SELECT SUM(reported) FROM Task") }).isEqualTo(0)
    }

    @Test
    fun `what a newer version added is ignored`() = runBlocking<Unit> {
        bench.keep(Task("t", "Task", listOf(Step("s1", StepKind.HOME))))
        bench.store.change { settings { it.copy(agreedAt = 5) } }
        write("Step", "content = ? WHERE task = 't'", StepRow.spot("t", 0), """{"id":"s1","kind":"BACK","colour":{"red":1}}""")
        write("Value", "content = ? WHERE name = 'settings'", ValueRow.spot("settings"), """{"agreedAt":7,"voice":"loud"}""")
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
        assertThat(bench.store.tasks.value.single().steps).containsExactly(Step("s1", StepKind.BACK))
        assertThat(bench.store.settings.value).isEqualTo(Settings(agreedAt = 7))
        // Settings that mean nothing to this version count as lost, so nothing works without a new agreement.
        write("Value", "content = ? WHERE name = 'settings'", ValueRow.spot("settings"), """{"agreedAt":7,"speed":"WARP"}""")
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE, lostSettings = true))
        assertThat(bench.store.settings.value.agreedAt).isEqualTo(0)
        assertThat(bench.restart()).isEqualTo(Opening(Opening.How.FINE))
    }

    private suspend fun write(table: String, where: String, spot: Spot, content: String) {
        val closed = bench.contents().close(Old.json.parseToJsonElement(content), JsonElement.serializer(), spot)
        bench.store.close()
        bench.tables { execSQL("UPDATE $table SET $where", arrayOf(closed)) }
    }
}
