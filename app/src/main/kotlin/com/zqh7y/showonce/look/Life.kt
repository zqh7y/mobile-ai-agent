package com.zqh7y.showonce.look

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Whether the small things on a page move by themselves right now: the breath of the slime, the bubbles. They rest when
 * nobody has touched the page for a while or it isn't in front, so that they don't cost battery.
 */
@Stable
internal class Life {
    private var stirs = 0
    private var awake by mutableStateOf(true)
    private var front by mutableStateOf(false)
    val moves: Boolean get() = awake && front && !isOff

    /** The user has switched off everything that moves, in the settings of the phone. */
    var isOff by mutableStateOf(!ValueAnimator.areAnimatorsEnabled())
        private set

    /** Somebody is here. */
    fun stir() {
        stirs++
        awake = true
    }

    fun shown(now: Boolean) {
        front = now
        isOff = !ValueAnimator.areAnimatorsEnabled()
        if (now) stir()
    }

    /** Looks now and then whether somebody was here in the meantime. */
    suspend fun rest() {
        while (awake) {
            val before = stirs
            pause(REST)
            if (stirs == before) awake = false
        }
    }
}

internal val LocalLife = staticCompositionLocalOf { Life() }

/** The life of one page. */
@Composable
internal fun rememberLife(): Life {
    val life = remember { Life() }
    LifecycleResumeEffect(life) {
        life.shown(true)
        onPauseOrDispose { life.shown(false) }
    }
    LaunchedEffect(life, life.moves) { life.rest() }
    return life
}

/** Every touch counts, whatever it hits. */
internal fun Modifier.stirs(life: Life): Modifier = pointerInput(life) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
            life.stir()
        }
    }
}

/** Goes from 0 to 1 and back, again and again, and comes to rest at 0. */
@Composable
internal fun swinging(millis: Int, easing: Easing = FastOutSlowInEasing): State<Float> {
    val at = remember { Animatable(0f) }
    val moves = LocalLife.current.moves && !LocalStill.current
    LaunchedEffect(moves, millis) {
        while (moves) {
            at.animateTo(1f, tween(millis, easing = easing))
            at.animateTo(0f, tween(millis, easing = easing))
        }
        at.animateTo(0f, tween(millis / 2))
    }
    return at.asState()
}

/** Waits by the clock of the phone, which a test can turn. */
internal suspend fun pause(millis: Long) = withContext(Dispatchers.Main) { delay(millis) }

private const val REST = 20_000L
