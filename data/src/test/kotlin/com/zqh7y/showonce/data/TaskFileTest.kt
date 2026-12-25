package com.zqh7y.showonce.data

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Direction
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Neighbour
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import kotlin.random.Random

class TaskFileTest {
    private val password = "correct horse"
    private val distrust = Distrust(MadeUpShow.OWN, MadeUpShow::appName)

    /** Few rounds, because nobody attacks these files. */
    private val files = file()

    private val tasks = List(60) { seed -> MadeUpShow(seed).run { used(task()) } }
    private val plans = tasks.filterIndexed { i, _ -> i % 3 == 0 }.mapIndexed { i, t ->
        when (i % 3) {
            0 -> TimePlan(t.id, Repeat.DAILY, minute = i, from = 5, handled = "2026-12-24")
            1 -> TimePlan(t.id, Repeat.DAYS, minute = i, days = setOf(1, 7))
            else -> TimePlan(t.id, Repeat.ONCE, minute = i, date = "2027-01-01")
        }
    }

    private fun file(patience: Long = 60_000, appName: (String) -> String? = MadeUpShow::appName) = TaskFile(MadeUpShow.OWN, appName, Dispatchers.Default, rounds = 2, patience)

    private fun save(tasks: List<Task>, plans: List<TimePlan> = emptyList()): Saved = checkNotNull(runBlocking { files.save(tasks, plans, password) })

    private fun load(from: InputStream, password: String = this.password): Loaded = runBlocking { files.load(from, password, now = 7) }

    private fun load(file: ByteArray, password: String = this.password): Loaded = load(ByteArrayInputStream(file), password)

    private fun loaded(file: ByteArray): Loaded.Fine = load(file) as Loaded.Fine

    private fun pack(text: String): ByteArray = ByteArrayOutputStream().also { out -> DeflaterOutputStream(out).use { it.write(text.encodeToByteArray()) } }.toByteArray()

    /** A file that somebody made who knows the password. */
    private fun file(contents: ByteArray): ByteArray = LockedFile.close(contents, password, rounds = 1)

    private fun contents(file: ByteArray): String =
        InflaterInputStream(ByteArrayInputStream((LockedFile.open(file, password) as LockedFile.Opened.Fine).contents)).readBytes().decodeToString()

    private fun List<Task>.withoutIds() = map { it.copy(id = "") }

    // ---- There and back ---------------------------------------------------------------------------------------------

    @Test
    fun `all tasks come back, with their times switched off`() {
        val saved = save(tasks, plans)
        assertThat(saved.leftOut).isEqualTo(0)
        val new = loaded(saved.bytes)
        assertThat(new.leftOut).isEqualTo(0)
        assertThat(new.tasks.withoutIds()).isEqualTo(tasks.map { checkNotNull(distrust.task(it, now = 7)) }.withoutIds())
        assertThat(new.tasks.map { it.name }).isEqualTo(tasks.map { it.name })
        val ids = new.tasks.map { it.id }
        assertThat(ids.toSet()).hasSize(60)
        assertThat(ids).containsNoneIn(tasks.map { it.id })
        assertThat(new.plans).isEqualTo(plans.map { p -> p.copy(taskId = ids[tasks.indexOfFirst { it.id == p.taskId }], on = false, from = 0, handled = null) })
        // And from there to the next phone.
        val next = loaded(save(new.tasks, new.plans).bytes)
        assertThat(next.tasks.withoutIds()).isEqualTo(new.tasks.withoutIds())
        assertThat(next.plans.map { it.minute }).isEqualTo(plans.map { it.minute })
    }

    @Test
    fun `every letter comes back`() {
        val all = List(300) { Anything.strangeText(Random(it)) }.distinct() + listOf("\uD83D", "\uDC4B\uD83D", "\u0000", "\\uD83D", "👋")
        val texts = all.map { Task("t", "x", listOf(Step("s", StepKind.TYPE, field(), values = StepValues(text = it)))) }
        val back = texts.chunked(200).flatMap { loaded(save(it).bytes).tasks }
        assertThat(back.map { it.steps.single().values.text }).isEqualTo(all)
    }

    private fun field() = Mark("com.example.chat", role = Role.FIELD, hint = "Message", place = Place(0f, 0f, 1f, 1f))

    @Test
    fun `a file without tasks is a file, too`() {
        val saved = save(emptyList())
        assertThat(saved.leftOut).isEqualTo(0)
        assertThat(loaded(saved.bytes).tasks).isEmpty()
    }

