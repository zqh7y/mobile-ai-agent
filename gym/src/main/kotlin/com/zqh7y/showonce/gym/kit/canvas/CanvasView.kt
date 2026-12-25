package com.zqh7y.showonce.gym.kit.canvas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.OverScroller
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Thing
import kotlin.math.abs

/**
 * Draws the whole page itself, like a game or a drawing app. For accessibility services this is one empty rectangle:
 * no texts, no buttons, no names. Which touch means what is worked out by hand.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility") // Being useless for others is the point of this view.
internal class CanvasView(context: Context, look: Look, private val desk: Desk) : View(context) {
    private val pen = Pen(context, look)
    private val offsets = Offsets()
    private val typist = Typist(context) { id, text ->
        desk.type(id, text)
        redraw()
    }
    private val cells = Cells(pen, offsets, typist)
    private val scroller = OverScroller(context)

    /** What the finger or the last push moves. */
    private var moving: Pane? = null
    private var page: Page? = null
    private var drawing: Drawing? = null

    /** How many rows a list had when it asked for more. It asks once for every length. */
    private val asked = mutableMapOf<String, Int>()

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        // No ring around the whole page when a key is pressed.
        defaultFocusHighlightEnabled = false
        setBackgroundColor(look.page)
    }

    fun show(next: Page) {
        // Another place is another page: it starts at the top.
        if (next.place != page?.place) {
            scroller.forceFinished(true)
            moving = null
            offsets.clear()
            asked.clear()
        }
        page = next
        typist.follow(next.things().map { it.first }, this)
        redraw()
    }

    fun boxes(): Map<String, Rect> = drawing?.boxes().orEmpty()

    fun focusField() {
        page?.things()?.firstOrNull { (thing, _) -> thing.kind == Kind.FIELD }?.let { typist.open(it.first, this) }
    }

    private fun redraw() {
        val now = page?.takeIf { width > 0 && height > 0 } ?: return
        drawing = Drawing(pen, cells, now, width, height)
        askForMore()
        invalidate()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) = redraw()

    override fun onDraw(canvas: Canvas) {
        drawing?.draw(canvas)
    }

    private fun askForMore() {
        for (pane in drawing?.endingLists(offsets).orEmpty()) {
            val rows = pane.rows ?: continue
            if (asked.put(pane.key, rows.rows.size) != rows.rows.size) rows.onEnd?.let { post(it) }
        }
    }

    // Touch

    private val gestures = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(event: MotionEvent): Boolean {
                scroller.forceFinished(true)
                moving = null
                return true
            }

            override fun onSingleTapUp(event: MotionEvent): Boolean {
                thingAt(event)?.let { press(it) }
                return true
            }

            override fun onLongPress(event: MotionEvent) {
                thingAt(event)?.let { desk.hold(it.id) }
            }

            override fun onScroll(first: MotionEvent?, event: MotionEvent, x: Float, y: Float): Boolean {
                val start = first ?: event
                val pane = moving ?: paneFor(start, abs(y) >= abs(x))?.also { moving = it } ?: return true
                move(pane, (if (pane.vertical) y else x).toInt())
                return true
            }

            override fun onFling(first: MotionEvent?, event: MotionEvent, x: Float, y: Float): Boolean {
                val pane = moving?.takeIf { it.pages == null } ?: return true
                val speed = (if (pane.vertical) -y else -x).toInt() * if (pane.backwards) -1 else 1
                scroller.fling(0, offsets[pane.key], 0, speed, 0, 0, 0, pane.max)
                postInvalidateOnAnimation()
                return true
            }
        },
    ).apply {
        // Two quick presses are two presses here, and not a double tap.
        setOnDoubleTapListener(null)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Without something to hold, a finger that stays a little longer is still a press.
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            gestures.setIsLongpressEnabled(thingAt(event)?.hold != null)
        }
        gestures.onTouchEvent(event)
        val lifted = event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL
        if (lifted) moving?.let { turnPage(it) }
        return true
    }

    private fun thingAt(event: MotionEvent): Thing? =
        drawing?.spotAt(event.x.toInt(), event.y.toInt())?.thing?.takeIf { it.enabled }

    private fun paneFor(event: MotionEvent, vertical: Boolean): Pane? =
        drawing?.paneAt(event.x.toInt(), event.y.toInt(), vertical)

    private fun press(thing: Thing) {
        desk.press(thing.id)
        if (thing.kind == Kind.FIELD) {
            typist.open(thing, this)
            redraw()
        }
    }

    private fun move(pane: Pane, by: Int) {
        val least = if (pane.pages == null) 0 else -pane.max
        val way = if (pane.backwards) -by else by
        offsets[pane.key] = (offsets[pane.key] + way).coerceIn(least, pane.max)
        moved()
    }

    private fun moved() {
        drawing?.place()
        askForMore()
        invalidate()
    }

    /** Pages don't stay half open. A quarter of the way is enough for the next one. */
    private fun turnPage(pane: Pane) {
        val pages = pane.pages ?: return
        val to = when (offsets[pane.key]) {
            in pane.max / 4..pane.max -> pages.open + 1
            in -pane.max..-pane.max / 4 -> pages.open - 1
            else -> pages.open
        }
        offsets[pane.key] = 0
        if (to != pages.open && to in pages.pages.indices) desk.turn(pages, to) else moved()
    }

    override fun computeScroll() {
        val pane = moving ?: return
        if (!scroller.computeScrollOffset()) return
        offsets[pane.key] = scroller.currY
        moved()
        postInvalidateOnAnimation()
    }

    // Text

    override fun onCheckIsTextEditor(): Boolean = typist.isOpen

    override fun onCreateInputConnection(info: EditorInfo): InputConnection? = typist.connect(this, info)

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean = typist.key(event) || super.onKeyDown(code, event)
}
