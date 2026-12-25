package com.zqh7y.showonce.gym.kit.views

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.graphics.drawable.toDrawable
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.kit.GymKit
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.OverStyle
import com.zqh7y.showonce.gym.page.Page

/** Classic Android views, only from the platform. */
internal class ViewsKit(context: Context, look: Look, private val desk: Desk) : GymKit {
    private val slots = Slots(Style(context, look), desk)
    private val style = slots.style
    private val root = FrameLayout(context)
    private var place: String? = null
    private var tree: PageTree? = null
    private val overs = mutableMapOf<String, OverSlot>()

    override val view: View get() = root

    init {
        root.layoutDirection = if (look.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        root.setBackgroundColor(look.page)
    }

    override fun show(page: Page) {
        val same = tree?.takeIf { page.place == place }
        val new = same ?: PageTree(slots)
        new.show(page)
        if (same == null) {
            tree?.let { root.removeView(it.view) }
            root.addView(new.view, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            tree = new
            place = page.place
        }
        showOvers(page.overs)
    }

    private fun showOvers(wanted: List<Over>) {
        val gone = overs.keys - wanted.map { it.key + it.style }.toSet()
        gone.forEach { overs.remove(it)?.close() }
        for (over in wanted) {
            val slot = overs.getOrPut(over.key + over.style) {
                if (over.style == OverStyle.DIALOG) DialogSlot(slots, desk) else CoverSlot(slots, root, over.style)
            }
            slot.show(over)
        }
    }

    override fun boxes(done: (Map<String, Rect>) -> Unit) {
        val boxes = mutableMapOf<String, Rect>()
        val roots = listOf(root.rootView) + overs.values.mapNotNull { it.window?.decorView }
        roots.forEach { collect(it, boxes) }
        overs.values.forEach { over -> over.content.seen()?.let { boxes[GymKit.over(over.key)] = it } }
        done(boxes)
    }

    private fun collect(view: View, boxes: MutableMap<String, Rect>) {
        if (view.visibility != View.VISIBLE) return
        (view.getTag(R.id.gym_thing) as? String)?.let { id -> view.seen()?.let { boxes[id] = it } }
        if (view is ViewGroup) for (i in 0 until view.childCount) collect(view.getChildAt(i), boxes)
    }

    /** The part of a view that is on the screen, in screen pixels. */
    private fun View.seen(): Rect? {
        val box = Rect()
        if (!isAttachedToWindow || !getGlobalVisibleRect(box)) return null
        val corner = IntArray(2).also { rootView.getLocationOnScreen(it) }
        return box.apply { offset(corner[0], corner[1]) }
    }

    override fun focusField() {
        firstField(root)?.requestFocus()
    }

    private fun firstField(view: View): View? = when (view) {
        is PressableEditText -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { firstField(view.getChildAt(it)) }
        else -> null
    }

    override fun close() = overs.values.forEach { it.close() }
}

/** Something on top of the page. */
internal abstract class OverSlot(slots: Slots) {
    var key = ""
        private set
    open val window: Window? = null
    private val group = LinearLayout(slots.style.context)
    private val column = Column(slots, group)
    val content = MaxHeightScroll(slots.style.context, group)

    init {
        val edge = slots.style.px(20)
        group.setPadding(0, edge, 0, edge)
    }

    fun show(over: Over) {
        key = over.key
        column.show(over.parts)
    }

    abstract fun close()
}

/** A window of its own. */
internal class DialogSlot(slots: Slots, desk: Desk) : OverSlot(slots) {
    private val dialog = Dialog(slots.style.context)
    override val window: Window? get() = dialog.window

    init {
        val style = slots.style
        content.background = style.shape(style.look.page, corner = 20)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(content)
        dialog.setCanceledOnTouchOutside(false)
        // The page decides what "back" means. The dialog doesn't close itself.
        dialog.setOnKeyListener { _, code, event ->
            if (code == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) desk.back()
            code == KeyEvent.KEYCODE_BACK
        }
        dialog.window?.let {
            it.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            it.decorView.layoutDirection =
                if (style.look.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            it.setLayout(minOf(style.px(340), style.context.resources.displayMetrics.widthPixels), WRAP_CONTENT)
        }
        dialog.show()
        dialog.window?.let { desk.opened(it) }
    }

    override fun close() = dialog.dismiss()
}

/** Lies in the same window as the page. The page below is still there, and accessibility services still find it. */
internal class CoverSlot(slots: Slots, private val root: FrameLayout, overStyle: OverStyle) : OverSlot(slots) {
    private val cover = FrameLayout(slots.style.context)
    private val top: View = if (overStyle == OverStyle.MESSAGE) content else cover

    init {
        val style = slots.style
        val look = style.look
        val margin = style.px(if (overStyle == OverStyle.SHEET) 0 else 16)
        val place = FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        place.gravity = if (overStyle == OverStyle.CARD) Gravity.CENTER else Gravity.BOTTOM
        place.setMargins(margin, margin, margin, margin)
        if (overStyle == OverStyle.MESSAGE) {
            content.background = style.shape(look.card, corner = 8, line = look.soft)
            root.addView(content, place)
        } else {
            content.background = style.shape(look.page, corner = 20)
            cover.setBackgroundColor(look.scrim)
            cover.addView(content, place)
            // Takes every touch that would reach the page.
            cover.isClickable = true
            cover.isFocusable = true
            cover.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            root.addView(cover, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
    }

    override fun close() = root.removeView(top)
}
