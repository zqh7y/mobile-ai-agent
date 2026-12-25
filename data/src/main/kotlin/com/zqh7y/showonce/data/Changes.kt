package com.zqh7y.showonce.data

import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.serialization.builtins.serializer

/**
 * One line of the chat. What is in it only the chat knows, here it is just a text.
 * @property id stands in the clear, like the ids of tasks. So it must not say anything about the user, see [Secrets.newId].
 */
data class StoredMessage(val id: String, val at: Long, val content: String) {
    /** Without the content, because this may end up in a report about a crash. */
    override fun toString(): String = "StoredMessage($id)"
}

/** What the app has in its memory all the time. */
internal class Held(
    val tasks: List<Task> = emptyList(),
    val plans: List<TimePlan> = emptyList(),
    val settings: Settings = Settings(),
    val tokens: TokenState = TokenState(),
)

/**
 * Everything that can be changed, for the inside of [Store.change]. What is done there happens together or not at all, and
 * every line sees what the lines above it did. It may be done a second time when the file couldn't be written the first time.
 *
 * @param rows null when there is no file to write into. Then only the memory changes.
 */
class Changes internal constructor(private val rows: Rows?, private val contents: Contents?, held: Held) {
    // Private, or they would quietly stand in front of "tasks" and "settings" of whoever writes a change.
    private var tasks = held.tasks
    private var plans = held.plans
    private var settings = held.settings
    private var tokens = held.tokens

    internal val held: Held get() = Held(tasks, plans, settings, tokens)
    internal var runsChanged = false
        private set
    internal var messagesChanged = false
        private set

    private inline fun inFile(what: (Rows, Contents) -> Unit) {
        if (rows != null && contents != null) what(rows, contents)
    }

    // ---- Tasks ------------------------------------------------------------------------------------------------------

    fun task(id: String): Task? = tasks.firstOrNull { it.id == id }

    /** A new task goes to the end, a known one stays where it is. */
    fun keep(task: Task) {
        inFile { rows, contents -> TaskRows(rows, contents).write(task) }
        tasks = if (task(task.id) == null) tasks + task else tasks.map { if (it.id == task.id) task else it }
    }

    /** Only if it is still there. What was learned during a run must not bring back a task that was deleted meanwhile. */
    fun change(task: String, how: (Task) -> Task) {
        val old = task(task) ?: return
        val new = how(old)
        if (new != old) keep(new)
    }

    /** With everything that belongs to it: steps, learned marks, people, its time, its runs, and how far the last one came. */
    fun forget(task: String) {
        inFile { rows, contents ->
            rows.deleteTask(task)
            val row = rows.value(ValueRow.RUNNING)
            if (row != null && contents.open(row, SoFar.serializer(), ValueRow.spot(ValueRow.RUNNING)).taskId == task) rows.deleteValue(ValueRow.RUNNING)
        }
        tasks = tasks.filter { it.id != task }
        plans = plans.filter { it.taskId != task }
        runsChanged = true
    }

    // ---- Times ------------------------------------------------------------------------------------------------------

    /** A task has at most one. Nothing happens when the task isn't there any more. */
    fun keep(plan: TimePlan) {
        if (task(plan.taskId) == null) return
        inFile { rows, contents -> rows.put(PlanRow(plan.taskId, contents.close(plan, TimePlan.serializer(), PlanRow.spot(plan.taskId)))) }
        plans = if (plans.none { it.taskId == plan.taskId }) plans + plan else plans.map { if (it.taskId == plan.taskId) plan else it }
    }

    fun forgetPlan(task: String) {
        inFile { rows, _ -> rows.deletePlan(task) }
        plans = plans.filter { it.taskId != task }
    }

    // ---- Runs and chat ----------------------------------------------------------------------------------------------

    /** Nothing happens when the task isn't there any more. */
    fun add(run: RunRecord) {
        if (task(run.taskId) == null) return
        val done = run.how == RunEnd.DONE
        inFile { rows, contents ->
            val content = contents.close(run, RunRecord.serializer(), RunRow.spot(run.taskId, run.start, done))
            rows.add(RunRow(0, run.taskId, run.start, done, content))
            runsChanged = true
        }
    }

    /** A message with a known id is replaced and keeps its place among others of the same moment. */
    fun put(message: StoredMessage) = inFile { rows, contents ->
        val content = contents.close(message.content, String.serializer(), MessageRow.spot(message.id, message.at))
        if (rows.replaceMessage(message.id, message.at, content) == 0) rows.add(MessageRow(0, message.id, message.at, content))
        messagesChanged = true
    }

    fun clearMessages() = inFile { rows, _ ->
        rows.deleteMessages()
        messagesChanged = true
    }

    /**
     * What the chat remembers besides its messages: one text, and the last one counts.
     *
     * Only [Store.deleteEverything] deletes it. So lines of the chat don't belong in here: they are promised to be gone after 30 days.
     */
    fun memory(text: String) = inFile { rows, contents ->
        rows.put(ValueRow(ValueRow.MEMORY, contents.close(text, String.serializer(), ValueRow.spot(ValueRow.MEMORY))))
    }

    /** How far a run has come, or null when it told how it ended. */
    fun running(far: SoFar?) = inFile { rows, contents ->
        val name = ValueRow.RUNNING
        if (far == null) rows.deleteValue(name) else rows.put(ValueRow(name, contents.close(far, SoFar.serializer(), ValueRow.spot(name))))
    }

    /** Now it is known how that run ended. The note of a run that has begun since stays. */
    fun isOver(far: SoFar) = inFile { rows, contents ->
        val row = rows.value(ValueRow.RUNNING) ?: return@inFile
        if (contents.open(row, SoFar.serializer(), ValueRow.spot(ValueRow.RUNNING)) == far) rows.deleteValue(ValueRow.RUNNING)
    }

    // ---- Settings and tokens ----------------------------------------------------------------------------------------

    fun settings(how: (Settings) -> Settings) {
        val new = how(settings)
        if (new == settings) return
        inFile { rows, contents ->
            if (new.noTouch != settings.noTouch) {
                rows.deleteNoTouch()
                rows.addNoTouch(new.noTouch.mapIndexed { i, app -> NoTouchRow(i, contents.close(app, String.serializer(), NoTouchRow.spot(i))) })
            }
            val rest = new.copy(noTouch = emptySet())
            rows.put(ValueRow(ValueRow.SETTINGS, contents.close(rest, Settings.serializer(), ValueRow.spot(ValueRow.SETTINGS))))
        }
        settings = new
    }

    fun tokens(how: (TokenState) -> TokenState) {
        val new = how(tokens)
        if (new == tokens) return
        inFile { rows, contents -> rows.put(ValueRow(ValueRow.TOKENS, contents.close(new, TokenState.serializer(), ValueRow.spot(ValueRow.TOKENS)))) }
        tokens = new
    }

    internal fun clean(now: Long) = inFile { rows, _ ->
        runsChanged = rows.deleteRunsBefore(now - Store.RUNS_KEPT_MILLIS) > 0
        messagesChanged = rows.deleteMessagesBefore(now - Store.MESSAGES_KEPT_MILLIS) > 0
    }

    /** Writes all of it into an empty database. */
    internal fun fill(all: Held) {
        all.tasks.forEach(::keep)
        all.plans.forEach(::keep)
        settings { all.settings }
        tokens { all.tokens }
    }
}
