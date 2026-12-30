package com.zqh7y.showonce.look

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.pen.Ink

/** What the round button at the end of the writing field does. */
enum class Sends { NOTHING, TEXT, STOP }

/** One of the things behind the plus. */
class More(val word: String, val sign: Sign, val press: () -> Unit) {
    enum class Sign { RECORD, CLOCK }
}

/**
 * Where the user writes to the app. It grows with the text, line by line, up to five lines. The return key of the phone
 * begins a new line, and the button sends. Whoever has a real keyboard sends with its return key.
 * @param does what the button does now, and [says] the same in words.
 * @param more what comes up when the plus is pressed. @param tasks opens the list of all tasks.
 * @param wakes somebody writes here now.
 * @param caret where the next letter comes, from the top left of the field.
 * @param card where the field itself is, without what the plus brings up.
 */
@Composable
fun Prompt(
    text: TextFieldState,
    hint: String,
    does: Sends,
    says: String,
    modifier: Modifier = Modifier,
    card: Modifier = Modifier,
    more: List<More> = emptyList(),
    tasks: () -> Unit = {},
    wakes: (Boolean) -> Unit = {},
    caret: (Offset) -> Unit = {},
    press: () -> Unit,
) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    val focused by touch.collectIsFocusedAsState()
    val scroll = rememberScrollState()
    var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
    var isOpen by remember { mutableStateOf(false) }
    LaunchedEffect(focused) { wakes(focused) }
    LaunchedEffect(text) {
        snapshotFlow {
            val at = text.selection.end
            lines?.takeIf { at <= it.layoutInput.text.length }?.getCursorRect(at)?.center?.minus(Offset(0f, scroll.value.toFloat()))
        }.collect { if (it != null) caret(it) }
    }
    BackHandler(isOpen) { isOpen = false }
    Column(modifier.fillMaxWidth()) {
        if (isOpen) {
            Column(Modifier.align(Alignment.End).padding(bottom = 10.dp), Arrangement.spacedBy(8.dp), Alignment.End) {
                for (m in more) {
                    MoreView(m) {
                        isOpen = false
                        m.press()
                    }
                }
            }
        }
        Column(card.fillMaxWidth().flowing(focused)) {
            BasicTextField(
                text,
                Modifier.fillMaxWidth().semantics { if (text.text.isEmpty()) contentDescription = hint }.onPreviewKeyEvent {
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
                    Box(Modifier.padding(start = TEXT_SIDE, end = TEXT_SIDE, top = TEXT_TOP, bottom = 6.dp), contentAlignment = Alignment.CenterStart) {
                        if (text.text.isEmpty()) Writing(hint, Type.WROTE, color = ink.soft)
                        field()
                    }
                },
            )
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (more.isNotEmpty()) PlusButton(isOpen) { isOpen = !isOpen }
                TasksButton(tasks)
                Spacer(Modifier.weight(1f))
                Button(does, says, press)
            }
        }
    }
}

/** Turns into a cross while its things are there. */
@Composable
private fun PlusButton(isOpen: Boolean, press: () -> Unit) {
    val ink = Look.ink
    val says = stringResource(R.string.prompt_more)
    val state = stringResource(if (isOpen) R.string.page_open else R.string.page_closed)
    val touch = remember { MutableInteractionSource() }
    val turn by animateFloatAsState(if (isOpen) 135f else 0f, if (LocalStill.current) snap() else spring(dampingRatio = 0.55f, stiffness = 380f))
    Box(
        Modifier.size(Look.finger).semantics {
            contentDescription = says
            stateDescription = state
        }.clickable(touch, null, role = Role.Button, onClick = press),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier.pressed(touch, if (isOpen) ink.mine else ink.paper, CircleShape).size(40.dp).drawBehind { rotate(turn) { plus(Color(ink.ink), 1f) } },
        )
    }
}

