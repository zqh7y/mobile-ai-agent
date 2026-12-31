package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** An app that was left open on the very page the first button leads to. */
class ThereAlreadyTest {
    private val hash = WordHash("m")
    private val marks = Marks(hash)

    /** Three pages with the same three buttons at the bottom. Nothing says which one is open but the page itself. */
    private class Films(private val left: String, private val isDead: Boolean = false) : World() {
        private var page = ""

        fun at(name: String): Screen = if (name.isEmpty()) {
            screen("com.home") { icon("Films") }
        } else {
            screen("com.films") {
                when (name) {
                    "Movies" -> listOf("Movie of the day", "Start a game", "Your best round")
                    "Shows" -> listOf("Series of the day", "Pick a season", "Watched with friends")
                    else -> listOf("About this app", "Made by three friends", "Thank you for playing")
                }.forEach { text(it) }
                listOf("Movies", "Shows", "About").forEachIndexed { k, t -> button(t, id = "tab_$t", box = Box(k * 360, 2_200, k * 360 + 360, 2_350)) }
            }
        }

        override fun screen(now: Long) = at(page)

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> page = left

                is Action.Press -> {
                    val name = Look(on).face(a.node).name
                    note("press $name")
                    if (!isDead) page = checkNotNull(name)
                }

                else -> note("$a")
            }
        }
    }

    private val shown = Films("Movies")

    /** @param isPage whether the show took what came for another page */
    private fun press(id: String, page: String, name: String, isPage: Boolean) = Step(
        id,
        StepKind.PRESS,
        marks.of(shown.at(page), name),
        expected = if (isPage) Expected(newScreen = true, anyChange = true, screen = Look(shown.at(name)).print(hash)) else Expected(anyChange = true),
    )

    private fun day(w: Films, isPage: Boolean): FakePhone {
        val open = Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.films", appName = "Films"))
        val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
        phone.run(Task("t", "Films", listOf(open, press("s2", "Movies", "Shows", isPage), press("s3", "Shows", "About", isPage)), salt = "m", hasRun = true))
        return phone
    }

    @Test
    fun `a tab that is open already changes nothing, and that is fine`() {
        for (isPage in listOf(true, false)) {
            val w = Films(left = "Shows")
            assertThat(day(w, isPage).questions).isEmpty()
            assertThat(w.log.last()).isEqualTo("press About")
        }
    }

    @Test
    fun `a button that does nothing on the page from the show is still asked about`() {
        for (isPage in listOf(true, false)) {
            val w = Films(left = "Movies", isDead = true)
            assertThat(day(w, isPage).questions).hasSize(1)
            assertThat(w.log).doesNotContain("press About")
        }
    }
}
