package com.zqh7y.showonce.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.pen.PenCircle
import kotlinx.coroutines.launch

/** What became of a choice. */
enum class Taken {
    /** Can be pressed. */
    OPEN,

    /** This one it was. Keeps its circle. */
    YES,

    /** The question is answered. The circle is gone. */
    NO,
}

/**
 * A word with a pen line around it, like somebody circled it on paper.
 * @param acts the phone will press something now, so it is filled with yellow.
 * @param color for a choice that lies on something yellow.
 */
@Composable
fun Circled(
    word: String,
    modifier: Modifier = Modifier,
    acts: Boolean = false,
    taken: Taken = Taken.OPEN,
    color: Int = Look.ink.ink,
    press: () -> Unit,
) {
    val ink = Look.ink
    if (taken == Taken.NO) {
        Box(modifier.defaultMinSize(minHeight = Look.finger).padding(vertical = AIR), contentAlignment = Alignment.CenterStart) {
            Writing(word, Type.CHOICE, color = ink.soft)
        }
        return
    }
    val touch = remember { MutableInteractionSource() }
    val again = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val pressed = {
        if (moves) {
            scope.launch {
                again.snapTo(0f)
                again.animateTo(1f, tween(AGAIN_MILLIS, easing = LinearEasing))
            }
        }
        press()
    }
    val open = taken == Taken.OPEN
    val does = if (open) Modifier.clickable(touch, null, role = Role.Button, onClick = pressed) else Modifier.semantics { selected = true }
    // Yellow is what the app can do now. What it has done is a word with a line around it.
    val yellow = acts && open
    InCircle(word, modifier.notAtOnce(word).then(does), touch, line = if (yellow) ink.onWorks else color, inside = if (yellow) ink.works else null, drawn = {
        again.value
    })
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

/** One of several things that can be chosen. The one that is chosen has a thick line, the others a thin one. */
@Composable
fun Option(word: String, chosen: Boolean, modifier: Modifier = Modifier, choose: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    OptionCircle(word, chosen, modifier.selectable(chosen, touch, null, role = Role.RadioButton, onClick = choose), touch)
}

/** The same for things that don't exclude each other. */
@Composable
fun Tick(word: String, on: Boolean, modifier: Modifier = Modifier, change: (Boolean) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    OptionCircle(word, on, modifier.toggleable(on, touch, null, role = Role.Checkbox, onValueChange = change), touch)
}

@Composable
private fun OptionCircle(word: String, on: Boolean, modifier: Modifier, touch: MutableInteractionSource) {
    val ink = Look.ink
    InCircle(word, modifier, touch, line = if (on) ink.ink else ink.soft, thick = if (on) LINE * 2 else LINE)
}

/** Exactly one of a few short words. */
@Composable
fun <T> Pick(all: List<Pair<T, String>>, chosen: T, modifier: Modifier = Modifier, choose: (T) -> Unit) {
    Choices(modifier.selectableGroup()) { for ((value, word) in all) Option(word, value == chosen) { choose(value) } }
}

/** Choices next to each other. They go on in the next row when there is no more room. */
@Composable
fun Choices(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Look.gap), verticalArrangement = Arrangement.spacedBy(Look.gap)) { content() }
}

/** Keeps the room free from the beginning, so that nothing jumps when it comes. Until then nobody can see, hear or press it. */
fun Modifier.keepRoom(shown: Boolean): Modifier = layout { it, limits ->
    val p = it.measure(limits)
    layout(p.width, p.height) { if (shown) p.place(0, 0) }
}

@Composable
private fun InCircle(
    word: String,
    modifier: Modifier,
    touch: MutableInteractionSource,
    line: Int,
    inside: Int? = null,
    thick: Dp = LINE,
    drawn: () -> Float = { 1f },
) {
    val pressed by touch.collectIsPressedAsState()
    // Somebody who uses a keyboard has to see where he is.
    val focused by touch.collectIsFocusedAsState()
    val ink = Look.ink
    val strong = if (inside != null) ink.onWorks else ink.ink
    val touched = pressed || focused
    val circled = Modifier.drawWithCache {
        val air = LINE.toPx()
        val at = Offset(air, air)
        val circle = PenCircle.around(word, size.width - 2 * air, size.height - 2 * air, BESIDE.toPx() - 2 * air, AIR.toPx() - 2 * air)
        val whole = circle.path(at = at)
        onDrawBehind {
            if (inside != null) drawPath(whole, Color(inside))
            val part = drawn()
            val shown = if (part < 1f) circle.part(part).path(at = at) else whole
            val width = if (touched || part < 1f) LINE * 1.8f else thick
            drawPath(shown, Color(if (touched) strong else line), style = pen(width))
        }
    }
    // On something yellow the words are black, also at night.
    val letters = if (line == ink.onWorks) ink.onWorks else strong
    Box(
        modifier.defaultMinSize(minWidth = 60.dp, minHeight = Look.finger).then(circled).padding(horizontal = BESIDE, vertical = AIR),
        contentAlignment = Alignment.Center,
    ) { Writing(word, Type.CHOICE, color = letters, align = TextAlign.Center) }
}

private val LINE = 2.dp
private val AIR = 9.dp
private val BESIDE = 20.dp
private const val AGAIN_MILLIS = 180

/** Nobody reads a question faster than this. */
private const val UNREAD_MILLIS = 500L
