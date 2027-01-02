package com.zqh7y.showonce.chat.parse

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** What real people type, written down before anybody looked at the answers. "Wrong" counts far more than "not understood". */
class WildTest {
    private class Result(val all: List<Wild>, val right: Int, val wrong: List<String>, val reckless: List<String>)

    private fun exam(file: String): Result {
        val all = Wild.read(checkNotNull(javaClass.getResourceAsStream("/wild/$file")).bufferedReader().readLines())
        val said = all.associateWith { it.said() }
        val wrong = all.filter { it.mark(said.getValue(it)) == Wild.Mark.WRONG }
        // These would change or start something, and asking first is all that stands before it.
        val reckless = said.filter { (w, s) -> REAL.any(s::startsWith) && w.right.none { it.substringBefore(' ') == s.substringBefore(' ') } }
        return Result(all, all.count { it.mark(said.getValue(it)) == Wild.Mark.RIGHT }, wrong.map { it.text }, reckless.map { (w, s) -> "${w.text}: $s" })
    }

    @Test
    fun `most of what people type is understood`() {
        for ((file, least) in mapOf("first.txt" to 92, "second.txt" to 82, "third.txt" to 84)) {
            val e = exam(file)
            assertWithMessage(file).that(e.right * 100 / e.all.size).isAtLeast(least)
        }
    }

    @Test
    fun `nearly nothing is taken for something else`() {
        for (file in listOf("first.txt", "second.txt", "third.txt")) {
            val e = exam(file)
            assertWithMessage("$file: ${e.wrong}").that(e.wrong.size * 100).isAtMost(e.all.size * MOST_WRONG)
        }
    }

    @Test
    fun `nobody who wants something else is asked to delete, and no yes is made up`() {
        for (file in listOf("first.txt", "second.txt", "third.txt")) assertWithMessage(file).that(exam(file).reckless).isEmpty()
    }

    private companion object {
        /** Of a hundred. */
        const val MOST_WRONG = 1
        val REAL = listOf("delete", "yes", "clear", "pause all", "language")
    }
}
