package com.zqh7y.showonce.pages

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.WholePage

/**
 * What the app does with the accessibility permission, before anybody turns it on. Google reads this page
 * word by word, so nothing else is on it. Leaving it in any other way than "Agree" is a no.
 * @param agree null when the page is only read again from the settings.
 */
@Composable
fun AgreePage(agree: (() -> Unit)?, leave: () -> Unit) {
    if (agree != null) Uncovered()
    WholePage(
        bottom = {
            if (agree != null) {
                Circled(stringResource(R.string.agree), press = agree)
                Circled(stringResource(R.string.not_now), press = leave)
            } else {
                Circled(stringResource(R.string.page_back), press = leave)
            }
        },
    ) {
        val app = stringResource(R.string.app_name)
        Title(stringResource(R.string.disclosure_title))
        for (id in listOf(R.string.disclosure_why, R.string.disclosure_show, R.string.disclosure_repeat, R.string.disclosure_rest, R.string.disclosure_stays)) {
            Air(Look.near)
            Says(stringResource(id, app))
        }
    }
}
