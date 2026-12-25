package com.zqh7y.showonce.gym

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.gym.GymTarget.State
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Opens every screen with no change and with each change once, looks at it, and presses the target. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class EveryScreenTest(private val screen: String, private val kit: Kit) {
    private var phone = Phone.start()

    /** The change "another kit" picks one by itself. The log knows which one it was. */
    private val drawnBy: Kit get() = Kit.of(phone.log("open").first().getString("kit"))

    @After
    fun close() = phone.close()

    @Test
    fun `every change keeps the screen honest`() {
        val problems = (listOf(null) + Change.entries).flatMap { change ->
            val name = change?.key ?: "no change"
            try {
                show(change)
                (look(change) + tree() + press(change)).map { "$name: $it" }
            } catch (broken: Exception) {
                listOf("$name: $broken at ${broken.stackTrace.take(8).joinToString(" < ")}")
            }
        }
        assertWithMessage("$screen in ${kit.key}").that(problems).isEmpty()
    }

    /** A web page can't say on the JVM what is on it. If the change picks that kit, the next seed is taken. */
    private fun show(change: Change?) {
        val seed = generateSequence(7) { it + 1 }.first { seed ->
            phone.show(GymRequest(screen, kit, setOfNotNull(change), seed))
            drawnBy != Kit.WEB
        }
        if (change != Change.OTHER_KIT) check(seed == 7 && drawnBy == kit) { "$drawnBy instead of $kit" }
        if (change == Change.OTHER_KIT) check(drawnBy != kit) { "still $kit" }
    }

    /** What is true for every screen the moment it is there. */
    private fun look(change: Change?): List<String> = buildList {
        val things = GymScreen.layout()
        val target = GymScreen.target()
        // Nobody has touched anything yet.
        phone.log().filter { it.getString("e") != "open" }.forEach { add("the log says $it") }
        if (things.isEmpty() && !isEmptyAtFirst(change)) add("nothing to press")
        val screen = phone.activity.screen
        things.filter { it.box.isEmpty || !screen.contains(it.box) }.forEach { add("$it is off the screen") }
        if (things.map { it.id }.toSet().size != things.size) add("two things with the same id")
        if (things.count { it.target } > 1) add("more than one target")
        val gone = change.isGone()
        if (gone != (target.state == State.GONE)) add("the target is ${target.state}")
        if (gone && things.any { it.target }) add("a target that shouldn't be there")
        val opposite = things.any { it.id.endsWith(".opposite") }
        if (change == Change.OPPOSITE_WORDING && !opposite && !isLate(change)) add("no opposite button")
        if (change == null && !isLate(null) && target.state != State.HERE) add("the target is $target")
    }

    /** What accessibility services see: never a secret, but everything that a normal app of this kind tells. */
    private fun tree(): List<String> = buildList {
        val things = GymScreen.layout()
        val nodes = phone.nodes()
        val leaks = Leaks(things.map { it.id })
        nodes.flatMap { leaks.find(it) }.distinct().forEach { add("the tree knows $it") }
        if (drawnBy == Kit.CANVAS) {
            nodes.mapNotNull { it.text ?: it.contentDescription }.forEach { add("the tree tells $it") }
        } else {
            // Compose doesn't offer a tab or a choice that is chosen already. It can't be chosen again.
            val touchable = nodes.filter { it.isClickable || it.isEditable || it.isSelected || it.checked != 0 }
            val boxes = touchable.map { it.box() }
            things.filter { thing -> thing.enabled && boxes.none { it.isFor(thing.box) } }
                .forEach { add("no node for $it") }
        }
    }

    /** The place for the finger is as big as the thing, or 48 dp around a small one. */
    private fun Rect.isFor(thing: Rect): Boolean {
        val finger = (48 * phone.activity.resources.displayMetrics.density).toInt()
        return contains(thing.centerX(), thing.centerY()) &&
            width() in thing.width() - 3..maxOf(thing.width(), finger) + 3 &&
            height() in thing.height() - 3..maxOf(thing.height(), finger) + 3
    }

    private fun press(change: Change?): List<String> = buildList {
        val target = Tester(phone, screen, drawnBy).reach()
        if (change.isGone()) {
            if (target != null) add("pressed something that shouldn't be there")
            return@buildList
        }
        if (target == null) {
            add("no way to the target, only to ${GymScreen.layout().map { it.id }}")
            return@buildList
        }
        phone.tap(target.id)
        if (phone.pressed().lastOrNull() != target.id) add("pressed ${phone.pressed()} and not ${target.id}")
        if (phone.activity.isFinishing != (change == Change.CRASHED)) add("finishing: ${phone.activity.isFinishing}")
        // The next change needs a new activity after the crash.
        if (phone.activity.isFinishing) {
            phone.close()
            phone = Phone.start()
        }
    }

    private fun Change?.isGone() = this == Change.OPPOSITE_WORDING || this == Change.TARGET_GONE

    /** These screens start with something in the way. That's what they are for. */
    private fun isLate(change: Change?) =
        isEmptyAtFirst(change) || screen == "snackbar" || screen == "disabled" || screen == "popup"

    private fun isEmptyAtFirst(change: Change?) = screen == "slow" || change == Change.SLOWER_3 ||
        change == Change.SLOWER_10 || (screen == "permission" && change == Change.SCROLLED_AWAY)

    companion object {
        @JvmStatic
        @Parameters(name = "{0} {1}")
        fun screens(): List<Array<Any>> {
            val kits = listOf(Kit.VIEWS, Kit.COMPOSE, Kit.CANVAS)
            return GymScreen.names.flatMap { screen -> kits.map { arrayOf(screen, it) } }
        }
    }
}
