package com.zqh7y.showonce.model

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A rectangle on the screen, in pixels. */
@Serializable
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val centerX: Int get() = left + width / 2
    val centerY: Int get() = top + height / 2
    val area: Long get() = if (isEmpty) 0 else width.toLong() * height
    val isEmpty: Boolean get() = right <= left || bottom <= top

    fun contains(x: Int, y: Int): Boolean = x in left until right && y in top until bottom

    fun contains(other: Box): Boolean =
        left <= other.left && top <= other.top && right >= other.right && bottom >= other.bottom

    fun intersect(other: Box): Box? =
        Box(max(left, other.left), max(top, other.top), min(right, other.right), min(bottom, other.bottom))
            .takeUnless { it.isEmpty }

    fun moved(dx: Int, dy: Int): Box = Box(left + dx, top + dy, right + dx, bottom + dy)

    /**
     * Is it still at this place? Some buttons breathe or tremble without end, so that somebody presses them. They never stand still, but a
     * finger that wants the one box always meets the other.
     */
    fun isAt(other: Box): Boolean {
        if (this == other) return true
        if (isEmpty || other.isEmpty) return false
        val shift = min(min(other.width, other.height) / 8, 12)
        return abs(centerX - other.centerX) <= shift && abs(centerY - other.centerY) <= shift &&
            abs(width - other.width) * 10 <= other.width && abs(height - other.height) * 10 <= other.height
    }
}

/** What a thing on the screen is, no matter how the app was built. */
@Serializable
enum class Role {
    BUTTON,
    SWITCH,
    CHECKBOX,
    RADIO,
    FIELD,
    TAB,
    SLIDER,
    PICKER,

    /** Something is loading, and nobody knows how long. */
    PROGRESS,

    /** Shows how far something is: a download, a song, a lesson. */
    METER,
    IMAGE,
    TEXT,
    LIST,
    GRID,
    PAGER,
    WEB,
    GROUP,
    ;

    val hasState: Boolean get() = this == SWITCH || this == CHECKBOX || this == RADIO
    val holdsRows: Boolean get() = this == LIST || this == GRID
}

/**
 * One thing on the screen. The Android side copies this out of `AccessibilityNodeInfo` once and forgets the original,
 * because those get old in milliseconds.
 */
@Serializable
data class Node(
    val parent: Int = -1,
    val child: Int = 0,
    val window: Int = 0,
    val role: Role = Role.GROUP,
    val viewId: String? = null,
    val text: String? = null,
    val description: String? = null,
    val hint: String? = null,
    val state: String? = null,
    val box: Box,
    val visible: Boolean = true,
    val enabled: Boolean = true,
    val clickable: Boolean = false,
    val longClickable: Boolean = false,
    val checkable: Boolean = false,
    val checked: Boolean = false,
    val selected: Boolean = false,
    val editable: Boolean = false,
    val password: Boolean = false,
    val focused: Boolean = false,
    val scrollable: Boolean = false,
    /** Row number inside the list, if the app tells it. Counts from the start of the list, not of the screen. */
    val row: Int? = null,
    /** How many rows the list has, if the app tells it. Only on the list itself. */
    val rows: Int? = null,
)

@Serializable
enum class WindowKind {
    /** A page or a dialog of an app. A dialog blocks what is below it, also where it doesn't cover it. */
    APP,
    KEYBOARD,
    SYSTEM,
    OURS,

    /** Something that floats on top and blocks only the place it covers: a list of suggestions, a chat head. */
    OTHER,
}

@Serializable
data class WindowInfo(
    val kind: WindowKind,
    val packageName: String? = null,
    val title: String? = null,
    val box: Box,
    /** Higher means closer to the user. */
    val layer: Int = 0,
    val active: Boolean = false,
)

/** Everything the brain knows about one moment on the phone. */
@Serializable
data class Screen(
    val packageName: String,
    val title: String? = null,
    val paneTitles: List<String> = emptyList(),
    val windows: List<WindowInfo> = emptyList(),
    val width: Int,
    val height: Int,
    val rtl: Boolean = false,
    /** Parents always come before their children. */
    val nodes: List<Node> = emptyList(),
    /** True when Android hides this screen from apps like ours, or when it was too big to read completely. */
    val hidden: Boolean = false,
    val cut: Boolean = false,
) {
    private val childrenOf: Array<IntArray> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val counts = IntArray(nodes.size)
        nodes.forEach { if (it.parent >= 0) counts[it.parent]++ }
        val out = Array(nodes.size) { IntArray(counts[it]) }
        val filled = IntArray(nodes.size)
        nodes.forEachIndexed { i, n -> if (n.parent >= 0) out[n.parent][filled[n.parent]++] = i }
        out
    }

    fun children(index: Int): IntArray = childrenOf[index]

    fun parentOf(index: Int): Int = nodes[index].parent

    /** The node itself, then its parent, and so on up to the root. */
    fun upwards(index: Int): Sequence<Int> = generateSequence(index) { nodes[it].parent.takeIf { p -> p >= 0 } }

    /** Everything below a node, in reading order, without the node itself. */
    fun below(index: Int): Sequence<Int> = sequence {
        for (c in children(index)) {
            yield(c)
            yieldAll(below(c))
        }
    }

    fun isAbove(ancestor: Int, index: Int): Boolean = ancestor != index && upwards(index).any { it == ancestor }

    val keyboard: WindowInfo? get() = windows.firstOrNull { it.kind == WindowKind.KEYBOARD }

    companion object {
        const val MAX_NODES = 2_000
    }
}
