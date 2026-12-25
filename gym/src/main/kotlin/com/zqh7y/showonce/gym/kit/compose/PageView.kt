package com.zqh7y.showonce.gym.kit.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.zqh7y.showonce.gym.kit.GymKit
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.OverStyle
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.fill
import com.zqh7y.showonce.gym.page.touchesEdges

@Composable
internal fun GymPage(ui: Ui, shown: Shown, focus: String?) = CompositionLocalProvider(
    LocalUi provides ui,
    LocalVersion provides shown.version,
    LocalFocus provides focus,
    LocalLayoutDirection provides if (ui.look.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
) {
    Box(Modifier.fillMaxSize().background(ui.page).semantics { testTagsAsResourceId = ui.tellsTags }) {
        // Another place is another page: it starts at the top and with empty fields.
        key(shown.page.place) { PageView(shown.page) }
        for (over in shown.page.overs) key(over.key, over.style) { OverView(over) }
    }
}

@Composable
private fun PageView(page: Page) = Column(Modifier.fillMaxSize()) {
    TitleBar(page)
    if (page.tabs.isNotEmpty()) {
        Row(Modifier.fillMaxWidth()) { page.tabs.forEach { ThingView(it, Modifier.weight(1f)) } }
    }
    BodyView(page.body, Modifier.weight(1f))
    page.bottom?.let {
        val edge = if (it.touchesEdges()) 0 else Measures.SMALL_GAP
        Column(Modifier.fillMaxWidth().padding(vertical = edge.dp)) { PartsIn(listOf(it)) }
    }
}

@Composable
private fun TitleBar(page: Page) = Row(
    Modifier.fillMaxWidth().heightIn(min = Measures.BAR.dp).padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val ui = LocalUi.current
    page.start?.let { ThingView(it) }
    val name = with(ui) { Modifier.tagged(page.titleId) }
    Line(page.title.text, TextSize.HEADING, ui.ink, name.weight(1f).padding(start = 12.dp, end = 8.dp))
    page.actions.forEach { ThingView(it) }
}

/** It scrolls as a whole, unless something in it needs all the height for itself. */
@Composable
internal fun BodyView(parts: List<Part>, modifier: Modifier = Modifier) {
    val place = if (parts.fill()) modifier else modifier.verticalScroll(rememberScrollState())
    Column(place.fillMaxWidth().padding(vertical = Measures.GAP.dp)) { PartsIn(parts) }
}

@Composable
private fun BoxScope.OverView(over: Over) = when (over.style) {
    OverStyle.DIALOG -> DialogView(over)

    OverStyle.MESSAGE -> OverContent(over, Modifier.align(Alignment.BottomCenter).padding(16.dp), corner = 8)

    OverStyle.CARD, OverStyle.SHEET -> {
        val ui = LocalUi.current
        // Takes every touch that would reach the page. The page below is still there for accessibility services.
        val cover = Modifier.fillMaxSize().background(ui.scrim).pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        }
        val place = if (over.style == OverStyle.CARD) Alignment.Center else Alignment.BottomCenter
        val margin = if (over.style == OverStyle.CARD) 16.dp else 0.dp
        Box(cover, contentAlignment = place) { OverContent(over, Modifier.padding(margin), corner = 20) }
    }
}

@Composable
private fun DialogView(over: Over) {
    val ui = LocalUi.current
    Dialog({ ui.desk.back() }, DialogProperties(dismissOnClickOutside = false)) {
        val view = LocalView.current
        LaunchedEffect(view) { (view.parent as? DialogWindowProvider)?.let { ui.desk.opened(it.window) } }
        // A window of its own has a tree of its own, so it has to be told again.
        Box(Modifier.semantics { testTagsAsResourceId = ui.tellsTags }) {
            OverContent(over, Modifier.widthIn(max = 340.dp), corner = 20)
        }
    }
}

@Composable
private fun OverContent(over: Over, modifier: Modifier, corner: Int) {
    val ui = LocalUi.current
    val shape = RoundedCornerShape(corner.dp)
    val paper = if (over.style == OverStyle.MESSAGE) ui.card else ui.page
    val edge = if (over.style == OverStyle.MESSAGE) Modifier.border(1.dp, ui.soft, shape) else Modifier
    val place = with(ui) { modifier.located(GymKit.over(over.key)) }
    Column(
        place.fillMaxWidth().then(edge).background(paper, shape).verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp),
    ) { PartsIn(over.parts) }
}
