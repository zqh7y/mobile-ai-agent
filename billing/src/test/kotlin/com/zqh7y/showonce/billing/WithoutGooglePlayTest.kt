package com.zqh7y.showonce.billing

import android.app.Activity
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.tokens.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** A phone without Google Play: nothing is for sale, nothing hangs, and the free version works fully. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WithoutGooglePlayTest {
    private val google = GooglePlay(ApplicationProvider.getApplicationContext())

    @Before
    fun begin() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun end() = Dispatchers.resetMain()

    @Test
    fun `there is no answer, and that is said`() = runTest {
        assertThat(google.offers()).isNull()
        assertThat(google.owned()).isNull()
        assertThat(google.confirm("token")).isFalse()
    }

    @Test
    fun `the window doesn't open`() {
        val how = ArrayList<Sale>()
        google.sell(Robolectric.buildActivity(Activity::class.java).get(), Tier.PLUS) { how += it }
        assertThat(how).containsExactly(Sale.OFF)
    }

    @Test
    fun `closing what was never open does nothing`() = runTest {
        google.rest()
        google.offers()
        google.rest()
        google.rest()
        assertThat(google.offers()).isNull()
    }
}
