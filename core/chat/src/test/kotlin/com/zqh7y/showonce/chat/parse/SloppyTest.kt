package com.zqh7y.showonce.chat.parse

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** Each of these is one way people write, with other words than in the two exams. */
class SloppyTest {
    private val p = parser()

    private fun check(vararg rows: Pair<String, String>) {
        val wrong = rows.mapNotNull { (text, meant) -> p.said(text).takeIf { it != meant }?.let { "$text: $it instead of $meant" } }
        assertWithMessage(wrong.joinToString("\n")).that(wrong).isEmpty()
    }

    @Test
    fun `the wrong keyboard and the wrong alphabet`() = check(
        "elfkb enhj" to "delete Утро",
        "вудуеу ьщктштп" to "delete Morning",
        "cthbb" to "run Серии",
        "zapusti rabotu" to "run Работа",
        "udali rabotu" to "delete Работа",
    )

    @Test
    fun `two of one thing are corrected and not added`() = check(
        "morning at 7 not 8" to "time Morning 7:00",
        "не в 9 а в 10" to "time - 10:00",
        "sorry I meant 7:45" to "time - 7:45",
        "ой я ошиблась в 7" to "time - 7:00",
        "morning an hour later" to "when Morning",
    )

    @Test
    fun `several wishes at once`() = check(
        "delete work and delete morning" to "delete Work + delete Morning",
        "run work, then morning" to "run Work + run Morning",
        "hi, run work" to "run Work",
        // One "delete" and two names could be a slip, and it is asked what is meant.
        "delete work and morning" to "?",
    )

    @Test
    fun `a not is never overlooked`() {
        val english = listOf("please do not delete my morning", "i never said delete work", "dont run work pls")
        val russian = listOf("пожалуйста не надо удалять утро", "не трогай работу", "только не запускай утро")
        for (text in english + russian) {
            val c = p.parse(text)
            assertWithMessage(text).that(c is Command.Delete || c is Command.Run || c is Command.Both || c is Command.DeleteEverything || c is Command.RemoveTime && !c.isGuess).isFalse()
        }
    }

    @Test
    fun `a question starts nothing`() {
        for (text in listOf("is it time for work", "do i need to do work now", "should i start work again", "надо ли делать работу", "should i do it again", "once", "more", "same")) {
            val c = p.parse(text)
            assertWithMessage(text).that(c is Command.Run && (c.task as? Which.One)?.asks != true || c == Command.Again || c == Command.GoOn).isFalse()
        }
    }

    @Test
    fun `a yes is never guessed`() {
        for (text in listOf("yesss pls", "lf", "da", "yes but not now", "да нет", "ну даа", "yeah no", "ok wait", "ага щас")) {
            assertWithMessage(text).that(p.parse(text)).isNotEqualTo(Command.Yes)
        }
    }

    @Test
    fun `how often a day it can't be is known without being a command`() {
        for ((text, name) in listOf("morning every 3 hours" to "t1", "работа в 9 и в 18" to "t6")) {
            assertWithMessage(text).that(p.parse(text)).isNull()
            assertWithMessage(text).that((p.tooOften(text) as? Which.One)?.id).isEqualTo(name)
        }
        for (text in listOf("morning at 8", "pizza", "", "delete morning")) assertWithMessage(text).that(p.tooOften(text)).isNull()
    }
}
