package com.zqh7y.showonce.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * The tables of the database. `content` holds the whole thing, closed with a Seal. The other columns are only there to find, sort
 * and clean. They are part of the spot of the content, so whoever changes one of them makes the content unreadable.
 */

private const val CONTENT = "content"

/** A task without its steps and people. Those have rows of their own. */
@Entity(tableName = "Task")
internal class TaskRow(
    @PrimaryKey val id: String,
    val content: ByteArray,
    /** This version of the app can't read it, and the user was told. */
    val reported: Boolean = false,
) {
    companion object {
        fun spot(id: String) = Spot("Task", id, CONTENT)
    }
}

@Entity(
    tableName = "Step",
    primaryKeys = ["task", "position"],
    foreignKeys = [ForeignKey(TaskRow::class, parentColumns = ["id"], childColumns = ["task"], onDelete = ForeignKey.CASCADE)],
)
internal class StepRow(val task: String, val position: Int, val content: ByteArray) {
    companion object {
        fun spot(task: String, position: Int) = Spot("Step", task, position, CONTENT)
    }
}

/** A mark the app learned for a step. Who chooses which ones stay is the `Learner` of the brain. */
@Entity(
    tableName = "ExtraMark",
    primaryKeys = ["task", "position", "number"],
    foreignKeys = [ForeignKey(TaskRow::class, parentColumns = ["id"], childColumns = ["task"], onDelete = ForeignKey.CASCADE)],
)
internal class ExtraMarkRow(val task: String, val position: Int, val number: Int, val content: ByteArray) {
    companion object {
        fun spot(task: String, position: Int, number: Int) = Spot("ExtraMark", task, position, number, CONTENT)
    }
}

/**
 * One person of a group, with everything that is different for this person. A row for each, because Android refuses to read
 * rows of more than two megabytes, and a group with many people could get there.
 */
@Entity(
    tableName = "Member",
    primaryKeys = ["task", "place", "number"],
    foreignKeys = [ForeignKey(TaskRow::class, parentColumns = ["id"], childColumns = ["task"], onDelete = ForeignKey.CASCADE)],
)
internal class MemberRow(
    val task: String,
    /** The how-manieth group of the task. */
    val place: Int,
    val number: Int,
    val content: ByteArray,
) {
    companion object {
        fun spot(task: String, place: Int, number: Int) = Spot("Member", task, place, number, CONTENT)
    }
}

/** When a task runs by itself. */
@Entity(
    tableName = "Plan",
    foreignKeys = [ForeignKey(TaskRow::class, parentColumns = ["id"], childColumns = ["task"], onDelete = ForeignKey.CASCADE)],
)
internal class PlanRow(@PrimaryKey val task: String, val content: ByteArray) {
    companion object {
        fun spot(task: String) = Spot("Plan", task, CONTENT)
    }
}

@Entity(
    tableName = "Run",
    indices = [Index("task", "start"), Index("start")],
    foreignKeys = [ForeignKey(TaskRow::class, parentColumns = ["id"], childColumns = ["task"], onDelete = ForeignKey.CASCADE)],
)
internal class RunRow(
    @PrimaryKey(autoGenerate = true) val number: Long,
    val task: String,
    val start: Long,
    /** It came to its end. */
    val done: Boolean,
    val content: ByteArray,
) {
    companion object {
        fun spot(task: String, start: Long, done: Boolean) = Spot("Run", task, start, done, CONTENT)
    }
}

/** One line of a chat. The number keeps two lines of the same moment in order, also after one of them was replaced. */
@Entity(tableName = "Message", indices = [Index("id", unique = true), Index("at")])
internal class MessageRow(
    @PrimaryKey(autoGenerate = true) val number: Long,
    val id: String,
    val at: Long,
    val content: ByteArray,
    /** An id, like the one of a task. Null in rows from the time when there was only one chat. */
    val chat: String?,
) {
    companion object {
        fun spot(id: String, at: Long, chat: String?) = if (chat == null) Spot("Message", id, at, CONTENT) else Spot("Message", id, at, chat, CONTENT)
    }
}

/** An app the user told us never to touch. In a table of its own, so that it survives when the settings can't be read. */
@Entity(tableName = "NoTouch")
internal class NoTouchRow(@PrimaryKey val number: Int, val content: ByteArray) {
    companion object {
        fun spot(number: Int) = Spot("NoTouch", number, CONTENT)
    }
}

/** Things there is only one of: the settings, the tokens, what the chat remembers, and the key for all the contents. */
@Entity(tableName = "Value")
internal class ValueRow(@PrimaryKey val name: String, val content: ByteArray) {
    companion object {
        const val KEY = "key"
        const val SETTINGS = "settings"
        const val TOKENS = "tokens"
        const val MEMORY = "memory"
        const val RUNNING = "running"

        fun spot(name: String) = Spot("Value", name, CONTENT)
    }
}
