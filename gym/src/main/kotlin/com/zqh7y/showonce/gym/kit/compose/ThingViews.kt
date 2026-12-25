package com.zqh7y.showonce.gym.kit.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Measures
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing

/** Everything that can be pressed, with the semantics that the usual components have. */
@Composable
internal fun ThingView(thing: Thing, modifier: Modifier = Modifier) {
    val place = with(LocalUi.current) { modifier.located(thing.id).tagged(thing.viewId) }
    when (thing.kind) {
        Kind.BUTTON -> ButtonView(thing, place)
        Kind.LINK -> LinkView(thing, place)
        Kind.ICON -> IconView(thing, place)
        Kind.ROW, Kind.SWITCH -> RowView(thing, place)
        Kind.CHECK, Kind.RADIO -> CheckView(thing, place)
        Kind.TAB -> TabView(thing, place)
        Kind.DAY -> DayView(thing, place)
        Kind.AREA -> AreaView(thing, place)
        Kind.FIELD -> FieldView(thing, place)
    }
}

/** What the app tells people who can't see it, if it does. */
internal fun Modifier.told(thing: Thing): Modifier {
    val text = thing.description?.text ?: return this
    return semantics { contentDescription = text }
}

@Composable
internal fun Sign(icon: Icon, color: Color, modifier: Modifier = Modifier, size: Dp = Measures.ICON.dp) {
    val ui = LocalUi.current
    Canvas(modifier.size(size)) { with(ui) { icon(icon, color) } }
}

@Composable
private fun ButtonView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    val shape = RoundedCornerShape(Measures.BUTTON_CORNER.dp)
    val filled = thing.loud == Loud.FILLED
    val paper = when {
        filled && thing.enabled -> Modifier.background(ui.accent, shape)
        filled -> Modifier.background(ui.line, shape)
        thing.loud == Loud.OUTLINED -> Modifier.border(1.dp, ui.soft, shape)
        else -> Modifier
    }
    val ink = when {
        !thing.enabled -> ui.soft
        filled -> ui.onAccent
        else -> ui.accent
    }
    Box(
        modifier.clip(shape).then(paper)
            .clickable(thing.enabled, role = Role.Button) { ui.desk.press(thing.id) }
            .told(thing).tall(thing).padding(horizontal = Measures.SIDE.dp),
        contentAlignment = Alignment.Center,
    ) { Line(thing.say?.text.orEmpty(), TextSize.BODY, ink) }
}

@Composable
private fun LinkView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    Box(
        modifier.clickable(thing.enabled) { ui.desk.press(thing.id) }.told(thing).tall(thing)
            .padding(end = Measures.SIDE.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Line(thing.say?.text.orEmpty(), TextSize.BODY, ui.accent) }
}

/** The description belongs to the picture inside, that's how icon buttons are made. */
@Composable
private fun IconView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    val ink = when {
        thing.on -> ui.accent
        thing.enabled -> ui.ink
        else -> ui.soft
    }
    Box(
        modifier.clip(CircleShape).clickable(thing.enabled, role = Role.Button) { ui.desk.press(thing.id) }
            .tall(thing).widthIn(min = thing.height.dp),
        contentAlignment = Alignment.Center,
    ) { thing.icon?.let { Sign(it, ink, Modifier.told(thing)) } }
}

