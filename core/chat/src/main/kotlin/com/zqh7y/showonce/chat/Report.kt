package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task

/**
 * The text for "Report a problem". The user reads it first and sends it himself, so it is short, in English
 * and without a single name, text or label from his phone. Nothing in it is copied from a task but the kinds of its steps.
 */
object Report {
    class Phone(val appVersion: String, val android: String, val model: String)

    fun of(phone: Phone, tasks: List<Task>, runs: List<RunRecord>): String {
        val number = tasks.withIndex().associate { (i, t) -> t.id to i + 1 }
        val lines = ArrayList<String>()
        lines += "App ${phone.appVersion}"
        lines += "Android ${phone.android}"
        lines += "Phone ${phone.model}"
        lines += ""
        lines += "Last problems:"
        val problems = runs.filter { it.how != RunEnd.DONE }.sortedByDescending { it.end }.take(MOST)
        // The names of our own reasons and nothing else, whatever was stored.
        problems.mapTo(lines) { r -> "- ${r.how} ${r.why?.takeIf { it in reasons } ?: "?"}, task ${number[r.taskId] ?: "deleted"}, ${r.steps} steps done" }
        if (problems.isEmpty()) lines += "- none"
        lines += ""
        lines += "Tasks:"
        tasks.mapTo(lines) { t -> "${number[t.id]}. ${t.state}, ${t.steps.joinToString(", ", transform = ::kind)}" }
        if (tasks.isEmpty()) lines += "none"
        return lines.joinToString("\n")
    }

    private fun kind(s: Step): String {
        val more = listOfNotNull(
            "once".takeIf { s.once },
            "group".takeIf { s.group != null },
            "sometimes".takeIf { s.sometimes },
            "asked".takeIf { s.values.askText },
            "first".takeIf { s.values.byPosition },
            "user".takeIf { s.doer == Doer.USER },
            "learned ${s.learned.size}".takeIf { s.learned.isNotEmpty() },
        )
        return if (more.isEmpty()) "${s.kind}" else "${s.kind} (${more.joinToString(" ")})"
    }

    private val reasons = (FailReason.entries.map { it.name } + StartProblem.entries.map { it.name } + StopReason.entries.map { it.name }).toSet()
    private const val MOST = 10
}
