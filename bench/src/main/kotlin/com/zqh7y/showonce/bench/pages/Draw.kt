package com.zqh7y.showonce.bench.pages

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** A page the way the brain sees it, plus the truth: which nodes belong to which secret id. */
class Drawn(val screen: Screen, private val secrets: Map<String, Set<Int>>, private val cut: Set<String>) {
    /** The nodes where a finger would press this thing. Empty when it can't be seen. */
    fun nodes(secret: String): Set<Int> = secrets[secret].orEmpty()

    /** Only a slice of it can be seen. A person would scroll a bit, or press it. Both are fine, so it is no test. */
    fun isCut(secret: String): Boolean = secret in cut
}

private const val DENSITY = 2.625

/** Lays a page out like a phone does and turns it into a [Screen]. */
class Draw(private val page: Page) {
    private val nodes = ArrayList<Node>()
    private val windows = ArrayList<WindowInfo>()
    private val children = HashMap<Int, Int>()
    private val secrets = HashMap<String, MutableSet<Int>>()
    private val cut = HashSet<String>()
    private val wide = px(page.wide)
    private val high = px(page.high)
    private var window = 0

    private fun px(dp: Int): Int = (dp * DENSITY).toInt()

    fun draw(): Drawn {
        val rtl = page.lang == Lang.HE
        val title = page.title?.say(page.lang)
        windows += WindowInfo(WindowKind.APP, page.packageName, title, Box(0, 0, wide, high), layer = 0, active = page.dialog == null && page.popup == null)
        val root = add(Node(role = if (page.toolkit == Toolkit.WEB) Role.WEB else Role.GROUP, box = Box(0, 0, wide, high)))
        val top = px(STATUS)
        val bottom = high - px(NAVIGATION)
        if (page.loading) {
            add(Node(parent = root, role = Role.PROGRESS, box = Box(wide / 2 - 60, high / 2 - 60, wide / 2 + 60, high / 2 + 60)))
        } else {
            draw(page.behind, root, 0, top, wide, bottom)
        }
        for (d in listOfNotNull(page.dialog.takeUnless { page.loading }, page.popup)) {
            val h = min(measure(d.root, wide * 9 / 10) + px(32), high * 8 / 10)
            val y = if (d.sheet) high - h else (high - h) / 2
            val x = if (d.sheet) 0 else wide / 20
            val kind = if (d.ofSystem) WindowKind.SYSTEM else WindowKind.APP
            window(kind, d.packageName ?: page.packageName, d.title?.say(page.lang), Box(x, y, wide - x, y + h), d.root)
        }
        if (page.keyboard) window(WindowKind.KEYBOARD, "com.keyboard", null, Box(0, high * 6 / 10, wide, high), null)
        if (page.ourBar) window(WindowKind.OURS, "com.zqh7y.showonce", null, Box(0, high * 85 / 100, wide, high * 95 / 100), null)
        val screen = Screen(page.packageName, title, emptyList(), windows, wide, high, rtl, nodes)
        return Drawn(screen, secrets, cut)
    }

    private fun window(kind: WindowKind, pkg: String, title: String?, box: Box, content: El?) {
        windows += WindowInfo(kind, pkg, title, box, layer = windows.size, active = kind == WindowKind.APP)
        window = windows.lastIndex
        val root = add(Node(role = Role.GROUP, box = box))
        content?.let { draw(it, root, box.left, box.top + px(8), box.width, box.bottom) }
        window = 0
    }

    private fun add(n: Node): Int {
        val number = children.getOrDefault(n.parent, 0)
        children[n.parent] = number + 1
        nodes += n.copy(child = number, window = window)
        return nodes.lastIndex
    }

    // ---- Sizes ------------------------------------------------------------------------------------------------------

    private fun natural(e: El): Int = when {
        e.wide > 0 -> px(e.wide)
        e.kids.isNotEmpty() -> if (e.flow == Flow.SIDE) e.kids.sumOf(::natural) + px(e.pad * 2) else (e.kids.maxOfOrNull(::natural) ?: 0) + px(e.pad * 2)
        else -> (e.says(page.lang).orEmpty().length * px(8) * page.textScale).toInt() + px(8 + e.pad * 2)
    }

