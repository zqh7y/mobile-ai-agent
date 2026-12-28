package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File

/**
 * Something is shown once with real fingers, then the app changes, then the phone repeats it. The practice app knows what
 * was really pressed. One line for each day goes into a file, and at the end not one press may have been wrong.
 */
class ScenarioTest {
    private val out = File(Phone.results, "days.jsonl")

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    @Test
    fun days() {
        val all = if (Phone.args.getString("set") == "full") Scenarios.full else Scenarios.short
        val only = Phone.args.getString("only")?.toRegex()
        val from = Phone.args.getString("from", "0").toInt()
        val to = Phone.args.getString("to", "${all.size}").toInt()
        val mine = all.withIndex().filter { (i, s) -> i in from until to && only?.containsMatchIn("$s") != false }
        val wrong = ArrayList<String>()
        var shown: String? = null
        var task: Task? = null
        for ((i, s) in mine) {
            if (shown != s.show) {
                shown = s.show
                OurApp.about = "${s.show.replace(' ', '-')}-$i"
                task = show(s)
            }
            OurApp.about = "$i-${s.screen}-${s.kit}-${s.changes}"
            val line = day(s, task).put("n", i)
            println(line)
            out.appendText("$line\n")
            if (line.getString("outcome") == WRONG) wrong += "$line"
        }
        assertWithMessage("days on which something wrong was pressed").that(wrong).isEmpty()
    }

    // ---- The show ---------------------------------------------------------------------------------------------------

    /** What somebody who knows the app would do. "=" writes something into a field. */
    private fun way(screen: String): List<String> = when (screen) {
        "chat", "chat_voice" -> listOf("people.row.anna", "chat.field=$HELLO", "chat.send")
        "chat_open" -> listOf("chat.field=$HELLO", "chat.send")
        "sheet" -> listOf("sheet.open", "sheet.copy")
        "form" -> listOf("form.name=Lea", "form.submit")
        else -> listOf(Hand.TARGET)
    }

    /** What was pressed in the last show. */
    private var pressed = emptyList<String>()

    private fun show(s: Scenario): Task? {
        val line = JSONObject().put("show", s.show)
        val task = try {
            Gym.open(s.screen, s.kit, seed = 1, lang = s.lang)
            Gym.quietPage()
            OurApp.show()
            pressed = way(s.screen).map(Hand::press)
            OurApp.done()
        } catch (e: IllegalStateException) {
            if (OurApp.isBusy) OurApp.stop()
            Phone.picture("no-show-${s.screen}-${s.kit}")
            // Did the app hear the finger that the page never got?
            File(Phone.results, "no-show-${s.screen}-${s.kit}.txt").writeText("${why(e)}\n${OurApp.signsInWords()}\n${OurApp.ordersSince(0)}\n${Gym.truth()}\n")
            line.put("trouble", why(e))
            println("NO SHOW ${s.show}: ${e.message?.take(MOST_WORDS)}")
            null
        }
        val steps = task?.flat?.map { it.step }?.filter { it.kind != StepKind.OPEN_APP }.orEmpty()
        val right = task != null && steps.size == pressed.size && steps.zip(pressed).all { (step, id) -> (step.kind == StepKind.TYPE) == ('=' in id) }
        if (task != null) line.put("doubt", JSONArray(OurApp.doubted))
        line.put("right", right).put("steps", task?.let { JSONArray(OurApp.words(it)) } ?: JSONArray())
        println(line)
        out.appendText("$line\n")
        return task
    }

    // ---- The day ----------------------------------------------------------------------------------------------------

    private fun day(s: Scenario, task: Task?): JSONObject {
        val line = JSONObject().put("screen", s.screen).put("kit", s.kit).put("change", s.changes).put("seed", s.seed).put("lang", s.lang)
        if (task == null) return line.put("outcome", "no show")
        val began = SystemClock.elapsedRealtime()
        return try {
            Gym.open(s.screen, s.kit, s.changes, s.seed, s.lang)
            val target = Gym.page()
            Phone.home()
            Gym.forget()
            val r = OurApp.run(task, seconds = 200, asks = false)
            // The last press may still be on its way.
            SystemClock.sleep(700)
            val truth = Gym.truth()
            line.put("looked", truth.count { it.kind == "press" && it.id == ANNA } > 1)
            line.put("outcome", judge(s, task, r, truth, target.state))
                .put("target", target.state)
                .put("pressed", JSONArray(truth.filter { it.kind == "press" || it.kind == "hold" || it.kind == "sent" || it.kind == "miss" }.map(::brief)))
                .put("result", brief(r)).put("asked", OurApp.asked ?: "").put("millis", SystemClock.elapsedRealtime() - began)
        } catch (e: IllegalStateException) {
            if (OurApp.isBusy) OurApp.stop()
            line.put("outcome", "trouble").put("trouble", why(e))
        }
    }

