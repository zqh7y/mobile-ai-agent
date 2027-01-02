package com.zqh7y.showonce.e2e

import android.app.UiAutomation
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Task
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * What people really do, in real apps. A task is shown once with a finger and then repeated on five days: again at
 * once, after the app was closed, with other things in it, dark and with bigger letters, and a day later. What the app itself
 * has saved tells whether it was done, and whether it was done twice.
 *
 * Nobody tells us here what was pressed. So every press of a run has to be one that was shown.
 *
 * `-e only alarm` plays only the tasks with this word in their names, `-e days 135` only some of the days, and with
 * `-e anew yes` every app is led to its first page once more.
 */
class LabTest {
    private val out = File(Phone.results, "lab.jsonl")
    private val days = Phone.args.getString("days", "12345").map { it.digitToInt() }
    private val ready = HashSet<String>()
    private val realTime = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    /** What Android itself tells about every press. When the watcher loses one, this shows why. */
    private val clicks = CopyOnWriteArrayList<String>()
    private val ears = InstrumentationRegistry.getInstrumentation().getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)

    @Before
    fun listen() = ears.setOnAccessibilityEventListener { e ->
        if (e.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val from = e.source?.let { "${it.viewIdResourceName} ${it.text} ${it.contentDescription}" }
            clicks += "${e.eventTime} ${e.className} says ${e.text} ${e.contentDescription}, comes from $from"
        }
    }

    @After
    fun tidy() {
        ears.setOnAccessibilityEventListener(null)
        if (OurApp.isBusy) OurApp.stop()
        turnBack()
        Looks.usual()
    }

    private fun turnBack() = Phone.shell("date @${(realTime + SystemClock.elapsedRealtime()) / 1000}")

    /** The app as it was before the task. The first time somebody leads it there, after that it is only put back. */
    private fun reset(t: LabTask, finger: Finger) {
        turnBack()
        Looks.are(dark = false, letters = "1.0")
        Phone.speak(t.language)
        t.tidies()
        val place = "$t".replace(Regex("[^A-Za-z0-9.-]+"), "-")
        val isKept = finger.has(place) && (place in ready || Phone.args.getString("anew") != "yes")
        if (isKept) {
            finger.returns(place)
        } else {
            finger.empties(t.app.allowed)
            finger.opens()
            t.app.start(finger)
            t.before(finger)
            // Apps are on the screen before they have saved anything.
            SystemClock.sleep(FIRST_SAVE)
            finger.keeps(place)
        }
        ready += place
    }

    @Test
    fun tasks() {
        val only = Phone.args.getString("only")?.toRegex()
        val wrong = ArrayList<String>()
        // "2/3": the second of three parts, so that three phones can share the work.
        val (part, parts) = Phone.args.getString("part", "1/1").split('/').map(String::toInt)
        val mine = LabTasks.all.filterIndexed { i, t -> i % parts == part - 1 && only?.containsMatchIn("$t") != false }
        for (t in mine) {
            val finger = Finger(t.app.packageName)
            // An alarm that another task has set would ring in the middle of this one.
            LabTasks.all.map { it.app.packageName }.distinct().filter { it != t.app.packageName }.forEach { Phone.shell("am force-stop $it") }
            val shown = show(t, finger) ?: continue
            for (d in days) {
                val line = day(t, finger, shown, d)
                println("LAB $line")
                out.appendText("$line\n")
                if (line.getString("outcome") == "wrong") wrong += "$line"
            }
        }
        assertWithMessage("something was pressed that nobody showed").that(wrong).isEmpty()
    }

    private class Known(val task: Task, val did: List<String>, val names: List<String>)

    /**
     * When the app says "I missed that one", people begin again. Every time is written down, because every time is one that somebody
     * is annoyed about.
     */
    private fun show(t: LabTask, finger: Finger): Known? {
        for (n in 1..MOST_SHOWS) {
            val line = JSONObject().put("show", t.name).put("app", t.app.packageName).put("language", t.language).put("time", n)
            var missed = 0
            val known = try {
                reset(t, finger)
                Phone.home()
                finger.forget()
                clicks.clear()
                // The app remembers which apps don't tell their presses.
                OurApp.settings = OurApp.settings.copy(hiding = OurApp.hiding.toSet())
                OurApp.show(fromHome = true)
                finger.opens()
                t.show(finger)
                val task = OurApp.done(t.name)
                missed = OurApp.ordersSince(0).count { it is Order.Missed } + finger.others
                val truth = t.truth(finger)
                check(truth == Truth.DONE) { "by hand it is $truth. The page says ${finger.reads()}" }
                Known(task, finger.did.toList(), OurApp.words(task))
            } catch (e: IllegalStateException) {
                if (OurApp.isBusy) OurApp.stop()
                Phone.picture("lab-${t.name}-show")
                line.put("trouble", e.message)
                null
            }
            if (known != null) line.put("doubt", JSONArray(OurApp.doubted))
            line.put("did", "${known?.did}").put("steps", "${known?.names}").put("missed", missed)
            if (missed > 0) line.put("clicks", "$clicks")
            println("LAB $line")
            out.appendText("$line\n")
            if (known == null || missed == 0) return known
        }
        return null
    }

    private fun day(t: LabTask, finger: Finger, known: Known, day: Int): JSONObject {
        val line = JSONObject().put("task", t.name).put("app", t.app.packageName).put("language", t.language).put("day", day)
        try {
            // Every day begins with an app that was closed. On the first one it is open already, as right after the show.
            reset(t, finger)
            when (day) {
                1 -> finger.opens()
                3 -> t.other(finger)
                4 -> Looks.are(dark = true, letters = "1.3")
                5 -> Phone.shell("date @${System.currentTimeMillis() / 1000 + DAY}")
            }
            Phone.home()
            val pressed = ArrayList<String>()
            val back = ArrayList<String>()
            var isLast = false
            OurApp.hears = { e ->
                if (e is RunEffect.Act) {
                    val isOurs = isItsTab(e, known.task)
                    if (isOurs) name(e)?.let { back += it }
                    isLast = !isOurs && name(e)?.let { pressed += it } != null
                }
            }
            OurApp.letGo = { if (isLast) pressed.removeAt(pressed.lastIndex) }
            val r = OurApp.run(known.task, seconds = 240, asks = false)
            OurApp.hears = {}
            OurApp.letGo = {}
            // A slow phone writes the message down some seconds after it stands on the page. What counts is how it is in the end.
            if (r is RunResult.Done) Phone.until(5_000) { t.truth(finger) == Truth.DONE }
            SystemClock.sleep(1_000)
            val truth = t.truth(finger)
            val strange = pressed.filter { p -> known.did.none { alike(it, p) } }
            // A text that the field didn't take is put in again. It stands there once, and the truth tells if it doesn't.
            val once = pressed.filterIndexed { i, p -> !(p.startsWith("=") && pressed.getOrNull(i - 1) == p) }
            val twice = once.size > known.did.size
            val outcome = when {
                strange.isNotEmpty() || twice || truth == Truth.WRONG -> "wrong"
                r is RunResult.Done && truth == Truth.DONE -> "right"
                r is RunResult.Done -> "not done"
                else -> "asked"
            }
            line.put("outcome", outcome).put("truth", "$truth").put("pressed", "$pressed").put("tabs", "$back")
                .put("asked", OurApp.asked ?: "").put("result", "$r".take(300))
            if (outcome != "right") Phone.picture("lab-${t.name}-$day")
        } catch (e: IllegalStateException) {
            if (OurApp.isBusy) OurApp.stop()
            Phone.picture("lab-${t.name}-$day")
            line.put("outcome", "trouble").put("trouble", e.message)
        }
        return line
    }

    /**
     * The app came up with another tab open than in the show, so the one from the show is opened first. Nobody pressed it while showing, because
     * it was open then. Only a tab, and only the one that the steps belong to.
     */
    private fun isItsTab(e: RunEffect.Act, task: Task): Boolean {
        val node = (e.action as? Action.Press)?.node ?: return false
        val look = e.look ?: return false
        if (look.screen.nodes[node].role != Role.TAB) return false
        return WordHash(task.salt).line(look.face(node).name).let { tab -> tab != null && task.steps.any { it.mark?.tab == tab } }
    }

    /** What a press of the app stood on: its words and its id, as in "Save @button_save". */
    private fun name(e: RunEffect.Act): String? = when (val a = e.action) {
        is Action.Press -> e.look?.let { l ->
            val n = l.screen.nodes[a.node]
            // The letter of an icon and what it is called can both be there.
            listOfNotNull(l.face(a.node).name, n.description, n.viewId?.let { "@" + it.substringAfter('/') }).distinct().joinToString(" ")
        }?.ifEmpty { null } ?: "?"

        is Action.Write -> "=${a.text}"

        is Action.PressPlace -> "a place"

        else -> null
    }

    /** "Anna#2" is Anna, and a button may say a bit more than its name. */
    private fun alike(shown: String, pressed: String): Boolean {
        val s = shown.substringBefore('#').lowercase()
        val p = pressed.lowercase()
        return s == p || s in p || p in s
    }

    private companion object {
        const val DAY = 24 * 60 * 60L
        const val FIRST_SAVE = 5_000L
        const val MOST_SHOWS = 3
    }
}
