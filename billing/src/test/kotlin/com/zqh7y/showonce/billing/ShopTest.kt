package com.zqh7y.showonce.billing

import android.app.Activity
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.tokens.KnownPlan
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.Tier.FOREVER
import com.zqh7y.showonce.tokens.Tier.FREE
import com.zqh7y.showonce.tokens.Tier.PLUS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/** Every special case of buying, without a shop. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ShopTest {
    private val google = FakeCounter()
    private val page = Robolectric.buildActivity(Activity::class.java).get()
    private val news = ArrayList<ShopNews>()
    private var known: KnownPlan? = null
    private var now = 1_800_000_000_000L
    private val day = 24 * 60 * 60 * 1000L

    private fun shop(what: Shop.() -> Unit) = runTest(UnconfinedTestDispatcher()) {
        Shop(CoroutineScope(coroutineContext), google, { now }, { known }, { known = it }, { news += it }).what()
    }

    @Test
    fun `nobody hears a word while nothing is for sale`() = shop {
        google.offers = emptyList()
        look()
        assertThat(shelf.value).isEqualTo(Shelf())
        assertThat(tier).isEqualTo(FREE)
        assertThat(news).isEmpty()
        assertThat(known).isNull()
    }

    @Test
    fun `prices are the words of Google Play`() = shop {
        look()
        assertThat(shelf.value.prices).containsExactly(PLUS, "$2.99", FOREVER, "$24.99")
    }

    @Test
    fun `buying Plus counts at once and Google hears that we know`() = shop {
        look()
        buy(page, PLUS)
        assertThat(tier).isEqualTo(PLUS)
        assertThat(shelf.value.hasPlus).isTrue()
        assertThat(google.confirmed).containsExactly("token of PLUS")
        assertThat(news).containsExactly(ShopNews.Bought(PLUS))
    }

    /** The memory of the app takes a moment to write something down. */
    @Test
    fun `one purchase is told once, however quickly somebody looks again`() = runTest(UnconfinedTestDispatcher()) {
        val later = ArrayList<KnownPlan>()
        val shop = Shop(CoroutineScope(coroutineContext), google, { now }, { known }, { later += it }, { news += it })
        google.has(PLUS)
        shop.look()
        now += 1
        shop.look()
        assertThat(news).containsExactly(ShopNews.Bought(PLUS))
        assertThat(shop.tier).isEqualTo(PLUS)
        // The same when it is over.
        known = later.last()
        google.owned = emptyList()
        repeat(3) {
            now += 1
            shop.look()
        }
        assertThat(news).containsExactly(ShopNews.Bought(PLUS), ShopNews.Ended).inOrder()
        assertThat(shop.tier).isEqualTo(FREE)
    }

    @Test
    fun `whoever changes his mind in the window hears nothing about it`() = shop {
        google.ends = Sale.CANCELLED
        buy(page, PLUS)
        assertThat(tier).isEqualTo(FREE)
        assertThat(news).isEmpty()
    }

    @Test
    fun `a payment that takes its time turns on by itself`() = shop {
        google.has(FOREVER, paid = false)
        google.ends = Sale.DONE
        buy(page, FOREVER)
        assertThat(news).containsExactly(ShopNews.Pending)
        assertThat(tier).isEqualTo(FREE)
        assertThat(google.confirmed).isEmpty()
        look()
        assertThat(news).hasSize(1)
        google.has(FOREVER)
        look()
        assertThat(tier).isEqualTo(FOREVER)
        assertThat(news.last()).isEqualTo(ShopNews.Bought(FOREVER))
        assertThat(google.confirmed).containsExactly("token of FOREVER")
    }

    @Test
    fun `buying what is already there just finds it`() = shop {
        google.has(FOREVER)
        google.ends = Sale.ALREADY_OWNED
        buy(page, FOREVER)
        assertThat(news).containsExactly(ShopNews.Bought(FOREVER))
        assertThat(tier).isEqualTo(FOREVER)
    }

    @Test
    fun `a purchase that couldn't be confirmed is confirmed later`() = shop {
        google.confirms = false
        buy(page, PLUS)
        assertThat(tier).isEqualTo(PLUS)
        assertThat(google.confirmed).isEmpty()
        google.confirms = true
        look()
        assertThat(google.confirmed).containsExactly("token of PLUS")
        assertThat(news).containsExactly(ShopNews.Bought(PLUS))
    }

    @Test
    fun `money back or a plan that ended ends it`() = shop {
        buy(page, PLUS)
        google.owned = emptyList()
        look()
        assertThat(tier).isEqualTo(FREE)
        assertThat(news.last()).isEqualTo(ShopNews.Ended)
        look()
        assertThat(news).hasSize(2)
    }

    @Test
    fun `an old purchase comes back on a new phone, by itself and when asked`() = shop {
        google.has(FOREVER)
        look()
        assertThat(news).containsExactly(ShopNews.Bought(FOREVER))
        restore()
        assertThat(news).containsExactly(ShopNews.Bought(FOREVER), ShopNews.Bought(FOREVER))
    }

    @Test
    fun `asking for a purchase that isn't there gets an honest answer`() = shop {
        restore()
        assertThat(news).containsExactly(ShopNews.Nothing)
        google.owned = null
        restore()
        assertThat(news.last()).isEqualTo(ShopNews.Off)
    }

    @Test
    fun `somebody with Plus who buys Forever hears that Plus goes on`() = shop {
        buy(page, PLUS)
        buy(page, FOREVER)
        assertThat(news.last()).isEqualTo(ShopNews.Bought(FOREVER, plusRenews = true))
        assertThat(tier).isEqualTo(FOREVER)
        assertThat(shelf.value.hasPlus).isTrue()
        google.has(FOREVER)
        look()
        assertThat(shelf.value.hasPlus).isFalse()
        assertThat(news).hasSize(2)
    }

    @Test
    fun `without an answer the last known plan counts for 14 days`() = shop {
        buy(page, PLUS)
        google.owned = null
        google.offers = null
        now += 13 * day
        look()
        assertThat(tier).isEqualTo(PLUS)
        assertThat(shelf.value.isOff).isTrue()
        now += 2 * day
        assertThat(tier).isEqualTo(FREE)
        look()
        assertThat(news).containsExactly(ShopNews.Bought(PLUS))
        google.has(PLUS)
        look()
        assertThat(tier).isEqualTo(PLUS)
    }

    @Test
    fun `an answer makes the 14 days begin again`() = shop {
        buy(page, PLUS)
        now += 10 * day
        look()
        google.owned = null
        now += 10 * day
        assertThat(tier).isEqualTo(PLUS)
    }

    @Test
    fun `a window that doesn't open is said`() = shop {
        google.ends = Sale.OFF
        buy(page, PLUS)
        assertThat(news).containsExactly(ShopNews.Off)
    }

    @Test
    fun `leaving the app lets go of the shop`() = shop {
        look()
        rest()
        assertThat(google.rests).isEqualTo(1)
    }

    @Test
    fun `somebody with Plus pays for Forever in cash, and hears that it isn't there yet`() = shop {
        google.has(PLUS)
        look()
        news.clear()
        google.ends = Sale.ALREADY_OWNED
        google.owned = google.owned.orEmpty() + Owned(FOREVER, isPaid = false, isConfirmed = false, token = "cash")
        buy(page, FOREVER)
        assertThat(news).containsExactly(ShopNews.Pending)
        look()
        assertThat(news).hasSize(1)
        google.has(PLUS, FOREVER)
        look()
        assertThat(news.last()).isEqualTo(ShopNews.Bought(FOREVER, plusRenews = true))
    }

    @Test
    fun `whoever has cancelled Plus hears nothing about cancelling it`() = shop {
        google.owned = listOf(PLUS, FOREVER).map { Owned(it, isPaid = true, isConfirmed = true, token = "token of $it", renews = false) }
        look()
        assertThat(news).containsExactly(ShopNews.Bought(FOREVER))
        // Until it runs out he has it.
        assertThat(shelf.value.hasPlus).isTrue()
    }
}