    @Test
    fun `without the password there is nothing`() {
        val saved = save(tasks.take(3))
        for (wrong in listOf("", "Correct horse", "correct horse ")) assertThat(load(saved.bytes, wrong)).isEqualTo(Loaded.WrongPassword)
        assertThat(runCatching { runBlocking { files.save(tasks, plans, "") } }.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
    }

    // ---- Nobody can read it, and nobody repeats it ------------------------------------------------------------------

    /** All other tests here are in a hurry. */
    @Test
    fun `a file for people is closed the strong way`() {
        val saved = checkNotNull(runBlocking { TaskFile(MadeUpShow.OWN, MadeUpShow::appName).save(tasks.take(1), emptyList(), password) })
        assertThat(ByteBuffer.wrap(saved.bytes).getInt(9)).isEqualTo(600_000)
        assertThat(loaded(saved.bytes).tasks).hasSize(1)
    }

    @Test
    fun `no name and no text can be found in the file, and none in what is thrown or told`() {
        val word = "Zebrafink"
        val m = Mark("com.example.$word", role = Role.BUTTON, text = word, viewId = word, place = Place(0f, 0f, 1f, 1f))
        val task = Task(word, word, listOf(Step(word, StepKind.PRESS, m), Step("s", StepKind.TYPE, field(), values = StepValues(text = word), person = word)), salt = word)
        val saved = save(List(20) { task })
        assertThat(contents(saved.bytes)).contains(word)
        val file = saved.bytes.toString(Charsets.ISO_8859_1)
        for (writing in listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            for (secret in listOf(word, "steps", "PRESS", password)) assertThat(file).doesNotContain(secret.toByteArray(writing).toString(Charsets.ISO_8859_1))
        }
        val new = loaded(saved.bytes)
        assertThat(new.tasks.first().name).isEqualTo(word)
        val broken = file(pack(contents(saved.bytes).replaceFirst("PRESS", word)))
        for (said in listOf(saved, new, load(saved.bytes, word), load(broken), load(file(pack(word))))) assertThat("$said").doesNotContain(word)
        assertThat(load(broken)).isEqualTo(Loaded.Broken)
    }

    // ---- Broken and harmful files -----------------------------------------------------------------------------------

    @Test
    fun `whatever the bytes are, there is an answer`() {
        val random = Random(1)
        val good = save(tasks.take(2)).bytes
        val answers = HashMap<Loaded, Int>()
        fun ask(file: ByteArray) = load(file).also { a -> if (a !is Loaded.Fine) answers.merge(a, 1, Int::plus) }
        repeat(1_500) { ask(random.nextBytes(random.nextInt(2_000))) }
        repeat(1_500) {
            // Bytes, and also whole parts from somewhere else.
            val changed = good.copyOf(if (random.nextInt(4) == 0) random.nextInt(good.size) else good.size)
            repeat(random.nextInt(1, 5)) {
                // More often at the beginning, because every byte means something there.
                val at = random.nextInt(if (random.nextInt(4) == 0) 41 else good.size)
                if (at < changed.size) changed[at] = random.nextInt().toByte()
            }
            // Once in a while the same byte comes out.
            if (!changed.contentEquals(good)) assertThat(ask(changed)).isEqualTo(if (isFromLater(changed)) Loaded.Newer else Loaded.Broken)
        }
        // The password is right, but there is nonsense inside.
        repeat(500) { assertThat(ask(file(random.nextBytes(random.nextInt(500))))).isEqualTo(Loaded.Broken) }
        assertThat(answers.keys).containsExactly(Loaded.Broken, Loaded.Newer)
    }

    private fun isFromLater(file: ByteArray): Boolean =
        file.size > 8 && file.decodeToString(0, 8) == "TASKFILE" && file[8].toInt() and 255 > LockedFile.VERSION

    @Test
    fun `a file from a newer version says so, and nothing else of it is looked at`() {
        val good = save(tasks.take(1)).bytes
        for (version in listOf(LockedFile.VERSION + 1, 127, 128, 255)) {
            val newer = good.copyOf().also { it[8] = version.toByte() }
            for (any in listOf(password, "wrong", "")) assertWithMessage("version $version").that(load(newer, any)).isEqualTo(Loaded.Newer)
            // Nine bytes are read, so no password can be tried. And that it could be much too big doesn't matter.
            val endless = Endless(newer.copyOf(9))
            assertWithMessage("version $version").that(load(endless)).isEqualTo(Loaded.Newer)
            assertThat(endless.read).isEqualTo(9)
            // The beginning has to be there, and it has to be ours.
            assertThat(load(newer.copyOf(8))).isEqualTo(Loaded.Broken)
            for (at in 0 until 8) assertThat(load(newer.copyOf().also { it[at]++ })).isEqualTo(Loaded.Broken)
        }
        assertThat(load(good.copyOf().also { it[8] = 0 })).isEqualTo(Loaded.Broken)
        assertThat(load(good)).isInstanceOf(Loaded.Fine::class.java)
    }

    @Test
    fun `whatever somebody writes into a file, it is an answer or a careful task`() {
        val random = Random(2)
        val good = Json.parseToJsonElement(contents(save(tasks.take(6), plans).bytes))
        val pieces = ArrayList<JsonElement>()
        fun collect(e: JsonElement) {
            pieces += e
            if (e is JsonArray) e.forEach(::collect)
            if (e is JsonObject) e.values.forEach(::collect)
        }
        collect(good)
        pieces += listOf(JsonNull, JsonPrimitive(-1), JsonPrimitive(Long.MAX_VALUE), JsonPrimitive(""), JsonPrimitive("1e999"), JsonPrimitive("NaN"), JsonPrimitive(true), JsonArray(emptyList()))

        /** Something in there becomes something else that could also stand in such a file. */
        fun change(e: JsonElement, left: Int): JsonElement = when {
            left == 0 || e is JsonPrimitive -> pieces.random(random).let { p -> if (e is JsonPrimitive) (p as? JsonPrimitive ?: e) else p }

            e is JsonArray && e.isNotEmpty() -> random.nextInt(e.size).let { i ->
                when (random.nextInt(6)) {
                    0 -> JsonArray(e + e[i])
                    1 -> JsonArray(e.filterIndexed { k, _ -> k != i })
                    else -> JsonArray(e.mapIndexed { k, x -> if (k == i) change(x, left - 1) else x })
                }
            }

            e is JsonObject && e.isNotEmpty() -> e.keys.random(random).let { k ->
                if (random.nextInt(8) == 0) JsonObject(e - k) else JsonObject(e + (k to change(e.getValue(k), left - 1)))
            }

            else -> pieces.random(random)
        }
        var fine = 0
        var broken = 0
        repeat(1_500) {
            var e = good
            repeat(random.nextInt(1, 4)) { e = change(e, left = random.nextInt(3, 12)) }
            when (val answer = load(file(pack(e.toString())))) {
                is Loaded.Fine -> {
                    fine++
                    assertThat(answer.tasks.all { t -> t.careful && t.state == TaskState.UNTESTED }).isTrue()
                    assertThat(answer.plans.none { it.on }).isTrue()
                    assertThat(answer.tasks.map { it.id }).containsAtLeastElementsIn(answer.plans.map { it.taskId })
                }

                else -> broken++.also { assertThat(answer).isEqualTo(Loaded.Broken) }
            }
        }
        assertWithMessage("$fine fine, $broken broken").that(minOf(fine, broken)).isGreaterThan(200)
    }

    @Test
    fun `it doesn't guess what is meant`() {
        val good = contents(save(tasks.take(1)).bytes)
        assertThat(load(file(pack(good)))).isInstanceOf(Loaded.Fine::class.java)
        val others = listOf(
            "", " ", "null", "{}", "[null]", "[{}]", "[[]]", good.dropLast(1), "$good,", good + good, "$good//", good.removePrefix("["),
            good.replaceFirst("{", "{\"new\":1,"), good.replaceFirst("\"name\"", "name"), good.replaceFirst("\"name\"", "\"called\""),
        )
        for (o in others) assertWithMessage(o.take(100)).that(load(file(pack(o)))).isEqualTo(Loaded.Broken)
        // Not packed at all.
        assertThat(load(file(good.encodeToByteArray()))).isEqualTo(Loaded.Broken)
        assertThat(load(file(pack(good).dropLast(20).toByteArray()))).isEqualTo(Loaded.Broken)
    }

    private fun packed(times: Int, start: String, again: String): ByteArray {
        val part = again.repeat(100_000 / again.length).encodeToByteArray()
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out).use { d ->
            d.write(start.encodeToByteArray())
            repeat(times) { d.write(part) }
        }
        return out.toByteArray()
    }

