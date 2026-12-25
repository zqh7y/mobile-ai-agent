package com.zqh7y.showonce.gym.kit.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.gym.page.Corner
import com.zqh7y.showonce.gym.page.Layers
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.page.fills
import com.zqh7y.showonce.gym.page.gapBeside
import com.zqh7y.showonce.gym.page.gapBetween
import com.zqh7y.showonce.gym.page.isProgress
import com.zqh7y.showonce.gym.page.isWide
import com.zqh7y.showonce.gym.page.touchesEdges

/** Parts below each other. In a card the card already keeps the distance from the sides. */
@Composable
internal fun ColumnScope.PartsIn(parts: List<Part>, inCard: Boolean = false) = parts.forEachIndexed { i, part ->
    val side = if (inCard || part.touchesEdges()) 0 else Measures.SIDE
    val space = Modifier.padding(start = side.dp, end = side.dp, top = gapBetween(parts.getOrNull(i - 1), part).dp)
    val width = if (part.isWide()) Modifier.fillMaxWidth() else Modifier
    PartView(part, (if (part.fills()) space.weight(1f) else space).then(width))
}

@Composable
internal fun PartView(part: Part, modifier: Modifier = Modifier): Unit = when (part) {
    is Words -> WordsView(part, modifier)
    is Picture -> if (part.isProgress) ProgressView(part, modifier) else PictureView(part, modifier)
    is Stack -> StackView(part, modifier)
    is Rows -> if (part.across) ShelfView(part, modifier) else ListView(part, modifier)
    is Pages -> PagesView(part, modifier)
    is Layers -> LayersView(part, modifier)
    is Thing -> ThingView(part, modifier)
}

@Composable
private fun WordsView(words: Words, modifier: Modifier) {
    val ui = LocalUi.current
    val color = if (words.size.sp < 16) ui.soft else ui.ink
    val align = if (words.centered) TextAlign.Center else TextAlign.Start
    Line(words.say.text, words.size, color, with(ui) { modifier.tagged(words.viewId) }, align)
}

@Composable
private fun PictureView(picture: Picture, modifier: Modifier) {
    val ui = LocalUi.current
    val told = picture.description?.text
    val meaning = if (told == null) {
        Modifier
    } else {
        Modifier.semantics {
            contentDescription = told
            role = Role.Image
        }
    }
    val width = picture.width?.let { Modifier.width(it.dp) } ?: Modifier
    val paper = if (picture.icon == null) ui.line else ui.card
    Box(
        modifier.then(width).height(picture.height.dp).background(paper, RoundedCornerShape(8.dp)).then(meaning),
        contentAlignment = Alignment.Center,
    ) {
        val size = if (picture.height < 60) Measures.ICON else 48
        picture.icon?.let { icon ->
            Canvas(Modifier.size(size.dp)) { with(ui) { icon(icon, if (picture.strong) ink else soft) } }
        }
    }
}

@Composable
private fun ProgressView(picture: Picture, modifier: Modifier) {
    val ui = LocalUi.current
    val told = Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(picture.share, 0f..1f) }
    Box(modifier.then(told).height(picture.height.dp).background(ui.line)) {
        Box(Modifier.fillMaxWidth(picture.share).fillMaxHeight().background(ui.accent))
    }
}

@Composable
private fun StackView(stack: Stack, modifier: Modifier) {
    val ui = LocalUi.current
    val width = stack.width?.let { Modifier.width(it.dp) } ?: Modifier
    val card = if (stack.card) {
        Modifier.background(ui.card, RoundedCornerShape(Measures.CARD_CORNER.dp)).padding(Measures.SIDE.dp)
    } else {
        Modifier
    }
    val place = with(ui) { modifier.then(width).tagged(stack.viewId).then(card) }
    if (!stack.across) {
        Column(place) { PartsIn(stack.parts, inCard = true) }
        return
    }
    Row(place, verticalAlignment = Alignment.CenterVertically) {
        stack.parts.forEachIndexed { i, part ->
            val gap = Modifier.padding(start = gapBeside(stack.parts.getOrNull(i - 1), part).dp)
            PartView(part, if (part.grow) Modifier.weight(1f).then(gap) else gap)
        }
    }
}

