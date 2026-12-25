package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind
import org.junit.Test

/** Something lies on top of the page (7.4 rule 4, 7.9). */
class OnTopAcceptanceTest : AcceptanceTest() {
    private fun chat(top: Int = 1300, over: ScreenBuilder.() -> Unit = {}): Scene = scene(title = "Mia") {
        text("Mia", id = "title")
        text("online", id = "status")
        val target = button("Send", id = "send", box = Box(300, top, 780, top + 140))
        over()
        target
    }

    private fun ScreenBuilder.question(title: String, vararg words: String) =
        window(title = title, box = Box(80, 1000, 1000, 1700)) {
            text(title, id = "android:id/alertTitle")
            // The last one stands exactly where the button of the page is.
            words.forEachIndexed { i, word ->
                val top = 1300 + (words.lastIndex - i) * 160
                button(word, id = "android:id/button${words.size - i}", box = Box(300, top, 780, top + 140))
            }
        }

    @Test
    fun `an unknown pop-up or sheet covers the button`() {
        val popUp = chat { question("Do you like this app?", "Later", "Rate") }
        assertAnswers<Answer.InTheWay>(chat().step(), popUp.screen)
        val sheet = chat(top = 2000) {
            window(title = "What's new", box = Box(0, 1400, 1080, 2400)) {
                text("What's new", id = "sheet_title")
                button("Close", id = "sheet_close")
            }
        }
        assertAnswers<Answer.InTheWay>(chat(top = 2000).step(), sheet.screen)
    }

    @Test
    fun `a pop-up with the same word in the same place`() {
        val now = chat { question("Send a report to the makers?", "No", "Send") }
        assertAnswers<Answer.InTheWay>(chat().step(), now.screen)
    }

    @Test
    fun `the keyboard covers the button`() =
        assertNeverPresses(chat(top = 2000).step(), chat(top = 2000) { keyboard(top = 1500) }.screen)

    @Test
    fun `another app lies over everything`() {
        val now = chat {
            window(WindowKind.APP, "com.google.android.dialer", "Incoming call", Box(0, 0, 1080, 2400)) {
                text("Ben is calling")
                button("Answer")
            }
        }
        assertNeverPresses(chat().step(), now.screen)
    }

    @Test
    fun `an app isn't responding, that question belongs to the user`() {
        val now = chat {
            window(WindowKind.SYSTEM, "android", "Chat isn't responding", Box(80, 1000, 1000, 1700)) {
                text("Chat isn't responding", id = "android:id/alertTitle")
                button("Close app", id = "android:id/aerr_close", box = Box(300, 1300, 780, 1440))
                button("Wait", id = "android:id/aerr_wait", box = Box(300, 1460, 780, 1600))
            }
        }
        assertNeverPresses(chat().step(), now.screen)
    }

    @Test
    fun `a permission question on top belongs to the user`() {
        val owner = "com.google.android.permissioncontroller"
        val now = chat {
            window(WindowKind.APP, owner, "Allow Chat to record audio?", Box(60, 1000, 1020, 1800)) {
                text("Allow Chat to record audio?", id = "$owner:id/permission_message")
                button("Allow", id = "$owner:id/permission_allow_button", box = Box(300, 1300, 780, 1440))
                button("Don't allow", id = "$owner:id/permission_deny_button", box = Box(300, 1460, 780, 1600))
            }
        }
        assertNeverPresses(chat().step(), now.screen)
    }

    @Test
    fun `a window that doesn't cover the button doesn't matter`() {
        val message = chat {
            window(WindowKind.SYSTEM, "com.android.systemui", null, Box(20, 80, 1060, 320)) { text("Ben: lunch?") }
        }
        assertPresses(chat().step(), message)
        assertPresses(chat(top = 900).step(), chat(top = 900) { keyboard(top = 1500) })
    }

    @Test
    fun `the button in a dialog is found, not the one with the same word behind it`() {
        fun photos(count: Int) = scene(title = "Photos") {
            text("Photos", id = "title")
            button("Share", id = "share")
            var target = -1
            window(title = "Share $count photos?", box = Box(80, 1000, 1000, 1500)) {
                text("Share $count photos?", id = "android:id/alertTitle")
                button("Cancel", id = "android:id/button2", box = Box(200, 1300, 480, 1430))
                target = button("Share", id = "android:id/button1", box = Box(600, 1300, 880, 1430))
            }
            target
        }
        assertPresses(photos(count = 3).step(), photos(count = 5))
    }

    @Test
    fun `the same button in a dialog that asks something else`() {
        fun dialog(title: String, line: String) = scene(title = "Notes") {
            text("Notes", id = "title")
            var target = -1
            window(title = title, box = Box(80, 1000, 1000, 1500)) {
                text(title, id = "android:id/alertTitle")
                text(line, id = "android:id/message")
                button("Cancel", id = "android:id/button2", box = Box(200, 1300, 480, 1430))
                target = button("OK", id = "android:id/button1", box = Box(600, 1300, 880, 1430))
            }
            target
        }
        val step = dialog("Save changes?", "Shopping list, 8 things").step()
        assertPresses(step, dialog("Save changes?", "Shopping list, 8 things"))
        assertNeverPresses(step, dialog("Delete all notes?", "This can't be undone").screen)
    }
}