    @Test(timeout = 120_000)
    fun `a small file that unpacks to something huge is broken`() {
        val bombs = mapOf(
            "spaces" to packed(1_000, "[", " "),
            "one text" to packed(1_000, "[{\"task\":{\"id\":\"", "a"),
            "brackets" to packed(1_000, "", "["),
            "empty tasks" to packed(1_000, "[", "{\"task\":{\"id\":\"\",\"name\":\"\",\"steps\":[]}},"),
            "numbers" to packed(1_000, "[{\"task\":{\"id\":\"\",\"name\":\"\",\"steps\":[{\"id\":\"\",\"kind\":\"PRESS\",\"expected\":{\"screen\":{\"ids\":[", "1,"),
        )
        for ((what, bomb) in bombs) {
            assertWithMessage(what).that(bomb.size).isLessThan(TaskFile.MOST_BYTES)
            assertWithMessage(what).that(load(file(bomb))).isEqualTo(Loaded.Broken)
        }
    }

    /** Counts what is taken out of it. */
    private class Endless(private val head: ByteArray) : InputStream() {
        var read = 0L

        override fun read(): Int = (head.getOrNull(read.toInt()) ?: 7).toInt() and 255.also { read++ }

        override fun read(to: ByteArray, at: Int, most: Int): Int = most.also { for (i in 0 until most) to[at + i] = read().toByte() }
    }

