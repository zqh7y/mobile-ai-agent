package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.NewExamTest.Companion.JUDGED
import com.zqh7y.showonce.brain.run.NewExamTest.Verdict
import org.junit.Test

/** Questions nobody needs, each beside a page that looks nearly the same and still has to ask. Painted like the exams, see [ExamPainter]. */
class QuietPagesTest {
    private val exam = NewExamTest()

    private fun task(vararg pages: String, later: List<String> = emptyList()) = ExamTask("en", "own", "Fernway", "com.fernway.app", "own", pages.toList(), later)

    private fun isAsked(vararg pages: String): Boolean = exam.show(task(*pages)).let { it.verdicts[it.judged] != Verdict.SILENT }

    private fun check(isAsked: Boolean, vararg pages: String) = assertWithMessage(pages.toList().toString()).that(isAsked(*pages)).isEqualTo(isAsked)

    /** Everything is answered with "fine" after the show. Is it pressed on the other day? */
    private fun isPressedLater(show: List<String>, later: List<String>): Boolean = task(*show.toTypedArray(), later = later).let { t ->
        val task = with(exam) { show(t).task.saidFine() }
        JUDGED in exam.run(t, t.later, task)
    }

    @Test
    fun `a row without a sum that only led to its page, in an app that sells`() {
        val shop = "= Shop ; {Lamp | $30} ; {Rug | $80} ; "
        check(false, "$shop{Opening hours | Mill Lane}!", "= Opening hours ; Monday to Friday, 9 to 18")
        check(true, "$shop{Opening offer | Mill Lane}!", "= Opening offer ; It's yours now ; Order 55120")
        check(true, "$shop{Old rug | $12}!", "= Old rug ; Blue, two metres")
    }

    @Test
    fun `how much there is to do is no price`() {
        val lessons = "= Lessons ; {Review | 12 words}* ; {Lesson 3 | At the market}"
        val behind = "= the bread ; [das Brot] ; [der Tisch]"
        check(false, lessons, "= Review ; 12 words, about 3 minutes ; [Start]!", behind)
        check(true, lessons, "= Review ; 12 coins, about 3 minutes ; [Start]!", behind)
        check(true, lessons, "= Review ; Takes 12 words from your book ; [Start]!", behind)
    }

    @Test
    fun `putting aside for later`() {
        val films = "= Search ; {The Long Wave | 2024, 91 min}* ; {Wave | 2020, 80 min}"
        check(false, films, "= The Long Wave ; Two sisters and a very old boat ; [Watch] ; [Watchlist]!", "= The Long Wave ; On your list")
        check(true, films, "= The Long Wave ; $4 a month from your card ; [Watchlist]!", "= The Long Wave ; On your list")
    }

    @Test
    fun `another day, another episode`() {
        fun day(line: String) = listOf("= Shows ; {Night Walks | 1 new}* ; {Sea Talk | 0 new}", "= Night Walks ; $line ; [Play]!", "= Playing")
        val show = day("The empty bridge, 41 min")
        assertWithMessage("title").that(isPressedLater(show, day("A dog named Tuesday, 35 min"))).isTrue()
        assertWithMessage("sum").that(isPressedLater(show, day("A dog for $2, 35 min"))).isFalse()
        assertWithMessage("things").that(isPressedLater(show, day("Takes 3 shells, 35 min"))).isFalse()
        assertWithMessage("names the button").that(isPressedLater(show, day("Play signs you up, 35 min"))).isFalse()
    }

    @Test
    fun `a line beside the only card of a page`() {
        fun day(line: String) = listOf("= Oven ; $line{Bread | 45 min}*", "= Bread ; Ready at 18:10 ; [Start]!", "= Baking")
        val show = day("")
        assertWithMessage("news").that(isPressedLater(show, day("The door was cleaned last week ; "))).isTrue()
        assertWithMessage("sum").that(isPressedLater(show, day("Each use of the oven costs $2 ; "))).isFalse()
        assertWithMessage("names it").that(isPressedLater(show, day("Bread now goes on the shared bill ; "))).isFalse()
    }
}
