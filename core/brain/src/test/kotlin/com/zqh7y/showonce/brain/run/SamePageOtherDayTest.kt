package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import org.junit.Test

/** The page is the same and the button is there. Only something beside it, that says nothing about it, is another one today. */
internal class SamePageOtherDayTest {
    private fun search(day: Int, suggests: String, icon: String = "Search") = Made(Day(day)) {
        page("home", "Gallery") {
            text("Gallery", id = "title", box = Box(60, 150, 900, 230))
            field(suggests, id = "", text = typed[""], box = Box(37, 296, 1043, 443))
            icon(icon, clickable = false, box = Box(69, 339, 132, 402))
            text("All your pictures", id = "all", box = Box(60, 500, 900, 560))
            text("Nothing is shared", id = "none", box = Box(60, 600, 900, 660))
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `a search that suggests something else every day is the same search`() {
        val task = shown(search(0, "September 26 2016")) { type("milk", id = "") }
        val app = search(1, "Thursday December 2020")
        val phone = FakePhone(app, RunMachine())
        assertThat(phone.run(task)).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.questions).isEmpty()
        assertThat(app.typed[""]).isEqualTo("milk")
    }

    @Test
    fun `without the magnifier another hint is another field`() {
        val task = shown(search(0, "Name of the street", icon = "Pen")) { type("milk", id = "") }
        val app = search(1, "Name of the child", icon = "Pen")
        val phone = FakePhone(app, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isNotEmpty()
    }

    /** The chosen one can't be pressed in many apps, so its name looked like a line of the question. */
    private fun theme(day: Int, chosen: String) = Made(Day(day)) {
        page("home", "Fresh") {
            window(box = Box(120, 882, 960, 1582)) {
                text("Theme", id = "title", box = Box(183, 945, 386, 1034))
                listOf("Light", "Dark").forEachIndexed { k, name ->
                    val box = Box(183, 1076 + k * 127, 897, 1203 + k * 127)
                    group(role = Role.RADIO, clickable = name != chosen, box = box) { text(name, box = Box(278, box.top + 33, 897, box.top + 95)) }
                }
                button("Cancel", id = "no", box = Box(699, 1394, 897, 1520))
            }
        }
        press { what, _ -> got += what }
    }

    @Test
    fun `another choice stands in the window today, and the window asks the same`() {
        val task = shown(theme(0, "Light")) { touch("only", false) { l, i -> l.face(i).name == "Cancel" } }
        val app = theme(1, "Dark")
        val phone = FakePhone(app, RunMachine())
        phone.run(task)
        assertThat(phone.questions).isEmpty()
        assertThat(app.got).containsExactly("Cancel")
    }
}
