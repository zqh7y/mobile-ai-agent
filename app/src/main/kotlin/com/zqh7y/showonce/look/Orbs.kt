package com.zqh7y.showonce.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.pen.Ink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Where the slime sits on the main screen. @property at its middle, from the top left of the window. @property size how wide it is. */
class Seat(val at: Offset, val size: Dp)

/**
 * The main screen: a place for the slime in the middle, and the tasks around it as bubbles. Nothing to read but their names.
 * Pressing one lets the slime eat it, and then the task runs.
 * @param typed what is written below. Bubbles that fit come forward, the others step back.
 * @param seat tells where the slime belongs. Null when the page is too low for that, because the keyboard is there or the
 * phone lies on its side. Then the bubbles come together in rows, the ones that fit first.
 * @param looks a bubble was pressed: that way the slime looks, each from -1 to 1. Null when it is eaten up.
 * @param runs what pressing a bubble does, for people who can't see it.
 */
@Composable
fun Orbs(
    tasks: List<TaskFace>,
    typed: String,
    runs: String,
    newWord: String,
    newSays: String,
    modifier: Modifier = Modifier,
    seat: (Seat?) -> Unit,
    looks: (Offset?) -> Unit = {},
    eats: () -> Unit = {},
    run: (TaskFace) -> Unit,
    new: () -> Unit,
) {
    val said = typed.trim().lowercase()
    val count = tasks.size + 1
    val ways = remember(count) { (0 until count).map { way(it, count) } }
    // How far each bubble is from the middle. Only known once everything has its place.
    val home = remember(count) { Array(count) { Offset.Zero } }
    Layout(
        {
            tasks.forEachIndexed { i, t ->
                val fits = said.isEmpty() || fits(t.name.lowercase(), said)
                Orb(i, ways[i], t.name, "$runs: ${t.name}", if (said.isEmpty()) null else fits, t.at, {
                    home[i]
                }, looks, eats, press = { run(t) }) { Drop(t, DROP) }
            }
            Orb(tasks.size, ways.last(), newWord, newSays, if (said.isEmpty()) null else false, null, { home.last() }, looks, eats, new) { Plus() }
            // Only tells where the middle is.
            Spacer(Modifier)
        },
        modifier,
    ) { all, space ->
        val wide = space.maxWidth
        val high = space.maxHeight
        val far = Offset(minOf(150.dp.toPx(), wide / 2f - 52.dp.toPx()), (high / 2f - 44.dp.toPx()).coerceIn(56.dp.toPx(), 188.dp.toPx()))
        val middle = Offset(wide / 2f, high / 2f - 12.dp.toPx())
        val orbs = all.dropLast(1).map { it.measure(Constraints.fixedWidth(minOf(ORB.roundToPx(), wide / 3))) }
        val mark = all.last().measure(Constraints.fixed(0, 0))
        val size = minOf(MOST_WIDE, (far.x / 1.05f).toDp(), (far.y / 1.18f).toDp())
        // 1 is around the slime, 0 is in rows. While the keyboard comes up it is something between.
        val round = ((high - LOW.toPx()) / (HIGH - LOW).toPx()).coerceIn(0f, 1f)
        val each = Offset(minOf(ORB.toPx(), wide / 3f), orbs.maxOf { it.height } + 2.dp.toPx())
        val columns = minOf(count, (wide / each.x).toInt())
        val rows = minOf((count + columns - 1) / columns, (high / each.y).toInt().coerceAtLeast(1))
        val order = (0 until count).sortedByDescending { it < tasks.size && fits(tasks[it].name.lowercase(), said) }
        layout(wide, high) {
            order.forEachIndexed { n, i ->
                val p = orbs[i]
                val row = n / columns
                if (row >= rows && round == 0f) return@forEachIndexed
                val inRow = minOf(columns, count - row * columns)
                val inRows = Offset((wide + (2 * (n % columns) + 1 - inRow) * each.x) / 2, (high - rows * each.y) / 2 + row * each.y + (DROP / 2 + TOP).toPx())
                val around = middle + Offset(ways[i].x * far.x, ways[i].y * far.y - 14.dp.toPx())
                val at = lerp(inRows, around, round)
                home[i] = middle - at
                p.place((at.x - p.width / 2f).toInt(), (at.y - (DROP / 2 + TOP).toPx()).toInt())
            }
            mark.place(middle.x.toInt(), middle.y.toInt())
            val here = coordinates ?: return@layout
            if (here.isAttached) seat(if (round > 0.5f) Seat(here.positionInRoot() + middle, size) else null)
        }
    }
}