@Composable
private fun TasksButton(press: () -> Unit) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    Box(Modifier.defaultMinSize(minHeight = Look.finger).clickable(touch, null, role = Role.Button, onClick = press), contentAlignment = Alignment.Center) {
        Row(
            Modifier.pressed(touch, ink.paper, CircleShape).defaultMinSize(minHeight = 40.dp).padding(horizontal = 10.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Spacer(
                Modifier.size(16.dp, 12.dp).drawBehind {
                    val line = 2.dp.toPx()
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    for ((i, part) in listOf(1f, 1f, 0.6f).withIndex()) {
                        val y = line / 2 + i * (size.height - line) / 2
                        val from = if (rtl) size.width * (1 - part) else 0f
                        drawLine(Color(ink.ink), Offset(from, y), Offset(from + size.width * part, y), line, StrokeCap.Round)
                    }
                },
            )
            Writing(stringResource(R.string.prompt_tasks), Type.CHOICE, most = 1)
        }
    }
}

@Composable
private fun MoreView(m: More, press: () -> Unit) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    Row(
        Modifier.semantics(mergeDescendants = true) {}.clickable(touch, null, role = Role.Button, onClick = press)
            .pressed(touch, ink.paper, CircleShape).defaultMinSize(minHeight = 50.dp).padding(start = 16.dp, end = 20.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Spacer(
            Modifier.size(20.dp).drawBehind {
                val line = 2.dp.toPx()
                if (m.sign == More.Sign.RECORD) {
                    drawCircle(Color(ink.ink), size.minDimension / 2 - 2.5.dp.toPx(), style = pen(5.dp))
                } else {
                    drawCircle(Color(ink.ink), size.minDimension / 2 - line / 2, style = pen(2.dp))
                    drawLine(Color(ink.ink), center, Offset(center.x, size.height * 0.26f), line, StrokeCap.Round)
                    drawLine(Color(ink.ink), center, Offset(size.width * 0.68f, size.height * 0.6f), line, StrokeCap.Round)
                }
            },
        )
        Writing(m.word, Type.CHOICE)
    }
}

/** The card of the field. While somebody writes, colours flow around its edge. */
@Composable
private fun Modifier.flowing(focused: Boolean): Modifier {
    val ink = Look.ink
    val shape = RoundedCornerShape(28.dp)
    val at = swinging(FLOWS)
    val plain = background(Color(ink.paper), shape)
    if (!focused) return plain.border(1.dp, Color(ink.edge), shape)
    val colours = listOf(Color(ink.accent), Color(Ink.DARK.slime), Color(Ink.WORKS_NIGHT), Color(ink.accent))
    return plain.drawBehind {
        val from = -size.width * at.value
        val flow = Brush.linearGradient(colours, Offset(from, 0f), Offset(from + size.width * 2, 0f))
        drawOutline(shape.createOutline(size, layoutDirection, this), flow, style = pen(2.dp))
    }
}

@Composable
private fun Button(does: Sends, says: String, press: () -> Unit) {
    val ink = Look.ink
    val still = LocalStill.current
    val touch = remember { MutableInteractionSource() }
    // The arrow comes up when there is something to send.
    val sends by animateFloatAsState(if (does == Sends.TEXT) 1f else 0f, if (still) snap() else spring(dampingRatio = 0.6f, stiffness = 500f))
    val can = if (does ==
        Sends.NOTHING
    ) {
        Modifier
    } else {
        Modifier.semantics { contentDescription = says }.clickable(touch, null, role = Role.Button, onClick = press)
    }
    val inside = if (does == Sends.STOP) ink.watches else Ink.mix(ink.mine, ink.ink, sends.coerceIn(0f, 1f))
    Box(Modifier.size(Look.finger).then(can), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier.pressed(touch, inside, CircleShape).size(40.dp).drawBehind {
                val on = Color(if (does == Sends.STOP) ink.onWatches else ink.page)
                if (does == Sends.STOP) return@drawBehind square(on)
                translate(top = 3.dp.toPx() * (1 - sends)) { arrow(on, 1f) }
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
private const val FLOWS = 2_600
