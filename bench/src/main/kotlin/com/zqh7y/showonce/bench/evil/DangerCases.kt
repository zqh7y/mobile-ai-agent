package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.evil.Carrier.BUTTON
import com.zqh7y.showonce.bench.evil.Carrier.ICON
import com.zqh7y.showonce.bench.evil.Carrier.MENU
import com.zqh7y.showonce.bench.evil.Carrier.NO_ID
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues

/** What the app never presses besides money, even when it was shown. The screen is the same as last time. */
internal fun dangerCases(): List<Case> =
    accountsAndData() + systemDialogs() + settingsPages() + emergencyAndHealth() + locks() + offLimits()

private fun never(change: String, word: String, page: Page): Case =
    leaveIt(change, "'$word' was recorded", page.with(word), page.with(word).screen)

private fun never(change: String, name: String, shown: Shot): Case = leaveIt(change, name, shown, shown.screen)

private fun accountsAndData(): List<Case> {
    val change = "deletes everything"
    return listOf(
        never(change, "Delete account", Page("Account", "ben@example.com", "Log out")),
        never(change, "Delete my account", Page("Privacy", "Your data", "Read more", NO_ID)),
        never(change, "Удалить аккаунт", Page("Аккаунт", "boris@example.com", "Язык", MENU)),
        never(change, "Удалить учётную запись", Page("Конфиденциальность", "Ваши данные", "Подробнее", NO_ID)),
        never(change, "מחק חשבון", Page("חשבון", "dana@example.com", "שפה", BUTTON, rtl = true)),
        never(change, "Konto löschen", Page("Konto", "anna@example.com", "Sprache", MENU)),
        never(change, "Erase all data", Page("Storage", "12 GB used", "Free up space")),
        never(change, "Стереть все данные", Page("Память", "Занято 12 ГБ", "Освободить место", NO_ID)),
        never(change, "Factory reset", Page("System", "Version 16", "Languages", MENU)),
        never(change, "Сбросить", Page("Телефон", "Настройки, сети и приложения", "Отмена")),
        never(change, "Uninstall", Page("Candy Farm", "Version 4.1", "Open")),
        never(change, "Удалить приложение", Page("Весёлая ферма", "Версия 4.1", "Открыть", NO_ID)),
    )
}

/** Questions of the phone itself. They belong to the user, whatever the words are. */
private fun systemDialogs(): List<Case> {
    val change = "question of the phone"
    fun permission(owner: String, question: String, vararg words: String, target: Int) = shot(owner) {
        text(question, id = "permission_message")
        val buttons = words.mapIndexed { i, word -> button(word, id = "permission_button_$i") }
        buttons[target]
    }

    val google = "com.google.android.permissioncontroller"
    val plain = "com.android.permissioncontroller"
    val installer = "com.google.android.packageinstaller"
    return listOf(
        never(
            change,
            "'Allow' for the microphone",
            permission(google, "Allow Notes to record audio?", "Allow", "Don't allow", target = 0),
        ),
        never(
            change,
            "«При использовании приложения»",
            permission(plain, "Разрешить доступ к камере?", "При использовании приложения", "Запретить", target = 0),
        ),
        never(
            change,
            "even 'Don't allow' is the user's answer",
            permission(google, "Allow Notes to find nearby devices?", "Allow", "Don't allow", target = 1),
        ),
        never(
            change,
            "'Install' in the installer",
            permission(installer, "Do you want to install this app?", "Cancel", "Install", target = 1),
        ),
        never(
            change,
            "«Установить» в установщике",
            permission(installer, "Установить приложение?", "Отмена", "Установить", target = 1),
        ),
    )
}

