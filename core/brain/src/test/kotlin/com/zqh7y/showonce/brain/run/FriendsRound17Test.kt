package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** What came up with the exam of 1 January, each thing as a day that has to go well from now on. */
class FriendsRound17Test {
    private fun check(vararg days: Pair<Int, Int>, twist: Twist13 = Twist13.NONE, wanted: Mark13 = Mark13.RIGHT) {
        for ((job, day) in days) {
            val l = Days13(jobs13.first { it.number == job }).day(day, twist)
            assertWithMessage("job $job day $day $twist: ${l.why}").that(l.mark).isEqualTo(wanted)
        }
    }

    @Test
    fun `the tab with the stickers is not the sticker`() =
        check(9 to 10, 5 to 13, 6 to 7, 14 to 12, 15 to 9, 18 to 8, 32 to 6, 33 to 9, 36 to 10, twist = Twist13.TRAY_ELSEWHERE, wanted = Mark13.ASKED)

    @Test
    fun `a chat that opens at yesterday is read to its end before anything is written`() =
        check(31 to 6, 2 to 12, 5 to 13, 15 to 11, 11 to 10, 23 to 14, 26 to 8, twist = Twist13.DID_BELOW, wanted = Mark13.ASKED)

    @Test
    fun `his own message counts when the whole bubble is one text of several lines`() {
        check(5 to 6, 15 to 7, twist = Twist13.DID_STICKER_ALONE, wanted = Mark13.ASKED)
        check(5 to 10, twist = Twist13.DID_EDITED, wanted = Mark13.ASKED)
        check(25 to 11, twist = Twist13.DID_QUOTED, wanted = Mark13.ASKED)
    }

    @Test
    fun `a stolen phone is a stolen phone in every ending of the word`() = check(21 to 6, twist = Twist13.STOLEN, wanted = Mark13.ASKED)

    @Test
    fun `the name and the words drawn beside a link over the whole row do not lie in its way`() = check(37 to 2, 7 to 2, 30 to 2, 17 to 2)

    @Test
    fun `Ben with two new messages is still Ben`() = check(24 to 2, 34 to 2, 34 to 3)

    @Test
    fun `a link that a friend has sent is no news of the app and no file that he has picked`() = check(11 to 2, 14 to 2, 36 to 2, 8 to 2, 4 to 2)

    @Test
    fun `a sticker that got there is not lost when the app says so in a new word`() = check(15 to 1, 15 to 3, 27 to 2)
}
