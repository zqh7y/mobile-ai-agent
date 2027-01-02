package com.zqh7y.showonce.service.read

import android.accessibilityservice.AccessibilityService
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.zqh7y.showonce.brain.Roles
import com.zqh7y.showonce.brain.watch.Spoken
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import kotlin.math.abs

/** The screen at one moment, and Android's own things behind it. Only the newest one is kept, because those get old. */
class Snapshot(
    val screen: Screen,
    private val live: List<AccessibilityNodeInfo>,
    /** When reading began, and when it was over. */
    val at: Long,
    val until: Long,
    /** Pages like this don't tell about presses. */
    val hides: Boolean,
    /** The app was too slow to tell everything in time. */
    val late: Boolean,
    val split: Boolean,
    /** Everything the page has is in [screen], also what nobody sees. */
    private val whole: Boolean = !screen.cut,
) {
    fun live(node: Int): AccessibilityNodeInfo? = live.getOrNull(node)

    /** The index of something an event talks about. Null when that isn't clear. */
    fun find(source: AccessibilityNodeInfo): Int? {
        val same = live.indexOf(source)
        if (same >= 0) return same
        val r = Rect().also(source::getBoundsInScreen)
        val box = Box(r.left, r.top, r.right, r.bottom)
        val id = idOf(source)
        val nodes = screen.nodes
        nodes.indices.firstOrNull { nodes[it].box == box && nodes[it].viewId == id }?.let { return it }
        // There may be one more of the same kind in what wasn't read.
        if (!whole) return null
        val text = source.text?.toString()
        // Rows of a list are all alike. The nearest one could be somebody else.
        return nodes.indices.filter { nodes[it].viewId == id && nodes[it].text == text && (id != null || text != null) }.singleOrNull()
    }

    /**
     * What was pressed. The event still says what stood on it: the words inside in their order, and its description. That
     * helps when the button is gone already. And it is needed when the page changed since it was read ([changed]): then the
     * same row can show somebody else by now.
     */
    fun pressed(e: AccessibilityEvent, source: AccessibilityNodeInfo?, changed: Boolean): Int? {
        val said = e.text.mapNotNull { it?.toString() }.filter { it.isNotBlank() }
        val description = e.contentDescription?.toString()
        val nodes = screen.nodes
        source?.let(::find)?.takeIf { !changed || nodes[it].description == description && says(it, said) }?.let { return it }
        if (!whole) return null
        val role = Roles.of(e.className?.toString(), role = null, checkable = false, editable = false, rows = null, columns = null)
        val same = nodes.indices.filter { i ->
            val n = nodes[i]
            n.clickable && n.visible && !n.password && n.description == description && says(i, said) &&
                screen.windows.getOrNull(n.window)?.packageName == e.packageName
        }
        return same.singleOrNull() ?: same.filter { nodes[it].role == role }.singleOrNull()
    }

    /** The very same thing as in this look, whatever stands on it now. */
    fun same(source: AccessibilityNodeInfo): Int? = live.indexOf(source).takeIf { it >= 0 }

    private fun says(node: Int, said: List<String>): Boolean = Spoken.says(screen, node, said)
}

/**
 * Copies what is on the screen into a [Screen]. This is the only place that reads other apps, and it is only called
 * while the app watches or works. What stands in a password field is never read.
 */
