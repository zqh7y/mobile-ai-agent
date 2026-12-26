package com.zqh7y.showonce.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.keepRoom
import com.zqh7y.showonce.look.moves
import com.zqh7y.showonce.look.path
import com.zqh7y.showonce.look.pen
import com.zqh7y.showonce.pen.Dot
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.pen.Stroke
import kotlinx.coroutines.delay

/** How far the practice is. */
enum class Practice { WATCHES, WORKS, DONE }

/**
 * The whole app in half a minute, without any permission: the user presses three dots, then the app presses
 * the same dots in the same order, and the line of this little task is born.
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
    // How much of the line is drawn, and which dot the app presses right now.
    val line = remember { Animatable(if (start == Practice.WATCHES) 0f else 1f) }
    var now by remember { mutableStateOf<Int?>(null) }
    val haptic = LocalHapticFeedback.current
    fun tick() {
        if (tick) haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
    }
    LaunchedEffect(state, round) {
        if (state != Practice.WORKS || start == Practice.WORKS) return@LaunchedEffect
        line.snapTo(0f)
        delay(READ)
        val stroke = stroke(order.map { places(round)[it] })
        order.forEachIndexed { i, dot ->
            val share = if (i == 0) 0f else stroke.shareAfter(i - 1)
            if (moves) line.animateTo(share, tween(GO)) else line.snapTo(share)
            now = dot
            tick()
            delay(PRESS)
            now = null
            delay(PRESS / 2)
        }
        line.snapTo(1f)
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
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val r = DOT.toPx() / 2
                        fun at(d: Dot) = Offset(d.x * size.width, d.y * size.height)
                        if (state != Practice.WATCHES && order.size > 1) {
                            val whole = stroke(order.map { i -> at(dots[i]).let { Dot(it.x, it.y) } })
                            if (line.value > 0f) drawPath(whole.part(line.value).path(), Color(ink.ink), style = pen(4.dp))
                        }
                        dots.forEachIndexed { i, d ->
                            drawCircle(Color(ink.ink), r, at(d))
                            if (state == Practice.WATCHES && i in order) drawCircle(Color(ink.ink), r * 1.45f, at(d), style = pen(3.dp))
                            if (now == i) ring(at(d), r * 1.5f, ink)
                        }
                    },
                )
                if (state == Practice.WATCHES) {
                    dots.forEachIndexed { i, d ->
                        val name = stringResource(R.string.page_dot, i + 1)
                        Box(
                            Modifier.offset(wide * d.x - TOUCH / 2, high * d.y - TOUCH / 2).size(TOUCH).semantics { contentDescription = name }
                                .clickable(remember { MutableInteractionSource() }, null, enabled = i !in order, role = Role.Button) {
                                    order += i
                                    tick()
                                    if (order.size == dots.size) state = Practice.WORKS
                                },
                        )
                    }
                }
            }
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

/** Where the app presses right now. The bright line keeps the blue away from the dot. */
private fun DrawScope.ring(at: Offset, radius: Float, ink: Ink) {
    drawCircle(Color(ink.onWorks), radius, at, style = pen(8.dp))
    drawCircle(Color(ink.works), radius, at, style = pen(5.dp))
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

private fun stroke(points: List<Dot>): Stroke = Stroke.through(points)

private val DOT = 44.dp
private val TOUCH = 96.dp

/** Time to read "Now hands off". */
private const val READ = 1_200L
private const val GO = 450
private const val PRESS = 260L
