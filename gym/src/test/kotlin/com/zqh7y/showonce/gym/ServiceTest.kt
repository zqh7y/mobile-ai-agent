package com.zqh7y.showonce.gym

import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** show-once mostly doesn't touch the screen, it asks the nodes to do something. The log must tell the same then. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ServiceTest(private val kit: Kit) {
    private val phone = Phone.start()

    @After
    fun close() = phone.close()

    /** The smallest node in the middle of a thing that can do this. */
    private fun nodeOf(id: String, action: AccessibilityAction): AccessibilityNodeInfo? {
        val box = checkNotNull(phone.thing(id)) { "$id is not on the screen" }.box
        val around = phone.nodes().filter { action in it.actionList && it.box().contains(box.centerX(), box.centerY()) }
        return around.minByOrNull { node -> node.box().let { it.width() * it.height() } }
    }

    private fun act(id: String, action: AccessibilityAction, arguments: Bundle? = null) {
        val node = checkNotNull(nodeOf(id, action)) { "no node for $id" }
        assertThat(node.performAction(action.id, arguments)).isTrue()
        phone.settle()
    }

    @Test
    fun `everything can be pressed through its node`() {
        val problems = mutableListOf<String>()
        for (screen in GymScreen.names) {
            val request = GymRequest(screen, kit, delay = 0)
            phone.show(request)
            for (thing in GymScreen.layout().filter { it.enabled }) {
                phone.show(request)
                val node = nodeOf(thing.id, AccessibilityAction.ACTION_CLICK)
                node?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                phone.settle()
                val done = phone.pressed() == listOf(thing.id) || (node == null && isChosen(thing.box))
                if (!done) problems += "${thing.id}: ${phone.pressed()}"
            }
        }
        assertWithMessage(kit.key).that(problems).isEmpty()
    }

    /** Compose doesn't offer a press on a tab or a choice that is chosen already. */
    private fun isChosen(box: Rect) = phone.nodes().any { it.box() == box && (it.isSelected || it.checked != 0) }

    @Test
    fun `text can be set through the node`() {
        phone.show(GymRequest("chat_open", kit))
        val text = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "On my way")
        }
        act("chat.field", AccessibilityAction.ACTION_SET_TEXT, text)
        phone.later(300)
        assertThat(phone.log("type").single().getString("text")).isEqualTo("On my way")
        act("chat.send", AccessibilityAction.ACTION_CLICK)
        assertThat(phone.log("sent").single().getString("text")).isEqualTo("On my way")
    }

    @Test
    fun `a person can be held through the node`() {
        phone.show(GymRequest("chat", kit))
        act("people.row.ben", AccessibilityAction.ACTION_LONG_CLICK)
        assertThat(phone.log("hold").single().getString("id")).isEqualTo("people.row.ben")
        assertThat(phone.pressed()).isEmpty()
    }

    @Test
    fun `a switch tells how it stands`() {
        phone.show(GymRequest("settings", kit))
        val row = checkNotNull(phone.thing("settings.wifi")).box

        // In classic apps the switch is a small thing inside the row, in Compose it is the row itself.
        fun states() = phone.nodes().filter { it.isCheckable && row.contains(it.box()) }
            .map { it.checked == AccessibilityNodeInfo.CHECKED_STATE_TRUE }

        assertThat(states()).containsExactly(false)
        act("settings.wifi", AccessibilityAction.ACTION_CLICK)
        assertThat(states()).containsExactly(true)
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun kits(): List<Array<Any>> = listOf(arrayOf(Kit.VIEWS), arrayOf(Kit.COMPOSE))
    }
}
