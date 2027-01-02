package com.zqh7y.showonce.gym

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsCompat.Type
import com.zqh7y.showonce.gym.stage.GymLog

/**
 * A shopping list whose entries are held and carried to another place, and below it an empty sheet to draw on.
 *
 * `adb shell am start -n com.zqh7y.showonce.gym/.BoardActivity`. With `--es entries "Milk,Eggs"` other entries stand in the list.
 */
class BoardActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val entries = intent.getStringExtra("entries")?.split(",") ?: ENTRIES
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(row(TITLE).apply { textSize = BIG })
            addView(EntriesView(context).apply { entries.forEach { addView(row(it)) } }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(SheetView(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
        ViewCompat.setOnApplyWindowInsetsListener(page) { v, insets ->
            val bars = insets.getInsets(Type.systemBars() or Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(page)
        page.viewTreeObserver.addOnGlobalLayoutListener { tellPlaces(page) }
        GymLog.tell("open", "screen" to "board")
    }

    /** Where a finger finds the entries and the sheet: the middle of each entry, and the box of the sheet. */
    private fun tellPlaces(page: LinearLayout) {
        fun box(v: View) = Rect().also { r -> IntArray(2).also(v::getLocationOnScreen).let { (x, y) -> r.set(x, y, x + v.width, y + v.height) } }
        val list = page.getChildAt(1) as LinearLayout
        val all = (0 until list.childCount).map(list::getChildAt)
        GymLog.tell(
            "places",
            "entries" to all.joinToString(",") { "${(it as TextView).text}=${box(it).centerY()}" },
            "sheet" to box(page.getChildAt(2)).run { "$left,$top,$right,$bottom" },
        )
    }

    private fun row(name: String) = TextView(this).apply {
        text = name
        textSize = NORMAL
        val side = (SIDE * resources.displayMetrics.density).toInt()
        setPadding(side, side, side, side)
    }

    private companion object {
        const val TITLE = "Shopping"
        val ENTRIES = listOf("Milk", "Bread", "Apples", "Cheese", "Coffee")
        const val BIG = 24f
        const val NORMAL = 18f
        const val SIDE = 12
    }
}

/** The list. An entry that is held comes along with the finger, and the others make room when it is let go. */
@SuppressLint("ViewConstructor")
private class EntriesView(context: Context) : LinearLayout(context) {
    private var carried: View? = null
    private var from = 0f

    private val listener = object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            GymLog.tell("press", "id" to "board.entry", "name" to nameAt(e.y))
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            carried = entryAt(e.y)?.also { it.elevation = UP }
            from = e.y
            GymLog.tell("press", "id" to "board.held", "name" to nameAt(e.y))
        }
    }
    private val fingers = GestureDetector(context, listener)

    init {
        orientation = VERTICAL
    }

    override fun getAccessibilityClassName(): CharSequence = "androidx.recyclerview.widget.RecyclerView"

    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        child.isLongClickable = true
    }

    override fun onInterceptTouchEvent(e: MotionEvent) = true

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        fingers.onTouchEvent(e)
        val me = carried ?: return true
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> me.translationY = e.y - from

            MotionEvent.ACTION_UP -> {
                carried = null
                me.elevation = 0f
                me.translationY = 0f
                // Behind everything whose middle the finger has passed.
                val to = (0 until childCount).map(::getChildAt).count { it !== me && (it.top + it.bottom) / 2 < e.y }
                removeView(me)
                addView(me, to)
                GymLog.tell("press", "id" to "board.order", "names" to (0 until childCount).joinToString(",") { name(getChildAt(it)) })
            }

            MotionEvent.ACTION_CANCEL -> {
                carried = null
                me.translationY = 0f
            }
        }
        return true
    }

    private fun entryAt(y: Float): View? = (0 until childCount).map(::getChildAt).firstOrNull { y >= it.top && y < it.bottom }

    private fun nameAt(y: Float): String = entryAt(y)?.let(::name).orEmpty()

    private fun name(v: View): String = (v as TextView).text.toString()

    private companion object {
        const val UP = 12f
    }
}

/** A sheet of paper. When the finger goes up, it says through which of its nine parts the line went. */
@SuppressLint("ViewConstructor")
private class SheetView(context: Context) : View(context) {
    private val line = Path()
    private val parts = ArrayList<Int>()
    private val pen = Paint().apply {
        color = Color.BLUE
        style = Paint.Style.STROKE
        strokeWidth = WIDE
        isAntiAlias = true
    }

    init {
        contentDescription = "Sheet"
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parts.clear()
                line.moveTo(e.x, e.y)
                note(e.x, e.y)
            }

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.historySize) go(e.getHistoricalX(i), e.getHistoricalY(i))
                go(e.x, e.y)
            }

            MotionEvent.ACTION_UP -> GymLog.tell("press", "id" to "board.drawn", "parts" to parts.joinToString(""))
        }
        invalidate()
        return true
    }

    private fun go(x: Float, y: Float) {
        line.lineTo(x, y)
        note(x, y)
    }

    private fun note(x: Float, y: Float) {
        val part = (y * 3 / height).toInt().coerceIn(0, 2) * 3 + (x * 3 / width).toInt().coerceIn(0, 2) + 1
        if (parts.lastOrNull() != part) parts += part
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.WHITE)
        canvas.drawPath(line, pen)
    }

    private companion object {
        const val WIDE = 8f
    }
}
