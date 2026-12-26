package com.zqh7y.showonce.look

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp

/** What the round button at the end of the writing field does. */
enum class Sends { NEW, TEXT, STOP }

/**
 * Where the user writes to the app. It grows with the text, line by line, up to five lines. The return key of the phone
 * begins a new line, and the button sends. Whoever has a real keyboard sends with its return key.
 * @param does what the button does now, and [says] the same in words.
 * @param wakes somebody writes here now.
 * @param caret where the next letter comes, from the top left of the field.
 */
@Composable
fun Prompt(
    text: TextFieldState,
    hint: String,
    does: Sends,
    says: String,
    modifier: Modifier = Modifier,
    wakes: (Boolean) -> Unit = {},
    caret: (Offset) -> Unit = {},
    press: () -> Unit,
) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    val focused by touch.collectIsFocusedAsState()
    val scroll = rememberScrollState()
    var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
    LaunchedEffect(focused) { wakes(focused) }
    LaunchedEffect(text) {
        snapshotFlow {
            val at = text.selection.end
            lines?.takeIf { at <= it.layoutInput.text.length }?.getCursorRect(at)?.center?.minus(Offset(0f, scroll.value.toFloat()))
        }.collect { if (it != null) caret(it) }
    }
    Row(modifier.fillMaxWidth().field(focused), verticalAlignment = Alignment.Bottom) {
        BasicTextField(
            text,
            Modifier.weight(1f).semantics { contentDescription = hint }.onPreviewKeyEvent {
                val sends = it.key == Key.Enter && !it.isShiftPressed && does == Sends.TEXT
                if (sends && it.type == KeyEventType.KeyDown) press()
                sends
            },
            inputTransformation = InputTransformation.maxLengthTrim(MOST),
            textStyle = Type.WROTE.style(Color(ink.ink)),
            lineLimits = TextFieldLineLimits.MultiLine(1, LINES),
            onTextLayout = { lines = it() },
            interactionSource = touch,
            cursorBrush = SolidColor(Color(ink.accent)),
            scrollState = scroll,
            decorator = { field ->
                Box(Modifier.padding(start = TEXT_SIDE, top = TEXT_TOP, bottom = TEXT_TOP), contentAlignment = Alignment.CenterStart) {
                    if (text.text.isEmpty()) Writing(hint, Type.WROTE, color = ink.soft)
                    field()
                }
            },
        )
        Button(does, says, press)
    }
}

@Composable
private fun Button(does: Sends, says: String, press: () -> Unit) {
    val ink = Look.ink
    val still = LocalStill.current
    val touch = remember { MutableInteractionSource() }
    // The plus turns away, and the arrow comes up from below.
    val sends by animateFloatAsState(if (does == Sends.TEXT) 1f else 0f, if (still) snap() else spring(dampingRatio = 0.6f, stiffness = 500f), label = "sends")
    Box(
        Modifier.size(FIELD).semantics { contentDescription = says }.clickable(touch, null, role = Role.Button, onClick = press),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier.pressed(touch, if (does == Sends.STOP) ink.watches else ink.ink, CircleShape).size(38.dp).drawBehind {
                val on = Color(if (does == Sends.STOP) ink.onWatches else ink.page)
                if (does == Sends.STOP) return@drawBehind square(on)
                rotate(90 * sends) { plus(on, 1 - sends) }
                translate(top = 12.dp.toPx() * (1 - sends)) { arrow(on, sends) }
            },
        )
    }
}

private fun DrawScope.plus(color: Color, alpha: Float) {
    val r = 6.5.dp.toPx()
    val line = pen(2.2.dp)
    val sign = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x, center.y + r)
        moveTo(center.x - r, center.y)
        lineTo(center.x + r, center.y)
    }
    drawPath(sign, color, alpha.coerceIn(0f, 1f), line)
}

private fun DrawScope.arrow(color: Color, alpha: Float) {
    val r = 6.dp.toPx()
    val sign = Path().apply {
        moveTo(center.x, center.y + r)
        lineTo(center.x, center.y - r)
        moveTo(center.x - r * 0.85f, center.y - r * 0.15f)
        lineTo(center.x, center.y - r)
        lineTo(center.x + r * 0.85f, center.y - r * 0.15f)
    }
    drawPath(sign, color, alpha.coerceIn(0f, 1f), pen(2.2.dp))
}

private fun DrawScope.square(color: Color) {
    val a = 12.dp.toPx()
    drawRoundRect(color, center - Offset(a / 2, a / 2), Size(a, a), CornerRadius(3.dp.toPx()))
}

/** From the edge of the field to its letters. */
internal val TEXT_SIDE = 20.dp
internal val TEXT_TOP = 16.dp

private const val LINES = 5
