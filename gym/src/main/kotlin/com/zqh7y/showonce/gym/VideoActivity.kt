package com.zqh7y.showonce.gym

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsCompat.Type
import androidx.core.view.WindowInsetsControllerCompat
import com.zqh7y.showonce.gym.stage.GymLog
import kotlin.math.abs

/**
 * A film with a comment below it, and a button that makes it as big as the screen. Unlike the screens of [GymActivity] it turns
 * together with the phone. It isn't one of them, because it has nothing to learn: it is there for what lies on top of it.
 *
 * `adb shell am start -n com.zqh7y.showonce.gym/.VideoActivity`
 */
class VideoActivity : Activity() {
    private lateinit var film: FilmView
    private lateinit var below: View
    private lateinit var page: LinearLayout
    private var isBig = false
    private var isPulled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        film = FilmView(this).apply {
            id = R.id.video_film
            contentDescription = FILM
            setOnClickListener {
                GymLog.tell("press", "id" to "video.film")
                plays = !plays
            }
            likes()
        }
        val whole = Button(this).apply {
            id = R.id.video_whole
            text = WHOLE
            setOnClickListener {
                GymLog.tell("press", "id" to "video.whole")
                big(true)
            }
        }
        val comment = EditText(this).apply {
            id = R.id.video_comment
            hint = COMMENT
            // Otherwise a phone on its side shows nothing but the field.
            imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
            setSingleLine()
        }
        below = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(whole, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(comment, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Takes the first focus, so that no keyboard comes by itself.
            isFocusableInTouchMode = true
            addView(film, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(below, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        ViewCompat.setOnApplyWindowInsetsListener(page) { v, insets ->
            val bars = insets.getInsets(Type.systemBars() or Type.displayCutout())
            val bottom = maxOf(bars.bottom, insets.getInsets(Type.ime()).bottom)
            if (isBig) v.setPadding(0, 0, 0, 0) else v.setPadding(bars.left, bars.top, bars.right, bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(page)
        GymLog.tell("open", "screen" to "video", "page" to "small")
    }

    override fun onResume() {
        super.onResume()
        film.runs = true
    }

    override fun onPause() {
        film.runs = false
        super.onPause()
    }

    @SuppressLint("GestureBackNavigation")
    @Deprecated("Its successor needs Android 13")
    override fun onBackPressed() {
        @Suppress("DEPRECATION")
        if (isBig) big(false) else super.onBackPressed()
    }

    /** Two quick presses give a heart, as everywhere with short films. Each of them is a press as well. A finger that pulls winds the film. */
    @SuppressLint("ClickableViewAccessibility")
    private fun View.likes() {
        val listener = object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                GymLog.tell("press", "id" to "video.heart")
                return true
            }

            override fun onDown(e: MotionEvent): Boolean {
                isPulled = false
                return false
            }

            /** A finger that moves sideways over the film winds it, once per finger. */
            override fun onScroll(from: MotionEvent?, e: MotionEvent, dx: Float, dy: Float): Boolean {
                val way = e.x - (from ?: return false).x
                if (isPulled || abs(way) < width / WIND) return false
                isPulled = true
                GymLog.tell("press", "id" to if (way > 0) "video.on" else "video.back")
                return true
            }
        }
        val fingers = GestureDetector(context, listener)
        setOnTouchListener { _, e ->
            fingers.onTouchEvent(e)
            // A pull is no press when the finger leaves the film.
            isPulled && e.actionMasked == MotionEvent.ACTION_UP
        }
    }

    private fun big(on: Boolean) {
        isBig = on
        below.visibility = if (on) View.GONE else View.VISIBLE
        WindowCompat.getInsetsController(window, page).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (on) hide(Type.systemBars()) else show(Type.systemBars())
        }
        ViewCompat.requestApplyInsets(page)
        GymLog.tell("open", "screen" to "video", "page" to if (on) "whole" else "small")
    }

    private companion object {
        const val FILM = "Film"
        const val WHOLE = "Full screen"
        const val COMMENT = "Write a comment"

        /** This part of the film the finger has to go. */
        const val WIND = 5
    }
}

/** A made-up film: a bright stripe runs over a dark ground. Once a second it says how many pictures it has drawn. */
@SuppressLint("ViewConstructor")
private class FilmView(context: Context) : View(context) {
    private val pen = Paint().apply { color = Color.LTGRAY }
    private var pictures = 0
    var plays = true

    var runs = false
        set(value) {
            field = value
            removeCallbacks(next)
            if (value) postDelayed(next, PICTURE)
        }

    private val next = object : Runnable {
        override fun run() {
            if (plays && ++pictures % A_SECOND == 0) GymLog.tell("plays", "pictures" to pictures)
            invalidate()
            postDelayed(this, PICTURE)
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.DKGRAY)
        val wide = width / 8f
        val x = pictures % A_SECOND * (width + wide) / A_SECOND - wide
        canvas.drawRect(x, 0f, x + wide, height.toFloat(), pen)
    }

    private companion object {
        const val PICTURE = 40L
        const val A_SECOND = 25
    }
}
