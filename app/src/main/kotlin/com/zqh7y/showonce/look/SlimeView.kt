package com.zqh7y.showonce.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import com.zqh7y.showonce.service.over.Hat
import com.zqh7y.showonce.service.over.Slime

/** What the slime is doing. Its eye is only open while it looks at something. */
enum class Mood { SLEEPS, LOOKS, HAPPY }

/**
 * The slime. It breathes while it sleeps, and its eyelids open and close slowly.
 * @param at where it looks, each from -1 to 1.
 * @param pokes counts up whenever something touches it. Then it wobbles. @param nods the same, but only a little.
 * @param bare without a hat, for the small ones. @param color red while the app watches, blue while it works.
 */
@Composable
fun SlimeView(
    mood: Mood,
    size: Dp,
    modifier: Modifier = Modifier,
    at: () -> Offset = { Offset.Zero },
    pokes: Int = 0,
    nods: Int = 0,
    bare: Boolean = false,
    color: Int = Look.ink.slime,
    lines: Int = Look.ink.onSlime,
) {
    val ink = Look.ink
    val still = LocalStill.current
    val slime = remember { if (bare) Slime(Hat.NONE) else Slime() }
    val awake = mood != Mood.SLEEPS
    val open by goes(if (awake) 1f else 0f, if (awake) OPENS else SHUTS, LIDS)
    val smile by goes(if (mood == Mood.HAPPY) 1f else 0f, OPENS)
    val look = at()
    val x by goes(if (awake) look.x else 0f, FOLLOWS)
    val y by goes(if (awake) look.y else 0.6f, FOLLOWS)
    val breath = swinging(BREATH)
    val blink = blinking()
    val life = LocalLife.current
    val squash = remember { Animatable(0f) }
    LaunchedEffect(pokes) {
        if (pokes > 0) life.stir()
        if (pokes == 0 || still) return@LaunchedEffect
        squash.animateTo(1f, tween(SQUASH, easing = FastOutSlowInEasing))
        squash.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = 380f))
    }
    LaunchedEffect(nods) {
        if (nods > 0) life.stir()
        if (nods == 0 || still) return@LaunchedEffect
        squash.animateTo(NOD, tween(SQUASH / 2))
        squash.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 600f))
    }
    Spacer(
        modifier.size(size).graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f)
            scaleX = (1 + 0.03f * breath.value) * (1 + 0.24f * squash.value)
            scaleY = (1 - 0.05f * breath.value) * (1 - 0.2f * squash.value)
        }.drawBehind {
            slime.open = open * if (mood == Mood.LOOKS) blink.value else 1f
            slime.smile = smile
            slime.x = x
            slime.y = if (mood == Mood.HAPPY) -0.6f else y
            drawIntoCanvas { slime.draw(it.nativeCanvas, 0f, 0f, this.size.width, color, lines) }
        },
    )
}

@Composable
private fun goes(to: Float, millis: Int, easing: Easing = FastOutSlowInEasing): State<Float> =
    if (LocalStill.current) rememberUpdatedState(to) else animateFloatAsState(to, tween(millis, easing = easing))

/** 1 is open. The eye blinks now and then. */
@Composable
private fun blinking(): State<Float> {
    val lid = remember { Animatable(1f) }
    val moves = LocalLife.current.moves && !LocalStill.current
    LaunchedEffect(moves) {
        while (moves) {
            pause(BLINKS)
            lid.animateTo(0f, tween(BLINK))
            lid.animateTo(1f, tween(BLINK))
        }
        lid.animateTo(1f)
    }
    return lid.asState()
}

private const val BREATH = 1_800
private const val BLINKS = 3_800L
private const val BLINK = 170
private const val OPENS = 380
private const val SHUTS = 550
private const val FOLLOWS = 160
private const val SQUASH = 110
private const val NOD = 0.25f
private val LIDS = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
