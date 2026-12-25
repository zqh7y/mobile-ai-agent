package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Numbers, times, dates, prices and counters are covered before texts are compared (7.4, rule 2). */
class NumbersAcceptanceTest : AcceptanceTest() {
    private fun covered(text: String): String = Numbers.withoutChanging(Clean.text(text))

    private fun expectOnlyNumbersChanged(vararg pairs: Pair<String, String>) = pairs.forEach { (then, now) ->
        expect.withMessage("'%s' and '%s'", then, now).that(covered(now)).isEqualTo(covered(then))
    }

    private fun expectPrice(wanted: Boolean, vararg texts: String) = texts.forEach { text ->
        expect.withMessage("price in '%s'", text).that(Numbers.hasPrice(Clean.text(text))).isEqualTo(wanted)
    }

    @Test
    fun `counters are covered`() = expectOnlyNumbersChanged(
        "Inbox (3)" to "Inbox (7)",
        "Inbox (3)" to "Inbox (128)",
        "Чаты (12)" to "Чаты (99+)",
        "הודעות (3)" to "הודעות (12)",
        "987 followers" to "1,204 followers",
    )

    @Test
    fun `times and dates in numbers are covered`() = expectOnlyNumbersChanged(
        "Today at 9:14" to "Today at 18:05",
        "Next one at 7:00 AM" to "Next one at 10:30 PM",
        "Сегодня в 9:14" to "Сегодня в 18:05",
        "Report 24.12.2026" to "Report 3.1.2027",
        "Report 2026-12-24" to "Report 2027-01-03",
        "Report 12/24/2026" to "Report 1/3/2027",
    )

    @Test
    fun `dates with the name of the month are covered`() = expectOnlyNumbersChanged(
        "Today, December 24" to "Today, January 3",
        "Today, 24 Dec" to "Today, 3 Jan",
        "Сегодня, 24 декабря" to "Сегодня, 3 января",
        "היום, 24 בדצמבר" to "היום, 3 בינואר",
    )

    @Test
    fun `prices are covered, with small and with large numbers`() = expectOnlyNumbersChanged(
        "Basket $4.99" to "Basket $12",
        "סל ₪14.90" to "סל ₪129",
        "Корзина 999 ₽" to "Корзина 1 299 ₽",
        "Корзина 999 ₽" to "Корзина 12\u00A0999\u00A0₽",
        "Warenkorb 4,99 €" to "Warenkorb 1.299,00 €",
    )

    @Test
    fun `the words around a number stay what they are`() {
        listOf(
            "Inbox (3)" to "Spam (3)",
            "3 photos" to "3 videos",
            "Today, December 24" to "Yesterday, December 24",
            "Сегодня, 24 декабря" to "Вчера, 24 декабря",
            "Basket $4.99" to "Pay $4.99",
        ).forEach { (one, other) ->
            expect.withMessage("'%s' and '%s'", one, other).that(covered(one)).isNotEqualTo(covered(other))
        }
    }

    @Test
    fun `a text without numbers stays as it is`() {
        assertThat(covered("Go online")).isEqualTo("go online")
        assertThat(covered("Включить звук")).isEqualTo("включить звук")
    }

    @Test
    fun `a number next to a currency sign is a price`() = expectPrice(
        true,
        "₪14.90", "14.90 ₪", "$4.99", "4.99 $", "€5", "4,99 €", "£2", "2 £", "199 ₽", "₽199", "99 ₴", "₴99", "₺49,99",
        "49,99 ₺", "19,99 zł", "Continue · $4.99", "Открыть за 1 299 ₽",
    )

    @Test
    fun `a number next to the letters of a currency is a price`() = expectPrice(
        true,
        "ILS 15", "15 ILS", "USD 5", "5 USD", "5 EUR", "GBP 3", "199 RUB", "99 UAH", "TRY 49", "19.99 PLN",
        "Continue for 5 USD",
    )

    @Test
    fun `other numbers aren't prices`() = expectPrice(
        false,
        "Inbox (3)", "10:30", "5 GB", "24.12.2026", "24 декабря", "Room 12", "+7 916 555-01-12", "3 photos", "80%",
        // A currency, but no number.
        "USD to EUR", "$", "Dollar", "Евро",
    )
}
