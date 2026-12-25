package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** The Enter key does what the button of the page does. */
class EnterKeyTest {
    private fun rule(title: String, hint: String, text: String, enter: Boolean = true): Rule? {
        var field = -1
        val page = screen("com.example.chat", title = title) { field = field(hint = hint, id = "field", text = text, focused = true) }
        return Guard.press(Look(page), field, enter)
    }

    @Test
    fun `enter doesn't pay`() {
        for ((title, hint) in listOf("Send money" to "Amount", "Payment" to "Amount", "Checkout" to "Card number", "Перевод денег" to "Сумма")) {
            assertWithMessage("%s, %s", title, hint).that(rule(title, hint, "500")).isEqualTo(Rule.MONEY)
            assertWithMessage("only writing").that(rule(title, hint, "500", enter = false)).isNull()
        }
        assertThat(rule("Bolus", "Units", "4")).isEqualTo(Rule.HEALTH)
    }

    @Test
    fun `what is written in the field is no reason, and searching is free`() {
        assertThat(rule("Anna", "Message", "Pay the rent, 500 €")).isNull()
        assertThat(rule("Payment", "Search", "Anna")).isNull()
    }
}
