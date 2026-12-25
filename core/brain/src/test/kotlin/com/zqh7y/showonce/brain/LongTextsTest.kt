package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Any app can put anything on its page. One endless number must not keep the phone busy while a finger waits. */
class LongTextsTest {
    private fun page(text: String): Screen = screen("com.numbers", title = "Page") { button(text, id = "x") }

    /** The best of several tries. The computer may be busy, but it can't be quicker than the code allows. */
    private fun millis(what: () -> Unit): Double = (1..150).minOf {
        val start = System.nanoTime()
        what()
        (System.nanoTime() - start) / 1e6
    }

    @Test
    fun `no single thing takes longer than a moment, whatever is written on it`() {
        Guard.press(Look(page("Warm up 12:30")), 0)
        val pieces = listOf("9", "1 ", "1.", "112 a ", "call ", "1,2 ₪ ", "a", " ", "(", "12:30 ", "7'", "9-", "\n", "١", "Pay later. ")
        for (piece in pieces) {
            for (length in listOf(5_000, 20_000)) {
                val s = page(piece.repeat(length / piece.length) + "x")
                val row = screen("com.numbers", title = "Page") {
                    list(box = Box(0, 0, 1_080, 2_000)) { for (n in 0..1) row(description = piece.repeat(length / piece.length) + "x", box = Box(0, n * 200, 1_080, n * 200 + 200)) {} }
                }
                for ((where, page) in listOf("button" to s, "row" to row)) {
                    val took = millis { Guard.press(Look(page), page.nodes.lastIndex) }
                    assertWithMessage("$length times '$piece' on a $where").that(took).isLessThan(5.0)
                }
            }
        }
    }

    /** The end of a card number was looked for anew at every dot. */
    @Test
    fun `a page full of dots takes no longer than a page full of letters`() {
        fun full(of: String) = screen("com.numbers", title = "Page") {
            repeat(500) { text(of.repeat(760)) }
            button("Next")
        }.let { p -> millis { Guard.press(Look(p), p.nodes.lastIndex) } }
        full("a")
        assertThat(full("•")).isLessThan(full("a") * 5 + 50)
        assertThat(Guard.press(Look(page("•••• 4471")), 0)).isEqualTo(Guard.press(Look(page("Visa 4471")), 0))
    }

    @Test
    fun `what a long text begins and ends with still counts`() {
        fun rule(text: String) = page(text).let { Guard.press(Look(it), it.nodes.lastIndex) }
        assertThat(rule("Pay " + "9".repeat(20_000))).isEqualTo(Rule.MONEY)
        assertThat(rule("9".repeat(20_000) + " ₪")).isEqualTo(Rule.MONEY)
        assertThat(rule("Terms ".repeat(4_000) + "Buy now")).isEqualTo(Rule.MONEY)
        assertThat(rule("9".repeat(20_000))).isNull()
    }

    @Test
    fun `nothing that a person would write is changed`() {
        for (text in listOf("+972 50 123 45 67", "DE89 3704 0044 0532 0130 00", "4580 1234 5678 9010", "A letter. ".repeat(80))) assertThat(Clean.short(text)).isEqualTo(text)
        val long = "1".repeat(5_000) + " and " + "word ".repeat(5_000)
        assertThat(Clean.short(Clean.short(long))).isEqualTo(Clean.short(long))
    }
}
