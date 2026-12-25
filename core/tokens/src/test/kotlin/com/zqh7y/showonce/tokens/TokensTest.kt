package com.zqh7y.showonce.tokens

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** Counting tokens, and every trick with the clock. */
class TokensTest {
    private val hour = 60 * 60 * 1000L
    private val noon = 1_800_000_000_000L

    /** The phone runs since a day. */
    private fun at(after: Long, clock: Long = noon + after, boot: Int = 7) = Moment(clock, 24 * hour + after, boot)

    private fun left(s: TokenState, m: Moment, t: Tier = Tier.FREE) = Tokens.now(s, t, m).left

    @Test
    fun `a new phone is full`() {
        assertThat(Tokens.now(TokenState(), Tier.FREE, at(0))).isEqualTo(TokensNow(100, 100, null))
        assertThat(Tokens.now(TokenState(), Tier.PLUS, at(0)).left).isEqualTo(1000)
        assertThat(Tokens.now(TokenState(), Tier.FOREVER, at(0)).left).isNull()
    }

    @Test
    fun `the window starts with the first run that costs something and ends five hours later`() {
        var s = Tokens.spend(TokenState(), at(0), 0)
        assertThat(s.since).isNull()
        s = Tokens.spend(s, at(hour), 6)
        s = Tokens.spend(s, at(2 * hour), 30)
        assertThat(Tokens.now(s, Tier.FREE, at(3 * hour))).isEqualTo(TokensNow(64, 100, noon + 6 * hour))
        assertThat(left(s, at(6 * hour - 1))).isEqualTo(64)
        assertThat(Tokens.now(s, Tier.FREE, at(6 * hour))).isEqualTo(TokensNow(100, 100, null))
        s = Tokens.spend(s, at(9 * hour), 1)
        assertThat(Tokens.now(s, Tier.FREE, at(9 * hour))).isEqualTo(TokensNow(99, 100, noon + 14 * hour))
    }

    @Test
    fun `a run fits or it doesn't start`() {
        val s = Tokens.spend(TokenState(), at(0), 92)
        assertThat(Tokens.fits(s, Tier.FREE, at(1), 8)).isEqualTo(Fit.Yes)
        assertThat(Tokens.fits(s, Tier.FREE, at(1), 12)).isEqualTo(Fit.No(12, 8, noon + 5 * hour))
        assertThat(Tokens.fits(s, Tier.PLUS, at(1), 12)).isEqualTo(Fit.Yes)
        assertThat(Tokens.fits(s, Tier.FOREVER, at(1), 100_000)).isEqualTo(Fit.Yes)
    }

    @Test
    fun `a task longer than everything runs when nothing was used and takes it all`() {
        assertThat(Tokens.fits(TokenState(), Tier.FREE, at(0), 260)).isEqualTo(Fit.Yes)
        val s = Tokens.spend(TokenState(), at(0), 260)
        assertThat(left(s, at(1))).isEqualTo(0)
        assertThat(Tokens.fits(s, Tier.FREE, at(1), 1)).isEqualTo(Fit.No(1, 0, noon + 5 * hour))
        assertThat(Tokens.fits(Tokens.spend(TokenState(), at(0), 1), Tier.FREE, at(1), 260)).isInstanceOf(Fit.No::class.java)
    }

    @Test
    fun `putting the clock forward gives nothing while the phone runs`() {
        val s = Tokens.spend(TokenState(), at(0), 100)
        assertThat(left(s, at(hour, clock = noon + 100 * hour))).isEqualTo(0)
        // What is shown still fits to the clock on the wall.
        assertThat(Tokens.now(s, Tier.FREE, at(hour, clock = noon + 100 * hour)).fullAt).isEqualTo(noon + 104 * hour)
        assertThat(left(s, at(5 * hour, clock = noon - 100 * hour))).isEqualTo(100)
    }