class ScreenReader(
    private val service: AccessibilityService,
    private val clock: () -> Long,
    /** Makes Android throw away its own copy of the page. */
    private val forget: () -> Unit,
) {
    /** How many screens were read since the service started. A test proves that it stands still while the app sleeps. */
    @Volatile
    var count = 0L
        private set

    fun read(): Snapshot {
        count++
        // Android keeps a copy of every page and renews only what the app reports. Web pages forget to report, and then the copy
        // still shows a page that is long gone.
        forget()
        val at = clock()
        val all = try {
            service.windows.orEmpty()
        } catch (_: RuntimeException) {
            emptyList()
        }
        val metrics = service.resources.displayMetrics
        val out = Reading(at, metrics.widthPixels, metrics.heightPixels)
        val active = all.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isActive }
            ?: all.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }
            ?: all.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        var split = false
        // The highest window first, so that the limit never cuts off a dialog.
        for (w in all.sortedByDescending { it.layer }) {
            when (w.type) {
                AccessibilityWindowInfo.TYPE_APPLICATION -> out.app(w, isActive = w.id == active?.id, below = active)
                AccessibilityWindowInfo.TYPE_INPUT_METHOD -> out.window(w, WindowKind.KEYBOARD, null)
                AccessibilityWindowInfo.TYPE_SYSTEM -> out.system(w, metrics.heightPixels)
                AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY -> out.window(w, WindowKind.OURS, null)
                AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> split = true
                else -> Unit
            }
        }
        val seen = wholeScreen(all)
        // Between two apps only the thin bars are there. Measured by them alone, a bar would look like a question that fills the screen.
        // Android 13 also tells no size at all for an app that is just opening.
        // Of an old menu Android only tells about the menu itself, and that is no screen either. By its area, so that a phone lying
        // on its side isn't taken for a part of itself.
        val isOnlyPart = seen != null && seen.area * 10 < metrics.widthPixels.toLong() * metrics.heightPixels * 7
        val whole = if (seen != null && active != null && hasSize(active) && !isOnlyPart) {
            settled(seen)
        } else {
            Box(0, 0, maxOf(metrics.widthPixels, seen?.right ?: 0), maxOf(metrics.heightPixels, seen?.bottom ?: 0))
        }
        return out.done(whole, split, service.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL)
    }

    /**
     * A page that slides in or shrinks away still moves its window, and for a moment it sticks out of the screen or doesn't reach its edge.
     * A place on the page would be counted from that, and the finger lands beside it.
     */
    private fun settled(seen: Box): Box {
        val real = display()
        val isNear = abs(seen.right - real.right) * 5 < real.right && abs(seen.bottom - real.bottom) * 5 < real.bottom
        return if (isNear) real else seen
    }

    private fun display(): Box {
        val windows = service.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return windows.maximumWindowMetrics.bounds.let { Box(0, 0, it.width(), it.height()) }
        val size = Point()
        @Suppress("DEPRECATION")
        windows.defaultDisplay.getRealSize(size)
        return Box(0, 0, size.x, size.y)
    }

    private fun hasSize(w: AccessibilityWindowInfo): Boolean = Rect().also(w::getBoundsInScreen).let { it.width() > 0 && it.height() > 0 }

    private fun wholeScreen(all: List<AccessibilityWindowInfo>): Box? {
        val r = Rect()
        var right = 0
        var bottom = 0
        for (w in all) {
            w.getBoundsInScreen(r)
            right = maxOf(right, r.right)
            bottom = maxOf(bottom, r.bottom)
        }
        return if (right > 0 && bottom > 0) Box(0, 0, right, bottom) else null
    }

    private inner class Reading(private val at: Long, private val width: Int, private val height: Int) {
        private val screen = width.toLong() * height
        private val nodes = ArrayList<Node>()
        private val live = ArrayList<AccessibilityNodeInfo>()
        private val windows = ArrayList<WindowInfo>()
        private val panes = ArrayList<String>()
        private var front: String? = null
        private var title: String? = null
        private var hidden = false
        private var cut = false

        /** What nobody sees was thrown out again, so that everything in sight finds room. */
        private var thinned = false
        private var seen = 0
        private var hides = false
        private var late = false

        /** Some parts out of sight were left closed, because the page already took too long. */
        private var isShort = false

        /** Some button has an id from the app's own resources, whether or not it still says anything. */
        private var isNamed = false

        /** How every one of [nodes] came to be on the page: one of [REAL], [DRAWN], [WEB]. */
        private val made = ArrayList<Int>()
        private val rect = Rect()

        fun window(w: AccessibilityWindowInfo, kind: WindowKind, packageName: String?, active: Boolean = false): Int {
            w.getBoundsInScreen(rect)
            windows += WindowInfo(kind, packageName, w.title?.toString(), Box(rect.left, rect.top, rect.right, rect.bottom), w.layer, active)
            return windows.lastIndex
        }

        fun app(w: AccessibilityWindowInfo, isActive: Boolean, below: AccessibilityWindowInfo?) {
            val root = rootOf(w)
            val pkg = root?.packageName?.toString()
            // Suggestions under a text field float over the page without taking it over.
            val floats = !isActive && !w.isFocused && below != null && w.layer > below.layer
            val index = window(w, if (floats) WindowKind.OTHER else WindowKind.APP, pkg, isActive)
            if (isActive) {
                front = pkg
                title = w.title?.toString()
                if (root == null) hidden = true
            }
            if (root != null) copy(root, index)
        }

        /** Notification shade, volume panel, a question of the system. The bars at the edges are only noted. */
        fun system(w: AccessibilityWindowInfo, height: Int) {
            w.getBoundsInScreen(rect)
            val big = rect.height() * 4 > height
            val root = if (big) rootOf(w) else null
            window(w, WindowKind.SYSTEM, root?.packageName?.toString() ?: SYSTEM_UI)
        }

        private fun rootOf(w: AccessibilityWindowInfo): AccessibilityNodeInfo? = try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> w.getRoot(AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_HYBRID)

                // Older versions keep what comes along with it only when it is asked for in this way. Otherwise everything is
                // fetched twice.
                w.isActive -> service.rootInActiveWindow?.takeIf { it.windowId == w.id } ?: w.root

                else -> w.root
            }
        } catch (_: RuntimeException) {
            null
        }

        /** Parents before children, children in the order they are drawn. */
        private fun copy(root: AccessibilityNodeInfo, window: Int) {
            class Todo(val info: AccessibilityNodeInfo, var parent: Int, val child: Int)

            val todo = ArrayDeque<Todo>()
            todo.addLast(Todo(root, -1, 0))
            while (todo.isNotEmpty()) {
                val spent = clock() - at
                late = late || spent > MOST_MILLIS
                // The app isn't slow, its page is long. So this never takes as long as waiting for an app that hardly answers.
                val isEnough = thinned && !late && (seen >= Screen.MAX_NODES * MOST_ROUNDS || spent > MOST_MILLIS / 2)
                if (late || isEnough) {
                    cut = true
                    return
                }
                if (nodes.size >= Screen.MAX_NODES) {
                    val moved = thinOut(todo.map { it.parent })
                    if (moved == null) {
                        cut = true
                        return
                    }
                    for (t in todo) if (t.parent >= 0) t.parent = moved[t.parent]
                }
                seen++
                val t = todo.removeLast()
                nodes += node(t.info, t.parent, t.child, window)
                live += t.info
                val me = nodes.lastIndex
                if (spent > HURRY_MILLIS && isOutside(nodes[me])) {
                    isShort = isShort || t.info.childCount > 0
                    continue
                }
                for (i in t.info.childCount - 1 downTo 0) {
                    val c = try {
                        t.info.getChild(i)
                    } catch (_: RuntimeException) {
                        null
                    }
                    if (c != null) todo.addLast(Todo(c, me, i))
                }
            }
        }

        /** Nobody sees it, and nothing in it reaches the screen. An empty box says nothing about what is inside. */
        private fun isOutside(n: Node): Boolean {
            val b = n.box
            if (n.visible || b.width <= 0 || b.height <= 0) return false
            return b.bottom <= 0 || b.right <= 0 || b.top >= height || b.left >= width
        }

        /**
         * Web pages tell everything they have, also what is far below the edge of the screen. That is thrown out, but nothing that
         * has something visible in it. [open] are the things whose children are still to come.
         * @return where everything stands now, or null when that wouldn't give enough room.
         */
        private fun thinOut(open: List<Int>): IntArray? {
            val stays = BooleanArray(nodes.size) { nodes[it].visible }
            for (i in open) if (i >= 0) stays[i] = true
            for (i in nodes.indices.reversed()) if (stays[i] && nodes[i].parent >= 0) stays[nodes[i].parent] = true
            if (stays.count { !it } < ROOM) return null
            val moved = IntArray(nodes.size) { -1 }
            var next = 0
            for (i in nodes.indices) {
                if (!stays[i]) continue
                val n = nodes[i]
                nodes[next] = if (n.parent < 0) n else n.copy(parent = moved[n.parent])
                live[next] = live[i]
                made[next] = made[i]
                moved[i] = next++
            }
            nodes.subList(next, nodes.size).clear()
            live.subList(next, live.size).clear()
            made.subList(next, made.size).clear()
            thinned = true
            return moved
        }

        private fun node(n: AccessibilityNodeInfo, parent: Int, child: Int, window: Int): Node {
            n.getBoundsInScreen(rect)
            val className = n.className?.toString()
            if (className != null && hidingViews.any { it in className }) hides = true
            // Web pages often replace what was pressed, and then nobody tells. A small one is only an ad.
            if (className != null && "WebView" in className && rect.width() * rect.height() * 5L > screen * 2) hides = true
            // A big thing that says nothing about itself is a drawing: a game, a map, a chart. Nobody tells where it is pressed.
            val silent = className == PLAIN && n.childCount == 0 && !n.isClickable && n.text == null && n.contentDescription == null
            if (silent && n.isVisibleToUser && rect.width() * rect.height() * 5L > screen) hides = true
            val isButton = n.isClickable && n.isVisibleToUser && windows.getOrNull(window)?.kind == WindowKind.APP
            if (isButton && n.viewIdResourceName?.contains(RESOURCE) == true) isNamed = true
            val how = made(n, className, if (parent < 0) REAL else made[parent])
            made += how
            if (isButton && how == DRAWN) hides = true
            val rows = n.collectionInfo
            val row = n.collectionItemInfo
            val password = n.isPassword
            val hint = n.hintText?.toString()
            val shown = if (password) null else n.text?.toString()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) n.paneTitle?.let { panes += it.toString() }
            val role = Roles.of(
                className,
                n.extras?.getCharSequence(ROLE)?.toString(),
                n.isCheckable,
                n.isEditable,
                rows?.rowCount,
                rows?.columnCount,
                hasRange = n.rangeInfo != null,
            )
            return Node(
                parent = parent,
                child = child,
                window = window,
                role = role,
                viewId = idOf(n),
                text = shown.takeUnless { n.isShowingHintText },
                description = n.contentDescription?.toString(),
                hint = hint ?: shown.takeIf { n.isShowingHintText },
                state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) n.stateDescription?.toString() else null,
                box = Box(rect.left, rect.top, rect.right, rect.bottom),
                visible = n.isVisibleToUser,
                enabled = n.isEnabled,
                clickable = n.isClickable,
                longClickable = n.isLongClickable,
                checkable = n.isCheckable,
                checked = isChecked(n),
                selected = n.isSelected,
                editable = n.isEditable,
                password = password,
                focused = n.isFocused,
                scrollable = n.isScrollable,
                row = row?.rowIndex?.takeIf { it >= 0 },
                rows = rows?.rowCount?.takeIf { it > 0 && (role == Role.LIST || role == Role.GRID) },
            )
        }

        /**
         * Compose draws its buttons itself and doesn't say when a finger presses one. In a finished app its own name is mostly gone.
         * But only a thing that is drawn calls itself a plain view and still has something inside, and only Compose numbers its parts.
         */
        private fun made(n: AccessibilityNodeInfo, className: String?, around: Int): Int = when {
            className != null && "WebView" in className -> WEB
            around != REAL -> around
            className == PLAIN && n.childCount > 0 -> DRAWN
            n.availableExtraData.orEmpty().any { it.startsWith(DRAWN_DATA) } -> DRAWN
            else -> REAL
        }

        fun done(whole: Box, split: Boolean, rtl: Boolean): Snapshot {
            val screen = Screen(
                packageName = front ?: windows.filter { it.kind == WindowKind.SYSTEM }.maxByOrNull { it.box.area }?.packageName.orEmpty(),
                title = title,
                paneTitles = panes.distinct(),
                windows = windows,
                width = whole.right,
                height = whole.bottom,
                rtl = rtl,
                nodes = Roles.joined(nodes),
                hidden = hidden,
                cut = cut,
            )
            return Snapshot(screen, live, at, clock(), hides || isUnnamed(), late, split, whole = !cut && !thinned && !isShort)
        }

        /**
         * Many new apps build their pages without the parts of Android. Such a page gives none of its buttons an id, and it doesn't tell
         * when one of them is pressed. Whoever only finds that out after the first press has lost it.
         */
        private fun isUnnamed(): Boolean {
            val buttons = nodes.filter { it.clickable && it.visible && windows.getOrNull(it.window)?.kind == WindowKind.APP }
            return buttons.size >= FEW_BUTTONS && !isNamed && buttons.none { it.viewId != null }
        }
    }

    @Suppress("DEPRECATION")
    private fun isChecked(n: AccessibilityNodeInfo): Boolean = n.isChecked

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        const val FEW_BUTTONS = 2
        const val ROLE = "AccessibilityNodeInfo.roleDescription"
        const val PLAIN = "android.view.View"

        /** An app that is stuck must not take us with it. */
        const val MOST_MILLIS = 1_500L

        /** From here on, what is out of sight isn't opened any more. So a long page still gives all that can be seen. */
        const val HURRY_MILLIS = 600L

        /** A page that is many times too long isn't read any further, even when nearly nothing of it is in sight. */
        const val MOST_ROUNDS = 5

        /** Throwing out less than this isn't worth it. */
        const val ROOM = 100

        const val REAL = 0
        const val DRAWN = 1
        const val WEB = 2
        const val DRAWN_DATA = "androidx.compose.ui.semantics"

        /** Toolkits that draw their buttons themselves and don't say when a finger presses one. */
        val hidingViews = listOf("ComposeView", "FlutterView", "ReactRootView", "UnityPlayer", "GLSurfaceView", "SurfaceView")
    }
}

/**
 * Some toolkits, like Flutter, give everything an empty id. And many big apps are packed so that all their ids have one and the same
 * name, which no real name could be ("0_resource_name_obfuscated", "(name removed)"). That is none at all, or all their buttons
 * would look alike.
 */
internal fun idOf(n: AccessibilityNodeInfo): String? {
    val id = n.viewIdResourceName?.ifEmpty { null } ?: return null
    // What a web page or Compose calls its parts is no name of a resource and can be anything.
    val name = id.substringAfter(RESOURCE, missingDelimiterValue = "").ifEmpty { return id }
    return id.takeIf { RESOURCE_NAME.matches(name) }
}

private const val RESOURCE = ":id/"
private val RESOURCE_NAME = Regex("[A-Za-z_][A-Za-z0-9_.$-]*")
