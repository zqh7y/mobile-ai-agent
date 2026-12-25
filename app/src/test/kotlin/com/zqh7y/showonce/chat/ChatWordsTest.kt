package com.zqh7y.showonce.chat

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Say
import com.zqh7y.showonce.brain.StepLine
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatWordsTest {
    private val today = LocalDate.of(2026, 12, 25)

    private fun words(tag: String, hours24: Boolean = true): ChatWords {
        val base = ApplicationProvider.getApplicationContext<Context>()
        return ChatWords(base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }), hours24)
    }

    private fun millis(at: LocalDateTime) = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Something for every kind of gap. */
    private fun arg(s: Slot, n: Int): Arg = when (s) {
        Slot.NAME -> Arg.Name("Streaks 100%")
        Slot.NAMES -> Arg.Names(listOf("Anna", "Ben", "Mia"))
        Slot.NUMBER -> Arg.Number(n)
        Slot.COUNT -> Arg.Count(n)
        Slot.TIME -> Arg.Time(8 * 60)
        Slot.MOMENT -> Arg.At(millis(today.atTime(14, 20)))
        Slot.DAY -> Arg.Day("2027-01-03")
        Slot.DAYS -> Arg.Days(setOf(1, 3, 5))
        Slot.PRICE -> Arg.Price("$2.99")
        Slot.STEP -> Arg.OfStep(StepLine(Say.PRESS, "Go online"))
        Slot.APP -> Arg.App
        Slot.LINK -> Arg.Link(Text.TERMS, Page.TERMS)
    }

    @Test
    fun `every text has words for every gap in both languages`() {
        for (tag in listOf("en-US", "ru-RU")) {
            val w = words(tag)
            for (t in Text.entries) {
                for (n in listOf(1, 2, 5, 11, 21, 100)) {
                    val args = t.slots.map { arg(it, n) }
                    val said = w.say(Words(t, args), today)
                    assertWithMessage("$t in $tag").that(said).isNotEmpty()
                    assertWithMessage("$t in $tag").that(said).doesNotContainMatch("%\\d|\\$\\ds|[!\uE000]")
                    for ((slot, a) in t.slots.zip(args)) {
                        val shown = when (a) {
                            is Arg.Name -> a.text
                            is Arg.Number -> "${a.n}"
                            is Arg.Count -> "${a.n}"
                            is Arg.Time -> "8:00"
                            is Arg.At -> "14:20"
                            is Arg.Price -> a.text
                            else -> null
                        }
                        if (shown != null) assertWithMessage("$t in $tag says $slot").that(said).contains(shown)
                    }
                    if (tag == "ru-RU" && t != Text.JUST_NAME && t != Text.OK) assertWithMessage("$t").that(said).containsMatch("[а-яё]")
                }
            }
        }
    }

    @Test
    fun `numbers and their endings`() {
        val en = words("en-US")
        val ru = words("ru-RU")
        fun finished(w: ChatWords, n: Int) = w.say(Words(Text.FINISHED, Arg.Count(n)), today)
        assertThat(listOf(1, 9).map { finished(en, it) }).containsExactly("Done. 1 second.", "Done. 9 seconds.").inOrder()
        assertThat(listOf(1, 3, 9, 11, 21).map { finished(ru, it) }).containsExactly(
            "Готово. 1 секунда.",
            "Готово. 3 секунды.",
            "Готово. 9 секунд.",
            "Готово. 11 секунд.",
            "Готово. 21 секунда.",
        ).inOrder()
        assertThat(en.say(Words(Text.PLAN_PLUS, Arg.Number(1000), Arg.Price("$2.99")), today)).isEqualTo("Plus. 1,000 tokens every 5 hours. $2.99 a month.")
        // The number that counts is not always the first gap.
        assertThat(ru.say(Words(Text.NOT_ENOUGH, Arg.Name("Утро"), Arg.Count(21), Arg.Number(8), Arg.At(millis(today.atTime(14, 20)))), today))
            .isEqualTo("Для «Утро» нужен 21 токен, а осталось 8. Снова можно в 14:20.")
    }

    @Test
    fun `times follow the clock of the phone`() {
        // Newer phones put a narrow space there.
        fun twelve(minute: Int) = words("en-US", hours24 = false).time(minute).replace("\u202F", " ")
        assertThat(twelve(8 * 60)).isEqualTo("8:00 AM")
        assertThat(twelve(13 * 60 + 5)).isEqualTo("1:05 PM")
        assertThat(words("en-US").time(8 * 60)).isEqualTo("8:00")
        assertThat(words("ru-RU").time(23 * 60 + 5)).isEqualTo("23:05")
    }

    @Test
    fun `days are told from the day it was said`() {
        val en = words("en-US")
        fun once(day: String, on: LocalDate = today) = en.say(Words(Text.NOTHING_FOR, Arg.Day(day)), on)
        assertThat(once("2026-12-25")).isEqualTo("Nothing is planned for today.")
        assertThat(once("2026-12-26")).isEqualTo("Nothing is planned for tomorrow.")
        assertThat(once("2026-12-26", on = today.plusDays(1))).isEqualTo("Nothing is planned for today.")
        assertThat(once("2026-12-31")).isEqualTo("Nothing is planned for December 31.")
        assertThat(once("2027-01-03")).isEqualTo("Nothing is planned for January 3, 2027.")
        assertThat(words("ru-RU").say(Words(Text.NOTHING_FOR, Arg.Day("2026-12-31")), today)).isEqualTo("На 31 декабря ничего не запланировано.")
        // Here the date itself is the point.
        assertThat(en.say(Words(Text.Q_DATE, Arg.Day("2026-12-25"), Arg.Day("2026-12-25")), today))
            .isEqualTo("You picked December 25. Always December 25, or today’s date each time it runs?")
    }

    @Test
    fun `days of the week`() {
        val en = words("en-US")
        val ru = words("ru-RU")
        assertThat(en.days(setOf(1, 2, 3, 4, 5))).isEqualTo("Mon to Fri")
        assertThat(en.days(setOf(1, 3, 5))).isEqualTo("Mon, Wed and Fri")
        assertThat(en.days(setOf(1, 2, 3, 6))).isEqualTo("Mon to Wed and Sat")
        assertThat(ru.days(setOf(1, 2, 3, 4, 5))).isEqualTo("пн–пт")
        assertThat(ru.days(setOf(6, 7))).isEqualTo("сб и вс")
        // Here the week begins on Sunday, and people work until Thursday.
        assertThat(words("en-IL").days(setOf(7, 1, 2, 3, 4))).isEqualTo("Sun to Thu")
        assertThat(ru.week.first()).isEqualTo(1)
        assertThat(words("en-IL").week.first()).isEqualTo(7)
    }

    @Test
    fun `words that open a page`() {
        val accept = Words(Text.ACCEPT, Arg.Link(Text.TERMS, Page.TERMS), Arg.Link(Text.PRIVACY_POLICY, Page.PRIVACY))
        assertThat(words("en-US").pieces(accept, today)).containsExactly(
            Piece("By going on you accept the "),
            Piece("Terms", Page.TERMS),
            Piece(". Here is the "),
            Piece("Privacy policy", Page.PRIVACY),
            Piece("."),
        ).inOrder()
        assertThat(words("ru-RU").pieces(accept, today).joinToString("") { it.text }).isEqualTo("Продолжая, вы принимаете Условия. Вот Политика конфиденциальности.")
        assertThat(words("en-US").pieces(Words(Text.HOME), today)).containsExactly(Piece("What should I do?"))
    }
}
