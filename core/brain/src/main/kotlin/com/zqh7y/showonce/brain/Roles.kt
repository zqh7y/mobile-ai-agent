package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role

/** Turns the class name a view gives itself into a [Role]. Every toolkit uses the names of the classic Android views. */
object Roles {
    /**
     * @param role what the app calls it itself ("Tab", "Вкладка"), only known from newer toolkits.
     * @param hasRange it says how far it is: 3 of 10.
     */
    fun of(className: String?, role: String?, checkable: Boolean, editable: Boolean, rows: Int?, columns: Int?, hasRange: Boolean = false): Role {
        if (editable) return Role.FIELD
        val name = className.orEmpty().substringAfterLast('.').substringAfterLast('$')
        if (role != null && tabs.any { it in role.lowercase() }) return Role.TAB
        exact[name]?.let { return it }
        val down = rows ?: 0
        val across = columns ?: 0
        return when {
            name.endsWith("Switch") || name.endsWith("SwitchCompat") || name.endsWith("ToggleButton") -> Role.SWITCH

            name.endsWith("CheckBox") || name == "CheckedTextView" -> Role.CHECKBOX

            name.endsWith("RadioButton") -> Role.RADIO

            name.endsWith("TabView") || name == "Tab" -> Role.TAB

            name.endsWith("Button") -> if (checkable) Role.SWITCH else Role.BUTTON

            name.endsWith("EditText") || name.endsWith("AutoCompleteTextView") -> Role.FIELD

            name.endsWith("RecyclerView") || name.endsWith("ListView") -> if (across > 1) Role.GRID else Role.LIST

            name.endsWith("GridView") -> Role.GRID

            name.endsWith("ViewPager") || name.endsWith("ViewPager2") || name.endsWith("Pager") -> Role.PAGER

            name.endsWith("ProgressBar") || name.endsWith("ProgressIndicator") -> if (hasRange) Role.METER else Role.PROGRESS

            name.endsWith("ImageView") -> Role.IMAGE

            name.endsWith("TextView") -> Role.TEXT

            name.endsWith("WebView") -> Role.WEB

            // Compose and web pages only say how many rows and columns there are. -1 means "I don't know how many".
            down != 0 && across != 0 -> if (across > 1 && down > 1) Role.GRID else Role.LIST

            checkable -> Role.CHECKBOX

            else -> Role.GROUP
        }
    }

    private val exact = mapOf(
        "Image" to Role.IMAGE,
        "SeekBar" to Role.SLIDER,
        "RatingBar" to Role.SLIDER,
        "Spinner" to Role.PICKER,
        "NumberPicker" to Role.PICKER,
        "DatePicker" to Role.PICKER,
        "TimePicker" to Role.PICKER,
        "Chip" to Role.BUTTON,
    )

    /**
     * Many new apps tell a button in two parts: a thing without a role that can be pressed, and in it an empty one of the same size that says
     * "tab" or "button". Without this a bar at the bottom looks like a list, and "Contacts" and "Calls" like two people in it.
     */
    fun joined(nodes: List<Node>): List<Node> {
        val isParent = BooleanArray(nodes.size)
        for (n in nodes) if (n.parent >= 0) isParent[n.parent] = true
        var out: ArrayList<Node>? = null
        for ((i, n) in nodes.withIndex()) {
            if (n.parent < 0 || isParent[i] || n.clickable || n.text != null || n.description != null) continue
            val whole = nodes[n.parent]
            val tells = whole.role == Role.GROUP && (n.role == Role.TAB || n.role == Role.BUTTON) || whole.role == Role.CHECKBOX && n.role == Role.RADIO
            if (!tells || !whole.clickable || !isAsBig(whole.box, n.box)) continue
            val all = out ?: ArrayList(nodes).also { out = it }
            all[n.parent] = all[n.parent].copy(role = n.role)
        }
        return out ?: nodes
    }

    /** What is too flat for a finger gets a margin above and below, so the two parts may differ by a little. */
    private fun isAsBig(whole: Box, part: Box): Boolean = whole == part ||
        whole.contains(part) && part.width * 10 >= whole.width * 9 && part.height * 4 >= whole.height * 3

    /** What a tab is called by the toolkits (Material, Compose, React Native), in the languages of the phones this app is made for. */
    private val tabs = listOf("tab", "вкладк", "כרטיסי", "לשונית")
}
