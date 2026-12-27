package com.zqh7y.showonce.e2e

import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.read.ScreenReader
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.concurrent.thread

/**
 * The table of speed and weight, as this phone does it. A number that misses its limit is written down as it is.
 * Only what doesn't depend on the phone has to be right: asleep it hears nothing. On a phone that is as fast as a real one
 * `-e strict yes` makes every missed limit a red test.
 *
 * `-e n 5` measures less often, `-e only read,find` only these. The debug build is slower than the finished app. How long a cold
 * start takes can't be measured from inside: `python tools/start-time.py`.
 */
class SpeedTest {
    private val n = Phone.args.getString("n", "20").toInt()
    private val only = Phone.args.getString("only")?.split(',')
    private val out = File(Phone.results, "speed.jsonl")
    private val missed = ArrayList<String>()
    private val rows = ArrayList<String>()

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
        OurApp.settings = OurApp.settings.copy(speed = Speed.FAST)
    }

    @Test
    fun table() {
        val all = listOf(
            "find" to ::finds,
            "read" to ::reads,
            "glass" to ::glass,
            "stop" to ::stops,
            "asleep" to ::asleep,
            "start" to ::starts,
            "presses" to ::presses,
            "memory" to ::memory,
            "size" to ::size,
            "battery" to ::battery,
        )
        val broken = ArrayList<String>()
        for ((name, what) in all) {
            if (only != null && name !in only) continue
            try {
                what()
            } catch (e: IllegalStateException) {
                if (OurApp.isBusy) OurApp.stop()
                broken += "$name: ${e.message}"
                say(JSONObject().put("what", name).put("trouble", "${e.message}".take(400)))
            }
        }
        val phone = "${Build.MODEL}, Android ${Build.VERSION.RELEASE}, ${Runtime.getRuntime().availableProcessors()} processors, debug build"
        OurApp.keep("speed", (listOf(phone, ROW.format("what", "limit", "middle", "worst", "times", "")) + rows).joinToString("\n"))
        assertWithMessage("couldn't be measured").that(broken).isEmpty()
        if (Phone.args.getString("strict") == "yes") assertWithMessage("limits that were missed").that(missed).isEmpty()
    }

    // ---- What has a limit ----------------------------------------------------------------------------------------------

    /** The brain alone: a real page, made longer until it has 500 things on it. */
    private fun finds() {
        Gym.open("feed")
        Gym.quietPage()
        OurApp.show()
        Hand.press(Hand.TARGET)
        val task = OurApp.done()
        val step = checkNotNull(task.steps.lastOrNull { it.mark != null }) { "no step has a mark: ${OurApp.words(task)}" }
        Gym.open("feed")
        Gym.quietPage()
        val page = longer(reader().read().screen, NODES)
        val finder = Finder()
        val hash = WordHash(task.salt)
        // Android translates what is used often into faster code.
        repeat(WARM) { finder.find(page, step, hash) }
        val took = (1..n * 5).map {
            val from = System.nanoTime()
            finder.find(page, step, hash)
            (System.nanoTime() - from) / 1e6
        }
        row("brain, one decision on ${page.nodes.size} things", 30.0, took, "ms")
    }

    /** The same page again and again below itself, each time with other words. */
    private fun longer(s: Screen, size: Int): Screen {
        check(s.nodes.isNotEmpty()) { "the page is empty" }
        val all = ArrayList(s.nodes)
        var round = 1
        while (all.size < size) {
            val first = all.size
            for (node in s.nodes.take(size - first)) {
                val parent = if (node.parent < 0) 0 else node.parent + first
                all += node.copy(parent = parent, text = node.text?.let { "$it $round" }, box = node.box.moved(0, s.height * round))
            }
            round++
        }
        return s.copy(nodes = all)
    }

    private fun reads() {
        for (kit in listOf("views", "compose", "web")) {
            val took = ArrayList<Double>()
            var most = 0
            for (screen in listOf("messages", "settings", "feed", "chat")) {
                Gym.open(screen, kit)
                Gym.quietPage()
                val reader = reader()
                reader.read()
                repeat(n / 2) {
                    val r = reader.read()
                    took += (r.until - r.at).toDouble()
                    most = maxOf(most, r.screen.nodes.size)
                }
            }
            row("reading one page, $kit, up to $most things", 120.0, took, "ms")
        }
    }

    private fun reader(): ScreenReader {
        val s = OurApp.service
        return ScreenReader(s, SystemClock::elapsedRealtime) { s.serviceInfo = s.serviceInfo }
    }

    /** From the finger leaving the screen until the app has the press, with and without the glass. */
    private fun glass() {
        Gym.open("tabs")
        val page = Gym.quietPage()
        val tabs = TABS.map { checkNotNull(page[it]).box }
        fun fingers() = (0 until n).map { i ->
            val before = Gym.truth().size
            val up = Phone.tap(tabs[i % tabs.size].centerX(), tabs[i % tabs.size].centerY())
            check(Phone.until(20_000) { Gym.truth().size > before }) { "the gym didn't notice the finger" }
            val at = Gym.truth()[before].at
            SystemClock.sleep(700)
            (at - up).toDouble()
        }
        val without = fingers()
        OurApp.show(Way.GLASS)
        val with = fingers()
        OurApp.done()
        row("finger until press, without a show", null, without, "ms")
        row("finger until press, through the glass", null, with, "ms")
        row("extra delay of the glass", 120.0, listOf(middle(with) - middle(without)), "ms")
    }

    private fun stops() {
        val task = tabs(rounds = 40)
        val s = OurApp.service
        val word = OurApp.word(R.string.choice_stop)
        val whole = ArrayList<Double>()
        val ours = ArrayList<Double>()
        repeat(maxOf(3, n / 4)) {
            val before = s.pressed
            OurApp.start(task)
            check(Phone.until(60_000) { s.pressed > before }) { "the run doesn't press anything" }
            val (x, y) = OurApp.where(word)
            val felt = OurApp.feel(word)
            var gone = 0L
            val eyes = thread {
                val end = SystemClock.uptimeMillis() + 20_000
                while (s.windowsOnTop > 0 && SystemClock.uptimeMillis() < end) Thread.sleep(1)
                gone = SystemClock.uptimeMillis()
            }
            val up = Phone.tap(x, y)
            eyes.join()
            OurApp.end(task)
            check(felt.up > 0) { "Android didn't tell us about the finger" }
            whole += (gone - up).toDouble()
            ours += (gone - felt.up).toDouble()
        }
        row("Stop, from the finger until everything is gone", 100.0, whole, "ms")
        row("Stop, from when Android told us", 100.0, ours, "ms")
    }

    private fun asleep() {
        val s = OurApp.service
        Gym.open("tabs")
        SystemClock.sleep(1_000)
        val events = s.events
        val read = s.screensRead
        repeat(n) {
            val box = checkNotNull(Gym.page()[TABS[it % TABS.size]]).box
            Phone.tap(box.centerX(), box.centerY())
        }
        SystemClock.sleep(1_000)
        val heard = s.events - events + s.screensRead - read
        row("events and pages while asleep, $n fingers", 0.0, listOf(heard.toDouble()), "")
        check(heard == 0L) { "asleep it heard $heard" }
    }

    /** Warm: our process is there already, only the page is made anew. */
    private fun starts() {
        val user = User("en")
        val pkg = Phone.context.packageName
        val first = ArrayList<Double>()
        val words = ArrayList<Double>()
        repeat(maxOf(3, n / 4)) {
            user.opensTheApp()
            Phone.until(60_000) { Phone.isInFront(pkg) }
            // "Back" closes the page. From another page than the chat it takes more than one.
            repeat(5) {
                if (Phone.isInFront(pkg)) {
                    Phone.back()
                    SystemClock.sleep(1_500)
                }
            }
            check(!Phone.isInFront(pkg)) { "our page doesn't close" }
            val from = SystemClock.uptimeMillis()
            Phone.context.startActivity(checkNotNull(Phone.context.packageManager.getLaunchIntentForPackage(pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            check(Phone.until(60_000) { Phone.words().flatten().any { it.app == pkg && it.text.isNotBlank() } }) { "no word of ours comes" }
            words += (SystemClock.uptimeMillis() - from).toDouble()
            Phone.home()
        }
        for (i in 1..maxOf(3, n / 4)) {
            val said = Phone.shell("am start -W -n $pkg/.MainActivity")
            Regex("TotalTime: (\\d+)").find(said)?.let { first += it.groupValues[1].toDouble() }
            Phone.home()
        }
        row("start, our process is there, until words can be read", 900.0, words, "ms")
        if (first.isNotEmpty()) row("back to the front, first picture", 900.0, first, "ms")
    }

    // ---- What has no limit, but should be known --------------------------------------------------------------------------

    private fun presses() {
        for (speed in listOf(Speed.FAST, Speed.NORMAL)) {
            OurApp.settings = OurApp.settings.copy(speed = speed)
            val task = tabs(rounds = maxOf(2, n / 3))
            Gym.forget()
            OurApp.run(task, seconds = 600)
            val at = Gym.truth().filter { it.kind == "press" }.map { it.at }
            check(at.size > 1) { "nothing was pressed" }
            row("one press after the other, ${speed.name.lowercase()}", null, at.zipWithNext { a, b -> (b - a).toDouble() }, "ms")
        }
    }

    private fun memory() {
        OurApp.service
        Phone.home()
        SystemClock.sleep(5_000)
        fun mb() = listOf(Phone.memory().all / 1024.0)
        row("memory asleep, with the test inside", null, mb(), "MB")
        Gym.open("tabs")
        OurApp.show()
        row("memory while it watches", null, mb(), "MB")
        OurApp.done()
        val task = tabs(rounds = 20)
        val before = OurApp.service.pressed
        OurApp.start(task)
        check(Phone.until(60_000) { OurApp.service.pressed > before + 3 }) { "the run doesn't press anything" }
        row("memory while it works", null, mb(), "MB")
        OurApp.stop()
        OurApp.end(task)
    }

    private fun size() {
        val file = File(Phone.context.applicationInfo.sourceDir)
        // The finished app is much smaller. Its size is checked with every build.
        row("size of this debug build", null, listOf(file.length() / 1024.0 / 1024.0), "MB")
    }

    /** A virtual phone has no battery. What our process makes the processor do is the part of it that belongs to us. */
    private fun battery() {
        OurApp.service
        Phone.home()
        SystemClock.sleep(3_000)
        row("processor time in a minute asleep", null, listOf(busy { SystemClock.sleep(60_000) }), "ms")
        Gym.open("tabs")
        Gym.quietPage()
        OurApp.show()
        row("processor time in a minute of watching a quiet page", null, listOf(busy { SystemClock.sleep(60_000) }), "ms")
        OurApp.done()
        val task = tabs(rounds = 5)
        row("processor time of a run with ${task.steps.size} presses", null, (1..3).map { busy { OurApp.run(task, seconds = 300) } }, "ms")
    }

    /** What all threads of our process have used in the meantime, from Linux's own list. */
    private fun busy(what: () -> Unit): Double {
        // The name of the process may have spaces in it, and stands in brackets.
        fun ticks() = File("/proc/self/stat").readText().substringAfterLast(')').trim().split(' ').let { it[11].toLong() + it[12].toLong() }
        val before = ticks()
        what()
        return (ticks() - before) * 1_000.0 / Os.sysconf(OsConstants._SC_CLK_TCK)
    }

    // ---- Small things --------------------------------------------------------------------------------------------------

    /** Presses the three tabs in turn, again and again. */
    private fun tabs(rounds: Int): Task {
        Gym.open("tabs")
        Gym.quietPage()
        OurApp.show()
        TABS.forEach(Hand::press)
        val t = OurApp.done()
        val steps = t.steps.filter { it.kind != StepKind.OPEN_APP }
        return t.copy(steps = List(rounds) { r -> steps.map { it.copy(id = "${it.id}.$r") } }.flatten())
    }

    private fun middle(all: List<Double>): Double = all.sorted()[all.size / 2]

    /** @param limit null when there is none. */
    private fun row(what: String, limit: Double?, all: List<Double>, unit: String) {
        val m = middle(all)
        val isMet = limit == null || m <= limit
        if (!isMet) missed += "$what: ${short(m)} $unit instead of ${short(checkNotNull(limit))}"
        rows +=
            ROW.format(
                what,
                limit?.let {
                    "${short(it)} $unit"
                } ?: "",
                "${short(m)} $unit",
                "${short(all.max())} $unit",
                "${all.size}",
                if (isMet) "" else "MISSED",
            )
        say(
            JSONObject().put("what", what).put("limit", limit ?: JSONObject.NULL).put("middle", short(m)).put("worst", short(all.max()))
                .put("unit", unit).put("times", all.size).put("met", isMet),
        )
    }

    private fun short(x: Double): String = "%.1f".format(Locale.ROOT, x).removeSuffix(".0")

    private fun say(line: JSONObject) {
        println("SPEED $line")
        out.appendText("$line\n")
    }

    private companion object {
        val TABS = listOf("tabs.week", "tabs.saved", "tabs.today")
        const val NODES = 500
        const val WARM = 30
        const val ROW = "%-58s%10s%12s%12s%7s  %s"
    }
}
