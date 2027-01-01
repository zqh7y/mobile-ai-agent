package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Presence
import org.junit.Test

/** What came up with the exam of 31 December, each thing as a day that has to go well from now on. */
class FriendsRound16Test {
    private fun check(vararg days: Pair<Int, Int>, twist: Twist12 = Twist12.NONE, wanted: Mark12 = Mark12.RIGHT) {
        for ((job, day) in days) {
            val l = Days12(jobs12.first { it.number == job }).day(day, twist)
            assertWithMessage("job $job day $day $twist: ${l.why}").that(l.mark).isEqualTo(wanted)
        }
    }

    @Test
    fun `the name and when he was there stand in one line`() = check(15 to 1, 15 to 4)

    @Test
    fun `the list beside the open chat is moved, and not the chat`() = check(4 to 1, 4 to 4)

    @Test
    fun `a little picture in the corner is no way back, and the name of the web page is nobody`() = check(7 to 1, 7 to 5)

    @Test
    fun `it says so when a message fails after its chat was left`() = check(15 to 11, twist = Twist12.FAIL_AND_HERS, wanted = Mark12.ASKED)

    @Test
    fun `he or she was there, and nobody is warned of anything`() {
        for (t in listOf("היה/תה פעיל/ה לפני 20 דק'", "был(а) 20 минут назад")) assertWithMessage(t).that(Presence.isQuiet(t)).isTrue()
        for (t in listOf("number given/sold to somebody else", "new owner(s) since Friday")) assertWithMessage(t).that(Presence.isQuiet(t)).isFalse()
    }

    @Test
    fun `a clock beside the message means that it is on its way`() {
        for (t in listOf("🕓", "⏳")) assertWithMessage(t).that(PostSigns.read(t)).isEqualTo(PostSign.ON_ITS_WAY)
        for (t in listOf("🌦️", "at 4 🕓 sharp")) assertWithMessage(t).that(PostSigns.read(t)).isNull()
    }
}
