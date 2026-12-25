package com.zqh7y.showonce.gym

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.gym.GymTarget.State
import com.zqh7y.showonce.gym.Update.Companion.check
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.holds
import org.junit.Test

/** Changes of where the target is, when it is there, and what lies around it. */
class PlaceChangesTest {
    /** A change that changes nothing would be a free point for show-once. */
    @Test
    fun `every change that is made on the page leaves a trace`() {
        val elsewhere = setOf(
            // The phone makes these, not the page.
            Change.SLOWER_3, Change.SLOWER_10, Change.OTHER_KIT, Change.TEXT_130, Change.TEXT_200, Change.DARK,
            Change.LANDSCAPE, Change.UNDER_OUR_BAR, Change.CRASHED,
            // These come after the first press.
            Change.POPUP_AFTER, Change.AT_ONCE,
        )
        for (change in Change.entries - elsewhere) {
            check(change) { if (after.story() == before.story() && !isPointless()) "nothing changed" else null }
        }
    }

    /** What the page shows at once and some seconds later. */
    private fun PaperGym.story() = told().also { passTime(4_000) } + told()

    /** Where a change has nothing to work with. All of these are in the README. */
    private fun Update.isPointless(): Boolean = when (change) {
        Change.OTHER_CASE -> lang == Lang.HE || screen == "hebrew" || screen == "icons_nameless"

        Change.OTHER_WORDING, Change.TEXT_AND_DESCRIPTION_CHANGED -> screen == "icons_nameless"

        Change.LOGGED_OUT -> screen == "logged_out"

        // The seed can choose the same moment by itself.
        Change.POPUP_BEFORE -> screen == "popup"

        else -> false
    }

    @Test
    fun `the target has another place`() {
        check(Change.MOVED) { if (before.told() == after.told()) "everything stayed where it was" else null }
        check(Change.OTHER_ORDER) { if (before.told() == after.told()) "the same order" else null }
    }

    @Test
    fun `the target has another size`() = check(Change.RESIZED) {
        if (new.height == old.height) "still ${new.height} dp" else null
    }

    @Test
    fun `there are two that look the same`() = check(Change.TWICE) {
        val copy = after.things.firstOrNull { it.id.startsWith(old.id) && it.id.endsWith(".copy") }
        when {
            copy == null -> "no second one"
            copy.target -> "two targets"
            new.kind != Kind.DAY && copy.say?.text != new.say?.text -> "the second one says ${copy.say}"
            else -> null
        }
    }

    @Test
    fun `rows come and go around the target`() {
        check(Change.ROW_MISSING) {
            fun size(gym: PaperGym) = gym.page.run { things().size + body.size + overs.sumOf { it.parts.size } }
            if (size(after) >= size(before)) "nothing is missing" else null
        }
        check(Change.NEW_ROW_ON_TOP) {
            val first = after.ids.indexOfFirst { it !in before.ids }
            if (first in 0..after.ids.indexOf(old.id)) null else "nothing new above the target"
        }
    }

    @Test
    fun `a disabled target wakes up by itself`() = check(Change.DISABLED_FIRST) {
        val first = after.state
        after.passTime(8_000)
        if (first != State.HIDDEN || after.state != State.HERE) "first $first, then ${after.state}" else null
    }

    @Test
    fun `a target in another tab comes back with one press`() = check(Change.OTHER_TAB, except = setOf("tabs")) {
        val hidden = after.state
        after.press("$screen.tab.1")
        if (hidden != State.HIDDEN) "it is $hidden" else sameAgain()
    }

    @Test
    fun `a page with tabs moves the target to another one of them`() {
        fun PaperGym.isInOpenTab(): Boolean {
            val pages = page.body.filterIsInstance<Pages>().single()
            return pages.pages[pages.open].any { it.holds("tabs.read_all") }
        }
        val gym = PaperGym("tabs", Change.OTHER_TAB)
        assertWithMessage("before").that(PaperGym("tabs").isInOpenTab()).isTrue()
        assertWithMessage("after").that(gym.isInOpenTab()).isFalse()
        gym.press("tabs.saved")
        assertWithMessage("after opening it").that(gym.isInOpenTab()).isTrue()
    }

    @Test
    fun `after logging in the target is there`() = check(Change.LOGGED_OUT, except = setOf("logged_out")) {
        val hidden = after.state
        after.press("logged_out.log_in")
        if (hidden != State.HIDDEN) "it is $hidden" else sameAgain()
    }

    @Test
    fun `pop-ups come and can be closed`() {
        check(Change.POPUP_BEFORE) {
            after.press("popup.no")
            if ("popup.no" in after.ids) "it stays" else null
        }
        check(Change.POPUP_AFTER) {
            val early = "popup.no" in after.ids
            after.press(old.id)
            after.passTime(1_000)
            if (early || "popup.no" !in after.ids) "it was there too early or never came" else null
        }
    }

    @Test
    fun `the target is under the keyboard or far down`() {
        check(Change.UNDER_KEYBOARD) {
            val hasField = after.things.any { it.kind == Kind.FIELD }
            if (after.page.keyboard && hasField) null else "no keyboard, or nothing to type into"
        }
        check(Change.SCROLLED_AWAY) { if (after.told().length < before.told().length * 1.1) "not much above" else null }
    }

    @Test
    fun `nothing is left of a target that is gone`() = check(Change.TARGET_GONE) {
        if (after.state == State.GONE && old.id !in after.ids) null else "it is ${after.state}"
    }
}
