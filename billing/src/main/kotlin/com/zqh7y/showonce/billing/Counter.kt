package com.zqh7y.showonce.billing

import android.app.Activity
import com.zqh7y.showonce.tokens.Tier

/** What is for sale. @property price in the words of Google Play. */
data class Offer(val tier: Tier, val price: String)

/**
 * What this Google account has.
 * @property isPaid false while the money isn't there yet, for example when somebody pays in cash at a kiosk.
 * @property isConfirmed Google gives the money back when the app doesn't say within three days that it knows about it.
 */
data class Owned(val tier: Tier, val isPaid: Boolean, val isConfirmed: Boolean, val token: String, val renews: Boolean = false)

/** How the window of Google Play was left. */
enum class Sale { DONE, CANCELLED, ALREADY_OWNED, OFF }

/** The few things one can ask Google Play. Everything around it is in [Shop] and can be tested without a shop. */
interface Counter {
    /** Null: no answer. Empty: nothing is for sale. */
    suspend fun offers(): List<Offer>?

    /** Null: no answer. */
    suspend fun owned(): List<Owned>?
    suspend fun confirm(token: String): Boolean

    /** Opens the window of Google Play, which asks before anything is paid. [left] comes once, when the window is gone. */
    fun sell(from: Activity, tier: Tier, left: (Sale) -> Unit)

    /** Nobody is looking any more, so nothing has to stay open. */
    fun rest()
}
