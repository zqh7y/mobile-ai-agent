package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.AfterPress
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import org.junit.Test

class SlidersTest {
    private fun step(says: String?, values: StepValues = StepValues()) =
        Step("s", StepKind.PRESS, Mark("com.game", role = Role.SLIDER, place = Place(0f, 0f, 1f, 1f), after = says?.let { AfterPress(state = it) }), values = values)

    private val bar = Node(role = Role.SLIDER, state = "33%", box = Box(351, 1_433, 729, 1_564))
    private val page = Screen("com.game", width = 1_080, height = 2_400, nodes = listOf(bar))

    @Test
    fun `where nobody saw the finger the slider says how far it went`() {
        val (x, y) = Sliders.place(step("67%"), bar, page)!!
        assertThat(x).isWithin(0.05f).of(0.63f)
        assertThat(y).isEqualTo(0.5f)
        assertThat(Sliders.place(step("67%"), bar, page.copy(rtl = true))!!.first).isWithin(0.05f).of(0.37f)
        assertThat(Sliders.place(step("0%"), bar, page)!!.first).isGreaterThan(0.05f)
        assertThat(Sliders.place(step("Loud"), bar, page)).isNull()
        assertThat(Sliders.place(step("67%", StepValues(x = 0.2f, y = 0.4f)), bar, page)).isEqualTo(0.2f to 0.4f)
    }

    @Test
    fun `a slider that stands there already is left alone`() {
        assertThat(Sliders.isThere(step("33%"), bar)).isTrue()
        assertThat(Sliders.isThere(step("67%"), bar)).isFalse()
        assertThat(Sliders.isThere(step(null), bar)).isFalse()
    }
}