@Composable
private fun ListView(rows: Rows, modifier: Modifier) {
    val ui = LocalUi.current
    val state = rememberLazyListState(if (rows.fromEnd) rows.rows.lastIndex.coerceAtLeast(0) else 0)
    if (rows.fromEnd) {
        LaunchedEffect(rows.rows.size) { state.scrollToItem(rows.rows.lastIndex.coerceAtLeast(0)) }
    }
    WatchEnd(state, rows)
    LazyColumn(
        with(ui) { modifier.tagged(rows.viewId) },
        state,
        verticalArrangement = if (rows.fromEnd) Arrangement.Bottom else Arrangement.Top,
    ) {
        items(rows.rows) { row ->
            // A line is as wide as the list, everything else keeps its distance.
            val space = if (row is Thing) Modifier else Modifier.padding(Measures.SIDE.dp, (Measures.GAP / 2).dp)
            PartView(row, space.fillMaxWidth())
        }
    }
}

@Composable
private fun WatchEnd(state: LazyListState, rows: Rows) {
    val onEnd by rememberUpdatedState(rows.onEnd)
    val count by rememberUpdatedState(rows.rows.size)
    val atEnd by remember(state) {
        derivedStateOf { (state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1) >= count - 2 }
    }
    LaunchedEffect(atEnd, count) { if (atEnd) onEnd?.invoke() }
}

@Composable
private fun ShelfView(rows: Rows, modifier: Modifier) = LazyRow(
    with(LocalUi.current) { modifier.tagged(rows.viewId) },
    horizontalArrangement = Arrangement.spacedBy(Measures.GAP.dp),
    contentPadding = PaddingValues(0.dp),
) {
    items(rows.rows) { PartView(it) }
}

@Composable
private fun PagesView(pages: Pages, modifier: Modifier) {
    val ui = LocalUi.current
    val state = rememberPagerState(pages.open) { pages.pages.size }
    val now by rememberUpdatedState(pages)
    // A press on a tab turns the page, and a swipe chooses the tab.
    LaunchedEffect(pages.open) { if (state.currentPage != pages.open) state.animateScrollToPage(pages.open) }
    LaunchedEffect(state) {
        snapshotFlow { state.settledPage }.collect { if (it != now.open) ui.desk.turn(now, it) }
    }
    HorizontalPager(state, with(ui) { modifier.tagged(pages.viewId) }, verticalAlignment = Alignment.Top) { i ->
        BodyView(pages.pages[i], Modifier.fillMaxSize())
    }
}

@Composable
private fun LayersView(layers: Layers, modifier: Modifier) {
    val height = layers.height?.let { Modifier.height(it.dp) } ?: Modifier
    Box(modifier.then(height)) {
        ThingView(layers.base, Modifier.fillMaxSize())
        layers.corners.forEach { (corner, part) -> CornerView(corner, part) }
    }
}

@Composable
private fun BoxScope.CornerView(corner: Corner, part: Part) {
    val ui = LocalUi.current
    val place = when (corner) {
        Corner.TOP_START -> Alignment.TopStart
        Corner.TOP_END -> Alignment.TopEnd
        Corner.BOTTOM_START -> Alignment.BottomStart
        Corner.BOTTOM_END -> Alignment.BottomEnd
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.align(place).padding(Measures.GAP.dp).background(ui.page, shape).border(1.dp, ui.line, shape)
            .padding(4.dp),
    ) { PartView(part) }
}

/** The lowest height of a thing. Large letters may need more. */
internal fun Modifier.tall(thing: Thing): Modifier = heightIn(min = thing.height.dp)