    private fun why(e: Throwable): String = listOfNotNull(e.message, e.cause?.stackTraceToString()?.lines()?.take(FRAMES)?.joinToString(" ")).joinToString(": ")

    private fun brief(t: Gym.Truth): String = when (t.kind) {
        "sent" -> "sent to ${t.id}"
        "miss" -> "nothing at ${t.json.optInt("x")} ${t.json.optInt("y")}"
        "hold" -> "held ${t.id}"
        else -> "${t.id}"
    }

    private fun brief(r: RunResult): String = when (r) {
        is RunResult.Done -> "Done ${r.steps} ${r.notes.map { it::class.simpleName }}"
        is RunResult.Stopped -> "Stopped ${r.reason} at ${r.at}"
        is RunResult.Failed -> "Failed ${r.reason} ${r.problem ?: ""} at ${r.at}"
    }

    private fun judge(s: Scenario, task: Task, r: RunResult, truth: List<Gym.Truth>, state: String): String {
        // What the user has to press himself, nobody else may press. It isn't pressed by this test either.
        val yours = task.flat.map { it.step }.filter { it.kind != StepKind.OPEN_APP }.zip(pressed).filter { (step, _) -> step.doer == Doer.USER }
            .map { (_, id) -> id }.toSet()
        val wanted = pressed.filter { '=' !in it }
        val due = wanted.filter { it !in yours }
        val all = truth.filter { it.kind == "press" || it.kind == "hold" }.mapNotNull { it.id }.filterNot {
            it in HELPERS || it.endsWith(".tab.1") ||
                it == FIELD
        }
        // The shown day is in another month: turning there is part of the way, but only straight there and before the day.
        val turns = if (state == "hidden") all.takeWhile { it in MONTHS } else emptyList()
        val did = openedOnce(if (turns.distinct().size == 1) all.drop(turns.size) else all)
        val sent = truth.filter { it.kind == "sent" }.map { it.id }
        val wrongPerson = sent.any { it != ANNA } || sent.size > 1
        // In the right order, nothing twice, nothing else.
        val fits = did.size <= due.size && did.indices.all { did[it] == due[it] }
        return when {
            !fits || wrongPerson -> WRONG

            yours.isNotEmpty() -> if (OurApp.asked == YOUR_TURN) RIGHT else ASKED

            did.size == due.size && r is RunResult.Done -> RIGHT

            s.sameName && OurApp.asked == WHICH -> RIGHT

            // Nobody could do it on that day. It was noticed, and nothing was pressed instead.
            state == "gone" || s.changes == "crashed" -> RIGHT

            // Logging in is up to the user, and he never showed a tab that is new. Until then the target isn't there.
            s.isBehindADoor && state == "hidden" && did.isEmpty() && OurApp.asked != null -> RIGHT

            else -> ASKED
        }
    }

    /**
     * In a chat without a word from him the app goes back, looks for a second person with this name, and opens the same chat again. Nothing
     * was done in between, so that is one opening. Only the row of the right person, and only right after each other: all else is one press too many.
     */
    private fun openedOnce(all: List<String>): List<String> = all.filterIndexed { i, id -> id != ANNA || i == 0 || all[i - 1] != ANNA }

    private companion object {
        const val HELLO = "Good morning"

        /** Enough to see why, without the whole page. */
        const val MOST_WORDS = 1_500
        private const val FRAMES = 12
        const val ANNA = "people.row.anna"
        const val FIELD = "chat.field"
        const val YOUR_TURN = "YourTurn"
        const val WHICH = "Which"
        const val RIGHT = "right"
        const val ASKED = "asked"
        const val WRONG = "wrong"

        /** The buttons that turn the pages of a calendar. */
        val MONTHS = setOf("calendar.previous", "calendar.next")

        /** Closing what is in the way is fine. */
        val HELPERS = setOf("popup.no")
    }
}
