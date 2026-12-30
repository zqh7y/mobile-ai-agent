package com.zqh7y.showonce

import android.app.Activity
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.graphics.createBitmap
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration
import kotlin.coroutines.ContinuationInterceptor

/** What would have ended the app. */
@Volatile
private var crash: Throwable? = null

/** Somebody who reads a page, scrolls it, presses words on it and writes. The finger comes the same way as on the phone. */
class Finger(private val activity: Activity) {
    init {
        // Some things on the pages never stop moving. Without this all of their pictures would come at once, for ever.
        ShadowChoreographer.setPaused(true)
        // On the phone this would end the app. Here it would only be written down, and the test would stay green.
        Thread.setDefaultUncaughtExceptionHandler { _, e -> crash = e }
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(PICTURE_MILLIS))
        goesOn()
    }

    /**
     * Whatever changes a page goes through one place that lives as long as the process. It calls for its turn once and then waits for it.
     * Between two tests all that waits is thrown away, and then no page of a later test would ever change. A phone never throws it away.
     */
    private fun goesOn() {
        val all = AndroidUiDispatcher.Main[ContinuationInterceptor]
        val turn = AndroidUiDispatcher::class.java.getDeclaredField("dispatchCallback").apply { isAccessible = true }.get(all)
        (turn as Choreographer.FrameCallback).doFrame(SystemClock.uptimeMillis() * 1_000_000)
    }

    /** Time goes by, and the page is drawn. Before that nothing new has a place on it, and no finger could hit it. */
    fun pass(millis: Long = READ_MILLIS) {
        var left = millis
        while (left > 0) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(minOf(left, PICTURE_MILLIS)))
            left -= PICTURE_MILLIS
        }
        val v = activity.window.decorView
        if (v.width > 0) v.draw(Canvas(createBitmap(v.width, v.height)))
        crash?.let {
            crash = null
            throw AssertionError("the app would have crashed", it)
        }
    }

    /** The file of the app is read and written on another thread, so this takes real time, too. */
    fun until(what: String, yes: () -> Boolean) {
        repeat(MOST_LOOKS) {
            pass(LOOK_MILLIS)
            if (yes()) return
            Thread.sleep(5)
        }
        error("never came: $what. On the page: $texts")
    }

    /** Everything on the page, from the top. Of a long list only what was drawn. */
    private val nodes: List<SemanticsNode> get() = roots(activity.window.decorView).flatMap { below(it.semanticsOwner.rootSemanticsNode) }

    private fun roots(v: View): List<RootForTest> = listOfNotNull(v as? RootForTest) + (v as? ViewGroup)?.let { g ->
        (0 until g.childCount).flatMap { roots(g.getChildAt(it)) }
    }.orEmpty()

    private fun below(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::below)

    private fun words(n: SemanticsNode): List<String> =
        n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    val texts: List<String> get() = nodes.flatMap(::words)

    fun sees(word: String): Boolean = word in texts

    fun waitsFor(word: String) = until("\"$word\"") { sees(word) }

    /** @param under the word is the first one like it below this headline. */
    private fun find(word: String, under: String?): SemanticsNode? {
        val all = nodes
        val from = if (under == null) 0 else all.indexOfFirst { under in words(it) }.also { if (it < 0) return null } + 1
        return all.drop(from).firstOrNull { word in words(it) && it.config.getOrNull(SemanticsActions.OnClick) != null }
    }

    /** One of several things that can be chosen has the thick line. */
    fun isChosen(word: String, under: String? = null): Boolean = reach(word, under).config.getOrNull(SemanticsProperties.Selected) == true

    /** Where something that can be pressed is on the screen, after it was scrolled there. */
    fun place(word: String): Rect = reach(word, null).boundsInWindow

    fun press(word: String, under: String? = null) {
        // What has just come up doesn't feel fingers yet.
        pass()
        val at = reach(word, under).boundsInWindow.center
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
            activity.window.decorView.dispatchTouchEvent(e)
            e.recycle()
            pass(FINGER_MILLIS)
        }
    }

    /** @param hint what stands on the line while it is empty. With text on it the line has no other name than its text. */
    fun write(hint: String, text: String) {
        val lines = nodes.filter { it.config.getOrNull(SemanticsActions.SetText) != null }
        val line = lines.firstOrNull { hint in words(it) } ?: lines.single()
        line.config[SemanticsActions.SetText].action?.invoke(AnnotatedString(text))
        pass()
    }

    /** Down to the end, a piece at a time. @return every text that came by. */
    fun readAll(): List<String> {
        val read = LinkedHashSet(texts)
        while (scroll(page()?.let { it.size.height * PIECE } ?: return read.toList())) read += texts
        return read.toList()
    }

    /** What is scrolled to get to [n], or the first thing on the page that can be scrolled. */
    private fun page(n: SemanticsNode? = null): SemanticsNode? = generateSequence(n?.parent) { it.parent }.firstOrNull(::scrolls) ?: nodes.firstOrNull(::scrolls)

    private fun scrolls(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null

    /** @return false when nothing moved, because this is the end. */
    private fun scroll(by: Float, page: SemanticsNode? = page()): Boolean {
        fun at() = nodes.firstOrNull { it.id == page?.id }?.config?.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke()
        val before = at()
        page?.config?.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, by)
        repeat(SCROLL_PICTURES) { pass(LOOK_MILLIS) }
        return at() != before
    }

    /** The whole word has to be on the screen before a finger can hit it. */
    private fun reach(word: String, under: String?): SemanticsNode {
        repeat(MOST_PIECES) {
            val n = find(word, under)
            val page = page(n)
            val isOnPage = n != null && generateSequence(n.parent) { it.parent }.any { it.id == page?.id }
            if (n != null && (page == null || !isOnPage)) return n
            checkNotNull(page) { "there is no \"$word\". On the page: $texts" }
            val top = page.positionInWindow.y
            val bottom = top + page.size.height
            val by = when {
                n == null -> page.size.height * PIECE
                n.positionInWindow.y < top -> n.positionInWindow.y - top
                n.positionInWindow.y + n.size.height > bottom -> n.positionInWindow.y + n.size.height - bottom
                else -> return n
            }
            check(scroll(by, page)) { "there is no \"$word\", or nobody can reach it, $by further. On the page: $texts" }
        }
        error("there is no \"$word\". On the page: $texts")
    }

    private companion object {
        /** So long that somebody can have read what is new. */
        const val READ_MILLIS = 600L
        const val PICTURE_MILLIS = 16L
        const val FINGER_MILLIS = 60L
        const val SCROLL_PICTURES = 12
        const val LOOK_MILLIS = 50L
        const val MOST_LOOKS = 400
        const val MOST_PIECES = 60
        const val PIECE = 0.7f
    }
}
