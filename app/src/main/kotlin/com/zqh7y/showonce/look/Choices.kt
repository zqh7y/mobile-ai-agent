package com.zqh7y.showonce.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * A word that can be pressed, on a small pill. The finger may miss it a little: it feels more than what is seen.
 * @param acts the phone will press something now, so it is the one that stands out.
 */
@Composable
fun Circled(word: String, modifier: Modifier = Modifier, acts: Boolean = false, icon: (@Composable () -> Unit)? = null, press: () -> Unit) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    Pill(
        word,
        modifier.notAtOnce(word).clickable(touch, null, role = Role.Button, onClick = press),
        touch,
        inside = if (acts) ink.ink else ink.paper,
        letters = if (acts) ink.page else ink.ink,
        icon,
    )
}

/**
 * A finger that comes down twice must not answer the next question, which stands where the last one stood and which nobody
 * has read yet. So a new word doesn't feel fingers for a moment. Screen readers and keyboards don't have to wait.
 */
private fun Modifier.notAtOnce(word: String): Modifier = composed {
    // Pictures and fingers come with the same clock, so this counts exactly, also on a phone that is busy.
    val seen = remember(word) { mutableLongStateOf(Long.MAX_VALUE) }
    LaunchedEffect(word) { seen.longValue = withFrameMillis { it } }
    pointerInput(word) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                e.changes.forEach { if (it.uptimeMillis < seen.longValue || it.uptimeMillis - seen.longValue < UNREAD_MILLIS) it.consume() }
            }
        }
    }
}

/** One of several things that can be chosen. The one that is chosen is dark. */
@Composable
fun Option(word: String, chosen: Boolean, modifier: Modifier = Modifier, choose: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    OptionPill(word, chosen, modifier.selectable(chosen, touch, null, role = Role.RadioButton, onClick = choose), touch)
}

/** The same for things that don't exclude each other. */
@Composable
fun Tick(word: String, on: Boolean, modifier: Modifier = Modifier, change: (Boolean) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    OptionPill(word, on, modifier.toggleable(on, touch, null, role = Role.Checkbox, onValueChange = change), touch)
}

@Composable
private fun OptionPill(word: String, on: Boolean, modifier: Modifier, touch: MutableInteractionSource) {
    val ink = Look.ink
    Pill(word, modifier, touch, inside = if (on) ink.ink else ink.paper, letters = if (on) ink.page else ink.ink)
}

/** Exactly one of a few short words. */
@Composable
fun <T> Pick(all: List<Pair<T, String>>, chosen: T, modifier: Modifier = Modifier, choose: (T) -> Unit) {
    Choices(modifier.selectableGroup()) { for ((value, word) in all) Option(word, value == chosen) { choose(value) } }
}

/** Choices next to each other. They go on in the next row when there is no more room. */
@Composable
fun Choices(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Look.gap)) { content() }
}

/** Keeps the room free from the beginning, so that nothing jumps when it comes. Until then nobody can see, hear or press it. */
fun Modifier.keepRoom(shown: Boolean): Modifier = layout { it, limits ->
    val p = it.measure(limits)
    layout(p.width, p.height) { if (shown) p.place(0, 0) }
}

@Composable
private fun Pill(
    word: String,
    modifier: Modifier,
    touch: MutableInteractionSource,
    inside: Int,
    letters: Int,
    icon: (@Composable () -> Unit)? = null,
) {
    Box(modifier.defaultMinSize(minWidth = Look.finger, minHeight = Look.finger).padding(vertical = AIR), contentAlignment = Alignment.Center) {
        Row(
            Modifier.pressed(touch, inside, CircleShape).defaultMinSize(minWidth = Look.finger, minHeight = HIGH).padding(horizontal = BESIDE, vertical = AIR),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(6.dp))
            }
            Writing(word, Type.CHOICE, color = letters, align = TextAlign.Center)
        }
    }
}

/**
 * Gives way under the finger and springs back, with a ring that runs away from it. Somebody who uses a keyboard sees a
 * line around it.
 */
@Composable
internal fun Modifier.pressed(touch: MutableInteractionSource, inside: Int, shape: Shape): Modifier {
    val ink = Look.ink
    val still = LocalStill.current
    val down by touch.collectIsPressedAsState()
    val focused by touch.collectIsFocusedAsState()
    val size by animateFloatAsState(
        if (down) DOWN else 1f,
        if (still) snap() else spring(dampingRatio = 0.42f, stiffness = if (down) 2_000f else 420f),
        label = "pressed",
    )
    val ring = remember { Animatable(1f) }
    LaunchedEffect(down) {
        if (still) return@LaunchedEffect
        if (down) {
            ring.snapTo(0f)
        } else if (ring.value < 1f) {
            ring.animateTo(1f, tween(RING_MILLIS))
        }
    }
    return graphicsLayer {
        scaleX = size
        scaleY = size
    }.drawBehind {
        val outline = shape.createOutline(this.size, layoutDirection, this)
        if (ring.value < 1f) {
            val out = RING.toPx() * ring.value
            drawOutline(outline, Color(ink.accent), alpha = 0.4f * (1 - ring.value), style = Stroke(2 * out))
        }
        drawOutline(outline, Color(inside))
        if (focused) drawOutline(outline, Color(ink.accent), style = Stroke(3.dp.toPx()))
    }
}

private val AIR = 6.dp
private val HIGH = 36.dp
private val BESIDE = 15.dp
private val RING = 12.dp
private const val DOWN = 0.9f
private const val RING_MILLIS = 480

/** Nobody reads a question faster than this. */
private const val UNREAD_MILLIS = 500L
