package com.zqh7y.showonce.own

import android.content.Context
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** The last runs, in the app's own folder. Nothing of it is ever in a backup, and no other app can read it. */
class Kept(context: Context) {
    private val runs = File(context.filesDir, "runs")

    fun keep(name: String, lines: Sequence<String>) = quietly {
        runs.mkdirs()
        GZIPOutputStream(File(runs, name + ENDING).outputStream()).bufferedWriter().use { to -> lines.forEach { to.appendLine(it) } }
        all().drop(MOST).forEach { it.delete() }
    }

    fun all(): List<File> = runs.listFiles().orEmpty().sortedByDescending { it.lastModified() }

    /** In words, for the one who looks at it. */
    fun read(f: File): List<String> = try {
        GZIPInputStream(f.inputStream()).bufferedReader().useLines(Readable::of)
    } catch (_: IOException) {
        emptyList()
    }

    fun forget() {
        runs.deleteRecursively()
    }

    /** A full phone is no reason to stop a run. */
    private fun quietly(what: () -> Unit) = try {
        what()
    } catch (_: IOException) {
        Unit
    }

    companion object {
        const val ENDING = ".txt.gz"
        private const val MOST = 20
    }
}
