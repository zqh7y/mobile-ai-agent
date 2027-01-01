package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** What came up with the second exam of 1 January, each thing as a day that has to go well from now on. */
class FriendsRound18Test {
    private fun check(vararg days: Pair<Int, Int>, twist: Twist14 = Twist14.NONE, wanted: Mark14 = Mark14.RIGHT) {
        for ((job, day) in days) {
            val l = Days14(jobs14.first { it.number == job }).day(day, twist)
            assertWithMessage("job $job day $day $twist: ${l.why}").that(l.mark).isEqualTo(wanted)
        }
    }

    @Test
    fun `a number that belongs to somebody else now gets nothing without a question`() =
        check(27 to 12, 9 to 10, twist = Twist14.PASSED_ON, wanted = Mark14.ASKED)

    @Test
    fun `a capital letter and an exclamation mark make no other message`() =
        check(11 to 11, 1 to 12, 4 to 10, 17 to 12, 35 to 13, twist = Twist14.DID_LOUDER, wanted = Mark14.ASKED)

    @Test
    fun `a day and an hour in Arabic say that he sent it today`() {
        check(16 to 10, 9 to 6, twist = Twist14.DID_AND_HERS, wanted = Mark14.ASKED)
        check(2 to 8, 9 to 8, 16 to 12, twist = Twist14.DID_ABOVE, wanted = Mark14.ASKED)
    }

    @Test
    fun `a long talk is read up to where the day begins`() =
        check(28 to 10, 10 to 14, 23 to 11, 39 to 8, twist = Twist14.DID_ABOVE, wanted = Mark14.ASKED)

    @Test
    fun `a sticker that he pressed himself may wait for the network as well`() = check(18 to 12, twist = Twist14.NET_BAR, wanted = Mark14.ASKED)

    @Test
    fun `a count of new messages and who sent them are no news`() = check(18 to 1, 0 to 1, 38 to 1, 25 to 1)

    @Test
    fun `a row that is one sentence is called like the friend, and not like the camera beside it`() = check(28 to 1, 21 to 1, 39 to 1)

    @Test
    fun `what he sent yesterday is not from today`() = check(16 to 1, 29 to 1, 9 to 1, 2 to 1)
}
