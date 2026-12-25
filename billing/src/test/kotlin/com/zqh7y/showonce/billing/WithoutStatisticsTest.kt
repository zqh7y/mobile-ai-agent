package com.zqh7y.showonce.billing

import androidx.test.core.app.ApplicationProvider
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

/** We leave out the part of Google's library that sends statistics. The library has to live with that. */
@RunWith(RobolectricTestRunner::class)
class WithoutStatisticsTest {
    @Test
    fun `the sender for statistics is not in the app`() {
        for (name in listOf(
            "com.google.android.datatransport.cct.CctTransportBackend",
            "com.google.firebase.encoders.DataEncoder",
            "com.google.android.gms.location.LocationServices",
        )) {
            val found = runCatching { Class.forName(name) }.isSuccess
            assertThat(found).isFalse()
        }
    }

    @Test
    fun `the library starts without it and says that the store is not there`() {
        val answers = ArrayList<BillingResult>()
        val client = BillingClient.newBuilder(ApplicationProvider.getApplicationContext())
            .setListener { _, _ -> }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                answers += result
            }

            override fun onBillingServiceDisconnected() = Unit
        })
        ShadowLooper.idleMainLooper()
        assertThat(client.isReady).isFalse()
        assertThat(
            answers.map {
                it.responseCode
            },
        ).containsExactly(BillingClient.BillingResponseCode.BILLING_UNAVAILABLE)
        client.endConnection()
    }
}
