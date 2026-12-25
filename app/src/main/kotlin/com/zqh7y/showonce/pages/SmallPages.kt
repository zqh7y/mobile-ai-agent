package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.comesIntoSight
import com.zqh7y.showonce.service.R as ServiceR

/** While the app lock is on and nobody has opened it. */
@Composable
fun LockedPage(open: () -> Unit) {
    WholePage(bottom = { Circled(stringResource(R.string.lock_open), press = open) }) { Says(stringResource(R.string.lock_title)) }
}

/** The phone doesn't give out the file with the tasks. Nothing may look like a new app now, because everything is still there. */
@Composable
fun NotNowPage(notDeleted: Boolean = false, again: () -> Unit, startOver: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    WholePage(bottom = {
        if (asking) {
            Circled(stringResource(R.string.settings_delete_yes), press = startOver)
            Circled(stringResource(ServiceR.string.choice_no)) { asking = false }
        } else {
            Circled(stringResource(R.string.no_open_again), press = again)
            Circled(stringResource(R.string.no_open_over)) { asking = true }
        }
    }) {
        Says(stringResource(if (asking) R.string.settings_delete_q else R.string.no_open))
        Air(Look.near)
        Note(stringResource(R.string.no_open_note))
        if (notDeleted) {
            Air(Look.near)
            Says(stringResource(R.string.settings_delete_not), Modifier.comesIntoSight())
        }
    }
}

/** The user reads it before anything leaves the phone, and sends it himself. */
@Composable
fun ReportPage(text: String, share: (String) -> Unit, back: () -> Unit) {
    WholePage(bottom = {
        Circled(stringResource(R.string.page_back), press = back)
        Circled(stringResource(R.string.report_share)) { share(text) }
    }) {
        Title(stringResource(R.string.report_title))
        Air(Look.near)
        Says(stringResource(R.string.report_what))
        Air()
        Writing(text, Type.READS, Modifier.padding(Look.sides).widthIn(max = Look.line))
    }
}
