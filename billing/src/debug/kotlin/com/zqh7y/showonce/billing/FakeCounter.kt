package com.zqh7y.showonce.billing

import android.app.Activity
import com.zqh7y.showonce.tokens.Tier

/** A shop for tests, only in the debug build. Everything can be set, and nothing costs money. */
class FakeCounter(var offers: List<Offer>? = listOf(Offer(Tier.PLUS, "$2.99"), Offer(Tier.FOREVER, "$24.99"))) : Counter {
    var owned: List<Owned>? = emptyList()

    /** How the next window ends. The purchase itself has to be put into [owned]. */
    var ends = Sale.DONE
    val confirmed = ArrayList<String>()
    var confirms = true
    var rests = 0
        private set

    /** What the user has from now on. */
    fun has(vararg tiers: Tier, paid: Boolean = true) {
        owned = tiers.map { Owned(it, paid, isConfirmed = false, token = "token of $it", renews = it == Tier.PLUS) }
    }

    override suspend fun offers(): List<Offer>? = offers

    override suspend fun owned(): List<Owned>? = owned?.map { if (it.token in confirmed) it.copy(isConfirmed = true) else it }

    override suspend fun confirm(token: String): Boolean {
        if (confirms) confirmed += token
        return confirms
    }

    override fun sell(from: Activity, tier: Tier, left: (Sale) -> Unit) {
        if (ends == Sale.DONE &&
            owned.orEmpty().none { it.tier == tier }
        ) {
            owned = owned.orEmpty() + Owned(tier, isPaid = true, isConfirmed = false, token = "token of $tier", renews = tier == Tier.PLUS)
        }
        left(ends)
    }

    override fun rest() {
        rests++
    }
}
