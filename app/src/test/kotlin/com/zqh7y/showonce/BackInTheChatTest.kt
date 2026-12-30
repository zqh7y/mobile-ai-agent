package com.zqh7y.showonce

import android.view.ViewGroup
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.chat.GENERAL
import org.junit.Test

/** Somebody writes, the app goes over to the chat of the task, and he presses back because the keyboard is in the way. */
class BackInTheChatTest : WholeAppTest() {
    private fun keyboard(isOpen: Boolean) {
        val type = WindowInsetsCompat.Type.ime()
        val i = WindowInsetsCompat.Builder().setInsets(type, Insets.of(0, 0, 0, if (isOpen) 300 else 0)).setVisible(type, isOpen).build()
        ViewCompat.dispatchApplyWindowInsets(activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0), i)
        finger.pass()
    }

    @Test
    fun `back leaves the chat of a task only when the keyboard is closed`() {
        lives()
        opens()
        graph.chats.open(morning.id)
        finger.until("the chat of the task") { graph.talk.chat.value?.memory?.open == morning.id }
        keyboard(true)
        assertThat(activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        keyboard(false)
        assertThat(activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
        activity.onBackPressedDispatcher.onBackPressed()
        finger.until("the general chat") { graph.talk.chat.value?.memory?.open == GENERAL }
    }
}
