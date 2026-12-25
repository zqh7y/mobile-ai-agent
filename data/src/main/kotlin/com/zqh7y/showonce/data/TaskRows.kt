package com.zqh7y.showonce.data

import android.database.sqlite.SQLiteDatabaseCorruptException
import com.zqh7y.showonce.model.LearnedMark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import kotlinx.serialization.Serializable

/**
 * What stands in the row of a task: everything but its steps and people, and how many of those there have to be. A task with
 * a missing step would do something else than what the user showed.
 */
@Serializable
internal class TaskContent(val task: Task, val steps: Int, val members: List<Int>)

/**
 * Takes a task apart into rows and puts it together again.
 * @property damaged is called when something in the file is broken that this task gets along without.
 */
internal class TaskRows(private val rows: Rows, private val contents: Contents, private val damaged: () -> Unit = {}) {

    fun write(task: Task) {
        val id = task.id
        val bare = task.copy(steps = emptyList(), groups = task.groups.map { it.copy(members = emptyList()) })
        val content = TaskContent(bare, task.steps.size, task.groups.map { it.members.size })
        rows.put(TaskRow(id, contents.close(content, TaskContent.serializer(), TaskRow.spot(id))))
        rows.deleteSteps(id)
        rows.addSteps(
            task.steps.mapIndexed { i, s ->
                StepRow(id, i, contents.close(s.copy(learned = emptyList()), Step.serializer(), StepRow.spot(id, i)))
            },
        )
        rows.deleteExtraMarks(id)
        rows.addExtraMarks(
            task.steps.flatMapIndexed { i, s ->
                s.learned.mapIndexed { n, m -> ExtraMarkRow(id, i, n, contents.close(m, LearnedMark.serializer(), ExtraMarkRow.spot(id, i, n))) }
            },
        )
        rows.deleteMembers(id)
        rows.addMembers(
            task.groups.flatMapIndexed { g, group ->
                group.members.mapIndexed { n, m -> MemberRow(id, g, n, contents.close(m, Member.serializer(), MemberRow.spot(id, g, n))) }
            },
        )
    }

    /** @throws Unreadable */
    fun read(row: TaskRow): Task {
        val id = row.id
        val content = contents.open(row.content, TaskContent.serializer(), TaskRow.spot(id))
        val learned = learned(id)
        val steps = find(content.steps, { rows.steps(id) }, { rows.stepsTheLongWay(id) }).map { r ->
            contents.open(r.content, Step.serializer(), StepRow.spot(id, r.position)).copy(learned = learned[r.position].orEmpty())
        }
        val members = find(content.members.sum(), { rows.members(id) }, { rows.membersTheLongWay(id) })
            .groupBy({ it.place }, { contents.open(it.content, Member.serializer(), MemberRow.spot(id, it.place, it.number)) })
        val groups = content.task.groups.mapIndexed { g, group -> group.copy(members = members[g].orEmpty()) }
        if (steps.size != content.steps || groups.map { it.members.size } != content.members) throw Unreadable(forever = true)
        return content.task.copy(steps = steps, groups = groups)
    }

    /** The index of a table breaks like everything else. Then the rows are still there, it only takes longer to find them. */
    private fun <T> find(count: Int, quickly: () -> List<T>, slowly: () -> List<T>): List<T> {
        val found = try {
            quickly()
        } catch (_: SQLiteDatabaseCorruptException) {
            emptyList()
        }
        if (found.size == count) return found
        damaged()
        return slowly()
    }

    /** By position of the step. The app gets along without them, so a broken one only costs itself. */
    private fun learned(id: String): Map<Int, List<LearnedMark>> {
        val all = try {
            rows.extraMarks(id)
        } catch (_: SQLiteDatabaseCorruptException) {
            damaged()
            emptyList()
        }
        return all.mapNotNull { r ->
            try {
                r.position to contents.open(r.content, LearnedMark.serializer(), ExtraMarkRow.spot(id, r.position, r.number))
            } catch (_: Unreadable) {
                null
            }
        }.groupBy({ it.first }, { it.second })
    }
}
