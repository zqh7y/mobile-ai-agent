package com.zqh7y.showonce.tokens

import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Task
import kotlinx.serialization.Serializable
import kotlin.math.abs

/** What somebody has: nothing bought, the subscription, or the one-time product. */
@Serializable
enum class Tier(val tokens: Int?) { FREE(100), PLUS(1_000), FOREVER(null) }

/** A moment as the phone tells it: its clock, the time since it was started, and the how-manieth start this is. */
@Serializable
data class Moment(val clock: Long, val sinceBoot: Long, val boot: Int) {
    /** When the phone was started, by its clock. If that changes, somebody has turned the clock. */
    val started: Long get() = clock - sinceBoot
}

/** A place where the phone's own time was tied to ours. */
@Serializable
data class Anchor(val time: Long, val sinceBoot: Long, val boot: Int)

/** What Google Play said last. @property at by the phone's clock. */
@Serializable
data class KnownPlan(val tier: Tier, val at: Long) {
    /**
     * Somebody without a connection doesn't lose what he paid for. A subscription may have ended in the
     * meantime, so it counts for 14 days. What was paid once and for ever counts until Google Play says otherwise.
     */
    fun tier(now: Long): Tier = if (tier == Tier.FOREVER || abs(now - at) <= TRUST) tier else Tier.FREE

    private companion object {
        const val TRUST = 14 * 24 * 60 * 60 * 1000L
    }
}

@Serializable
data class TokenState(
    /** Used since the window began. */
    val used: Int = 0,
    /** When the window began, in our own time. Null when nothing was used since it was full. */
    val since: Long? = null,
    val anchor: Anchor? = null,
    /** Null for somebody who never bought anything. */
    val plan: KnownPlan? = null,
)

/** @property left null means that there is no limit. @property fullAt by the phone's clock, null when it is full now. */
data class TokensNow(val left: Int?, val of: Int?, val fullAt: Long?)

sealed interface Fit {
    data object Yes : Fit

    /** @property fullAt by the phone's clock. */
    data class No(val need: Int, val left: Int, val fullAt: Long) : Fit
}

/** Counts tokens. Pure: everything it knows is in [TokenState]. */
object Tokens {
    const val WINDOW = 5 * 60 * 60 * 1000L

    /** A task that sends, posts or calls runs at most this often a day, in every plan. */
    const val MOST_RUNS_A_DAY = 50

    /** What a whole run costs: every step the app does itself. */
    fun cost(t: Task): Int = t.flat.count { !it.step.sometimes && it.step.doer == Doer.APP }

    /**
     * Our own time. As long as the phone runs it doesn't care about the clock, so putting the clock forward does
     * nothing. After a restart it believes the clock, but it never goes back, and what has gone by since the start really
     * has. So nobody waits for ever whose clock was ahead once.
     */
    fun time(s: TokenState, m: Moment): Long {
        val a = s.anchor ?: return m.clock
        return if (a.boot == m.boot && m.sinceBoot >= a.sinceBoot) a.time + (m.sinceBoot - a.sinceBoot) else maxOf(a.time + m.sinceBoot, m.clock)
    }

    /** Remembers what time it is. Worth saving whenever something else is saved, so that a restart finds a fresh one. */
    fun anchored(s: TokenState, m: Moment): TokenState = s.copy(anchor = Anchor(time(s, m), m.sinceBoot, m.boot))

    fun now(s: TokenState, tier: Tier, m: Moment): TokensNow {
        val of = tier.tokens ?: return TokensNow(null, null, null)
        val rest = rest(s, m)
        if (rest <= 0 || s.used <= 0) return TokensNow(of, of, null)
        return TokensNow((of - s.used).coerceAtLeast(0), of, m.clock + rest)
    }

    /** May a run that costs [need] tokens begin? It never stops in the middle because of tokens. */
    fun fits(s: TokenState, tier: Tier, m: Moment, need: Int): Fit {
        val n = now(s, tier, m)
        val left = n.left ?: return Fit.Yes
        // A task that is longer than the whole allowance may run when nothing was used yet.
        if (need <= left || left == n.of) return Fit.Yes
        return Fit.No(need, left, n.fullAt ?: m.clock)
    }

    /** After a run that began at [began] and did [steps] steps. Failed runs and the first try cost nothing: don't call it. */
    fun spend(s: TokenState, began: Moment, steps: Int): TokenState {
        if (steps <= 0) return s
        val at = time(s, began)
        val fresh = rest(s, began) <= 0
        return anchored(s.copy(used = if (fresh) steps else s.used + steps, since = if (fresh) at else s.since), began)
    }

    /** How long this window still lasts. */
    private fun rest(s: TokenState, m: Moment): Long = s.since?.let { it + WINDOW - time(s, m) } ?: 0
}
