package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/**
 * Only what the user does with his finger is a step (section 6.2). Questions of the system, calls, other apps that come
 * up by themselves and pages that nobody may watch leave nothing behind (sections 3.3 and 9.1).
 */
class OnlyTheUserAcceptanceTest : WatchAcceptanceTest() {
    private var add = 0
    private var link = 0
    private val list = screen(APP, title = "Notes") {
        text("All notes")
        add = button("New note", id = "add")
        link = button("Open the map", id = "map")
        text("Shopping list")
        text("Things to fix")
    }
    private val editor = screen(APP, title = "New note") {
        text("Write something")
        field("Title", id = "title")
        button("Save", id = "save")
        text("Pinned")
        text("Colour")
    }
    private var way = 0
    private val map = screen(OTHER, title = "Map") {
        text("You are here")
        text("Herzl street")
        way = button("Directions", id = "go")
    }
    private var allow = 0
    private val question = screen(PERMISSIONS, title = "Permissions") {
        text("Allow Example to send you notifications?")
        allow = button("Allow", id = "permission_allow_button")
        button("Don't allow", id = "permission_deny_button")
    }

    @Test
    fun `a permission question right after an app was opened`() {
        val seenBefore = show {
            finger(list)
            see(question, 900)
            press(allow, list)
            press(add, editor)
        }
        expect.withMessage("the app was there first").that(seenBefore.line()).isEqualTo("open($APP) press(New note)")
        val atOnce = show {
            finger(question)
            press(allow, list)
            press(add, editor)
        }
        expect.withMessage("the question was there first").that(atOnce.line()).isEqualTo("open($APP) press(New note)")
    }

    @Test
    fun `a permission question that comes late after a press`() {
        val s = show {
            finger(list)
            press(add, editor)
            see(question, 6_000)
            press(allow, editor)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(New note)")
    }

    @Test
    fun `an app that comes up by itself wasn't opened by the user`() {
        val calling = screen("com.google.android.dialer", title = "Incoming call") {
            text("Mom")
            button("Answer")
            button("Decline")
        }
        val s = show {
            finger(list)
            press(add, editor)
            see(calling, 20_000)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(New note)")
    }

    @Test
    fun `a press that leads to another app doesn't open that app once more`() {
        val s = show {
            finger(list)
            press(link, map)
        }
        expect.that(s.line()).isEqualTo("open($APP) press(Open the map)")
        // For a moment the system is in front, like it often is between two apps.
        val slow = show {
            finger(list)
            press(link, screen("com.android.systemui") { text(" ") })
            see(map)
        }
        expect.withMessage("over a page of the system").that(slow.line()).isEqualTo("open($APP) press(Open the map)")
    }

    @Test
    fun `the way back from another app doesn't open the first one once more`() {
        val s = show {
            finger(list)
            press(link, map)
            press(way, map.copy(title = "Directions"))
            key(Key.BACK)
            see(list)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(Open the map) press(Directions) back")
    }

    private var other = 0
    private var send = 0

    /** Two apps side by side. The upper one had the last finger. */
    private fun split(below: String, name: String): Screen = screen(APP, title = "Chat") {
        text("Anna", box = Box(180, 90, 700, 160))
        send = button("Say hello", id = "hello", box = Box(40, 900, 500, 1_030))
        window(WindowKind.APP, below, "Below", Box(0, 1_210, 1_080, 2_400)) {
            text("Overview", box = Box(40, 1_260, 500, 1_330))
            other = button(name, box = Box(40, 1_700, 500, 1_830))
        }
    }.let { s -> s.copy(windows = s.windows.mapIndexed { i, w -> if (i == 0) w.copy(box = Box(0, 0, 1_080, 1_190)) else w }) }

    private fun front(s: Screen, app: String): Screen =
        s.copy(packageName = app, title = "Below", windows = s.windows.map { it.copy(active = it.packageName == app) })

    @Test
    fun `nothing of a bank beside another app is written down`() {
        val bank = "com.example.mybank"
        val both = split(bank, "Accounts")
        val told = show {
            finger(both)
            press(send, both)
            press(other, front(both, bank), app = bank)
        }
        expect.withMessage("watching stops").that(told.stopped).isTrue()
        expect.withMessage("told by the app").that(told.line()).isEqualTo("open($APP) press(Say hello)")
        val glass = show(hiding = setOf(APP)) {
            finger(both)
            touch(270, 1_760, front(both, bank))
        }
        expect.withMessage("on the glass").that(glass.line()).isEqualTo("open($APP)")
    }

    @Test
    fun `a press that opens the bank isn't kept`() {
        val bank = screen("com.example.mybank", title = "My bank") { text("Your money") }
        val s = show {
            finger(list)
            press(link, bank)
        }
        assertThat(s.stopped).isTrue()
        // What was done before stays. The press alone would open the bank in every run.
        assertThat(s.line()).isEqualTo("open($APP)")
    }

    @Test
    fun `two apps side by side, and a press in each of them`() {
        val both = split(OTHER, "Next song")
        val s = show {
            finger(both)
            press(send, both)
            press(other, front(both, OTHER), app = OTHER)
        }
        val steps = s.steps()
        assertThat(steps.filter { it.kind == StepKind.PRESS }.map { it.mark?.name to it.mark?.packageName })
            .containsExactly("Say hello" to APP, "Next song" to OTHER).inOrder()
    }

    private var row = 0
    private fun sound(quiet: Boolean) = screen("com.android.settings", title = "Sound") {
        text("Volume")
        row = switchRow("Do not disturb", checked = quiet, id = "dnd")
        text("Ringtone")
        text("Vibration")
    }

    @Test
    fun `what happens long after the last press doesn't change it`() {
        val s = show {
            finger(sound(false))
            press(row, sound(true))
            // The hour is over, and the phone turns it off by itself. Or the user did it himself in a pause.
            see(sound(false), 90_000)
        }
        assertThat(s.line()).isEqualTo("open(com.android.settings) switch(Do not disturb=true)")
    }

    @Test
    fun `a turned phone, a dark theme and a keyboard that comes and goes are not steps`() {
        val wide = screen(APP, title = "New note", width = 2_400, height = 1_080) {
            text("Write something")
            field("Title", id = "title")
            button("Save", id = "save")
            text("Pinned")
            text("Colour")
        }
        val withKeyboard = screen(APP, title = "New note") {
            text("Write something")
            field("Title", id = "title")
            button("Save", id = "save")
            text("Pinned")
            text("Colour")
            keyboard()
        }
        val s = show {
            finger(list)
            press(add, editor)
            see(wide, 3_000)
            see(editor, 3_000)
            see(withKeyboard, 3_000)
            see(editor, 3_000)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(New note)")
        assertThat(s.orders).doesNotContain(Order.Missed)
    }

    @Test
    fun `our own app is never written down`() {
        val own = screen("com.own", title = "Show once") { button("Done") }
        val s = show {
            finger(list)
            press(add, editor)
            see(own)
            press(0, own, app = "com.own")
            see(editor)
        }
        assertThat(s.line()).isEqualTo("open($APP) press(New note)")
    }
}
