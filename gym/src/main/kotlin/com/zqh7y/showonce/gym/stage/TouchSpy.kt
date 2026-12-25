package com.zqh7y.showonce.gym.stage

import android.view.MotionEvent
import android.view.Window
import kotlin.math.abs

/**
 * Sees every touch before the page does, to notice the ones that land on nothing. It takes nothing away: the page works
 * as if the spy wasn't there.
 */
internal class TouchSpy private constructor(
    private val real: Window.Callback,
    private val slop: Int,
    /** Is there something to press at this place of the screen? The answer may come later. */
    private val look: (x: Int, y: Int, answer: (Boolean) -> Unit) -> Unit,
    private val miss: (x: Int, y: Int) -> Unit,
) : Window.Callback by real {
    private class Touch(val x: Float, val y: Float) {
        var hit: Boolean? = null
        var lifted = false
    }

    private var touch: Touch? = null

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> down(Touch(event.rawX, event.rawY))

            MotionEvent.ACTION_MOVE -> if (moved(event)) touch = null

            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> touch = null

            MotionEvent.ACTION_UP -> touch?.let {
                touch = null
                it.lifted = true
                settle(it)
            }
        }
        return real.dispatchTouchEvent(event)
    }

    private fun down(new: Touch) {
        touch = new
        look(new.x.toInt(), new.y.toInt()) { hit ->
            new.hit = hit
            settle(new)
        }
    }

    /** A finger that moves scrolls, it doesn't press. */
    private fun moved(event: MotionEvent): Boolean {
        val start = touch ?: return false
        return abs(event.rawX - start.x) > slop || abs(event.rawY - start.y) > slop
    }

    private fun settle(touch: Touch) {
        if (touch.lifted && touch.hit == false) miss(touch.x.toInt(), touch.y.toInt())
    }

    companion object {
        /** Puts a new spy into a window and takes away the one of the screen before. */
        fun watch(
            window: Window,
            slop: Int,
            look: (x: Int, y: Int, answer: (Boolean) -> Unit) -> Unit,
            miss: (x: Int, y: Int) -> Unit,
        ) {
            val callback = window.callback ?: return
            val real = (callback as? TouchSpy)?.real ?: callback
            window.callback = TouchSpy(real, slop, look, miss)
        }
    }
}
