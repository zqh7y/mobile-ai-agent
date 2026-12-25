package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.model.Task
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File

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

    @After
    fun tidy() {
        if (Rerun.isBusy) Rerun.stop()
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
        for (t in LabTasks.all.filter { only?.containsMatchIn("$it") != false }) {
            val finger = Finger(t.app.packageName)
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

    private fun show(t: LabTask, finger: Finger): Known? {
        val line = JSONObject().put("show", t.name).put("app", t.app.packageName).put("language", t.language)
        val known = try {
            reset(t, finger)
            Phone.home()
            finger.forget()
            Rerun.show(fromHome = true)
            finger.opens()
            t.show(finger)
            val task = Rerun.done(t.name)
            val truth = t.truth(finger)
            check(truth == Truth.DONE) { "by hand it is $truth. The page says ${finger.reads()}" }
            Known(task, finger.did.toList(), Rerun.words(task))
        } catch (e: IllegalStateException) {
            if (Rerun.isBusy) Rerun.stop()
            Phone.picture("lab-${t.name}-show")
            line.put("trouble", e.message)
            null
        }
        line.put("did", "${known?.did}").put("steps", "${known?.names}")
        println("LAB $line")
        out.appendText("$line\n")
        return known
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
            Rerun.hears = { e -> if (e is RunEffect.Act) name(e)?.let { pressed += it } }
            val r = Rerun.run(known.task, seconds = 240, asks = false)
            Rerun.hears = {}
            SystemClock.sleep(1_000)
            val truth = t.truth(finger)
            val strange = pressed.filter { p -> known.did.none { alike(it, p) } }
            val twice = pressed.size > known.did.size
            val outcome = when {
                strange.isNotEmpty() || twice || truth == Truth.WRONG -> "wrong"
                r is RunResult.Done && truth == Truth.DONE -> "right"
                r is RunResult.Done -> "not done"
                else -> "asked"
            }
            line.put("outcome", outcome).put("truth", "$truth").put("pressed", "$pressed").put("asked", Rerun.asked ?: "").put("result", "$r".take(300))
            if (outcome != "right") Phone.picture("lab-${t.name}-$day")
        } catch (e: IllegalStateException) {
            if (Rerun.isBusy) Rerun.stop()
            Phone.picture("lab-${t.name}-$day")
            line.put("outcome", "trouble").put("trouble", e.message)
        }
        return line
    }

    /** What a press of the app stood on: its words and its id, as in "Save @button_save". */
    private fun name(e: RunEffect.Act): String? = when (val a = e.action) {
        is Action.Press -> e.look?.let { l ->
            listOfNotNull(l.face(a.node).name, l.screen.nodes[a.node].viewId?.let { "@" + it.substringAfter('/') }).joinToString(" ")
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
    }
}