    private fun measure(e: El, width: Int): Int {
        if (e.high > 0 && e.kids.isEmpty()) return px(e.high)
        val inner = max(1, width - px(e.pad * 2))
        val h = when {
            e.kids.isEmpty() -> {
                val length = e.says(page.lang).orEmpty().length * px(8) * page.textScale
                (max(1.0, ceil(length / inner)) * px(22) * page.textScale).toInt()
            }

            e.flow == Flow.DOWN -> e.kids.filter { it.pin == Pin.NONE }.sumOf { measure(it, inner) + px(GAP) }

            else -> widths(e, inner).withIndex().maxOfOrNull { (i, w) -> measure(e.kids[i], w) } ?: 0
        } + px(e.pad * 2)
        return if (e.press) max(h, px(48)) else h
    }

    private fun widths(e: El, inner: Int): List<Int> {
        val fixed = e.kids.filterNot { it.fill }.sumOf { min(natural(it), inner) }
        val fills = e.kids.count { it.fill }
        val rest = max(px(24), if (fills == 0) 0 else (inner - fixed) / fills)
        return e.kids.map { if (it.fill) rest else min(natural(it), inner) }
    }

    // ---- Placing ----------------------------------------------------------------------------------------------------

    private fun draw(e: El, parent: Int, x: Int, y: Int, width: Int, bottom: Int) {
        val pinnedTop = e.kids.filter { it.pin == Pin.TOP }
        val pinnedBottom = e.kids.filter { it.pin == Pin.BOTTOM }
        var top = y
        for (k in pinnedTop) {
            val h = measure(k, width)
            place(k, parent, x, top, width, h, Box(x, top, x + width, top + h))
            top += h
        }
        val below = pinnedBottom.sumOf { measure(it, width) }
        val area = Box(x, top, x + width, max(top + 1, bottom - below))
        var line = top - if (window == 0) px(page.scrolled) else 0
        for (k in e.kids.filter { it.pin == Pin.NONE }) {
            val h = if (k.role.holdsRows) min(measure(k, width), area.bottom - max(line, area.top)) else measure(k, width)
            if (k.role.holdsRows && h <= px(24)) continue
            place(k, parent, x, line, width, h, area)
            line += h + px(GAP)
        }
        var foot = bottom - below
        for (k in pinnedBottom) {
            val h = measure(k, width)
            place(k, parent, x, foot, width, h, Box(x, foot, x + width, foot + h))
            foot += h
        }
        for (k in e.kids.filter { it.pin == Pin.FLOAT }) {
            val size = px(56)
            val left = if (page.lang == Lang.HE) x + px(16) else x + width - size - px(16)
            place(k, parent, left, bottom - below - size - px(16), size, size, Box(0, 0, wide, high))
        }
    }

