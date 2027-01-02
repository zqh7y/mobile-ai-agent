package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Direction
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenPrint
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

/**
 * It opened a page, or it sent something: then one press did it, also when the finger was there twice. "+" counts twice, and with "Next"
 * somebody may be in a hurry to get over two pages.
 */
internal val Step.isOneEnough: Boolean get() =
    (kind == StepKind.PRESS || kind == StepKind.PICK_IN_LIST) && (once || expected.newScreen) && Meaning.NEXT !in Label(mark?.name).reading.meanings

/**
 * A finger that slips presses a button twice, and the page can't answer in between. In a run the second press would hit the next page, or
 * look for a button that is gone. This tells which of the two was none.
 */
internal enum class Slip {
    FIRST,
    SECOND,
    ;

    companion object {
        /** Nobody presses the same button on purpose again so soon. */
        const val MILLIS = 400L

        fun of(first: Step, second: Step): Slip? {
            val a = first.mark ?: return null
            val b = second.mark ?: return null
            if (first.kind != StepKind.PRESS && first.kind != StepKind.PICK_IN_LIST || first.doer != second.doer || first.expected.newScreen) return null
            if (a.packageName != b.packageName || a.viewId != b.viewId || a.name != b.name || a.row?.name != b.row?.name || a.place != b.place) return null
            if (!second.isOneEnough) return null
            return if (first.expected.anyChange) SECOND.takeIf { first.once } else FIRST
        }
    }
}

/** By its name, in any language the app knows. An arrow without a name is one when it is in the corner where pages are left. */
private val Mark.isWayBack: Boolean get() {
    if (row != null || place.centerY > TOP) return false
    if (ledBack) return true
    val names = listOfNotNull(text, description).map(::Label).filterNot { it.isEmpty }
    if (names.isNotEmpty()) return names.all { it.reading.rest.isEmpty() && it.reading.meanings.singleOrNull() in ways }
    val corner = if (rtl) Direction.RIGHT else Direction.LEFT
    return role in small && corner in place.sticksTo
}

/**
 * "Hinterher" in the corner where pages are left, and the page that came after it was one of those that led here. No list of words knows
 * how all apps in all languages call it. A word that is known and means something else is no way back.
 * @param before the pages from the start of the app until now
 */
internal fun Mark.leadsBack(now: ScreenPrint, before: List<ScreenPrint>, hash: WordHash): Boolean {
    if (row != null || place.centerY > TOP || role !in small && role != Role.TEXT || place.right - place.left > NARROW) return false
    if ((if (rtl) Direction.RIGHT else Direction.LEFT) !in place.sticksTo) return false
    val isWord = listOfNotNull(text, description).map(::Label).all { l -> l.reading.meanings.all { it in ways } }
    if (!isWord || Reach.isSame(screen, now)) return false
    // The little picture of Anna in the corner led to a page that looks like the chat before it. But now "Anna" stands there, and then it didn't.
    val name = listOfNotNull(text, description).mapNotNull(hash::line).filter { it in now.texts }
    return before.any { b -> Reach.isSame(b, now) && name.all { it in b.texts } }
}

private const val NARROW = 0.35f
private val ways = setOf(Meaning.BACK, Meaning.CLOSE)
private val small = setOf(Role.IMAGE, Role.BUTTON)
private const val TOP = 0.2f
