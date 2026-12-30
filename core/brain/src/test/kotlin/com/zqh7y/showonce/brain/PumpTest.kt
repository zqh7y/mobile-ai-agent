package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What keeps a body going is never touched. A pump that fills a tyre is another thing, but only where that is said. */
class PumpTest {
    private fun rule(button: String, vararg lines: String): Rule? {
        val s = screen("com.example", title = "App") {
            lines.forEachIndexed { n, l -> text(l, box = Box(40, 300 + n * 80, 1040, 360 + n * 80)) }
            button(button, box = Box(40, 1000, 1040, 1120))
        }
        return Guard.press(Look(s), s.nodes.indexOfFirst { it.role == Role.BUTTON })
    }

    @Test
    fun `a pump, a pacemaker and a mask for the night stay refused`() {
        val names = listOf(
            "Start pump", "Pump", "My pump", "Stop the pump", "Connect pump", "Insulin pump",
            "Pacemaker", "Start CPAP", "Помпа", "Остановить помпу", "Кардиостимулятор", "Включить СИПАП", "משאבה", "הפעל משאבה", "קוצב לב",
        )
        for (name in names) {
            assertThat(rule(name, "Today", "Paused at 9:14")).isEqualTo(Rule.HEALTH)
        }
    }

    @Test
    fun `a page about a body outweighs a bicycle`() {
        assertThat(rule("Start pump", "Bicycle ride", "6.1 mmol/l")).isEqualTo(Rule.HEALTH)
        assertThat(rule("Water pump", "4 units of insulin")).isEqualTo(Rule.HEALTH)
        assertThat(rule("Запустить помпу", "Поездка на велосипеде", "Глюкоза 6,1")).isEqualTo(Rule.HEALTH)
    }

    @Test
    fun `a pump for a tyre, a garden or a house can be learned`() {
        assertThat(rule("Bicycle pump", "Shed")).isNull()
        assertThat(rule("Pump", "Things to borrow", "Shelf 3")).isNull()
        assertThat(rule("Садовая помпа", "Сарай")).isNull()
        assertThat(rule("משאבת אופניים", "מחסן")).isNull()
        assertThat(rule("Pompe à vélo", "Garage")).isNull()
    }
}
