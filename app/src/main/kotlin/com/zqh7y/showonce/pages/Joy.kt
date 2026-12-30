package com.zqh7y.showonce.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.chat.Body
import com.zqh7y.showonce.chat.Message
import com.zqh7y.showonce.chat.Text
import com.zqh7y.showonce.look.Drop
import com.zqh7y.showonce.look.LocalStill
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.look.moves
import com.zqh7y.showonce.look.pause
import com.zqh7y.showonce.pen.Ink
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A task on its way into the slime. @property from the middle of its picture, from the top left of the page. */
internal class Bite(val task: TaskFace, val from: Offset)

/** What was pressed flies in a bow to wherever the slime is right now, and gets smaller. Nothing waits for it. */
@Composable
internal fun Flies(bite: Bite?, places: Places, eaten: () -> Unit) {
    if (bite == null) return
    val still = LocalStill.current || !moves
    val way = remember(bite) { Animatable(0f) }
    LaunchedEffect(bite) {
        if (!still) way.animateTo(1f, tween(FLIES, easing = FastOutLinearInEasing))
        eaten()
    }
    if (still) return
    Box(
        Modifier.graphicsLayer {
            val part = way.value
            // Under the eye, where a mouth would be.
            val mouth = places.slime + Offset(0f, places.high * 0.3f)
            val at = lerp(bite.from, mouth, part) - Offset(size.width / 2, size.height / 2 + sin(part * PI.toFloat()) * BOW.toPx())
            translationX = at.x
            translationY = at.y
            scaleX = 1 - 0.65f * part
            scaleY = scaleX
        }.clearAndSetSemantics {},
    ) { Drop(bite.task, 34.dp) }
}

/** A few drops jump out of the slime. @param cheers counts up whenever there is something to be glad about. */
@Composable
internal fun Sparks(cheers: Int, places: Places) {
    val ink = Look.ink
    val far = remember { Animatable(1f) }
    val still = LocalStill.current || !moves
    LaunchedEffect(cheers) {
        if (cheers == 0 || still) return@LaunchedEffect
        // It may still be on its way down to the writing field.
        pause(LANDS)
        far.snapTo(0f)
        far.animateTo(1f, tween(SPARKS, easing = LinearOutSlowInEasing))
    }
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val part = far.value
            if (part == 1f) return@drawBehind
            val colours = listOf(Color(ink.accent), Color(Ink.DARK.slime), Color(ink.slime))
            repeat(DROPS) { i ->
                // Only upwards: below it is what somebody writes.
                val turn = PI.toFloat() * (1 + (i + 0.5f) / DROPS)
                val way = (60 + i % 3 * 26).dp.toPx() * part
                val at = places.slime + Offset(cos(turn) * way, sin(turn) * way + 34.dp.toPx() * part * part)
                drawCircle(colours[i % colours.size], (4 + i * 5 % 4).dp.toPx() * (1 - part * part * part), at)
            }
        },
    )
}

/** Something that was asked for is done. */
internal val Message.isGood: Boolean get() = (body as? Body.Said)?.words?.text in setOf(Text.FINISHED, Text.FINISHED_MINUTES, Text.SAVED)

private const val FLIES = 380
private const val SPARKS = 900
private const val LANDS = 260L
private const val DROPS = 11
private val BOW = 56.dp
