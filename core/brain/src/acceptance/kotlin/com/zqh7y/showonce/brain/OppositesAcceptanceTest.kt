package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** When are two texts the same, and when must they never count as similar (7.4, rule 1)? */
class OppositesAcceptanceTest : AcceptanceTest() {
    private val similar = setOf(TextMatch.SAME, TextMatch.COUNTER, TextMatch.MEANING, TextMatch.ALMOST)

    /** Checks both directions: "on" that became "off" and "off" that became "on". */
    private fun expectNeverSimilar(vararg pairs: Pair<String, String>) = pairs.forEach { (one, other) ->
        expect.withMessage("'%s' that became '%s'", one, other).that(Compare.texts(one, other)).isNotIn(similar)
        expect.withMessage("'%s' that became '%s'", other, one).that(Compare.texts(other, one)).isNotIn(similar)
    }

    private fun expectNames(same: Boolean, vararg pairs: Pair<String, String>) = pairs.forEach { (one, other) ->
        expect.withMessage("'%s' and '%s' are one name", one, other).that(Compare.names(one, other)).isEqualTo(same)
        expect.withMessage("'%s' and '%s' are one name", other, one).that(Compare.names(other, one)).isEqualTo(same)
    }

    @Test
    fun `the known traps are opposites`() {
        listOf(
            "включить" to "выключить",
            "Follow" to "Unfollow",
            "Mute" to "Unmute",
            "Подписаться" to "Отписаться",
        ).forEach { (one, other) ->
            expect.withMessage("'%s' to '%s'", one, other).that(Compare.texts(one, other)).isEqualTo(TextMatch.OPPOSITE)
            expect.withMessage("'%s' to '%s'", other, one).that(Compare.texts(other, one)).isEqualTo(TextMatch.OPPOSITE)
        }
    }

    @Test
    fun `English opposites are never similar`() = expectNeverSimilar(
        "Enable" to "Disable",
        "Activate" to "Deactivate",
        "Connect" to "Disconnect",
        "Like" to "Unlike",
        "Like" to "Dislike",
        "Pin" to "Unpin",
        "Lock" to "Unlock",
        "Select all" to "Deselect all",
        "Archive" to "Unarchive",
        "Subscribe" to "Unsubscribe",
        "Go online" to "Go offline",
        "Clock in" to "Clock out",
        "Start" to "Stop",
        "Show" to "Hide",
        "Accept" to "Decline",
        "Increase" to "Decrease",
    )

    @Test
    fun `Russian opposites are never similar`() = expectNeverSimilar(
        "Включить" to "Отключить",
        "Подключить" to "Отключить",
        "Закрепить" to "Открепить",
        "Войти" to "Выйти",
        "Открыть" to "Закрыть",
        "Заблокировать" to "Разблокировать",
        "Развернуть" to "Свернуть",
        "Показать" to "Скрыть",
        "Начать" to "Закончить",
        "Принять" to "Отклонить",
        "Выйти на линию" to "Уйти с линии",
        "Прочитанное" to "Непрочитанное",
    )

    @Test
    fun `Hebrew opposites are never similar`() = expectNeverSimilar(
        "הפעל" to "כבה",
        "עקוב" to "הפסק לעקוב",
        "השתק" to "בטל השתקה",
        "חסום" to "בטל חסימה",
        "התחבר" to "התנתק",
        "הוסף" to "הסר",
        "הצג" to "הסתר",
        "פתח" to "סגור",
        "התחל משמרת" to "סיים משמרת",
    )

    @Test
    fun `one small word turns a longer text around`() = expectNeverSimilar(
        "Turn on daily reminders" to "Turn off daily reminders",
        "Enable reminders for this group" to "Disable reminders for this group",
        "Mark as read" to "Mark as unread",
        "Включить звук в этом чате" to "Выключить звук в этом чате",
        "Пометить прочитанным" to "Пометить непрочитанным",
        "Нравится" to "Не нравится",
        "Сохранять историю поиска" to "Не сохранять историю поиска",
        "Allow" to "Don't allow",
        "Save my history" to "Don't save my history",
        // The same number doesn't make them more similar.
        "Mute (3)" to "Unmute (3)",
        "Включить 12" to "Выключить 12",
    )

    @Test
    fun `a word is never the opposite of itself, even if it begins like one`() {
        listOf("Unfollow", "Disable", "Display", "Details", "Выключить", "Отправить", "Не беспокоить").forEach {
            expect.withMessage(it).that(Compare.texts(it, it)).isEqualTo(TextMatch.SAME)
        }
    }

    @Test
    fun `capitals, spaces, direction marks and ё don't make another text`() {
        listOf(
            "Go online" to "GO ONLINE",
            "Go online" to " Go  online ",
            "Ещё раз" to "Еще раз",
            "שלח" to "\u200Fשלח\u200F",
        ).forEach { (one, other) ->
            expect.withMessage("'%s' and '%s'", one, other).that(Compare.texts(one, other)).isEqualTo(TextMatch.SAME)
        }
    }

    @Test
    fun `another number is still the same button, another word isn't`() {
        val counted = setOf(TextMatch.SAME, TextMatch.COUNTER)
        expect.that(Compare.texts("Inbox (3)", "Inbox (7)")).isIn(counted)
        expect.that(Compare.texts("Сегодня, 24 декабря", "Сегодня, 3 января")).isIn(counted)
        expect.that(Compare.texts("Inbox (3)", "Spam (3)")).isNotIn(similar)
        expect.that(Compare.texts("Archive", "Settings")).isNotIn(similar)
    }

    @Test
    fun `a name is the same in capitals, with other spaces, with marks and without ё`() = expectNames(
        true,
        "Anna" to "ANNA",
        "Mia Carter" to "Mia  Carter",
        "Anna" to "\u2068Anna\u2069",
        "Алёна" to "Алена",
        "דנה" to "\u200Fדנה",
    )

    @Test
    fun `almost the same name is somebody else`() = expectNames(
        false,
        "Anna" to "Anne",
        "Daniel" to "Daniela",
        "Mom" to "Tom",
        "Дима" to "Дина",
        "Саша" to "Паша",
        "Александр" to "Александра",
        "דנה" to "דינה",
        "אמא" to "אבא",
        // One more word is somebody else too.
        "Anna" to "Anna K.",
        "Mom" to "Mom's doctor",
        "Дима" to "Дима Работа",
        "דני" to "דני מהעבודה",
        "Anna" to "Anna, Ben, Mia",
    )

    @Test
    fun `a number in a name isn't a counter`() = expectNames(
        false,
        "Room 12" to "Room 14",
        "3А класс" to "3Б класс",
        "+7 916 555-01-12" to "+7 916 555-01-21",
        "Episode 5" to "Episode 6",
    )

    @Test
    fun `nobody is called like a row without a name`() {
        assertThat(Compare.names("Anna", null)).isFalse()
        assertThat(Compare.names("Anna", "")).isFalse()
        assertThat(Compare.names(null, "Anna")).isFalse()
    }
}
