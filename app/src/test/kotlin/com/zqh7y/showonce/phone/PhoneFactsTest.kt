package com.zqh7y.showonce.phone

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.chat.Brand
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhoneFactsTest {
    private val facts = PhoneFacts(ApplicationProvider.getApplicationContext<Application>())

    /** Every maker writes itself in its own way: "OPPO", "realme", "HUAWEI". */
    @Test
    fun `makers with a page of their own against switching off are known`() {
        val makers = mapOf(
            "Xiaomi" to Brand.XIAOMI, "Redmi" to Brand.XIAOMI, "POCO" to Brand.XIAOMI,
            "samsung" to Brand.SAMSUNG,
            "HUAWEI" to Brand.HUAWEI, "HONOR" to Brand.HUAWEI,
            "OPPO" to Brand.OPPO, "realme" to Brand.OPPO, "OnePlus" to Brand.OPPO,
            "Google" to Brand.OTHER, "motorola" to Brand.OTHER, "" to Brand.OTHER,
        )
        for ((maker, brand) in makers) {
            ShadowBuild.setManufacturer(maker)
            assertWithMessage(maker).that(facts.brand).isEqualTo(brand)
        }
    }
}