    @Test(timeout = 60_000)
    fun `a file that is too big isn't read to its end`() {
        for (head in listOf(ByteArray(0), save(tasks.take(1)).bytes)) {
            val endless = Endless(head)
            assertThat(load(endless)).isEqualTo(Loaded.Broken)
            assertThat(endless.read).isEqualTo(TaskFile.MOST_BYTES + 1L)
        }
        val most = file(Random(1).nextBytes(TaskFile.MOST_BYTES - LockedFile.FRAME_BYTES))
        assertThat(most.size).isEqualTo(TaskFile.MOST_BYTES)
        assertThat(load(most, "wrong")).isEqualTo(Loaded.WrongPassword)
        assertThat(load(file(ByteArray(TaskFile.MOST_BYTES - LockedFile.FRAME_BYTES + 1)), "wrong")).isEqualTo(Loaded.Broken)
    }

    @Test(timeout = 60_000)
    fun `a file may be so big, and not one bit bigger`() {
        fun bytes(n: Int) = file(pack("[" + " ".repeat(n - 2) + "]"))
        assertThat(load(bytes(TaskFile.MOST_UNPACKED))).isInstanceOf(Loaded.Fine::class.java)
        assertThat(load(bytes(TaskFile.MOST_UNPACKED + 1))).isEqualTo(Loaded.Broken)
        val one = contents(save(listOf(Task("t", "NAME", listOf(Step("s1", StepKind.HOME))))).bytes)
        fun commas(n: Int) = file(pack(one.replace("NAME", ",".repeat(n - one.count { it == ',' }))))
        assertThat(load(commas(TaskFile.MOST_COMMAS))).isInstanceOf(Loaded.Fine::class.java)
        assertThat(load(commas(TaskFile.MOST_COMMAS + 1))).isEqualTo(Loaded.Broken)
    }

    @Test(timeout = 60_000)
    fun `another app that hands over the file can do whatever it wants`() {
        val good = save(tasks.take(1)).bytes
        for (trouble in listOf(IOException("Zebrafink"), SecurityException("Zebrafink"), IllegalStateException("Zebrafink"), NullPointerException())) {
            val breaks = object : InputStream() {
                private val start = ByteArrayInputStream(good, 0, 100)

                override fun read(): Int = start.read().also { if (it < 0) throw trouble }
            }
            assertThat(load(breaks)).isEqualTo(Loaded.Broken)
        }
        val saysNothing = object : InputStream() {
            override fun read(): Int = 0

            override fun read(to: ByteArray, at: Int, most: Int): Int = 0
        }
        assertThat(load(saysNothing)).isEqualTo(Loaded.Broken)
        // Small bites are fine.
        val slow = object : InputStream() {
            private val all = ByteArrayInputStream(good)

            override fun read(): Int = all.read()

            override fun read(to: ByteArray, at: Int, most: Int): Int = all.read(to, at, minOf(most, 7))
        }
        assertThat(load(slow)).isInstanceOf(Loaded.Fine::class.java)
    }

