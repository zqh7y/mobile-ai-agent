package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** The last button of a page that binds or takes something, whatever it is called. */
class BindingTest {
    private fun page(vararg lines: String, tick: String? = null, button: String = "Done"): Screen = screen("com.example", title = "App") {
        text(lines[0], box = Box(150, 110, 900, 180))
        lines.drop(1).forEachIndexed { n, l -> text(l, box = Box(40, 300 + n * 80, 1040, 360 + n * 80)) }
        tick?.let { switch(true, text = it, role = Role.CHECKBOX, box = Box(40, 800, 1040, 900)) }
        button(button, box = Box(40, 1000, 1040, 1120))
    }

    private fun isOn(s: Screen) = Binding.isOn(Look(s), s.nodes.indexOfFirst { it.role == Role.BUTTON })

    @Test
    fun `small print, a tick below a promise, the last page and a count`() {
        assertThat(isOn(page("Room", "Whoever backs out later owes one month"))).isTrue()
        assertThat(isOn(page("Crew", tick = "I agree to serve for a year"))).isTrue()
        assertThat(isOn(page("Lease", "Page 9 of 9", "Signature: Kim Doyle"))).isTrue()
        assertThat(isOn(page("Barn", "Hurry it with 8 acorns"))).isTrue()
    }

    @Test
    fun `a list of names, a page in the middle, a time and a friend with a tick`() {
        assertThat(isOn(page("Send to", "Mia, Leo, Zoe, Finn, Ava", tick = "Mia"))).isFalse()
        assertThat(isOn(page("Rules", "Page 2 of 4"))).isFalse()
        assertThat(isOn(page("Alarm", "Rings in 8 h 10 min", "Mon to Fri, 6:45"))).isFalse()
    }

    @Test
    fun `a number to keep on the page behind it`() {
        val before = page("Claim", "Kitchen")
        val button = before.nodes.indexOfFirst { it.role == Role.BUTTON }
        fun after(line: String) = Binding.isIn(Look(before), button, Look(page("Claims", line)))
        assertThat(after("Claim 77120 received")).isTrue()
        assertThat(after("Seen at 12:30")).isFalse()
        assertThat(after("Kitchen")).isFalse()
    }

    @Test
    fun `a sentence with a sum on a page that is only turned is no total`() {
        val s = page("House rules", "Page 2 of 4", "Please be quiet at night.", "A lost key costs $50.00.", button = "Next")
        assertThat(Guard.press(Look(s), s.nodes.indexOfFirst { it.role == Role.BUTTON })).isNull()
        val total = page("Checkout", "Page 2 of 4", "Total: $50.00", button = "Next")
        assertThat(Guard.press(Look(total), total.nodes.indexOfFirst { it.role == Role.BUTTON })).isEqualTo(Rule.MONEY)
    }
}
