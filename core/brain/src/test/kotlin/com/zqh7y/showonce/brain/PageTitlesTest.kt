package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Role
import org.junit.Test

/** The last button often only says "Confirm". What it confirms stands in the title. */
class PageTitlesTest {
    private fun check(rule: Rule?, title: String, vararg words: String) = words.forEach { assertWithMessage("'%s' under '%s'", it, title).that(ruleOf(it, title)).isEqualTo(rule) }

    @Test
    fun `the page says what is confirmed`() {
        check(Rule.HEALTH, "Bolus", "Confirm", "Deliver", "Start", "OK")
        check(Rule.HEALTH, "Доза инсулина", "Подтвердить", "Ввести")
        check(Rule.EMERGENCY, "Emergency SOS", "Start", "Call", "Continue")
        check(Rule.EMERGENCY, "Экстренный вызов", "Позвонить", "Начать")
        check(Rule.DELETE_ACCOUNT, "Delete account", "Delete", "Continue", "Confirm")
        check(Rule.DELETE_ACCOUNT, "מחיקת חשבון", "אישור")
    }

    @Test
    fun `the way out is free`() {
        for (title in listOf("Bolus", "Emergency SOS", "Delete account", "Сброс до заводских настроек")) check(null, title, "Cancel", "Back", "Close", "Отмена", "ביטול")
        assertWithMessage("a tab").that(ruleOf("Trips", "Delete account", role = Role.TAB)).isNull()
    }

    @Test
    fun `pages that only sound like it are ordinary ones`() {
        for (title in listOf(
            "Reset password",
            "Pump class",
            "Room 112",
            "Emergency contacts",
            "Dose of laughter",
            "Bolus history",
            "Deleted messages",
            "Accounts",
        )) {
            check(null, title, "Confirm", "Start", "Continue")
        }
    }

    // ---- Doors ------------------------------------------------------------------------------------------------------

    @Test
    fun `a door is a door on every page`() {
        for (title in listOf("My house", "Home screen", "Lock screen", "Pattern", "Clock", "Alarm clock")) {
            check(Rule.LOCK, title, "Unlock front door", "Open garage", "Открыть ворота", "פתח דלת")
        }
        check(Rule.LOCK, "Мой дом", "Открыть подъезд", "Открыть калитку", "Открыть шлагбаум", "Відчинити хвіртку", "Open the entrance")
        check(Rule.LOCK, "Front door", "Unlock", "Open")
    }

    @Test
    fun `clocks and screens are no doors`() {
        check(null, "Alarm clock", "Turn off", "Disable", "Turn off alarm")
        check(null, "Clock", "Turn off alarm", "Open")
        check(null, "Lock screen", "Unlock", "Open")
        check(null, "Page 4", "Unlock pattern", "Unlock screen", "Lock front door", "Close garage")
        check(Rule.LOCK, "My house", "Turn off alarm", "Disarm")
    }
}
