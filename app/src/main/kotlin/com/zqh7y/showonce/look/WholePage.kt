package com.zqh7y.showonce.look

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** A page to scroll. What has to be at hand all the time stands under it, next to the thumb. */
@Composable
fun WholePage(bottom: @Composable () -> Unit, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).statusBarsPadding().padding(vertical = Look.between), content = content)
        Choices(Modifier.padding(Look.sides).padding(vertical = Look.gap).navigationBarsPadding()) { bottom() }
    }
}

/** What a page is about. */
@Composable
fun Title(text: String, modifier: Modifier = Modifier) {
    Writing(text, Type.TITLE, modifier.padding(Look.sides).widthIn(max = Look.line).semantics { heading() })
}

/** The app says something. */
@Composable
fun Says(text: String, modifier: Modifier = Modifier) {
    Writing(text, Type.SAYS, modifier.padding(Look.sides).widthIn(max = Look.line))
}

/** For news on a page that is longer than the screen: it is scrolled until everybody can see it. */
fun Modifier.comesIntoSight(): Modifier = composed {
    val here = remember { BringIntoViewRequester() }
    var hasPlace by remember { mutableStateOf(false) }
    // Asked before it has a place, Compose does nothing and says nothing.
    if (hasPlace) LaunchedEffect(here) { here.bringIntoView() }
    bringIntoViewRequester(here).onPlaced { hasPlace = true }
}

/** Something small on the side. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Writing(text, Type.NOTE, modifier.padding(Look.sides).widthIn(max = Look.line), color = Look.ink.soft)
}

@Composable
fun Air(high: Dp = Look.between) = Spacer(Modifier.height(high))
