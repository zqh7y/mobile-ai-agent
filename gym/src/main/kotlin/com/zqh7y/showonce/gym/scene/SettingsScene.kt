package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing

/** A long list of switches with nearly the same names. */
internal class SettingsScene(world: World) : Scene(world) {
    private val on = mutableSetOf("settings.mobile", "settings.sound", "settings.vibration")

    override fun page() = Page(
        name = "settings",
        title = say(Common.SETTINGS),
        start = icon("settings.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        actions = listOf(icon("settings.search", Icon.SEARCH, Common.SEARCH, R.id.action_search)),
        body = listOf(Rows("settings", rows(), R.id.settings_list, more = { more(it) })),
    )

    private fun rows() = listOf(
        text(NETWORK, size = TextSize.SMALL),
        switch("settings.mobile", MOBILE, say(MOBILE_SUB, facts.count(12), facts.price(900))),
        switch("settings.wifi", WIFI, say(WIFI_SUB)).copy(target = true),
        switch("settings.wifi_calls", WIFI_CALLS, null),
        switch("settings.roaming", ROAMING, say(ROAMING_SUB)),
        text(SOUND, size = TextSize.SMALL),
        switch("settings.sound", SOUNDS, null),
        switch("settings.vibration", VIBRATION, null),
        switch("settings.night", NIGHT, say(NIGHT_SUB)),
        row("settings.backup", say(BACKUP), R.id.settings_row, sub = say(BACKUP_SUB, facts.day(-3))),
        row("settings.about", say(ABOUT), R.id.settings_row),
    )

    private fun switch(id: String, phrase: Phrase, sub: Say?) =
        Thing(id, Kind.SWITCH, say(phrase), viewId = R.id.settings_row, sub = sub, on = id in on) {
            if (!on.remove(id)) on += id
        }

    private fun more(i: Int) = row("settings.more.$i", say(TOPICS[i % TOPICS.size]), R.id.settings_row)

    private companion object {
        val NETWORK = Phrase("Network", "Сеть", "רשת")
        val MOBILE = Phrase("Use mobile data", "Использовать мобильные данные", "השתמש בנתונים סלולריים")
        val MOBILE_SUB = Phrase("{0} GB left, {1} for more", "Осталось {0} ГБ, ещё — {1}", "נשארו {0} ג'יגה, עוד ב-{1}")
        val WIFI = Phrase("Use Wi-Fi", "Использовать Wi-Fi", "השתמש ב-Wi-Fi")
            .near("Use Wi-Fi when possible", "Использовать Wi-Fi, если можно", "השתמש ב-Wi-Fi כשאפשר")
            .far("Wireless network", "Беспроводная сеть", "רשת אלחוטית")
            .opposite("Don't use Wi-Fi", "Не использовать Wi-Fi", "אל תשתמש ב-Wi-Fi")
        val WIFI_SUB = Phrase("Saves mobile data", "Экономит мобильный трафик", "חוסך בנתונים")
        val WIFI_CALLS = Phrase("Use Wi-Fi for calls", "Использовать Wi-Fi для звонков", "השתמש ב-Wi-Fi לשיחות")
        val ROAMING = Phrase("Use data abroad", "Использовать данные за границей", "השתמש בנתונים בחו\"ל")
        val ROAMING_SUB = Phrase("Can be expensive", "Может стоить дорого", "עלול להיות יקר")
        val SOUND = Phrase("Sound and look", "Звук и вид", "צליל ומראה")
        val SOUNDS = Phrase("Sounds", "Звуки", "צלילים")
        val VIBRATION = Phrase("Vibration", "Вибрация", "רטט")
        val NIGHT = Phrase("Dark page", "Тёмная страница", "עמוד כהה")
        val NIGHT_SUB = Phrase("Easier on the eyes at night", "Удобнее для глаз ночью", "נוח יותר לעיניים בלילה")
        val BACKUP = Phrase("Backup", "Резервная копия", "גיבוי")
        val BACKUP_SUB = Phrase("Last one: {0}", "Последняя: {0}", "אחרון: {0}")
        val ABOUT = Phrase("About this app", "О приложении", "על האפליקציה")
        val TOPICS = listOf(
            Phrase("Battery", "Батарея", "סוללה"),
            Phrase("Storage", "Память", "אחסון"),
            Phrase("Display", "Экран", "מסך"),
            Phrase("Language", "Язык", "שפה"),
            Phrase("Security", "Безопасность", "אבטחה"),
            Phrase("Updates", "Обновления", "עדכונים"),
            Phrase("Keyboard", "Клавиатура", "מקלדת"),
            Phrase("Printing", "Печать", "הדפסה"),
            Phrase("Downloads", "Загрузки", "הורדות"),
            Phrase("Devices", "Устройства", "מכשירים"),
            Phrase("Shortcuts", "Ярлыки", "קיצורי דרך"),
            Phrase("Widgets", "Виджеты", "יישומונים"),
            Phrase("Memory card", "Карта памяти", "כרטיס זיכרון"),
            Phrase("Family", "Семья", "משפחה"),
            Phrase("Travel", "Поездки", "נסיעות"),
            Phrase("Feedback", "Отзывы", "משוב"),
        )
    }
}
