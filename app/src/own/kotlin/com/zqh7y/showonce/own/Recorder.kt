package com.zqh7y.showonce.own

import com.zqh7y.showonce.brain.run.Question
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

/** Writes down what the app saw and did in the last shows and runs. All of it stays on the phone. */
class Recorder(private val kept: Kept) {
    private val work = Executors.newSingleThreadExecutor()
    private val log = ArrayDeque<String>()
    private var lastPage: Screen? = null
    private var task: Task? = null
    private var asked = false

    @Synchronized
    fun hears(what: Any) {
        when (what) {
            is RunEvent.Start -> {
                begins()
                task = what.task
            }

            is RunEvent.Looked -> page(what.look.screen)

            is RunEvent.Acted -> note("acted ${what.how} ${what.why.orEmpty()}")

            // Why a run stands still or ended is only clear with what he did meanwhile.
            is RunEvent.Touched -> note("a finger of yours" + if (what.onPage) "" else " on our bar")

            is RunEvent.UserPressed -> note("you pressed ${what.node}")

            is RunEffect.Paused -> note("waits for you")

            is RunEffect.Act -> note("does ${what.action}")

            is RunEffect.Ask -> {
                asked = true
                note("asks ${what.question.javaClass.simpleName} ${step(what.question)}")
            }

            is RunEffect.YourTurn -> note("your turn ${what.reason} ${what.step.id}")

            is RunEffect.Progress -> note("step ${what.done} of ${what.total}")

            is RunEffect.Finish -> ran(what.result)

            is Sign.Seen -> page(what.screen)

            is Sign -> note("sign " + Json.encodeToString(Sign.serializer(), what))

            is Order.Count -> note("steps ${what.steps}")

            is Order -> note("order ${what.javaClass.simpleName}")
        }
    }

    private fun begins() {
        // What was noted until now belongs to a show. It is kept beside the runs.
        if (log.size > FEW) keep("show", log.toList())
        log.clear()
        lastPage = null
        asked = false
    }

    private fun note(line: String) {
        log += line
        if (log.size > MOST_LINES) log.removeFirst()
    }

    private fun page(s: Screen) {
        if (s == lastPage) return
        lastPage = s
        // A page with a password on it is nobody's business.
        note(if (s.nodes.any { it.password }) "a page with a password" else Readable.PAGE + Json.encodeToString(s))
    }

    private fun step(q: Question): String = when (q) {
        is Question.Which -> q.step
        is Question.Show -> q.step
        is Question.DidItWork -> q.step
        else -> null
    }.let { s: Step? -> s?.id.orEmpty() }

    private fun ran(r: RunResult) {
        note(
            Readable.END + r.javaClass.simpleName + when (r) {
                is RunResult.Failed -> " ${r.reason} ${r.problem ?: ""} at ${r.at}"
                is RunResult.Stopped -> " ${r.reason} at ${r.at}"
                is RunResult.Done -> ""
            },
        )
        val t = task ?: return
        val how = if (r !is RunResult.Done) {
            "stuck"
        } else if (asked) {
            "asked"
        } else {
            "done"
        }
        keep("$how ${t.name}", listOf("task " + Json.encodeToString(Task.serializer(), t)) + log)
        task = null
        log.clear()
    }

    private fun keep(what: String, lines: List<String>) {
        val at = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss"))
        val name = what.filter { it.isLetterOrDigit() || it == ' ' }.take(MOST_NAME).trim()
        work.execute { kept.keep("$at $name", lines.joinToString("\n")) }
    }

    private companion object {
        const val FEW = 5
        const val MOST_LINES = 400
        const val MOST_NAME = 40
    }
}
