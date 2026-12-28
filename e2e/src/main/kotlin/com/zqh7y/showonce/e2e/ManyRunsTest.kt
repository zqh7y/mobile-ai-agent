package com.zqh7y.showonce.e2e

import android.os.Debug
import android.os.Process
import android.os.SystemClock
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.model.Task
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Two hundred runs in a row. Three presses each, and every tenth run writes a message to a friend. The
 * practice app tells what was pressed, Android tells what our app holds: memory, windows, threads, files.
 *
 * `-e times 20` ends it sooner, `-e every 5` counts more often.
 */
class ManyRunsTest {
    private val times = Phone.args.getString("times", "200").toInt()
    private val every = Phone.args.getString("every", "10").toInt()

    /** Writes down who holds which piece of memory (`native=1`, only through phoneTest). */
    private val tracks = Phone.args.getString("native") == "1"

    /** Saves everything on the heap early and at the end (`heap=1`), to see what is still held after a run. */
    private val dumps = Phone.args.getString("heap") == "1"
    private val out = File(Phone.results, "many-runs.jsonl")
    private val began = System.currentTimeMillis()

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    /** A task, and what the practice app wrote down when it was shown by hand. */
    private class Known(val screen: String, val task: Task, val did: List<String>)

    /** What our process holds after so many runs. */
    private class Count(val run: Int, val memory: Phone.Memory, val threads: List<String>, val files: List<String>, val onTop: List<String>, val driver: Int)

    @Test
    fun inARow() {
        val tabs = learns("tabs", "tabs.week", "tabs.saved", "tabs.today")
        val message = learns("chat", "people.row.anna", "chat.field=hey", "chat.send", "chat.back")
        val pid = Process.myPid()
        val counts = arrayListOf(count(0))
        val wrong = ArrayList<String>()
        opens(tabs)
        for (i in 1..times) {
            val isMessage = i % every == 0
            val t = if (isMessage) message else tabs
            // The list of chats changes with every message, so that page begins anew.
            if (isMessage) opens(message)
            val from = SystemClock.uptimeMillis()
            val how = play(t)
            say(JSONObject().put("run", i).put("task", t.screen).put("millis", SystemClock.uptimeMillis() - from).put("wrong", how ?: ""))
            if (how != null) {
                wrong += "run $i: $how"
                Phone.picture("many-runs-$i")
                // The next one shall not suffer from it.
                if (!isMessage) opens(tabs)
            }
            if (isMessage) counts += count(i)
            if (isMessage && i < times) opens(tabs)
        }
        if (times % every != 0) counts += count(times)
        judge(counts, wrong, pid)
    }

    private fun opens(t: Known) {
        Gym.open(t.screen)
        Gym.quietPage()
    }

    private fun learns(screen: String, vararg way: String): Known {
        Gym.open(screen)
        Gym.quietPage()
        Gym.forget()
        OurApp.show()
        way.forEach(Hand::press)
        val task = OurApp.done(screen)
        val did = did()
        check(did.isNotEmpty()) { "nothing was pressed by hand" }
        return Known(screen, task, did)
    }

    /** What was pressed and sent, without the fields: a finger has to press them, our app may write into them at once. */
    private fun did(): List<String> = Gym.truth().filter { it.kind in setOf("press", "hold", "sent") && "field" !in "${it.id}" }.map { "${it.kind} ${it.id}" }

    /** @return what went wrong, or null. */
    private fun play(t: Known): String? {
        Gym.forget()
        val r = try {
            OurApp.run(t.task, seconds = 180, asks = false)
        } catch (e: IllegalStateException) {
            return "trouble: ${e.message?.take(300)}, pressed ${did()}"
        }
        // The last line may still be on its way, and one press too many as well.
        Phone.until(5_000) { did().size >= t.did.size }
        SystemClock.sleep(500)
        val did = did()
        return when {
            r is RunResult.Done && (did == t.did || openedOnce(did) == t.did) -> null
            did.size != did.distinct().size -> "pressed twice: $did, $r".take(500)
            else -> "$did instead of ${t.did}, asked ${OurApp.asked}, $r".take(500)
        }
    }

    /** It may go back from the chat, look for a second person with this name and open the same chat again. */
    private fun openedOnce(did: List<String>) = did.filterIndexed { i, it -> !it.startsWith("press people.row.") || i == 0 || did[i - 1] != it }

    private fun count(run: Int): Count {
        // The bar is taken down on the main thread after the run has ended.
        Phone.until(5_000) { Phone.oursOnTop().isEmpty() }
        val threads = File("/proc/self/task").listFiles().orEmpty().mapNotNull { t -> runCatching { File(t, "comm").readText().trim() }.getOrNull() }
        val files = File("/proc/self/fd").listFiles().orEmpty()
            .mapNotNull { f -> runCatching { Files.readSymbolicLink(f.toPath()).toString().replace(Regex("\\d+"), "#") }.getOrNull() }
        val memory = Phone.memory()
        val c = Count(run, memory, threads, files, Phone.oursOnTop(), if (tracks) driverKb(run) else 0)
        if (dumps && (run == EARLY || run == times)) Debug.dumpHprofData(File(Phone.results, "heap-$run.hprof").path)
        say(
            JSONObject().put("after", run).put("pssKb", c.memory.all).put("javaKb", c.memory.java).put("nativeKb", c.memory.native)
                .put("ourWindows", c.onTop.size).put("viewRoots", c.memory.windows).put("threads", threads.size)
                .put("files", files.size).put("driverKb", c.driver),
        )
        return c
    }