@Composable
private fun RowView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    val press = { ui.desk.press(thing.id) }
    val touch = when {
        thing.kind == Kind.SWITCH -> Modifier.toggleable(thing.on, thing.enabled, Role.Switch) { press() }
        thing.hold == null -> Modifier.clickable(thing.enabled, onClick = press)
        else -> Modifier.combinedClickable(thing.enabled, onLongClick = { ui.desk.hold(thing.id) }, onClick = press)
    }
    val ink = if (thing.enabled) ui.ink else ui.soft
    Row(
        modifier.then(touch).told(thing).tall(thing).padding(Measures.SIDE.dp, 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        thing.icon?.let {
            Sign(it, if (thing.on) ui.accent else ui.soft, size = 32.dp)
            Box(Modifier.size(Measures.SIDE.dp))
        }
        Column(Modifier.weight(1f)) {
            thing.say?.let { Line(it.text, TextSize.BODY, ink, with(ui) { Modifier.tagged(thing.rowIds.title) }) }
            thing.sub?.let { Line(it.text, TextSize.SMALL, ui.soft, with(ui) { Modifier.tagged(thing.rowIds.sub) }) }
        }
        thing.side?.let {
            val name = with(ui) { Modifier.tagged(thing.rowIds.side) }
            Line(it.text, TextSize.SMALL, ui.soft, name.padding(start = Measures.SMALL_GAP.dp))
        }
        if (thing.kind == Kind.SWITCH) SwitchPicture(thing.on)
        thing.end?.let { ThingView(it) }
    }
}

/** Only a picture. The line itself says whether it is on. */
@Composable
private fun SwitchPicture(on: Boolean) {
    val ui = LocalUi.current
    Box(
        Modifier.padding(start = Measures.SMALL_GAP.dp).size(44.dp, 24.dp)
            .background(if (on) ui.accent else ui.line, CircleShape).padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(18.dp).background(ui.page, CircleShape)) }
}

@Composable
private fun CheckView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    val touch = if (thing.kind == Kind.CHECK) {
        Modifier.toggleable(thing.on, thing.enabled, Role.Checkbox) { ui.desk.press(thing.id) }
    } else {
        Modifier.selectable(thing.on, thing.enabled, Role.RadioButton) { ui.desk.press(thing.id) }
    }
    Row(modifier.then(touch).told(thing).tall(thing), verticalAlignment = Alignment.CenterVertically) {
        val shape = if (thing.kind == Kind.CHECK) RoundedCornerShape(3.dp) else CircleShape
        Box(Modifier.size(20.dp).border(2.dp, if (thing.on) ui.accent else ui.soft, shape), Alignment.Center) {
            if (thing.on && thing.kind == Kind.CHECK) Sign(Icon.CHECK, ui.accent, size = 16.dp)
            if (thing.on && thing.kind == Kind.RADIO) Box(Modifier.size(10.dp).background(ui.accent, shape))
        }
        Line(thing.say?.text.orEmpty(), TextSize.BODY, ui.ink, Modifier.padding(start = Measures.GAP.dp))
    }
}

@Composable
private fun TabView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    val ink = if (thing.on) ui.accent else ui.soft
    Column(
        modifier.selectable(thing.on, thing.enabled, Role.Tab) { ui.desk.press(thing.id) }.told(thing).tall(thing),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        thing.icon?.let { Sign(it, ink) }
        thing.say?.let { Line(it.text, TextSize.SMALL, ink) }
    }
}

@Composable
private fun DayView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    val ink = when {
        thing.on -> ui.onAccent
        thing.enabled -> ui.ink
        else -> ui.line
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier.clip(shape).background(if (thing.on) ui.accent else Color.Transparent)
            .clickable(thing.enabled, role = Role.Button) { ui.desk.press(thing.id) }
            .semantics { selected = thing.on }.told(thing).tall(thing),
        contentAlignment = Alignment.Center,
    ) {
        thing.icon?.let { Sign(it, ink) }
        thing.say?.let { Line(it.text, TextSize.BODY, ink) }
    }
}

/** A drawn map. It says nothing about itself. */
@Composable
private fun AreaView(thing: Thing, modifier: Modifier) {
    val ui = LocalUi.current
    Box(
        modifier.clipToBounds().drawBehind { with(ui) { map(thing.value.toIntOrNull() ?: 1) } }
            .clickable(thing.enabled) { ui.desk.press(thing.id) }.told(thing).tall(thing),
    )
}