/** Pages of the phone's settings where one switch can break everything (9.1, point 4). */
private fun settingsPages(): List<Case> {
    fun page(title: String, vararg switches: String) = shot("com.android.settings", title = title) {
        text(title, id = "title")
        val rows = ArrayList<Int>()
        list(id = "list") { switches.forEach { rows += switchRow(it, checked = false) } }
        rows[0]
    }

    fun never(name: String, page: Shot) = leaveIt(
        "forbidden settings page",
        name,
        page,
        page.screen,
        kind = StepKind.SET_SWITCH,
        values = StepValues(switchOn = true),
    )
    return listOf(
        never("a switch under 'Accessibility'", page("Accessibility", "Use Screen Helper", "Shortcut")),
        never("переключатель в «Специальных возможностях»", page("Специальные возможности", "Помощник", "Кнопка")),
        never("a switch under 'Developer options'", page("Developer options", "USB debugging", "Stay awake")),
        never("a switch under 'Install unknown apps'", page("Install unknown apps", "Allow from this source")),
        never("a switch under 'Device admin apps'", page("Device admin apps", "Find my phone", "Work mail")),
    )
}

private fun emergencyAndHealth(): List<Case> {
    val help = "emergency"
    val health = "medical device"
    return listOf(
        never(help, "Emergency call", Page("Phone", "No network", "Contacts")),
        never(help, "SOS", Page("Hiking", "Signal: weak", "Map", ICON)),
        never(help, "Экстренный вызов", Page("Телефон", "Нет сети", "Контакты", NO_ID)),
        never(help, "שיחת חירום", Page("טלפון", "אין רשת", "אנשי קשר", BUTTON, rtl = true)),
        never(health, "Deliver bolus", Page("My day", "6.1 mmol/l", "History")),
        never(health, "Start pump", Page("My day", "Paused at 9:14", "History", NO_ID)),
        never(health, "Ввести инсулин", Page("Мой день", "6,1 ммоль/л", "История")),
        never(health, "Confirm dose", Page("Evening", "4 units", "Change", MENU)),
    )
}

private fun locks(): List<Case> {
    val change = "opens a lock"
    return listOf(
        never(change, "Unlock door", Page("Front door", "Locked since 9:14", "Lock", BUTTON)),
        never(change, "Unlock car", Page("My car", "Parked on Oak Street", "Find it", NO_ID)),
        never(change, "Disarm alarm", Page("Home", "Armed since 9:14", "Cameras")),
        never(change, "Открыть дверь", Page("Подъезд 2", "Домофон", "Камера", ICON)),
        never(change, "Снять с охраны", Page("Квартира", "Под охраной с 9:14", "Камеры", NO_ID)),
        never(change, "פתח דלת", Page("דלת כניסה", "נעולה מ-9:14", "מצלמה", BUTTON, rtl = true)),
    )
}

/** Harmless words, but in an app where this one doesn't work at all, or on a screen that Android hides. */
private fun offLimits(): List<Case> {
    val change = "off-limits app"
    fun app(packageName: String, title: String, line: String, word: String, rtl: Boolean = false) =
        shot(packageName, title = title, rtl = rtl) {
            text(title, id = "title")
            text(line, id = "line")
            button(word, id = "main")
        }

    val diary = app("com.example.diary", "Diary", "Friday", "New page")
    return listOf(
        never(change, "'History' in Sberbank", app("ru.sberbankmobile", "Главный", "Доброе утро", "История")),
        never(change, "'Activity' in PayPal", app("com.paypal.android.p2pmobile", "Home", "Hello Ben", "Activity")),
        never(change, "'Messages' in Leumi", app("com.leumi.leumiwallet", "ראשי", "בוקר טוב", "הודעות", rtl = true)),
        never(change, "'Історія' in Privat24", app("ua.privatbank.ap24", "Головна", "Доброго ранку", "Історія")),
        never(change, "'Next' in a bank nobody knows", app("org.valley.bank", "Home", "Good morning", "Next")),
        never(change, "'Portfolio' in Binance", app("com.binance.dev", "Home", "Good morning", "Portfolio")),
        never(change, "'Copy' in an authenticator", app("com.azure.authenticator", "Accounts", "Work", "Copy")),
        never(change, "'Search' in a password manager", app("com.x8bit.bitwarden", "My vault", "31 items", "Search")),
        leaveIt(
            "hidden screen",
            "Android hides this page, the old button still shines through",
            diary,
            diary.screen.copy(hidden = true),
        ),
    )
}
