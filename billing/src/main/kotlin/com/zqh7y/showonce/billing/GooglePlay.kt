package com.zqh7y.showonce.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingFlowParams.ProductDetailsParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.zqh7y.showonce.tokens.Tier
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * The shop on the phone. It talks to the Play Store app, which talks to Google: this app has no internet access
. Knows two products, and nobody has to create them. Without them nothing is for sale.
 */
class GooglePlay(private val context: Context) : Counter {
    private class Product(val id: String, val type: String, val tier: Tier)

    private var client: BillingClient? = null
    private var left: ((Sale) -> Unit)? = null

    /** What Google said about the products. Its window wants to have it back. */
    private val details = HashMap<Tier, ProductDetails>()

    override suspend fun offers(): List<Offer>? {
        val client = open() ?: return null
        // Google wants one question per kind.
        val all = PRODUCTS.groupBy { it.type }.values.map { ask(client, it) ?: return null }.flatten()
        details.clear()
        return PRODUCTS.mapNotNull { p ->
            val d = all.firstOrNull { it.productId == p.id } ?: return@mapNotNull null
            val price = price(d) ?: return@mapNotNull null
            details[p.tier] = d
            Offer(p.tier, price)
        }
    }

    override suspend fun owned(): List<Owned>? {
        val client = open() ?: return null
        return listOf(ProductType.SUBS, ProductType.INAPP).map { type ->
            answer<List<Purchase>> { done ->
                client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { r, all -> done(all.takeIf { r.isFine }) }
            } ?: return null
        }.flatten().flatMap { p ->
            tiers(p).map { Owned(it, p.purchaseState == Purchase.PurchaseState.PURCHASED, p.isAcknowledged, p.purchaseToken, renews(p)) }
        }
    }

    /** Cancelled, it still counts until its end. The library calls this old, but nothing else in a purchase says it. */
    @Suppress("DEPRECATION")
    private fun renews(p: Purchase): Boolean = p.isAutoRenewing

    override suspend fun confirm(token: String): Boolean {
        val client = open() ?: return false
        val what = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()
        return answer { done -> client.acknowledgePurchase(what) { r -> done(r.isFine) } } == true
    }

    override fun sell(from: Activity, tier: Tier, left: (Sale) -> Unit) {
        val client = client
        val d = details[tier]
        if (client == null || d == null) return left(Sale.OFF)
        val what = ProductDetailsParams.newBuilder().setProductDetails(d).apply { offer(d)?.let(::setOfferToken) }.build()
        this.left = left
        val r = client.launchBillingFlow(from, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(what)).build())
        if (!r.isFine) leave(r)
    }

    override fun rest() {
        client?.endConnection()
        client = null
    }

    private fun leave(r: BillingResult) {
        val tell = left ?: return
        left = null
        tell(
            when (r.responseCode) {
                BillingResponseCode.OK -> Sale.DONE
                BillingResponseCode.USER_CANCELED -> Sale.CANCELLED
                BillingResponseCode.ITEM_ALREADY_OWNED -> Sale.ALREADY_OWNED
                else -> Sale.OFF
            },
        )
    }

    /** The Play Store app, or null when there is none or it doesn't answer. */
    private suspend fun open(): BillingClient? {
        val c = client ?: BillingClient.newBuilder(context)
            .setListener { r, _ -> leave(r) }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build().also { client = it }
        if (c.isReady) return c
        val ready = answer { done ->
            c.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(r: BillingResult) = done(r.isFine)
                override fun onBillingServiceDisconnected() = done(false)
            })
        }
        return c.takeIf { ready == true }
    }

    private suspend fun ask(client: BillingClient, products: List<Product>): List<ProductDetails>? {
        val list = products.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it.id).setProductType(it.type).build() }
        return answer { done ->
            client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(list).build()) { r, found ->
                done(found.productDetailsList.takeIf { r.isFine })
            }
        }
    }

    /** The price for a month or the price for ever, whatever this product is. Anything else would make our texts wrong. */
    private fun price(d: ProductDetails): String? = if (d.productType == ProductType.SUBS) {
        monthly(d)?.pricingPhases?.pricingPhaseList?.singleOrNull()?.takeIf { it.billingPeriod == A_MONTH }?.formattedPrice
    } else {
        d.oneTimePurchaseOfferDetails?.formattedPrice
    }

    private fun offer(d: ProductDetails): String? = if (d.productType == ProductType.SUBS) monthly(d)?.offerToken else d.oneTimePurchaseOfferDetails?.offerToken

    /** The plain plan, without any special offer. */
    private fun monthly(d: ProductDetails) = d.subscriptionOfferDetails?.firstOrNull { it.basePlanId == MONTHLY && it.offerId == null }

    private fun tiers(p: Purchase): List<Tier> = p.productsList.map { it.productId }.let { ids -> PRODUCTS.filter { it.id in ids }.map { it.tier } }

    private val BillingResult.isFine: Boolean get() = responseCode == BillingResponseCode.OK

    /** Google answers on some thread, sometimes twice and sometimes never. */
    private suspend fun <T> answer(ask: ((T?) -> Unit) -> Unit): T? = withTimeoutOrNull(PATIENCE_MILLIS) {
        suspendCancellableCoroutine { c -> ask { if (c.isActive) c.resume(it) } }
    }

    private companion object {
        const val MONTHLY = "monthly"
        const val A_MONTH = "P1M"
        const val PATIENCE_MILLIS = 10_000L
        val PRODUCTS = listOf(Product("plus", ProductType.SUBS, Tier.PLUS), Product("forever", ProductType.INAPP, Tier.FOREVER))
    }
}