    /**
     * How much of our memory the graphics driver of the emulator has taken and never gives back: some bytes with every picture of
     * every window, in every app. No real phone has this driver, so it says nothing about us.
     */
    private fun driverKb(run: Int): Int {
        val name = "native-$run.txt"
        Phone.shell("am dumpheap -n ${Process.myPid()} $HEAP")
        Phone.shell("cp $HEAP ${Phone.results.path}/$name")
        val file = File(Phone.results, name)
        val places = file.useLines { all ->
            all.filter { DRIVER in it }.map { l -> l.substringBefore(' ').split('-').map { it.toULong(HEX) } }.map { it[0]..<it[1] }.toList()
        }
        var bytes = 0L
        file.useLines { all ->
            for (line in all) {
                val (size, number, way) = RECORD.matchEntire(line)?.destructured ?: continue
                val isDriver = way.split(' ').any { step -> step.toULongOrNull(HEX)?.let { at -> places.any { at in it } } == true }
                if (isDriver) bytes += size.toLong() * number.toLong()
            }
        }
        return (bytes / BYTES).toInt()
    }

    private fun judge(counts: List<Count>, wrong: List<String>, pid: Int) {
        // The first runs fill what is needed anyway: letters, pictures, code. After that nothing may grow.
        val warm = counts.filter { it.run >= minOf(WARM, times / 4) }
        val part = maxOf(1, warm.size / 4)
        val early = warm.take(part)
        val late = warm.takeLast(part)
        fun grew(what: (Count) -> Int) = middle(late.map(what)) - middle(early.map(what))
        val driver = grew { it.driver }
        val memory = grew { it.memory.all - it.driver }
        val threads = grew { c -> c.threads.count { !it.startsWith(BINDER) } }
        val answering = late.maxOf { c -> c.threads.count { it.startsWith(BINDER) } }
        val files = grew { it.files.size }
        val roots = grew { it.memory.windows }
        val crashes = Phone.crashes(began)
        val left = counts.filter { it.onTop.isNotEmpty() }.map { "after ${it.run}: ${it.onTop}" }
        val sum = JSONObject().put("runs", times).put("right", times - wrong.size)
            .put("pssGrewKb", grew { it.memory.all }).put("driverGrewKb", driver).put("oursGrewKb", memory).put("threadsGrew", threads)
            .put("filesGrew", files).put("viewRootsGrew", roots).put("windowsLeft", "$left").put("crashes", "$crashes")
            .put("pssKb", "${counts.map { it.memory.all }}")
        // Names of what there is more of now, so that somebody can look for it.
        if (threads > 0) sum.put("newThreads", more(early.last().threads, late.last().threads))
        if (files > 0) sum.put("newFiles", more(early.last().files, late.last().files))
        say(sum)
        assertWithMessage("runs that weren't right").that(wrong).isEmpty()
        assertWithMessage("crashes").that(crashes).isEmpty()
        assertWithMessage("the process").that(Process.myPid()).isEqualTo(pid)
        assertWithMessage("our windows between the runs").that(left).isEmpty()
        assertWithMessage("KB of memory more at the end. $sum").that(memory).isAtMost(MOST_KB)
        assertWithMessage("threads more at the end. $sum").that(threads).isAtMost(MOST_THREADS)
        assertWithMessage("threads that answer other apps. $sum").that(answering).isAtMost(MOST_ANSWERING)
        assertWithMessage("open files more at the end. $sum").that(files).isAtMost(MOST_FILES)
        assertWithMessage("windows in our process more at the end. $sum").that(roots).isAtMost(0)
    }

    private fun middle(all: List<Int>): Int = all.sorted()[all.size / 2]

    private fun more(before: List<String>, now: List<String>): String {
        val was = before.groupingBy { it }.eachCount()
        return "${now.groupingBy { it }.eachCount().mapValues { (k, n) -> n - (was[k] ?: 0) }.filterValues { it > 0 }}"
    }

    private fun say(line: JSONObject) {
        println("MANY $line")
        out.appendText("$line\n")
    }

    private companion object {
        const val HEAP = "/data/local/tmp/native.txt"
        const val DRIVER = "libEGL_emulation.so"
        const val HEX = 16
        const val BYTES = 1024

        /** One line of such a list: how large, how many, and who asked for it. */
        val RECORD = Regex("z \\d\\s+sz\\s+(\\d+)\\s+num\\s+(\\d+)\\s+bt (.*)")

        /** So many runs warm it up. */
        const val WARM = 20
        const val EARLY = 40

        /** The number swings by itself. 25 KB more with every run would already be too much after two hundred. */
        const val MOST_KB = 5_000

        /** Android's own helpers come and go. One lost with every tenth run would be found. */
        const val MOST_THREADS = 4

        /** Android starts these when several calls come at once, keeps them, and never has more than about sixteen. */
        const val BINDER = "binder:"
        const val MOST_ANSWERING = 20
        const val MOST_FILES = 8
    }
}