/** Around the middle, with a gap at the top where the hat is. Pulled a little into the corners, where there is room. */
private fun way(i: Int, count: Int): Offset {
    val angle = (-90 + 360f / count * (i + 0.5f)) * PI.toFloat() / 180
    val c = cos(angle)
    val s = sin(angle)
    return Offset(sign(c) * abs(c).pow(0.6f), sign(s) * abs(s).pow(0.8f))
}

/** "mor", "run morning" and "morning at 8" all mean Morning. */
private fun fits(name: String, said: String): Boolean =
    said.length > 1 && (said in name || name in said || said.split(' ').any { it.length > 2 && name.startsWith(it) })

@Composable
private fun Orb(
    i: Int,
    way: Offset,
    name: String,
    says: String,
    fits: Boolean?,
    at: String?,
    home: () -> Offset,
    looks: (Offset?) -> Unit,
    eats: () -> Unit,
    press: () -> Unit,
    what: @Composable () -> Unit,
) {
    val ink = Look.ink
    val still = LocalStill.current
    val touch = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val soft = if (still) snap<Float>() else spring(dampingRatio = 0.5f, stiffness = 300f)
    val size by animateFloatAsState(
        if (fits == true) {
            1.14f
        } else if (fits == false) {
            0.86f
        } else {
            1f
        },
        soft,
        label = "size",
    )
    val seen by animateFloatAsState(if (fits == false) 0.3f else 1f, if (still) snap() else tween(250), label = "seen")
    val comes = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { comes.animateTo(1f, pops) }
    val goes = remember { Animatable(0f) }
    var eaten by remember { mutableStateOf(false) }
    val floats = if (still) {
        null
    } else {
        rememberInfiniteTransition(label = "floats")
            .animateFloat(-1f, 1f, infiniteRepeatable(tween(2_400 + 170 * i, easing = LinearEasing), RepeatMode.Reverse), label = "floats")
    }
    val eat = {
        if (!eaten) {
            eaten = true
            looks(way)
            scope.launch {
                if (!still) goes.animateTo(1f, tween(EATS, delayMillis = LOOKS, easing = Swallow))
                eats()
                press()
                delay(CHEWS)
                looks(null)
                if (!still) comes.snapTo(0f)
                goes.snapTo(0f)
                eaten = false
                comes.animateTo(1f, pops)
            }
        }
    }
    Column(
        Modifier.semantics(mergeDescendants = true) { contentDescription = says }.clickable(touch, null, role = Role.Button, onClick = { eat() })
            .graphicsLayer {
                val part = goes.value
                translationX = home().x * part
                translationY = home().y * part + sin((floats?.value ?: 0f) * 1.5f) * 4.dp.toPx()
                val s = size * comes.value * (1 - 0.88f * part)
                scaleX = s
                scaleY = s
                // Nothing of it is left in the eye.
                alpha = seen * comes.value.coerceIn(0f, 1f) * ((1 - part) * 8).coerceIn(0f, 1f)
            }.padding(top = TOP),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(Modifier.pressed(touch, ink.paper, Blob)) { what() }
            if (at != null) {
                Writing(
                    at,
                    Type.SIGN,
                    Modifier.align(Alignment.TopEnd).offset(10.dp, (-4).dp).background(Color(ink.ink), CircleShape).padding(horizontal = 7.dp, vertical = 1.dp),
                    color = ink.page,
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Writing(name, Type.SIGN, Modifier.clearAndSetSemantics {}, align = TextAlign.Center, most = 2)
    }
}

@Composable
private fun Plus() {
    val pink = Color(Ink.mix(Look.ink.accent, Ink.LIGHT.paper, 0.4f))
    val sign = Color(Ink.LIGHT.ink)
    Spacer(
        Modifier.size(DROP).background(pink, Blob).drawBehind {
            val r = 8.dp.toPx()
            val line = 2.4.dp.toPx()
            drawLine(sign, center - Offset(r, 0f), center + Offset(r, 0f), line, StrokeCap.Round)
            drawLine(sign, center - Offset(0f, r), center + Offset(0f, r), line, StrokeCap.Round)
        },
    )
}

/** From here on there is room for the slime and the bubbles around it. */
private val HIGH = 340.dp
private val LOW = 270.dp

private val DROP = 64.dp
private val ORB = 100.dp
private val TOP = 6.dp
private val MOST_WIDE = 132.dp
private val pops = spring(dampingRatio = 0.5f, stiffness = 220f, visibilityThreshold = 0.001f)
private const val LOOKS = 160
private const val EATS = 340
private const val CHEWS = 700L
private val Swallow = CubicBezierEasing(0.5f, -0.25f, 0.8f, 0.6f)