    @Test
    fun `after a restart the clock counts, but time never goes back`() {
        val s = Tokens.spend(TokenState(), at(0), 100)
        // The phone was off for six hours.
        assertThat(left(s, Moment(noon + 6 * hour, 1000, 8))).isEqualTo(100)
        assertThat(left(s, Moment(noon + 2 * hour, 1000, 8))).isEqualTo(0)
        // Somebody put the clock back a year. The rest of the window is never longer than five hours, and the second since the start counts.
        val back = Moment(noon - 9000 * hour, 1000, 8)
        assertThat(Tokens.now(s, Tier.FREE, back).fullAt).isEqualTo(back.clock + 5 * hour - 1000)
        val anchored = Tokens.anchored(s, back)
        assertThat(left(anchored, Moment(back.clock + 5 * hour, 1000 + 5 * hour, 8))).isEqualTo(100)
    }

    @Test
    fun `a clock that was wrong at first punishes nobody`() {
        // Started without a network in 1970, and later the phone got the real time.
        val early = Moment(1000, 1000, 1)
        val s = Tokens.spend(TokenState(), early, 40)
        assertThat(left(s, Moment(noon, 1000 + 5 * hour, 1))).isEqualTo(100)
        assertThat(left(s, Moment(noon, 5000, 2))).isEqualTo(100)
    }

    @Test
    fun `the end of a plan keeps what was used`() {
        val s = Tokens.spend(TokenState(), at(0), 600)
        assertThat(left(s, at(1), Tier.PLUS)).isEqualTo(400)
        assertThat(left(s, at(1), Tier.FREE)).isEqualTo(0)
        assertThat(left(s, at(5 * hour), Tier.FREE)).isEqualTo(100)
    }

    @Test
    fun `only steps of the app cost something`() {
        val steps = listOf(
            Step("a", StepKind.OPEN_APP),
            Step("b", StepKind.PRESS),
            Step("c", StepKind.PRESS, sometimes = true),
            Step("d", StepKind.YOUR_TURN, doer = Doer.USER),
        )
        assertThat(Tokens.cost(Task("t", "T", steps))).isEqualTo(2)
    }

    @Test
    fun `without Google Play the subscription counts for 14 days, and what was paid once stays`() {
        val day = 24 * 60 * 60 * 1000L
        val plus = KnownPlan(Tier.PLUS, at = 0)
        assertThat(plus.tier(14 * day)).isEqualTo(Tier.PLUS)
        assertThat(plus.tier(14 * day + 1)).isEqualTo(Tier.FREE)
        assertThat(KnownPlan(Tier.FOREVER, at = 0).tier(400 * day)).isEqualTo(Tier.FOREVER)
    }

    @Test
    fun `after a clock that was ahead and a restart the tokens come back in time`() {
        for (ahead in listOf(3 * hour, 24 * 365 * hour)) {
            var s = Tokens.spend(TokenState(), Moment(noon + ahead, 24 * hour, 7), 100)

            // The clock is right again, and the phone was started again half an hour ago.
            fun later(after: Long, boot: Int = 8) = Moment(noon + after, after, boot)
            assertThat(left(s, later(hour / 2))).isEqualTo(0)
            assertThat(Tokens.now(s, Tier.FREE, later(hour / 2)).fullAt).isEqualTo(noon + 5 * hour)
            assertThat(left(s, later(5 * hour))).isEqualTo(100)
            // Somebody who starts it again and again loses only the time in which it was off.
            s = Tokens.anchored(s, later(3 * hour))
            assertThat(left(s, Moment(noon + 6 * hour, hour, 9))).isEqualTo(0)
            assertThat(left(s, Moment(noon + 7 * hour, 2 * hour, 9))).isEqualTo(100)
        }
    }

    @Test
    fun `as long as the phone runs, a clock that is put forward after a restart fills nothing`() {
        val s = Tokens.anchored(Tokens.spend(TokenState(), at(0), 100), Moment(noon + hour, hour / 2, 8))
        assertThat(left(s, Moment(noon + 100 * hour, hour, 8))).isEqualTo(0)
    }
}
