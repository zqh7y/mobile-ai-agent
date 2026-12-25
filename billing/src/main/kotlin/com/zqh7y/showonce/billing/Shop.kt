package com.zqh7y.showonce.billing

import android.app.Activity
import com.zqh7y.showonce.tokens.KnownPlan
import com.zqh7y.showonce.tokens.Tier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the plans page shows. */
data class Shelf(
    /** Prices by plan. Empty while Google Play sells nothing or doesn't answer: then nobody ever reads about plans. */
    val prices: Map<Tier, String> = emptyMap(),
    /** The subscription renews. That can go on next to [Tier.FOREVER] until the user cancels it. */
    val hasPlus: Boolean = false,
    val hasForever: Boolean = false,
    /** Something was bought, but the money isn't there yet. */
    val isPending: Boolean = false,
    /** Google Play didn't answer the last time. */
    val isOff: Boolean = false,
)

/** What the user should hear about. */
sealed interface ShopNews {
    /** @property plusRenews somebody with the subscription bought the one-time product, and pays twice until he cancels. */
    data class Bought(val tier: Tier, val plusRenews: Boolean = false) : ShopNews
    data object Pending : ShopNews

    /** Google Play doesn't answer, though the user wanted something from it. */
    data object Off : ShopNews

    /** There is no purchase to bring back. */
    data object Nothing : ShopNews
    data object Ended : ShopNews
}

/**
 * What the user has and what he could buy. Google Play knows it, this class only asks: at the start, when the
 * app comes to the front and after a sale. All functions are called on the main thread.
 * @param known what Google Play said last. @param keep remembers it, so that it counts for 14 days without an answer.
 */
class Shop(
    private val scope: CoroutineScope,
    var counter: Counter,
    private val clock: () -> Long,
    private val known: () -> KnownPlan?,
    private val keep: (KnownPlan) -> Unit,
    private val tell: (ShopNews) -> Unit,
) {
    private enum class Why { LOOK, SALE, RESTORE }

    private val _shelf = MutableStateFlow(Shelf())
    val shelf: StateFlow<Shelf> = _shelf.asStateFlow()
    private val turn = Mutex()
    private var selling = false

    /** What Google Play said last. It takes a moment until it is written down, and somebody may look again before that. */
    private var heard: KnownPlan? = null

    /** What counts right now, also when Google Play doesn't answer. */
    val tier: Tier get() = listOfNotNull(known(), heard).maxByOrNull { it.at }?.tier(clock()) ?: Tier.FREE

    /** The app came to the front. */
    fun look() = ask(Why.LOOK)

    /** The same without a page, and it comes back with the answer. */
    suspend fun check() = turn.withLock { answer(Why.LOOK) }

    /** "I already have a purchase". */
    fun restore() = ask(Why.RESTORE)

    fun buy(from: Activity, tier: Tier) {
        if (selling) return
        selling = true
        counter.sell(from, tier) { how ->
            selling = false
            when (how) {
                Sale.DONE, Sale.ALREADY_OWNED -> ask(Why.SALE)
                Sale.CANCELLED -> Unit
                Sale.OFF -> tell(ShopNews.Off)
            }
        }
    }

    /** The app left the front. The window of Google Play lies over it, too, so a sale isn't cut off. */
    fun rest() {
        if (!selling) counter.rest()
    }

    private fun ask(why: Why) {
        scope.launch { turn.withLock { answer(why) } }
    }

    private suspend fun answer(why: Why) {
        val offers = counter.offers()
        val owned = counter.owned()
        if (owned == null) {
            _shelf.update { it.copy(isOff = true) }
            if (why != Why.LOOK) tell(ShopNews.Off)
            return
        }
        // If it doesn't work now, the next look tries it again. There are three days for it.
        for (o in owned) if (o.isPaid && !o.isConfirmed) counter.confirm(o.token)
        val paid = owned.filter { it.isPaid }.map { it.tier }
        val before = tier
        val now = paid.maxOrNull() ?: Tier.FREE
        val wasPending = _shelf.value.isPending
        _shelf.value = Shelf(
            prices = offers.orEmpty().associate { it.tier to it.price },
            hasPlus = Tier.PLUS in paid,
            hasForever = Tier.FOREVER in paid,
            isPending = owned.any { !it.isPaid },
            isOff = offers == null,
        )
        // An empty answer from somebody who never bought anything is nothing to remember.
        if (now != Tier.FREE || known() != null || heard != null) keep(KnownPlan(now, clock()).also { heard = it })
        val pending = _shelf.value.isPending
        when {
            // What he has already is nothing to thank for while he waits for something better.
            pending && now == before && why != Why.LOOK -> tell(ShopNews.Pending)

            now > before || now != Tier.FREE && why != Why.LOOK -> tell(
                ShopNews.Bought(
                    now,
                    plusRenews =
                    now == Tier.FOREVER && owned.any { it.tier == Tier.PLUS && it.isPaid && it.renews },
                ),
            )

            now < before -> tell(ShopNews.Ended)

            pending && (!wasPending || why != Why.LOOK) -> tell(ShopNews.Pending)

            why == Why.RESTORE -> tell(ShopNews.Nothing)
        }
    }
}
