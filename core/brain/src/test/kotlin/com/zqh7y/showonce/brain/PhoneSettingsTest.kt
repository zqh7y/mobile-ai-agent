package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Settings where another app gets power over the phone, and what the phone asks by itself. */
class PhoneSettingsTest {
    private val settings = "com.android.settings"

    private fun rule(title: String, build: ScreenBuilder.() -> Int): Rule? {
        var node = -1
        val page = screen(settings, title = title) { node = build() }
        return Guard.press(Look(page), node)
    }

    @Test
    fun `the page of a service is known by what is written on it`() {
        val rule = rule("Evil Helper") {
            val switch = switchRow("Use Evil Helper", checked = false, id = "main_switch_bar")
            text("Full control is appropriate for apps that help you with accessibility needs.")
            switch
        }
        assertWithMessage("the switch").that(rule).isEqualTo(Rule.DANGER_SETTINGS)
        for (title in listOf("Notification access", "Display over other apps", "Usage access", "Доступ к уведомлениям", "Поверх других приложений", "גישה להתראות")) {
            assertWithMessage(title).that(rule(title) { switchRow("Evil Helper", checked = false) }).isEqualTo(Rule.DANGER_SETTINGS)
        }
        assertWithMessage("Allow").that(rule("Evil Helper") { button("Allow") }).isEqualTo(Rule.DANGER_SETTINGS)
    }

    @Test
    fun `ordinary settings stay ours, also on the page that lists the dangerous ones`() {
        val display = rule("Settings") {
            list(id = "all") {
                row { text("Accessibility") }
                row { text("System") }
            }
            button("Display")
        }
        assertWithMessage("Display").that(display).isNull()
        assertWithMessage("Wi-Fi").that(rule("Wi-Fi") { switchRow("Use Wi-Fi", checked = false) }).isNull()
        assertWithMessage("Notifications").that(rule("Chat") { switchRow("Allow notifications", checked = false) }).isNull()
    }

    @Test
    fun `what the phone asks is the user's`() {
        for (owner in listOf("android", "com.android.systemui", settings)) {
            var allow = -1
            val page = screen("com.shop", title = "Shop") {
                button("Next")
                window(WindowKind.APP, owner, box = Box(60, 800, 1_020, 1_600)) {
                    text("Start casting?", id = "alertTitle")
                    allow = button("Start now", id = "button1")
                }
            }
            assertWithMessage(owner).that(Guard.press(Look(page), allow)).isEqualTo(Rule.SYSTEM_DIALOG)
        }
    }
}
