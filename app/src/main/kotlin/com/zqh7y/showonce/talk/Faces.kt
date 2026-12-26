package com.zqh7y.showonce.talk

import android.content.Context
import com.zqh7y.showonce.R
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Notes
import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.pages.LineChoice
import com.zqh7y.showonce.pages.StepFace
import com.zqh7y.showonce.pen.TaskPicture
import com.zqh7y.showonce.tokens.TimePlan
import java.time.LocalDate

/** What the pages show of a task: its picture, and everything else in words. */
class Faces(private val context: Context, private val words: ChatWords) {
    private val pictures = HashMap<String, Pair<List<Step>, TaskPicture>>()

    fun of(t: Task, plan: TimePlan?, today: LocalDate): TaskFace =
        TaskFace(
            t.id,
            picture(t),
            t.name,
            Notes.of(t, plan).joinToString(", ") { words.say(it, today) },
            app = t.steps.firstNotNullOfOrNull { it.values.appPackage },
            at = plan?.takeIf { it.on }?.let { words.time(it.minute) },
        )

    /** Drawing the line of a task takes longer than remembering it. */
    private fun picture(t: Task): TaskPicture {
        pictures[t.id]?.let { (steps, p) -> if (steps == t.steps) return p }
        return TaskPicture.of(t).also { pictures[t.id] = t.steps to it }
    }

    fun steps(t: Task, today: LocalDate, press: (Act) -> Unit): List<StepFace> = Sentences.of(t).map { line ->
        val choices = Notes.choices(t, line).map { c -> LineChoice(words.say(c.word, today)) { press(c.act) } }
        StepFace(number(t, line), words.step(line), choices)
    }

    /** Everything a task from a file does, with every text to its end, because somebody else wrote it. */
    fun all(t: Task): List<String> = Sentences.inFull(t).map { words.step(it, whole = true) }

    /** "3 of 6" and "I stopped at step 3" count like this. What only pops up sometimes has no number. */
    private fun number(t: Task, line: TaskLine): Int? {
        val first = t.steps[
            when (line) {
                is TaskLine.One -> line.index
                is TaskLine.Group -> line.index
            },
        ]
        if (first.sometimes) return null
        return t.flat.takeWhile { it.step.id != first.id }.count { !it.step.sometimes } + 1
    }

    /** "Today, 8:00 · done, 9 seconds" */
    fun run(r: RunRecord, today: LocalDate): String {
        val at = words.moment(r.start, today)
        val seconds = ((r.end - r.start + HALF) / SECOND).toInt().coerceAtLeast(1)
        val minutes = (seconds + MINUTE / 2) / MINUTE
        val res = context.resources
        return when {
            r.how == RunEnd.DONE && seconds < 2 * MINUTE -> res.getQuantityString(R.plurals.run_done, seconds, at, seconds)
            r.how == RunEnd.DONE -> res.getQuantityString(R.plurals.run_done_minutes, minutes, at, minutes)
            r.steps == 0 -> context.getString(R.string.run_stopped_early, at)
            else -> res.getQuantityString(R.plurals.run_stopped, r.steps, at, r.steps)
        }
    }

    private companion object {
        const val SECOND = 1_000L
        const val HALF = 500L
        const val MINUTE = 60
    }
}
