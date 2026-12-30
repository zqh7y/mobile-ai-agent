package com.zqh7y.showonce.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.LocalLife
import com.zqh7y.showonce.look.LocalStill
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Mood
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.SlimeView
import com.zqh7y.showonce.look.Switch
import com.zqh7y.showonce.look.Title
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WholePage
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.pause
import com.zqh7y.showonce.pen.Ink

/**
 * What the app does with the accessibility permission, before anybody turns it on. Google reads this page
 * word by word, so its text is on no other page. Leaving it in any other way than "Agree" is a no.
 * @param agree null when the page is only read again from the settings.
 */
@Composable
fun AgreePage(agree: (() -> Unit)?, leave: () -> Unit) {
    if (agree != null) Uncovered()
    // On a small window or with big letters the hint would take the place of the text, so it stands behind it.
    val hasRoom = LocalDensity.current.run { fontScale <= MOST_LETTERS && LocalWindowInfo.current.containerSize.height.toDp() >= ROOM }
    WholePage(
        above = { if (agree != null && hasRoom) ComesNext(Modifier.padding(top = Look.near)) },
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
        if (agree != null && !hasRoom) ComesNext(Modifier.padding(top = Look.between))
    }
}

/** What Android asks after "Agree", so that nobody gets lost in its settings: in words and as the line to look for. */
@Composable
private fun ComesNext(modifier: Modifier) {
    val ink = Look.ink
    val app = stringResource(R.string.app_name)
    Column(
        modifier.padding(Look.sides).widthIn(max = Look.line).fillMaxWidth().background(Color(ink.paper), RoundedCornerShape(24.dp)).padding(14.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Writing(stringResource(R.string.agree_next, app), Type.NOTE)
        // Only a drawing: there is nothing to press and nothing more to read out.
        Row(
            Modifier.clearAndSetSemantics {}.fillMaxWidth().background(Color(ink.page), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 9.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp).background(Color(ink.pale), CircleShape), Alignment.Center) { SlimeView(Mood.LOOKS, 24.dp, bare = true) }
            Writing(app, Type.TASK, Modifier.weight(1f))
            Switch(turnsOn(), Modifier.size(38.dp, 22.dp))
        }
    }
}

/** Off for a moment, then on for longer, again and again while somebody looks. */
@Composable
private fun turnsOn(): Boolean {
    val moves = LocalLife.current.moves && !LocalStill.current
    var on by remember { mutableStateOf(true) }
    LaunchedEffect(moves) {
        while (moves) {
            on = false
            pause(OFF)
            on = true
            pause(ON)
        }
        on = true
    }
    return on
}

private val ROOM = 640.dp
private const val OFF = 1200L
private const val ON = 2600L
