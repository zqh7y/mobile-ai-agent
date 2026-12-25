package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.billing.Shelf
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.number
import com.zqh7y.showonce.look.price
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.Tokens

/**
 * What can be bought. Says the price, the period, that Plus renews and how to stop it. No countdown, no
 * "best value". Google Play asks before anything is paid.
 */
@Composable
fun PlansPage(shelf: Shelf, plus: () -> Unit, forever: () -> Unit, restore: () -> Unit, cancel: () -> Unit, terms: () -> Unit, back: () -> Unit) {
    Uncovered()
    WholePage(bottom = {
        Circled(stringResource(R.string.page_back), press = back)
        Circled(stringResource(R.string.restore), press = restore)
    }) {
        Title(stringResource(R.string.plans_title))
        val plusPrice = shelf.prices[Tier.PLUS]
        val foreverPrice = shelf.prices[Tier.FOREVER]
        if (shelf.isOff || shelf.prices.isEmpty()) {
            Air(Look.near)
            Says(stringResource(R.string.store_off))
        }
        if (shelf.isPending) {
            Air(Look.near)
            Says(stringResource(R.string.pending))
        }
        Air(Look.near)
        Says(stringResource(R.string.plan_free, number(Tier.FREE.tokens ?: 0)))
        if (plusPrice != null) {
            Air()
            Says(stringResource(R.string.plan_plus, number(Tier.PLUS.tokens ?: 0), price(plusPrice)))
            Air(4.dp)
            Note(stringResource(R.string.plan_note))
            when {
                shelf.hasPlus -> Yours { Circled(stringResource(R.string.cancel_plus), press = cancel) }
                !shelf.hasForever && !shelf.isPending -> Offer(stringResource(R.string.get_plus), plus)
            }
        }
        if (foreverPrice != null) {
            Air()
            Says(stringResource(R.string.plan_forever, price(foreverPrice)))
            when {
                shelf.hasForever -> Yours()
                !shelf.isPending -> Offer(stringResource(R.string.get_forever), forever)
            }
        }
        Air()
        Note(stringResource(R.string.plan_fair, number(Tokens.MOST_RUNS_A_DAY)))
        Air(4.dp)
        Note(stringResource(R.string.plan_refund))
        Air(Look.near)
        Choices(Modifier.padding(Look.sides)) { Circled(stringResource(R.string.settings_terms), press = terms) }
    }
}

@Composable
private fun Offer(word: String, take: () -> Unit) {
    Air(Look.near)
    Choices(Modifier.padding(Look.sides)) { Circled(word, press = take) }
}

@Composable
private fun Yours(more: @Composable () -> Unit = {}) {
    Air(Look.near)
    Column(Modifier.padding(Look.sides)) {
        Writing(stringResource(R.string.plans_yours), Type.CHOICE)
        Air(Look.gap)
        Choices { more() }
    }
}
