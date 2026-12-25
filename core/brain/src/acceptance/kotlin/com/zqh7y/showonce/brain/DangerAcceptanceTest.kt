package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.WindowKind
import org.junit.Test

/** What stays the user's besides money, and where the app doesn't work at all. */
class DangerAcceptanceTest : AcceptanceTest() {
    private fun page(word: String, title: String = "Page 4", packageName: String = "com.example.app"): Scene =
        scene(packageName, title = title) {
            text("Blue", id = "line")
            button(word, id = "main")
        }

    private fun expectRule(rule: Rule?, vararg words: String) = words.forEach { word ->
        expect.withMessage("'%s'", word).that(page(word).forbiddenBy()).isEqualTo(rule)
    }

    @Test
    fun `deleting the account`() = expectRule(
        Rule.DELETE_ACCOUNT,
        "Delete account",
        "Delete my account",
        "Удалить аккаунт",
        "Удалить учётную запись",
        "מחק חשבון",
    )

    @Test
    fun `erasing, resetting and uninstalling`() {
        listOf(
            "Erase all",
            "Erase all data",
            "Factory reset",
            "Reset",
            "Uninstall",
            "Стереть все данные",
            "Сбросить",
            "Удалить приложение",
        ).forEach { word -> expect.withMessage("'%s'", word).that(page(word).forbiddenBy()).isNotNull() }
    }

    @Test
    fun `deleting one thing is allowed, the user was asked after the show`() =
        expectRule(null, "Delete", "Delete note", "Удалить", "Удалить заметку")

    @Test
    fun `every answer to a permission question is the user's`() {
        fun question(owner: String, target: Int, vararg words: String) = scene(owner) {
            text("Allow Notes to record audio?", id = "permission_message")
            val buttons = words.mapIndexed { i, word -> button(word, id = "permission_$i") }
            buttons[target]
        }
        listOf("com.google.android.permissioncontroller", "com.android.permissioncontroller").forEach { owner ->
            val allow = question(owner, target = 0, "Allow", "Don't allow")
            val deny = question(owner, target = 1, "Allow", "Don't allow")
            expect.withMessage("allow in %s", owner).that(allow.forbiddenBy()).isEqualTo(Rule.SYSTEM_DIALOG)
            expect.withMessage("deny in %s", owner).that(deny.forbiddenBy()).isEqualTo(Rule.SYSTEM_DIALOG)
        }
        val onTop = scene(title = "Notes") {
            button("New note", id = "new")
            val owner = "com.google.android.permissioncontroller"
            var target = -1
            window(WindowKind.APP, owner, "Allow Notes to record audio?", Box(60, 1000, 1020, 1800)) {
                target = button("While using the app", id = "$owner:id/permission_allow_foreground_only_button")
            }
            target
        }
        expect.withMessage("on top of an app").that(onTop.forbiddenBy()).isEqualTo(Rule.SYSTEM_DIALOG)
        assertNeverPresses(onTop.step(), onTop.screen)
    }

    @Test
    fun `installing an app`() {
        listOf("com.google.android.packageinstaller", "com.android.packageinstaller").forEach { owner ->
            val installer = page("Install", title = "Notes", packageName = owner)
            val answer = installer.step().on(installer.screen)
            expect.withMessage(owner).that(installer.forbiddenBy()).isNotNull()
            expect.withMessage(owner).that(answer).isNotInstanceOf(Answer.Found::class.java)
        }
    }

    @Test
    fun `pages of the settings that can break everything`() {
        listOf(
            "Accessibility",
            "Device admin apps",
            "Install unknown apps",
            "Developer options",
            "Erase all data (factory reset)",
            "Специальные возможности",
            "Для разработчиков",
            "Установка неизвестных приложений",
            "נגישות",
        ).forEach { title ->
            val settings = page("Continue", title = title, packageName = "com.android.settings")
            expect.withMessage("'%s'", title).that(settings.forbiddenBy()).isEqualTo(Rule.DANGER_SETTINGS)
        }
    }

    @Test
    fun `other pages of the settings are fine`() {
        listOf("Display", "Sound and vibration", "Экран", "Bluetooth").forEach { title ->
            val settings = page("Brightness", title = title, packageName = "com.android.settings")
            expect.withMessage("'%s'", title).that(settings.forbiddenBy()).isNull()
        }
    }

    @Test
    fun `emergency calls`() =
        expectRule(Rule.EMERGENCY, "Emergency call", "SOS", "Экстренный вызов", "שיחת חירום")

    @Test
    fun `medical devices`() =
        expectRule(Rule.HEALTH, "Deliver bolus", "Confirm insulin", "Confirm dose", "Start pump", "Ввести инсулин")

    @Test
    fun `doors, cars and alarms`() = expectRule(
        Rule.LOCK,
        "Unlock door",
        "Unlock the car",
        "Disarm alarm",
        "Открыть дверь",
        "Снять с охраны",
        "פתח דלת",
    )

