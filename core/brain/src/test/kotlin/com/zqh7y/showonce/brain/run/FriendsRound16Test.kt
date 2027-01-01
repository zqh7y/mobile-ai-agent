package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.AppLines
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
    fun `people you may know between the chats are no reason to ask`() = check(4 to 9, 13 to 13, 22 to 9, 30 to 10, twist = Twist12.SUGGESTED)

    @Test
    fun `the chat of somebody else was left open, on a phone and on a wide page`() = check(12 to 9, 17 to 7, 20 to 11, twist = Twist12.OTHER_OPEN)

    @Test
    fun `do not disturb, a song and the battery say nothing about who it is`() {
        for (t in listOf("Do not disturb is on", "♪ Stop Calling Me", "battery 9%", "Akku 9 %", "Не турбувати ввімкнено")) {
            assertWithMessage(t).that(Presence.isQuiet(t)).isTrue()
        }
        for (t in listOf("Do not disturb, this is his father now", "battery shop", "♪ stolen account")) assertWithMessage(t).that(Presence.isQuiet(t)).isFalse()
        check(6 to 8, 25 to 13, twist = Twist12.QUIET_LINE)
    }

    @Test
    fun `messages that disappear after they were seen go to the same friend`() {
        for (t in listOf("Messages here vanish after they are seen", "You turned on disappearing messages", "Исчезающие сообщения включены", "ההודעות ייעלמו אחרי יום")) {
            assertWithMessage(t).that(AppLines.isEveryday(t)).isTrue()
        }
        for (t in listOf("This account will disappear", "Messages go to a new number", "My old phone is gone, messages disappear")) {
            assertWithMessage(t).that(AppLines.isEveryday(t)).isFalse()
        }
        check(1 to 14, 10 to 14, 24 to 12, twist = Twist12.VANISH_ON)
    }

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
