package com.zqh7y.showonce.pages

import android.content.Intent
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.R
import com.zqh7y.showonce.WholeAppTest
import com.zqh7y.showonce.billing.Sale
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.tokens.Tier
import org.junit.Test
import org.robolectric.Shadows.shadowOf

/** The whole way of buying, with a shop where nothing costs money: page, window, page again, chat and tokens. */
class PlansInTheAppTest : WholeAppTest() {
    private fun plans() {
        lives()
        opens()
        toPlans()
    }

    private fun toPlans() {
        graph.places.open(Page.TOKENS)
        finger.waitsFor(say(R.string.plans_title))
        finger.press(say(R.string.plans_title))
        finger.waitsFor(say(R.string.plan_refund))
    }

    /** The chat comes up by itself with the news, and says it once. */
    private fun chatSays(vararg lines: String) {
        for (l in lines) finger.waitsFor(l)
        finger.until("the chat") { graph.places.now.page == Page.CHAT }
        for (l in lines) assertThat(finger.texts.count { it == l }).isEqualTo(1)
    }

    /** What the page offers and what it calls the user's. */
    private fun pageSays(yours: Int, plus: Boolean, forever: Boolean) {
        toPlans()
        assertThat(finger.texts.count { it == say(R.string.plans_yours) }).isEqualTo(yours)
        assertThat(finger.sees(say(R.string.get_plus))).isEqualTo(plus)
        assertThat(finger.sees(say(R.string.get_forever))).isEqualTo(forever)
    }

    private fun tokens(of: Int?) {
        graph.places.open(Page.TOKENS)
        finger.waitsFor(if (of == null) say(R.string.no_limit) else app.resources.getQuantityString(R.plurals.tokens_left, of, of, of))
    }

    /** What the phone was asked to open. */
    private fun opened(): Intent {
        val asked = ArrayList<Intent>()
        finger.until("another app") { shadowOf(activity).nextStartedActivity?.let(asked::add) == true }
        return asked.single()
    }

    private fun buysPlus() {
        plans()
        finger.press(say(R.string.get_plus))
        chatSays(say(R.string.bought_plus, "1,000"))
    }

    @Test
    fun `Plus is bought, the page and the chat say so, and there are a thousand tokens`() {
        buysPlus()
        assertThat(app.counter.confirmed).hasSize(1)
        tokens(1000)
        pageSays(yours = 1, plus = false, forever = true)
    }

    @Test
    fun `Forever is bought, and there is no limit any more`() {
        plans()
        finger.press(say(R.string.get_forever))
        chatSays(say(R.string.bought_forever))
        tokens(null)
        pageSays(yours = 1, plus = false, forever = false)
    }

    /** Google Play would go on taking money. */
    @Test
    fun `whoever has Plus and buys Forever is told to cancel Plus`() {
        buysPlus()
        toPlans()
        finger.press(say(R.string.get_forever))
        chatSays(say(R.string.bought_forever), say(R.string.plus_goes_on))
        finger.press(say(R.string.cancel_plus))
        assertThat(opened().dataString).startsWith("https://play.google.com/store/account/subscriptions")
    }

    @Test
    fun `whoever leaves the window without buying has bought nothing`() {
        app.counter.ends = Sale.CANCELLED
        plans()
        finger.press(say(R.string.get_plus))
        finger.pass()
        assertThat(finger.sees(say(R.string.plans_yours))).isFalse()
        assertThat(finger.sees(say(R.string.get_plus))).isTrue()
        tokens(100)
    }

    @Test
    fun `a purchase from before comes back`() {
        plans()
        app.counter.has(Tier.FOREVER)
        finger.press(say(R.string.restore))
        chatSays(say(R.string.bought_forever))
        tokens(null)
        pageSays(yours = 1, plus = false, forever = false)
    }

    @Test
    fun `where there is no purchase, the chat says so`() {
        plans()
        finger.press(say(R.string.restore))
        chatSays(say(R.string.nothing_bought))
    }

    @Test
    fun `when Plus has ended, the chat says it and the free tokens are back`() {
        buysPlus()
        phone.pause().stop()
        app.counter.owned = emptyList()
        phone.start().resume()
        chatSays(say(R.string.plan_ended, "100"))
        tokens(100)
        pageSays(yours = 0, plus = true, forever = true)
    }

    @Test
    fun `cancelling happens in Google Play and nowhere else`() {
        buysPlus()
        toPlans()
        finger.press(say(R.string.cancel_plus))
        val asked = opened()
        assertThat(asked.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(asked.`package`).isEqualTo("com.android.vending")
        assertThat(asked.data?.getQueryParameter("sku")).isEqualTo("plus")
        assertThat(asked.data?.getQueryParameter("package")).isEqualTo(app.packageName)
    }

    @Test
    fun `the terms are one press away, before anything is bought`() {
        plans()
        finger.press(say(R.string.settings_terms))
        finger.waitsFor("Terms of use of ${say(R.string.app_name)}")
        finger.press(say(R.string.page_back))
        finger.waitsFor(say(R.string.plan_refund))
    }

    @Test
    fun `while nothing is for sale, nothing on the page of the tokens leads to the plans`() {
        app.counter.offers = emptyList()
        lives()
        opens()
        // The first look into the shop may have been before that.
        graph.shop.look()
        finger.until("an empty shelf") { graph.shop.shelf.value.prices.isEmpty() }
        graph.places.open(Page.TOKENS)
        finger.waitsFor(say(R.string.tokens_what))
        assertThat(finger.readAll()).doesNotContain(say(R.string.plans_title))

        app.counter.offers = null
        graph.shop.look()
        finger.pass()
        assertThat(finger.sees(say(R.string.plans_title))).isFalse()
    }
}
