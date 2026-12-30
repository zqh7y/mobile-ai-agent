package com.zqh7y.showonce.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Blob
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Mood
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.SlimeView
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.keepRoom
import com.zqh7y.showonce.look.moves
import com.zqh7y.showonce.look.pen
import com.zqh7y.showonce.look.pressed
import com.zqh7y.showonce.pen.Dot
import com.zqh7y.showonce.pen.Ink
import kotlinx.coroutines.delay
import kotlin.math.abs

/** How far the practice is. */
enum class Practice { WATCHES, WORKS, DONE }

/**
 * The whole app in half a minute, without any permission: the user presses three dots, then the app presses
 * the same dots in the same order, and that is the whole idea of the app.
 * @param done the dots were pressed again.
 * @param start only for pictures of the page: where to begin, with these dots pressed already.
 */
@Composable
fun PracticePage(real: () -> Unit, tick: Boolean = true, done: () -> Unit = {}, start: Practice = Practice.WATCHES, pressed: List<Int> = emptyList()) {
    var state by rememberSaveable { mutableStateOf(start) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val order = rememberSaveable(saver = listSaver({ it.toList() }, { mutableStateListOf<Int>().apply { addAll(it) } })) {
        mutableStateListOf<Int>().apply { addAll(pressed) }
    }
    // Where the finger of the app is, and which dot it presses right now.
    val finger = remember { Animatable(BELOW, Offset.VectorConverter) }
    var now by remember { mutableStateOf<Int?>(null) }
    val haptic = LocalHapticFeedback.current
    fun tick() {
        if (tick) haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
    }
    LaunchedEffect(state, round) {
        if (state != Practice.WORKS || start == Practice.WORKS) return@LaunchedEffect
        finger.snapTo(BELOW)
        delay(READ)
        for (dot in order) {
            val to = places(round)[dot].let { Offset(it.x, it.y) }
            if (moves) finger.animateTo(to, tween(GO, easing = FastOutSlowInEasing)) else finger.snapTo(to)
            now = dot
            tick()
            delay(PRESS)
            now = null
            delay(PRESS / 2)
        }
        state = Practice.DONE
        done()
    }
    val ink = Look.ink
    val words = stringResource(
        when (state) {
            Practice.WATCHES -> R.string.practice_ask
            Practice.WORKS -> R.string.practice_watch
            Practice.DONE -> R.string.practice_done
        },
    )
    Box(Modifier.fillMaxSize().drawBehind { frame(state, ink) }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(vertical = Look.between)) {
            Says(words, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val dots = places(round)
                val wide = maxWidth
                val high = maxHeight
                val room = room(dots, wide, high)
                dots.forEachIndexed { i, d ->
                    val name = stringResource(R.string.page_dot, i + 1)
                    val touch = remember { MutableInteractionSource() }
                    val can = Modifier.semantics { contentDescription = name }.clickable(touch, null, enabled = i !in order, role = Role.Button) {
                        order += i
                        tick()
                        if (order.size == dots.size) state = Practice.WORKS
                    }
                    Box(
                        Modifier.offset(wide * d.x - room / 2, high * d.y - room / 2).size(room).then(if (state == Practice.WATCHES) can else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { Target(order.indexOf(i), touch, minOf(DOT, room - 8.dp), isPressed = now == i) }
                }
                if (state == Practice.WORKS) {
                    Spacer(
                        Modifier.fillMaxSize().drawBehind {
                            val at = Offset(finger.value.x * size.width, finger.value.y * size.height)
                            if (now != null) drawCircle(Color(ink.accent), 26.dp.toPx(), at, alpha = 0.25f)
                            drawCircle(Color(Ink.WHITE), 13.dp.toPx(), at)
                            drawCircle(Color(ink.accent), 10.5.dp.toPx(), at)
                        },
                    )
                }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (state) {
                    Practice.WATCHES -> SlimeView(Mood.LOOKS, SLIME, at = { Offset(0f, -0.7f) }, nods = order.size, color = ink.watches, lines = ink.onWatches)
                    Practice.WORKS -> SlimeView(Mood.LOOKS, SLIME, at = { Offset(finger.value.x * 2 - 1, -0.7f) }, color = ink.works, lines = ink.onWorks)
                    Practice.DONE -> SlimeView(Mood.HAPPY, SLIME, pokes = 1)
                }
            }
            Air()
            Choices(Modifier.padding(Look.sides).keepRoom(shown = state == Practice.DONE)) {
                Circled(stringResource(R.string.in_my_apps), press = real)
                Circled(stringResource(R.string.again)) {
                    order.clear()
                    round++
                    state = Practice.WATCHES
                }
            }
        }
    }
}

/** Something to press. Once it was pressed it says as which one. */
@Composable
private fun Target(which: Int, touch: MutableInteractionSource, size: Dp, isPressed: Boolean) {
    val ink = Look.ink
    val done = which >= 0
    Box(Modifier.pressed(touch, if (done) ink.ink else ink.paper, Blob).size(if (isPressed) size * 0.9f else size), contentAlignment = Alignment.Center) {
        if (done) Writing((which + 1).toString(), Type.TASK, color = ink.page) else Spacer(Modifier.size(14.dp).background(Color(ink.pale), CircleShape))
    }
}

/** The same frame as later around the whole phone: red while it watches, blue while it works. */
private fun DrawScope.frame(state: Practice, ink: Ink) {
    if (state == Practice.DONE) return
    val wide = 4.dp.toPx()
    fun box(air: Float, width: Float, color: Int) =
        drawRect(Color(color), Offset(air + width / 2, air + width / 2), Size(size.width - 2 * air - width, size.height - 2 * air - width), style = pen(width))
    box(0f, wide, if (state == Practice.WATCHES) ink.watches else ink.works)
    if (state == Practice.WORKS) box(wide, 1.dp.toPx(), ink.onWorks)
}

/** Three places far from each other. Every round has others, so nobody thinks that only these three work. */
private fun places(round: Int): List<Dot> = when (round % 3) {
    0 -> listOf(Dot(0.24f, 0.26f), Dot(0.77f, 0.45f), Dot(0.36f, 0.76f))
    1 -> listOf(Dot(0.72f, 0.2f), Dot(0.25f, 0.5f), Dot(0.7f, 0.8f))
    else -> listOf(Dot(0.5f, 0.18f), Dot(0.22f, 0.72f), Dot(0.8f, 0.62f))
}

/** So wide around every dot a finger is felt, and never where it could also mean the next one. */
private fun room(dots: List<Dot>, wide: Dp, high: Dp): Dp {
    val apart = dots.flatMapIndexed { i, a -> dots.drop(i + 1).map { b -> maxOf(wide * abs(a.x - b.x), high * abs(a.y - b.y)) } }
    return apart.min().coerceIn(Look.finger, TOUCH)
}

private val DOT = 68.dp
private val SLIME = 72.dp

/** The finger of the app comes from the slime. */
private val BELOW = Offset(0.5f, 1.06f)
private val TOUCH = 96.dp

/** Time to read "Now hands off". */
private const val READ = 1_200L
private const val GO = 450
private const val PRESS = 260L
