package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Direction
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/**
 * Does this step do nothing but leave the page? The phone has a gesture for that, and most apps also draw an arrow or a cross
 * at the top of the page. For a task both are the same: the way from Anna's chat back to the list.
 */
val Step.onlyLeaves: Boolean get() = kind == StepKind.BACK || kind == StepKind.PRESS && !once && doer == Doer.APP && mark?.isWayBack == true

/**
 * Does it surely open a page and do nothing else? A tab, "Settings", or whatever is called like the page that came: "Help", "Living room".
 * "Vitamin D" above a page that says "Well done" counted something, and "Check in" does it whatever page comes.
 */
internal fun Step.onlyOpens(hash: WordHash): Boolean {
    val m = mark ?: return false
    if (m.role == Role.TAB) return true
    if (kind != StepKind.PRESS && kind != StepKind.PICK_IN_LIST) return false
    val name = Clean.text(m.row?.takeIf { it.whole }?.name ?: m.name)
    if (kind == StepKind.PRESS && Compare.onlyLeads(name)) return true
    val line = hash.line(name) ?: return false
    if (Compare.begins(name)) return false
    val isTitle = expected.title == line && m.windowTitle != line
    // In the list it stood in a row, and those are in no print. Now it stands on the page itself.
    return isTitle || line in expected.screen?.texts.orEmpty() && line !in m.screen.texts
}

/** By its name, in any language the app knows. An arrow without a name is one when it is in the corner where pages are left. */
private val Mark.isWayBack: Boolean get() {
    if (row != null || place.centerY > TOP) return false
    val names = listOfNotNull(text, description).map(::Label).filterNot { it.isEmpty }
    if (names.isNotEmpty()) return names.all { it.reading.rest.isEmpty() && it.reading.meanings.singleOrNull() in ways }
    val corner = if (rtl) Direction.RIGHT else Direction.LEFT
    return role in small && corner in place.sticksTo
}

private val ways = setOf(Meaning.BACK, Meaning.CLOSE)
private val small = setOf(Role.IMAGE, Role.BUTTON)
private const val TOP = 0.2f
