package com.zqh7y.showonce.own

import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.brain.run.Question
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.ShowOver
import com.zqh7y.showonce.service.Told
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/**
 * Writes down what the app saw and did in the last shows and runs. All of it stays on the phone. The page of a big app is a long text, so
 * all the work is done on a thread of its own: whoever watches or works must not wait for it.
 */
class Recorder(
    private val save: (name: String, lines: Sequence<String>) -> Unit,
    /** What phone this is, and which versions these apps have. */
    private val facts: (apps: Set<String>) -> List<String> = { emptyList() },
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val work: ExecutorService = Executors.newSingleThreadExecutor(),
) {
    private val waiting = AtomicInteger()

    // All of this is only touched on that thread.
    private val log = ArrayDeque<Line>()
    private var size = 0L
    private var leftOut = 0
    private var began = 0L
    private var now = 0L
    private val apps = LinkedHashSet<String>()
    private var lastPage: Screen? = null
    private var task: Task? = null
    private var asked = false

    /** The page on which something was pressed, until another one is seen. */
    private var pressedOn: Screen? = null
    private var pressedAt = 0L

    /** One line. Packed, because the same words stand on every page. */
    private class Line(text: String, val isPage: Boolean) {
        val size = text.length
        private val packed = ByteArrayOutputStream().also { to -> DeflaterOutputStream(to).use { it.write(text.encodeToByteArray()) } }.toByteArray()

        override fun toString(): String = InflaterInputStream(packed.inputStream()).use { it.readBytes() }.decodeToString()
    }

    fun hears(what: Any) {
        val at = clock()
        val isPage = what is RunEvent.Looked || what is Sign.Seen
        // So many pages at once are only a page that never stands still.
        if (isPage && waiting.get() > MOST_WAITING) return
        waiting.incrementAndGet()
        work.execute {
            waiting.decrementAndGet()
            now = at
            write(what)
        }
    }

    private fun write(what: Any) {
        when (what) {
            is Told -> note(Readable.ODD + what.what)

            is ShowOver -> shown(what)

            is RunEvent.Start -> {
                begins()
                task = what.task
            }

            is RunEvent.Looked -> page(what.look.screen)

            is RunEvent.Acted -> {
                note("acted ${what.how} ${what.why.orEmpty()}")
                if (what.how != Outcome.DONE && what.how != Outcome.UNSURE) pressedOn = null
            }

            // Why a run stands still or ended is only clear with what he did meanwhile.
            is RunEvent.Touched -> note("a finger of yours" + if (what.onPage) "" else " on our bar")

            is RunEvent.UserPressed -> note("you pressed ${what.node}")

            is RunEvent.Chosen -> note("you chose ${what.number ?: "none of them"}")

            is RunEvent.GoOn -> note("you said go on")

            is RunEvent.Stop -> note("stopped ${what.reason}")

            is RunEvent.Missed -> note("you pressed something, nobody knows what")

            is RunEffect.Paused -> note("waits for you")

            is RunEffect.Act -> {
                stayed()
                note("does ${what.action}")
                pressedOn = lastPage
                pressedAt = now
            }

            is RunEffect.Ask -> {
                stayed()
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
        // What was noted until now belongs to a show that never ended. It is kept beside the runs.
        if (log.size > FEW) keep("show")
        clear()
    }

    private fun clear() {
        log.clear()
        size = 0
        leftOut = 0
        apps.clear()
        lastPage = null
        pressedOn = null
        asked = false
        task = null
    }

    private fun note(line: String, isPage: Boolean = false) {
        if (log.isEmpty()) began = now
        val l = Line("${(now - began) / 1_000}.${(now - began) % 1_000 / 100} $line", isPage)
        log += l
        size += l.size
        // What was done is short and always stays. The oldest pages go.
        while (size > MOST_SIZE) {
            val i = log.indexOfFirst { it.isPage }
            if (i < 0) break
            size -= log.removeAt(i).size
            leftOut++
        }
        if (log.size > MOST_LINES) size -= log.removeFirst().size
    }

    private fun page(s: Screen) {
        if (s == lastPage) return
        apps += s.packageName
        if (pressedOn != null && s != pressedOn) {
            note("the page changed ${now - pressedAt} ms after that")
            pressedOn = null
        }
        lastPage = s
        // A page with a password on it is nobody's business.
        if (s.nodes.any { it.password }) note("a page with a password") else note(Readable.PAGE + Json.encodeToString(s), isPage = true)
    }

    /** Something else happens now, and the page is still the one on which it pressed. */
    private fun stayed() {
        if (pressedOn == null) return
        note(Readable.ODD + "the page did not change after the press")
        pressedOn = null
    }

    private fun step(q: Question): String = when (q) {
        is Question.Which -> q.step
        is Question.Show -> q.step
        is Question.DidItWork -> q.step
        else -> null
    }.let { s: Step? -> s?.id.orEmpty() }

    private fun shown(s: ShowOver) {
        note(Readable.END + "show ${s.how} steps ${s.steps.size}")
        // Opened and closed again, and nothing was seen.
        if (log.size > FEW) keep("show ${s.how.lowercase()}", "shown " + Json.encodeToString(ListSerializer(Step.serializer()), s.steps))
        clear()
    }

    private fun ran(r: RunResult) {
        if (r !is RunResult.Done) stayed()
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
        keep("$how ${t.name}", "task " + Json.encodeToString(Task.serializer(), t))
        clear()
    }

    private fun keep(what: String, vararg first: String) {
        val at = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss"))
        val name = what.filter { it.isLetterOrDigit() || it == ' ' }.take(MOST_NAME).trim()
        val missing = if (leftOut > 0) listOf("$leftOut pages from the beginning are left out") else emptyList()
        save("$at $name", facts(apps).asSequence() + first + missing + log.asSequence().map(Line::toString))
    }

    private companion object {
        const val FEW = 5
        const val MOST_LINES = 3_000
        const val MOST_WAITING = 40

        /** In letters, before packing. One page of a big app has a hundred thousand. */
        const val MOST_SIZE = 20_000_000L
        const val MOST_NAME = 40
    }
}