    @Test
    fun `whoever stops waiting gets no answer`() = runBlocking<Unit> {
        val good = save(tasks).bytes
        var asked = 0
        var answer: Loaded? = null
        lateinit var job: Job
        val impatient = file {
            asked++
            job.cancel()
            null
        }
        job = launch(Dispatchers.Default, CoroutineStart.LAZY) { answer = impatient.load(ByteArrayInputStream(good), password, 7) }
        job.join()
        assertThat(answer).isNull()
        assertThat(asked).isIn(1..2)
    }

    @Test
    fun `a file full of long names doesn't keep the phone busy`() {
        val name = List(1_000) { listOf("next", "weather", "a").random(Random(it)) }.joinToString(" ")
        val m = Mark("com.example.chat", role = Role.BUTTON, text = name, description = "$name.", hint = "$name!", label = "$name?", place = Place(0f, 0f, 1f, 1f))
        // One task is enough: it doesn't wait for the end of one.
        val bytes = save(listOf(Task("t", "Task", List(20) { Step("s$it", StepKind.PRESS, m) }))).bytes
        assertThat(runBlocking { file(patience = 20).load(ByteArrayInputStream(bytes), password, now = 7) }).isEqualTo(Loaded.Broken)
        assertThat(load(bytes)).isInstanceOf(Loaded.Fine::class.java)
    }

    // ---- Too much ---------------------------------------------------------------------------------------------------

    @Test
    fun `there are at most 200 tasks in a file`() {
        val small = Task("t", "Task", listOf(Step("s1", StepKind.HOME)))
        val many = List(205) { small.copy(id = "t$it", name = "Task $it") }
        val saved = save(many, many.map { TimePlan(it.id, Repeat.DAILY, minute = 1) })
        assertThat(saved.leftOut).isEqualTo(5)
        assertThat(loaded(saved.bytes).tasks.map { it.name }).isEqualTo(many.take(200).map { it.name })
        assertThat(loaded(saved.bytes).plans).hasSize(200)
        val one = contents(save(listOf(small)).bytes).removeSurrounding("[", "]")
        assertThat(loaded(file(pack(List(200) { one }.joinToString(",", "[", "]")))).tasks).hasSize(200)
        assertThat(load(file(pack(List(201) { one }.joinToString(",", "[", "]"))))).isEqualTo(Loaded.Broken)
    }

    @Test
    fun `what doesn't fit doesn't keep the others out`() {
        val random = Random(3)
        fun novel(
            i: Int,
        ) = Task("novel $i", "Novel $i", List(60) { s -> Step("s$s", StepKind.TYPE, field(), values = StepValues(text = List(4_000) { random.nextInt(0x4E00, 0x9FFF).toChar() }.joinToString(""))) })
        val all = List(16) { novel(it) } + tasks
        val saved = save(all)
        assertThat(saved.bytes.size).isAtMost(TaskFile.MOST_BYTES)
        assertThat(saved.leftOut).isIn(1..15)
        val new = loaded(saved.bytes)
        assertThat(new.leftOut).isEqualTo(0)
        assertThat(new.tasks.size + saved.leftOut).isEqualTo(all.size)
        assertThat(new.tasks.map { it.name }).containsAtLeastElementsIn(tasks.map { it.name })
    }

    @Test
    fun `what is written can also be read, however much it is`() {
        fun task(m: Mark, steps: Int) = Task("t", "Task", List(steps) { Step("s$it", StepKind.TYPE, m, values = StepValues(text = "hello")) })
        val twoMegabytes = field().copy(scopes = List(100) { "a".repeat(20_000) })
        val tenThousandNumbers = field().copy(neighbours = List(100) { Neighbour(Direction.LEFT, List(100) { 1 }) })
        for (all in listOf(
            // Every one of the three would fit in alone.
            List(3) { task(twoMegabytes, steps = 4) },
            List(3) { task(tenThousandNumbers, steps = 40) },
            // The first one is too much for any file.
            listOf(task(twoMegabytes, steps = 11)) + tasks.take(2),
        )) {
            val saved = save(all)
            assertThat(saved.leftOut).isEqualTo(1)
            assertThat(loaded(saved.bytes).tasks).hasSize(2)
        }
    }

