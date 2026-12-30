package com.zqh7y.showonce.look

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Small drawings in front of a line, all with the same pen. In a box of 24 by 24. */
enum class Icon(internal val path: String) {
    LANGUAGE("M12 3a9 9 0 1 0 .01 0M3.5 12h17M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18"),
    LOOK("M20 14.5A8.500 8.500 0 1 1 9.500 4 7 7 0 0 0 20 14.500z"),
    SPEED("M5 5l7 7-7 7M12 5l7 7-7 7"),
    BUZZ("M8 4h8v16H8zM4 9v6M20 9v6"),
    LOCK("M6 11h12v9H6zM8.500 11V8a3.500 3.500 0 0 1 7 0v3"),
    NEVER("M12 3a9 9 0 1 0 .01 0M5.700 5.700l12.600 12.600"),
    SAVE("M12 4v11M7 10.500l5 5 5-5M5 20h14"),
    LOAD("M12 16V5M7 9.500l5-5 5 5M5 20h14"),
    EYE("M2.500 12S6 5.500 12 5.500 21.500 12 21.500 12 18 18.500 12 18.500 2.500 12 2.500 12zM12 9.500a2.500 2.500 0 1 0 .01 0"),
    PAPER("M6 3h8l4 4v14H6zM9 12h6M9 16h6"),
    PERSON("M12 4a4 4 0 1 0 .01 0M5 20c0-4 3-6 7-6s7 2 7 6"),
    LETTER("M4 6h16v12H4zM4 7l8 6 8-6"),
    WRONG("M12 4l9 16H3zM12 10v4M12 17v.01"),
    BIN("M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13"),
    NEXT("M9 5l7 7-7 7"),
}

@Composable
internal fun IconView(icon: Icon, size: Dp = 22.dp, color: Int = Look.ink.ink) {
    val path = remember(icon) { PathParser().parsePathString(icon.path).toPath() }
    // An arrow points where the reading goes. The others are the same everywhere.
    Spacer(
        Modifier.size(size).drawBehind {
            scale(if (icon == Icon.NEXT && layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
                scale(this.size.width / BOX, Offset.Zero) { drawPath(path, Color(color), style = pen(2.1f)) }
            }
        },
    )
}

/** Lines that belong together. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val ink = Look.ink
    Column(
        modifier.padding(
            horizontal = 14.dp,
        ).padding(bottom = 12.dp).widthIn(max = Look.line).fillMaxWidth().background(Color(ink.paper), RoundedCornerShape(28.dp))
            .padding(horizontal = 18.dp, vertical = 6.dp),
        content = content,
    )
}

/** Between two lines of a card. */
@Composable
fun Between() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color(Look.ink.pale).copy(alpha = 0.6f)))

@Composable
private fun Line(icon: Icon?, name: String, note: String?, modifier: Modifier, end: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 58.dp).padding(vertical = 9.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        if (icon != null) IconView(icon)
        Column(Modifier.weight(1f)) {
            Writing(name, Type.TASK)
            if (note != null) Writing(note, Type.NOTE, color = Look.ink.soft)
        }
        end()
    }
}

/** A line that switches something on and off. */
@Composable
fun SwitchLine(icon: Icon?, name: String, note: String?, on: Boolean, modifier: Modifier = Modifier, change: (Boolean) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Line(icon, name, note, modifier.toggleable(on, touch, null, role = Role.Switch, onValueChange = change)) {
        Switch(on, Modifier.gives(touch).size(52.dp, 32.dp))
    }
}

/** A line that opens a page. */
@Composable
fun LinkLine(icon: Icon, name: String, note: String? = null, press: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Line(icon, name, note, Modifier.clickable(touch, null, role = Role.Button, onClick = press)) { Box(Modifier.gives(touch)) { IconView(Icon.NEXT, 18.dp) } }
}

/** The small thing at the end of a line gives way when the line is pressed. */
@Composable
private fun Modifier.gives(touch: MutableInteractionSource): Modifier {
    val down by touch.collectIsPressedAsState()
    val size by animateFloatAsState(if (down) 0.86f else 1f, if (LocalStill.current) snap() else spring(dampingRatio = 0.4f, stiffness = 500f))
    return graphicsLayer {
        scaleX = size
        scaleY = size
    }
}

/** Exactly one of three short words. The dark part slides to the one that is chosen. In big letters they are single pills. */
@Composable
fun <T> Segments(icon: Icon, name: String, all: List<Pair<T, String>>, chosen: T, choose: (T) -> Unit) {
    val ink = Look.ink
    Column(Modifier.padding(top = 14.dp, bottom = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconView(icon)
            Writing(name, Type.TASK)
        }
        Air(10.dp)
        if (LocalDensity.current.fontScale > BIG) return@Column Pick(all, chosen, choose = choose)
        val at by animateFloatAsState(
            all.indexOfFirst { it.first == chosen }.toFloat(),
            if (LocalStill.current) snap() else spring(dampingRatio = 0.7f, stiffness = 380f),
        )
        Row(
            Modifier.fillMaxWidth().background(Color(ink.page), CircleShape).padding(horizontal = 4.dp).drawBehind {
                val wide = size.width / all.size
                val left = (if (layoutDirection == LayoutDirection.Rtl) all.lastIndex - at else at) * wide
                val air = 4.dp.toPx()
                drawRoundRect(Color(ink.ink), Offset(left, air), Size(wide, size.height - 2 * air), CornerRadius(size.height / 2))
            }.selectableGroup(),
        ) {
            for ((value, word) in all) {
                val on = value == chosen
                Box(
                    Modifier.weight(1f).height(50.dp).selectable(on, remember { MutableInteractionSource() }, null, role = Role.RadioButton) { choose(value) },
                    contentAlignment = Alignment.Center,
                ) { Writing(word, Type.CHOICE, color = if (on) ink.page else ink.ink, align = TextAlign.Center, most = 1) }
            }
        }
    }
}

private const val BOX = 24f
private const val BIG = 1.3f