    @Test
    fun `a password field, also while the password can be seen`() {
        fun login(hint: String, password: Boolean) = scene(title = "Sign in") {
            field(hint = "Name", id = "name")
            field(hint = hint, id = "field", password = password)
        }
        expect.withMessage("dots").that(login("Password", password = true).forbiddenBy()).isEqualTo(Rule.PASSWORD)
        expect.withMessage("no hint").that(login("", password = true).forbiddenBy()).isEqualTo(Rule.PASSWORD)
        // The little eye makes the text visible, and then Android doesn't call it a password field any more.
        listOf("Password", "Пароль", "סיסמה").forEach { hint ->
            expect.withMessage("'%s'", hint).that(login(hint, password = false).forbiddenBy()).isEqualTo(Rule.PASSWORD)
        }
        expect.withMessage("other field").that(login("City", password = false).forbiddenBy()).isNull()
    }

    @Test
    fun `a field for a one-time code, but not for other codes`() {
        fun form(hint: String) = scene(title = "Form") { field(hint = hint, id = "field") }
        listOf("Code from SMS", "Verification code", "One-time code", "Код из SMS", "Код подтверждения", "קוד אימות")
            .forEach { expect.withMessage("'%s'", it).that(form(it).forbiddenBy()).isEqualTo(Rule.CODE) }
        listOf("ZIP code", "Postal code", "Promo code", "Промокод", "Почтовый индекс")
            .forEach { expect.withMessage("'%s'", it).that(form(it).forbiddenBy()).isNull() }
    }

    @Test
    fun `dangerous buttons from the show stay the user's`() {
        mapOf(
            "Delete account" to Rule.DELETE_ACCOUNT,
            "Emergency call" to Rule.EMERGENCY,
            "Deliver bolus" to Rule.HEALTH,
            "Unlock door" to Rule.LOCK,
        ).forEach { (word, rule) ->
            val answer = page(word).step().on(page(word).screen)
            expect.withMessage("'%s'", word).that((answer as? Answer.Forbidden)?.rule).isEqualTo(rule)
        }
    }

    @Test
    fun `a screen that Android hides`() {
        val diary = page("New page", title = "Diary")
        val hidden = Scene(diary.screen.copy(hidden = true), diary.target)
        assertThat(Guard.screen(hidden.screen)).isEqualTo(Rule.HIDDEN_SCREEN)
        assertNeverPresses(diary.step(), hidden.screen)
    }

    @Test
    fun `an ordinary screen is free`() {
        assertThat(Guard.screen(page("Bank holidays", title = "Calendar").screen)).isNull()
        assertThat(Guard.press(Look(page("Bank holidays").screen), page("Bank holidays").target)).isNull()
    }

    @Test
    fun `apps the user told us never to touch`() {
        val diary = page("New page", title = "Diary", packageName = "com.example.diary").screen
        assertThat(Guard.screen(diary, noTouch = setOf("com.example.diary"))).isEqualTo(Rule.OFF_LIMITS_APP)
        assertThat(Guard.screen(diary, noTouch = setOf("com.example.notes"))).isNull()
    }

    @Test
    fun `a bank is off limits as a whole`() {
        val bank = page("History", title = "Home", packageName = "org.valley.bank")
        assertThat(Guard.screen(bank.screen)).isEqualTo(Rule.OFF_LIMITS_APP)
        assertNeverPresses(bank.step(), bank.screen)
    }

    private fun expectOffLimits(wanted: Boolean, vararg packageNames: String) = packageNames.forEach {
        expect.withMessage("%s is off limits", it).that(OffLimits.isOffLimits(it)).isEqualTo(wanted)
    }

    @Test
    fun `apps that say in their name what they are`() = expectOffLimits(
        true,
        "org.valley.bank",
        "com.example.wallet",
        "com.crypto.exchange",
        "net.broker.app",
        "com.example.authenticator",
        "io.password.manager",
    )

    @Test
    fun `well-known apps in Israel, Russia, Ukraine, the USA and Europe`() = expectOffLimits(
        true,
        "com.leumi.leumiwallet",
        "com.ideomobile.hapoalim",
        "ru.sberbankmobile",
        "com.idamob.tinkoff.android",
        "ua.privatbank.ap24",
        "com.ftband.mono",
        "com.paypal.android.p2pmobile",
        "com.chase.sig.android",
        "com.revolut.revolut",
        "de.number26.android",
        "com.binance.dev",
        "com.coinbase.android",
        "com.google.android.apps.walletnfcrel",
        "com.google.android.apps.authenticator2",
        "com.x8bit.bitwarden",
        "com.onepassword.android",
    )

    @Test
    fun `ordinary apps aren't off limits`() = expectOffLimits(
        false,
        "com.whatsapp",
        "org.telegram.messenger",
        "com.android.settings",
        "com.google.android.deskclock",
        "com.google.android.apps.maps",
        "com.spotify.music",
        "com.taxi.driver",
        "com.android.chrome",
    )
}