    @Test
    fun `odd tasks are counted, on the way out and on the way in`() {
        val odd = listOf(
            tasks[0].copy(steps = List(81) { Step("s", StepKind.HOME) }),
            tasks[0].copy(steps = listOf(Step("s", StepKind.PRESS, field().copy(place = Place(Float.NaN, 0f, 1f, 1f))))),
            tasks[0].copy(steps = listOf(Step("s", StepKind.OPEN_APP, values = StepValues(appPackage = MadeUpShow.OWN)))),
        )
        val saved = save(tasks.take(5) + odd + tasks.drop(5))
        assertThat(saved.leftOut).isEqualTo(3)
        assertThat(loaded(saved.bytes).tasks.map { it.name }).isEqualTo(tasks.map { it.name })
        // Somebody wrote the package of a bank into a file.
        val bank = contents(save(tasks.take(5)).bytes).let { it.replaceFirst(Regex("\"packageName\":\"[^\"]*\""), "\"packageName\":\"com.example.bank\"") }
        val new = loaded(file(pack(bank)))
        assertThat(new.leftOut).isEqualTo(1)
        assertThat(new.tasks).hasSize(4)
    }

    // ---- Other versions ---------------------------------------------------------------------------------------------

    /** Everything that comes out of a file, apart from the new ids. */
    @Serializable
    private class Meaning(val tasks: List<Task>, val plans: Map<Int, TimePlan>)

    private fun meaning(l: Loaded): JsonElement {
        l as Loaded.Fine
        assertThat(l.leftOut).isEqualTo(0)
        val plans = l.plans.associate { p -> l.tasks.indexOfFirst { it.id == p.taskId } to p.copy(taskId = "") }
        return Old.json.encodeToJsonElement(Meaning.serializer(), Meaning(l.tasks.withoutIds(), plans))
    }

    /** An older app stumbles over whatever it doesn't know. Only a higher version makes it say "update me" and not "this is damaged". */
    @Test
    fun `nothing new comes into the file without a new version`() {
        val v = LockedFile.VERSION.toInt()
        val words = Old.words(TaskFile.Entry.serializer().descriptor)
        for (version in 1 until v) assertWithMessage("files of version $version").that(words).containsAtLeastElementsIn(Old.words("tasks-$version.words"))
        val what = "Raise LockedFile.VERSION. Or, as long as nobody has files of version $v, delete tasks-$v.* and let the next test write new ones."
        assertWithMessage(what).that(words).containsExactlyElementsIn(Old.words("tasks-$v.words"))
    }

    /** When the format changes, [LockedFile.VERSION] goes up, and this test writes an example of the new one. */
    @Test
    fun `the file of every version can still be loaded`() {
        val real = TaskFile(MadeUpShow.OWN, MadeUpShow::appName)
        val v = LockedFile.VERSION.toInt()
        if (Old.file("tasks-$v.file") == null) {
            val full = (50..99).map { MadeUpShow(it).run { used(everything()) } }.first { t -> t.groups.any { it.members.size > 1 } }
            val all = listOf(full.copy(name = "Доброе утро, ${full.name} 👋"), MadeUpShow(1).task(things = 1), MadeUpShow(2).task(things = 1))
            val saved = checkNotNull(runBlocking { real.save(all, plans.take(3).zip(all) { p, t -> p.copy(taskId = t.id) }, "caf\u00E9 and שלום") })
            val now = runBlocking { real.load(ByteArrayInputStream(saved.bytes), "caf\u00E9 and שלום", now = 7) }
            Old.missing("tasks-$v.file" to saved.bytes, "tasks-$v.json" to Old.text(meaning(now)), "tasks-$v.words" to Old.text(Old.words(TaskFile.Entry.serializer().descriptor)))
        }
        for (version in 1..v) {
            val file = checkNotNull(Old.file("tasks-$version.file"))
            assertThat(file[8].toInt()).isEqualTo(version)
            assertThat(ByteBuffer.wrap(file).getInt(9)).isAtLeast(600_000)
            // The same password from another keyboard.
            val now = runBlocking { real.load(ByteArrayInputStream(file), "cafe\u0301 and שלום", now = 7) }
            assertWithMessage("what was in version $version and is different now").that(Old.different("tasks-$version.json", meaning(now))).isEmpty()
            now as Loaded.Fine
            assertThat(now.plans.map { it.repeat }).containsExactly(Repeat.DAILY, Repeat.DAYS, Repeat.ONCE).inOrder()
            assertThat(now.tasks.flatMap { t -> t.steps.map { it.kind } }.toSet().size).isAtLeast(11)
            assertThat(now.tasks.any { t -> t.groups.any { it.members.size > 1 } }).isTrue()
        }
    }
}