    private fun place(e: El, parent: Int, x: Int, y: Int, width: Int, h: Int, area: Box) {
        val box = Box(x, y, x + width, y + h)
        val seen = box.intersect(area)?.takeIf { it.area * 4 >= box.area }
        if (e.id == El.GRID_LINE) {
            if (seen != null) sideways(e, parent, x, y, width, h, area)
            return
        }
        val flutter = page.toolkit == Toolkit.FLUTTER
        val compose = page.toolkit == Toolkit.COMPOSE
        val flat = flutter || compose
        // Flutter glues everything in a pressable row into one description, line by line.
        val merged = flutter && e.kids.isNotEmpty() && e.press
        val inner = e.all().drop(1).toList()
        val said = e.says(page.lang)
        val mergedWords = if (merged) inner.filter { !it.press }.mapNotNull { it.says(page.lang) ?: it.desc?.say(page.lang) } else emptyList()
        val switch = if (merged) inner.firstOrNull { it.check } else null
        // Compose keeps texts as things of their own: a button is a nameless frame with a text in it.
        val apart = compose && e.press && !e.edit && e.kids.isEmpty() && (said != null || e.desc != null) && !e.check
        val text = said.takeUnless { flutter && !e.edit || apart }
        val description = when {
            flutter -> (listOfNotNull(said, e.desc?.say(page.lang)) + mergedWords).joinToString("\n").ifEmpty { null }
            else -> e.desc?.say(page.lang).takeUnless { apart }
        }
        // A plain container without a meaning doesn't exist for Compose and Flutter.
        val ghost = flat && e.role == Role.GROUP && !e.press && !e.scroll
        val node = if (ghost) {
            parent
        } else {
            add(
                Node(
                    parent = parent,
                    role = if (apart) Role.GROUP else switch?.role ?: e.role,
                    viewId = e.id?.takeUnless { flat }?.let {
                        if (page.toolkit == Toolkit.WEB) {
                            it
                        } else if (':' in it) {
                            it
                        } else {
                            "${page.packageName}:id/$it"
                        }
                    },
                    text = text,
                    description = description,
                    hint = e.hint?.say(page.lang),
                    box = seen ?: box,
                    visible = seen != null,
                    enabled = e.enabled,
                    clickable = e.press,
                    longClickable = e.hold,
                    checkable = e.check || switch != null,
                    checked = e.on || switch?.on == true,
                    selected = e.selected,
                    editable = e.edit,
                    password = e.password,
                    scrollable = e.scroll,
                ),
            )
        }
        if (apart && seen != null) {
            val i = px(8)
            val inside = if (seen.width > 3 * i && seen.height > 3 * i) Box(seen.left + i, seen.top + i, seen.right - i, seen.bottom - i) else seen
            val child = add(Node(parent = node, role = if (said != null) Role.TEXT else Role.IMAGE, text = said, description = e.desc?.say(page.lang), box = inside, enabled = e.enabled))
            e.secret?.let { secrets.getOrPut(it) { HashSet() } += child }
        }
        val owner = e.secret
        if (owner != null && seen != null && !ghost) secrets.getOrPut(owner) { HashSet() } += node
        if (owner != null && (seen?.area ?: 0) * 10 < box.area * 7) cut += owner
        if (merged) {
            // Only things inside that can be pressed on their own stay visible as own nodes.
            for (k in e.kids.filter { it.press }) placeInside(e, k, node, x, y, width, h, area)
            return
        }
        if (e.kids.isEmpty()) return
        val before = nodes.size
        when {
            e.role.holdsRows -> if (seen != null) rows(e, node, x, y, width, seen)
            e.flow == Flow.SIDE -> sideways(e, node, x, y, width, h, area)
            else -> downwards(e, node, x, y, width, area)
        }
        // A finger on the text of a pressable row presses the row.
        if (owner != null && seen != null) {
            for (i in before until nodes.size) {
                val n = nodes[i]
                val own = generateSequence(i) { nodes[it].parent.takeIf { p -> p >= 0 } }.takeWhile { it != node }.any { nodes[it].clickable }
                if (!own && n.visible) secrets.getValue(owner) += i
            }
        }
    }

    private fun placeInside(e: El, k: El, node: Int, x: Int, y: Int, width: Int, h: Int, area: Box) {
        val inner = width - px(e.pad * 2)
        val widths = widths(e, inner)
        var left = x + px(e.pad)
        for ((i, other) in e.kids.withIndex()) {
            if (other === k) place(k, node, mirrored(x, width, left, widths[i]), y + px(e.pad), widths[i], min(h, measure(k, widths[i])), area)
            left += widths[i]
        }
    }

    private fun mirrored(x: Int, width: Int, left: Int, w: Int): Int = if (page.lang == Lang.HE) 2 * x + width - left - w else left

    private fun sideways(e: El, node: Int, x: Int, y: Int, width: Int, h: Int, area: Box) {
        val pad = px(e.pad)
        val widths = widths(e, width - 2 * pad)
        var left = x + pad
        for ((i, k) in e.kids.withIndex()) {
            val own = min(measure(k, widths[i]), max(1, h - 2 * pad))
            place(k, node, mirrored(x, width, left, widths[i]), y + (h - own) / 2, widths[i], own, area)
            left += widths[i]
        }
    }

    private fun downwards(e: El, node: Int, x: Int, y: Int, width: Int, area: Box) {
        var line = y + px(e.pad)
        for (k in e.kids) {
            val w = if (k.fill || k.kids.isNotEmpty()) width - px(e.pad * 2) else min(natural(k), width - px(e.pad * 2))
            val h = measure(k, w)
            place(k, node, mirrored(x, width, x + px(e.pad), w), line, w, h, area)
            line += h + px(GAP)
        }
    }

    /** A list only has the rows that can be seen, like on a phone. */
    private fun rows(e: El, node: Int, x: Int, y: Int, width: Int, area: Box) {
        var line = y
        for (k in e.kids) {
            val h = measure(k, width)
            if (line >= area.bottom) break
            if (line + h > area.top) place(k, node, x, line, width, h, area)
            line += h + px(GAP)
        }
    }

    private companion object {
        const val STATUS = 32
        const val NAVIGATION = 24
        const val GAP = 6
    }
}
