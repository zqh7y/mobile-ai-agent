package com.zqh7y.showonce.model

/**
 * Describes a screen in a few lines, for tests and for the benchmark.
 *
 * Things are placed like on a phone: one below the other, inside [horizontal] one next to the other. Every function
 * returns the index of the node it made, so a test can say which one was pressed. Pass [Box] to place something by hand.
 *
 * ```
 * val go: Int
 * val s = screen("com.taxi", title = "Shift") {
 *     text("Good morning")
 *     go = button("Go online", id = "go")
 *     list(id = "orders") {
 *         row { text("Order 12", id = "name"); button("Open", id = "open") }
 *     }
 * }
 * ```
 */
fun screen(
    packageName: String = "com.example.app",
    title: String? = null,
    width: Int = 1080,
    height: Int = 2400,
    rtl: Boolean = false,
    build: ScreenBuilder.() -> Unit,
): Screen = ScreenBuilder(packageName, title, width, height, rtl).apply(build).done()

@DslMarker
annotation class ScreenDsl

@ScreenDsl
class ScreenBuilder(private val packageName: String, private val title: String?, private val width: Int, private val height: Int, private val rtl: Boolean) {
    private val nodes = ArrayList<Node>()
    private val windows = ArrayList<WindowInfo>()
    private val panes = ArrayList<String>()
    private var childCount = HashMap<Int, Int>()
    private var window = 0
    private var parent = -1
    private var cursorX = 0
    private var cursorY = 0
    private var sideways = false
    private var innerWidth = width

    /** Android hides this screen from apps like ours. */
    var hidden = false

    init {
        windows += WindowInfo(WindowKind.APP, packageName, title, Box(0, 0, width, height), layer = 0, active = true)
        parent = add(Node(role = Role.GROUP, box = Box(0, 0, width, height)))
        cursorY = 100
    }

    private fun add(n: Node): Int {
        val number = childCount.getOrDefault(n.parent, 0)
        childCount[n.parent] = number + 1
        nodes += n.copy(child = number, window = window)
        return nodes.lastIndex
    }

    private fun next(w: Int, h: Int, box: Box?): Box {
        if (box != null) return box
        if (sideways) {
            val b = if (rtl) Box(width - cursorX - w, cursorY, width - cursorX, cursorY + h) else Box(cursorX, cursorY, cursorX + w, cursorY + h)
            cursorX += w + 16
            return b
        }
        val left = if (rtl) width - cursorX - w else cursorX + 40
        val b = Box(left, cursorY, left + w, cursorY + h)
        cursorY += h + 16
        return b
    }

    private fun id(name: String?): String? = name?.let { if (':' in it) it else "$packageName:id/$it" }

    fun text(text: String, id: String? = null, description: String? = null, box: Box? = null, visible: Boolean = true): Int =
        add(Node(parent = parent, role = Role.TEXT, viewId = id(id), text = text, description = description, box = next(text.length * 24 + 40, 60, box), visible = visible))

    fun button(
        text: String? = null,
        id: String? = null,
        description: String? = null,
        enabled: Boolean = true,
        visible: Boolean = true,
        role: Role = Role.BUTTON,
        clickable: Boolean = true,
        selected: Boolean = false,
        state: String? = null,
        box: Box? = null,
    ): Int = add(
        Node(
            parent = parent, role = role, viewId = id(id), text = text, description = description, state = state,
            box = next((text ?: "").length * 28 + 120, 132, box), enabled = enabled, visible = visible,
            clickable = clickable, selected = selected,
        ),
    )

    /** A button that is only a picture. */
    fun icon(description: String? = null, id: String? = null, clickable: Boolean = true, box: Box? = null): Int =
        add(Node(parent = parent, role = Role.IMAGE, viewId = id(id), description = description, box = next(120, 120, box), clickable = clickable))

    /** A settings row: a text on one side, a switch on the other. The row is pressed. Returns the row. */
    fun switchRow(text: String, checked: Boolean, id: String? = null, switchId: String? = "switch_widget", box: Box? = null, enabled: Boolean = true): Int {
        val b = next(width - 80, 160, box)
        val row = add(Node(parent = parent, role = Role.GROUP, viewId = id(id), box = b, clickable = true, enabled = enabled))
        add(Node(parent = row, role = Role.TEXT, viewId = "android:id/title", text = text, box = Box(b.left + 40, b.top + 50, b.left + 40 + text.length * 24, b.top + 110)))
        add(Node(parent = row, role = Role.SWITCH, viewId = id(switchId), checkable = true, checked = checked, enabled = enabled, box = Box(b.right - 180, b.top + 40, b.right - 40, b.top + 120)))
        return row
    }

    /** A bare switch or check box that is pressed itself. */
    fun switch(checked: Boolean, text: String? = null, id: String? = null, role: Role = Role.SWITCH, box: Box? = null, enabled: Boolean = true): Int =
        add(Node(parent = parent, role = role, viewId = id(id), text = text, checkable = true, checked = checked, clickable = true, enabled = enabled, box = next(160, 100, box)))

