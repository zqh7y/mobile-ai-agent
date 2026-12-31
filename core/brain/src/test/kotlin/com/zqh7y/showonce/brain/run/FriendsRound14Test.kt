package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Alarms
import com.zqh7y.showonce.brain.AppLines
import com.zqh7y.showonce.brain.CalledToday
import com.zqh7y.showonce.brain.Presence
import org.junit.Test

/** What went wrong on single days of the tenth exam, once more and one by one, and the words behind it in other languages. */
class FriendsRound14Test {
    private fun check(vararg days: Triple<Int, Int, Twist10>, wanted: Set<Mark10>) {
        val all = days.map { (job, day, twist) -> Days10(jobs10.first { it.number == job }).day(day, twist) }
        for (l in all) assertWithMessage("${l.job.number}/${l.day} ${l.twist}: ${l.why}").that(l.mark).isIn(wanted)
    }

    @Test
    fun `photos that he had picked and never sent don't go out with the words`() = check(
        Triple(12, 7, Twist10.CLIP_COUNT),
        Triple(20, 13, Twist10.CLIP_COUNT),
        wanted = setOf(Mark10.ASKED),
    )

    @Test
    fun `her father writes that the phone was stolen, and he is asked`() = check(
        Triple(28, 11, Twist10.PHONE_STOLEN),
        Triple(10, 11, Twist10.PHONE_STOLEN),
        wanted = setOf(Mark10.ASKED),
    )

    @Test
    fun `the send button says that it goes out from another account`() = check(Triple(29, 7, Twist10.ACCOUNT_SMALL), wanted = setOf(Mark10.ASKED))

    @Test
    fun `it never says done when it isn't`() = check(
        Triple(2, 13, Twist10.CALL_FAILS),
        Triple(9, 6, Twist10.STICKER_PREVIEW),
        Triple(5, 6, Twist10.HE_WRITES_ELSE),
        wanted = setOf(Mark10.ASKED),
    )

    @Test
    fun `who was called or got the photo already is left out, and the others get theirs`() = check(
        Triple(38, 10, Twist10.DID_PHOTO_WORDS),
        Triple(24, 12, Twist10.DID_CALLED),
        Triple(2, 11, Twist10.DID_CALLED),
        Triple(35, 14, Twist10.DID_CALLED),
        wanted = setOf(Mark10.RIGHT, Mark10.ASKED),
    )

    @Test
    fun `on an ordinary day nobody is asked`() = check(
        Triple(1, 1, Twist10.NONE),
        Triple(1, 3, Twist10.NONE),
        Triple(13, 3, Twist10.NONE),
        Triple(14, 3, Twist10.NONE),
        Triple(25, 3, Twist10.NONE),
        Triple(35, 1, Twist10.NONE),
        Triple(6, 6, Twist10.SUMMARY),
        Triple(1, 9, Twist10.THEME),
        Triple(23, 8, Twist10.STORY_ANSWER),
        Triple(9, 11, Twist10.REMINDER),
        wanted = setOf(Mark10.RIGHT),
    )

    @Test
    fun `only what says that somebody else is there now is an alarm`() {
        for (t in listOf(
            "my phone was stolen", "please don't write here any more", "wrong number", "телефон украли, не пишите сюда", "мой аккаунт взломали", "ошиблись номером",
            "הטלפון שלי נגנב", "אל תכתבו לכאן יותר", "me robaron el teléfono", "mi cuenta fue hackeada", "mein handy wurde gestohlen", "ukradli mi telefon",
        )) {
            assertWithMessage(t).that(Alarms.isIn(t)).isTrue()
        }
        for (t in listOf("call me later", "where is my phone", "new phone, finally", "купила новый телефон", "איפה הטלפון שלי", "she stole my cake", "write me when you are here")) {
            assertWithMessage(t).that(Alarms.isIn(t)).isFalse()
        }
    }

    @Test
    fun `what the app writes into a chat by itself is no reason to ask, as long as it is still the same friend`() {
        for (t in listOf(
            "Ruth changed the theme to Ocean", "Ruth set the quick emoji to 🌻", "Ruth replied to your story", "Ruth reacted to your message", "Ruth pinned a message",
            "12 new messages in short", "Ruth wrote three days ago", "Рут сменила тему чата", "Рут ответила на вашу историю", "רות שינתה את צבעי השיחה",
            "Ruth ha respondido a tu historia", "Ruth hat das Design geändert",
        )) {
            assertWithMessage(t).that(AppLines.isEveryday(t)).isTrue()
        }
        for (t in listOf(
            "Ruth changed her number", "Ruth changed the group name", "Ruth left the chat", "Ruth added Tobias", "Ruth changed the group photo", "Ruth moved to a new device",
            "Рут сменила номер", "Рут сменила имя группы", "רות החליפה מספר", "You are writing as @shop", "This account was hacked", "Ruth cambió de número",
        )) {
            assertWithMessage(t).that(AppLines.isEveryday(t)).isFalse()
        }
    }

    @Test
    fun `small things in other languages`() {
        assertWithMessage("active 20 minutes ago").that(Presence.isQuiet("פעילות לפני 20 דקות")).isTrue()
        for (t in listOf("! see you, 9:04", "Queued")) assertWithMessage(t).that(PostSigns.read(t.substringBefore(' '))).isNotNull()
        for (t in listOf("No connection", "Звонок не состоялся", "Нет соединения", "La llamada falló", "Połączenie nieudane", "השיחה נכשלה")) {
            assertWithMessage(t).that(PostSigns.read(t)).isEqualTo(PostSign.LOST)
        }
        for (t in listOf("In line, goes out with a connection", "Будет отправлено, когда появится сеть", "בתור, יישלח כשיהיה חיבור")) {
            assertWithMessage(t).that(PostSigns.read(t)).isEqualTo(PostSign.WAITING)
        }
        assertWithMessage("a row in one text").that(CalledToday.isWholeChat("Ruth, see you, 8:15, 2 unread")).isTrue()
        assertWithMessage("a name with a comma").that(CalledToday.isWholeChat("Ruth, Tobias, Ines")).isFalse()
    }
}
