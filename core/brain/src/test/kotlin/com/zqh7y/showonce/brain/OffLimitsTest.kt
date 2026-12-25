package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class OffLimitsTest {
    @Test
    fun `well-known banks and wallets whose names don't say it`() {
        for (app in listOf("com.anz.android.gomoney", "au.com.nab.mobile", "net.one97.paytm", "com.phonepe.app")) {
            assertWithMessage(app).that(OffLimits.isOffLimits(app)).isTrue()
        }
        for (app in listOf("com.example.mobile", "com.phone", "com.android.vending")) assertWithMessage(app).that(OffLimits.isOffLimits(app)).isFalse()
    }
}
