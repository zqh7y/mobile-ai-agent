package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawClick
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

/** The bar of tabs at the bottom. The toolkits call it a list with one row, a person wouldn't. */
class TabsTest {
    private val hash = WordHash("tabs")
    private val names = listOf("Clock", "Alarm", "Stopwatch", "Timer")

    /** Like Google's own library draws it: every tab is a frame with a picture and a text inside. */
    private fun clock(open: String, order: List<String> = names): Pair<Screen, Map<String, Int>> {
        val tabs = HashMap<String, Int>()
        val s = screen("com.clock", title = "Clock", width = 720, height = 1280) {
            text("Here is $open", id = "head")
            list(id = "tabs", box = Box(0, 1150, 720, 1280)) {
                order.forEachIndexed { k, n ->
                    tabs[n] = group(clickable = n != open, role = Role.TAB, box = Box(k * 180, 1150, k * 180 + 180, 1280)) {
                        node(Node(role = Role.IMAGE, viewId = "com.clock:id/icon", box = Box(k * 180 + 60, 1170, k * 180 + 120, 1230)))
                        text(n, id = "label", box = Box(k * 180 + 20, 1235, k * 180 + 160, 1270))
                    }
                }
            }
        }
        return s to tabs
    }

    private fun show(): Step {
        val maker = StepMaker(ShowContext("com.own", emptySet(), LocalDate.of(2026, 12, 25)), hash)
        val (before, tabs) = clock("Clock")
        maker.add(RawScreen(1_000, before))
        maker.add(RawTouch(1_940, TouchKind.OUTSIDE))
        maker.add(RawClick(2_000, "com.clock", tabs.getValue("Timer")))
        maker.add(RawScreen(2_500, clock("Timer").first))
        return maker.finish().last()
    }

    @Test
    fun `a tab is pressed, not picked from a list`() {
        val step = show()
        assertThat(step.kind).isEqualTo(StepKind.PRESS)
        assertThat(step.mark?.role).isEqualTo(Role.TAB)
        assertThat(step.mark?.row).isNull()
        assertThat(Sentences.of(step)).isEqualTo(StepLine(Say.PRESS, "Timer"))
    }

    @Test
    fun `a tab is found again by its name, wherever it stands now`() {
        val step = show()
        for (order in listOf(names, names.reversed(), listOf("Clock", "Timer", "Alarm", "World", "Stopwatch"))) {
            val (now, tabs) = clock("Clock", order)
            val a = Finder().find(now, step, hash)
            assertWithMessage("$order").that((a as? Answer.Found)?.node).isEqualTo(tabs.getValue("Timer"))
        }
        assertThat(Finder().find(clock("Clock", names - "Timer").first, step, hash)).isNotInstanceOf(Answer.Found::class.java)
    }

    @Test
    fun `tabs are recognized on phones in all three languages`() {
        // Material, Compose and React Native each have their own word for it.
        for (called in listOf("Tab", "Вкладка", "מקש Tab", "כרטיסייה", "לשונית")) {
            assertWithMessage(called).that(Roles.of("android.view.View", called, checkable = false, editable = false, rows = null, columns = null)).isEqualTo(Role.TAB)
        }
        assertThat(Roles.of("android.view.View", "Button", checkable = false, editable = false, rows = null, columns = null)).isNotEqualTo(Role.TAB)
    }
}
