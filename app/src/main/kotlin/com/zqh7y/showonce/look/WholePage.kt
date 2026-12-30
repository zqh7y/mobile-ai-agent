package com.zqh7y.showonce.look

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A page to scroll. What has to be at hand all the time stands under it, next to the thumb.
 * @param above what has to be seen before anything of the bottom is pressed.
 */
@Composable
fun WholePage(
    bottom: @Composable () -> Unit,
    scroll: ScrollState = rememberScrollState(),
    above: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).fillMaxWidth().softEdges().verticalScroll(scroll).statusBarsPadding().padding(vertical = Look.between), content = content)
        above()
        Choices(Modifier.padding(Look.sides).padding(vertical = Look.gap).navigationBarsPadding()) { bottom() }
    }
}

/** What is scrolled away does so softly, and nothing is ever seen behind the clock of the phone. */
@Composable
fun Modifier.softEdges(): Modifier {
    val page = Color(Look.ink.page)
    val none = page.copy(alpha = 0f)
    val clock = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    return drawWithContent {
        drawContent()
        val high = SOFT.toPx()
        drawRect(page, size = Size(size.width, clock))
        drawRect(Brush.verticalGradient(listOf(page, none), clock, clock + high), Offset(0f, clock), Size(size.width, high))
        drawRect(Brush.verticalGradient(listOf(none, page), size.height - high, size.height), Offset(0f, size.height - high))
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

/** Less than there is above the first and below the last words of a page, so that they are never pale. */
private val SOFT = 20.dp
