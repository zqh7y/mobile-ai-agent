package com.zqh7y.showonce.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert

/** When a run began that came to its end. */
internal class DoneRow(val task: String, val start: Long)

/** Where a message stands, without what is in it. */
internal class MessagePlace(val number: Long, val chat: String?)

/** Every question the app asks its database. Contents come out closed. */
@Dao
internal interface Rows {
    // ---- Tasks ------------------------------------------------------------------------------------------------------

    /** In the order they were first kept. */
    @Query("SELECT * FROM Task ORDER BY rowid")
    fun tasks(): List<TaskRow>

    @Query("SELECT * FROM Step WHERE task = :task ORDER BY position")
    fun steps(task: String): List<StepRow>

    /** The plus keeps SQLite away from the index. */
    @Query("SELECT * FROM Step WHERE +task = :task ORDER BY +position")
    fun stepsTheLongWay(task: String): List<StepRow>

    @Query("SELECT * FROM ExtraMark WHERE task = :task ORDER BY position, number")
    fun extraMarks(task: String): List<ExtraMarkRow>

    @Query("SELECT * FROM Member WHERE task = :task ORDER BY place, number")
    fun members(task: String): List<MemberRow>

    @Query("SELECT * FROM Member WHERE +task = :task ORDER BY +place, +number")
    fun membersTheLongWay(task: String): List<MemberRow>

    /** An update, never a new row in place of the old one: that would delete everything that belongs to the task. */
    @Upsert
    fun put(row: TaskRow)

    @Insert
    fun addSteps(rows: List<StepRow>)

    @Insert
    fun addExtraMarks(rows: List<ExtraMarkRow>)

    @Insert
    fun addMembers(rows: List<MemberRow>)

    @Query("DELETE FROM Step WHERE task = :task")
    fun deleteSteps(task: String)

    @Query("DELETE FROM ExtraMark WHERE task = :task")
    fun deleteExtraMarks(task: String)

    @Query("DELETE FROM Member WHERE task = :task")
    fun deleteMembers(task: String)

    /** With its steps, people, time and runs. */
    @Query("DELETE FROM Task WHERE id = :task")
    fun deleteTask(task: String)

    @Query("SELECT * FROM Task WHERE id = :task")
    fun task(task: String): TaskRow?

    @Query("SELECT rowid FROM Task WHERE id = :task")
    fun placeOfTask(task: String): Long?

    @Query("SELECT COUNT(*) FROM Task WHERE rowid = :place")
    fun tasksAt(place: Long): Int

    /** Makes room for one task. The usual way would meet a number that is still in use, so it goes over negative ones. */
    @Query("UPDATE Task SET rowid = -(rowid + 1) WHERE rowid >= :place")
    fun moveTasksAway(place: Long)

    @Query("UPDATE Task SET rowid = -rowid WHERE rowid < 0")
    fun moveTasksBack()

    @Query("INSERT INTO Task (rowid, id, content, reported) VALUES (:place, :id, :content, :reported)")
    fun addTask(place: Long, id: String, content: ByteArray, reported: Boolean)

    @Query("UPDATE Task SET reported = :reported WHERE id = :task")
    fun setReported(task: String, reported: Boolean)

    // ---- Times ------------------------------------------------------------------------------------------------------

    @Query("SELECT * FROM `Plan` ORDER BY rowid")
    fun plans(): List<PlanRow>

    @Upsert
    fun put(row: PlanRow)

    @Query("SELECT * FROM `Plan` WHERE task = :task")
    fun plan(task: String): PlanRow?

    @Query("DELETE FROM `Plan` WHERE task = :task")
    fun deletePlan(task: String)

    // ---- Runs -------------------------------------------------------------------------------------------------------

    @Query("SELECT * FROM Run WHERE :task IS NULL OR task = :task ORDER BY start DESC, number DESC LIMIT :newest")
    fun runs(task: String?, newest: Int): List<RunRow>

    @Query("SELECT task, start FROM Run WHERE done = 1 AND start >= :from ORDER BY start")
    fun doneSince(from: Long): List<DoneRow>

    @Query("SELECT COUNT(*) FROM Run WHERE task = :task AND start >= :from")
    fun countRuns(task: String, from: Long): Int

    @Insert
    fun add(row: RunRow)

    @Query("DELETE FROM Run WHERE start < :time")
    fun deleteRunsBefore(time: Long): Int

    // ---- Chat -------------------------------------------------------------------------------------------------------

    /** The newest first. */
    @Query("SELECT * FROM Message ORDER BY at DESC, number DESC LIMIT :newest")
    fun messages(newest: Int): List<MessageRow>

    @Query("SELECT number, chat FROM Message ORDER BY at DESC, number DESC")
    fun messagePlaces(): List<MessagePlace>

    @Query("SELECT * FROM Message WHERE number IN (:numbers) ORDER BY at DESC, number DESC")
    fun messages(numbers: List<Long>): List<MessageRow>

    @Query("SELECT * FROM Message WHERE chat = :chat")
    fun messagesOf(chat: String): List<MessageRow>

    @Query("SELECT * FROM Message WHERE chat IS NULL ORDER BY at, number")
    fun messagesWithoutChat(): List<MessageRow>

    @Query("UPDATE Message SET at = :at, content = :content, chat = :chat WHERE id = :id")
    fun replaceMessage(id: String, at: Long, content: ByteArray, chat: String?): Int

    @Query("DELETE FROM Message WHERE id = :id")
    fun deleteMessage(id: String): Int

    @Query("DELETE FROM Message WHERE chat = :chat")
    fun deleteMessagesOf(chat: String): Int

    @Insert
    fun add(row: MessageRow)

    @Query("DELETE FROM Message WHERE at < :time")
    fun deleteMessagesBefore(time: Long): Int

    @Query("DELETE FROM Message")
    fun deleteMessages()

    // ---- Everything else --------------------------------------------------------------------------------------------

    @Query("SELECT * FROM NoTouch ORDER BY number")
    fun noTouch(): List<NoTouchRow>

    @Insert
    fun addNoTouch(rows: List<NoTouchRow>)

    @Query("DELETE FROM NoTouch")
    fun deleteNoTouch()

    @Query("SELECT content FROM Value WHERE name = :name")
    fun value(name: String): ByteArray?

    @Upsert
    fun put(row: ValueRow)

    @Query("DELETE FROM Value WHERE name = :name")
    fun deleteValue(name: String)
}