    fun field(hint: String? = null, id: String? = null, text: String? = null, password: Boolean = false, focused: Boolean = false, box: Box? = null): Int =
        add(
            Node(
                parent = parent, role = Role.FIELD,
                viewId = id(
                    id,
                ),
                hint = hint, text = text, editable = true, password = password, clickable = true, focused = focused, box = next(width - 80, 140, box),
            ),
        )

    /** Any other node, written out completely. Parent, number and window are filled in. */
    fun node(node: Node): Int = add(node.copy(parent = parent))

    fun group(
        id: String? = null,
        clickable: Boolean = false,
        description: String? = null,
        role: Role = Role.GROUP,
        box: Box? = null,
        isSelected: Boolean = false,
        inside: ScreenBuilder.() -> Unit,
    ): Int = nest(
        Node(role = role, viewId = id(id), clickable = clickable, selected = isSelected, description = description, box = Box(0, 0, 1, 1)),
        box,
        sideways = false,
        inside,
    )

    fun horizontal(id: String? = null, clickable: Boolean = false, box: Box? = null, inside: ScreenBuilder.() -> Unit): Int =
        nest(Node(role = Role.GROUP, viewId = id(id), clickable = clickable, box = Box(0, 0, 1, 1)), box, sideways = true, inside)

    fun list(id: String? = null, role: Role = Role.LIST, rows: Int? = null, box: Box? = null, inside: ScreenBuilder.() -> Unit): Int =
        nest(Node(role = role, viewId = id(id), scrollable = true, rows = rows, box = Box(0, 0, 1, 1)), box, sideways = false, inside)

    /** A row of a list. [number] is the row number if the app tells it. */
    fun row(
        id: String? = null,
        clickable: Boolean = true,
        number: Int? = null,
        description: String? = null,
        box: Box? = null,
        longClickable: Boolean = false,
        inside: ScreenBuilder.() -> Unit,
    ): Int {
        val row = Node(role = Role.GROUP, viewId = id(id), clickable = clickable, longClickable = longClickable, row = number, description = description, box = Box(0, 0, 1, 1))
        return nest(row, box, sideways = true, inside)
    }

    /** A dialog, a sheet or the keyboard: its own window on top. */
    fun window(kind: WindowKind = WindowKind.APP, packageName: String? = this.packageName, title: String? = null, box: Box, inside: ScreenBuilder.() -> Unit = {}) {
        val old = listOf(window, parent, cursorX, cursorY)
        val wasSideways = sideways
        windows += WindowInfo(kind, packageName, title, box, layer = windows.size)
        window = windows.lastIndex
        parent = -1
        parent = add(Node(role = Role.GROUP, box = box))
        cursorX = box.left
        cursorY = box.top + 24
        sideways = false
        inside()
        window = old[0]
        parent = old[1]
        cursorX = old[2]
        cursorY = old[3]
        sideways = wasSideways
    }

    fun keyboard(top: Int = height * 6 / 10) = window(WindowKind.KEYBOARD, "com.android.inputmethod.latin", null, Box(0, top, width, height))

    fun pane(title: String) {
        panes += title
    }

    /** Empty space, or a jump to a place further down. */
    fun space(height: Int) {
        cursorY += height
    }

    private fun nest(node: Node, box: Box?, sideways: Boolean, inside: ScreenBuilder.() -> Unit): Int {
        val index = add(node.copy(parent = parent, box = box ?: Box(0, 0, 1, 1)))
        val outer = listOf(parent, cursorX, cursorY)
        val outerSideways = this.sideways
        val startX = box?.left ?: cursorX
        val startY = box?.top ?: cursorY
        parent = index
        cursorX = startX + if (sideways) 40 else 0
        cursorY = startY + 16
        this.sideways = sideways
        inside()
        val children = nodes.indices.filter { nodes[it].parent == index }.map { nodes[it].box }
        val bottom = (children.maxOfOrNull { it.bottom } ?: (startY + 100)) + 16
        val right = if (outerSideways) (children.maxOfOrNull { it.right } ?: (startX + 100)) + 16 else width
        val left = if (outerSideways) startX else 0
        val b = box ?: Box(left, startY, right, bottom)
        nodes[index] = nodes[index].copy(box = b)
        parent = outer[0]
        this.sideways = outerSideways
        if (box != null) {
            cursorX = outer[1]
            cursorY = outer[2]
        } else if (outerSideways) {
            cursorX = b.right + 16
            cursorY = outer[2]
        } else {
            cursorX = outer[1]
            cursorY = b.bottom + 8
        }
        return index
    }

    fun done(): Screen = Screen(
        packageName = packageName, title = title, paneTitles = panes, windows = windows, width = width, height = height,
        rtl = rtl, nodes = nodes, hidden = hidden,
    )
}
