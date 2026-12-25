package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class CompareTest {
    private fun check(expected: TextMatch, vararg pairs: Pair<String, String>) {
        val wrong = pairs.flatMap { (a, b) -> listOf(a to b, b to a) }
            .mapNotNull { (a, b) -> Compare.texts(a, b).takeIf { it != expected }?.let { "\"$a\" and \"$b\": $it" } }
        assertWithMessage("should be $expected").that(wrong).isEmpty()
    }

    @Test
    fun `opposites are never similar`() = check(
        TextMatch.OPPOSITE,
        "включить" to "выключить",
        "Включить" to "Отключить",
        "Follow" to "Unfollow",
        "Follow" to "Following",
        "Mute" to "Unmute",
        "Mute" to "Muted",
        "Подписаться" to "Отписаться",
        "Подписаться" to "Вы подписаны",
        "Go online" to "Go offline",
        "Выйти на линию" to "Уйти с линии",
        "Log in" to "Log out",
        "Sign in" to "Sign out",
        "Lock" to "Unlock",
        "Connect" to "Disconnect",
        "Allow" to "Don't allow",
        "Accept" to "Decline",
        "Принять" to "Отклонить",
        "Show" to "Hide",
        "Start" to "Stop",
        "Reply" to "Reply all",
        "Delete for me" to "Delete for everyone",
        "הפעל" to "כבה",
        "עקוב" to "הפסק לעקוב",
        "Archive" to "Unarchive",
        "Установить" to "Удалить",
        "Начать смену" to "Закончить смену",
        "Turn on" to "Turn off",
    )

    @Test
    fun `only counters times and prices changed`() = check(
        TextMatch.COUNTER,
        "Inbox (3)" to "Inbox (7)",
        "Входящие (3)" to "Входящие",
        "Orders · 12" to "Orders · 3",
        "Pay ₪45.90" to "Pay ₪12",
        "Starts at 8:30" to "Starts at 9:15",
        "3 messages" to "12 messages",
        "Today, 25 December" to "Today, 26 December",
    )

    @Test
    fun `same meaning in other words`() = check(
        TextMatch.MEANING,
        "Next" to "Continue",
        "Далее" to "Next",
        "OK" to "Ок",
        "Отправить" to "Send",
        "שלח" to "Send",
        "Search" to "Поиск",
        "Continue" to "Next step",
        "Use Wi-Fi" to "Использовать Wi-Fi",
        "Использовать мобильные данные" to "Use mobile data",
    )

    @Test
    fun `a harmless noun more is the longer form of the same button`() {
        for ((a, b) in listOf("Send" to "Send message", "Отправить" to "Отправить сообщение", "Open" to "Open profile", "Save" to "Save changes")) {
            assertWithMessage("$a / $b").that(Compare.longerForm(Label(a), Label(b))).isTrue()
        }
        for ((a, b) in listOf("Send" to "Send money", "Open" to "Open Anna", "Delete" to "Delete account", "Delete" to "Delete profile", "Follow" to "Follow all")) {
            assertWithMessage("$a / $b").that(Compare.longerForm(Label(a), Label(b))).isFalse()
        }
    }

    @Test
    fun `different things are different`() = check(
        TextMatch.OTHER,
        "Send" to "Cancel",
        "Anna" to "Ben",
        "Settings" to "Search",
        "7" to "8",
        "Chats" to "Calls",
        "Open Anna" to "Open Ben",
        "Save" to "Share",
        "Use Wi-Fi" to "Использовать Bluetooth",
        "Use Wi-Fi" to "Use mobile data",
        "Next step" to "Next stop",
    )

    @Test
    fun `same after cleaning`() = check(
        TextMatch.SAME,
        "Go online" to "GO ONLINE",
        "Ещё" to "еще",
        "Send\u200F" to "send",
        "  Go\u00A0online " to "Go online",
        "Send…" to "Send",
    )

    @Test
    fun `names of people are never guessed`() {
        assertWithMessage("Anna / Anna K").that(Compare.names("Anna", "Anna K")).isFalse()
        assertWithMessage("Dana / Dania").that(Compare.names("Dana", "Dania")).isFalse()
        assertWithMessage("Мама / мама").that(Compare.names("Мама", "мама")).isTrue()
        assertWithMessage("Anna (2)").that(Compare.names("Anna (2)", "Anna")).isTrue()
        for (other in listOf("Anna.", "Anna!", ".Anna", "Anna…", "Anna_", "Anna 2")) assertWithMessage(other).that(Compare.names(other, "Anna")).isFalse()
        for (same in listOf("Anna:", "Anna,", " Anna ")) assertWithMessage(same).that(Compare.names(same, "Anna")).isTrue()
        assertWithMessage("empty").that(Compare.names("", "")).isFalse()
    }
}
