package com.zqh7y.showonce.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File

/**
 * Most changes of the model need no new version here: contents are JSON, and a new field has a value for old ones. A change
 * of a table does. Then raise [VERSION], build once (that writes the new plan into `schemas/`), and add the way from the
 * old version to [ways]. `OtherVersionsTest` tries every version that ever existed.
 */
@Database(
    entities = [
        TaskRow::class, StepRow::class, ExtraMarkRow::class, MemberRow::class, PlanRow::class, RunRow::class, MessageRow::class, NoTouchRow::class,
        ValueRow::class,
    ],
    version = StoreDatabase.VERSION,
)
internal abstract class StoreDatabase : RoomDatabase() {
    abstract fun rows(): Rows

    /** Nothing that was deleted may stay behind in the file, not even closed. */
    private object Tidy : Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            // Zeros over everything that is deleted.
            set(db, "secure_delete = ON")
            // The journal holds pages from before a change. It is emptied after every change, on every phone.
            set(db, "journal_mode = TRUNCATE")
        }

        private fun set(db: SupportSQLiteDatabase, what: String) = db.query("PRAGMA $what").use { it.moveToFirst() }
    }

    /** When Android meets one damaged page, it deletes the whole file. This one leaves it alone, so that the rest can be saved. */
    private object KeepsDamaged : SupportSQLiteOpenHelper.Factory {
        private val real = FrameworkSQLiteOpenHelperFactory()

        override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
            val wanted = SupportSQLiteOpenHelper.Configuration.builder(configuration.context).name(configuration.name).callback(Patient(configuration.callback))
            return real.create(wanted.build())
        }

        private class Patient(private val real: SupportSQLiteOpenHelper.Callback) : SupportSQLiteOpenHelper.Callback(real.version) {
            override fun onConfigure(db: SupportSQLiteDatabase) = real.onConfigure(db)
            override fun onCreate(db: SupportSQLiteDatabase) = real.onCreate(db)
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = real.onUpgrade(db, oldVersion, newVersion)
            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = real.onDowngrade(db, oldVersion, newVersion)
            override fun onOpen(db: SupportSQLiteDatabase) = real.onOpen(db)
            override fun onCorruption(db: SupportSQLiteDatabase) = Unit
        }
    }

    /**
     * Every message knows its chat. Without an index, because making one reads the whole table: a file with one damaged page
     * would be lost then, and now only that page is.
     */
    private object ManyChats : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE `Message` ADD COLUMN `chat` TEXT")
    }

    companion object {
        const val VERSION = 2

        /** From every version to the next one. */
        val ways: List<Migration> = listOf(ManyChats)

        fun open(context: Context, file: File): StoreDatabase = Room.databaseBuilder(context, StoreDatabase::class.java, file.path)
            .openHelperFactory(KeepsDamaged)
            .setJournalMode(JournalMode.TRUNCATE)
            .addMigrations(*ways.toTypedArray())
            .addCallback(Tidy)
            .build()
    }
}
