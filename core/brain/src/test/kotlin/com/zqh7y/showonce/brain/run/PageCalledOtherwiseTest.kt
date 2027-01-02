package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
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

/** The page behind a row is called a little otherwise than the row. Is it the right one? */
class PageCalledOtherwiseTest {
    private val hash = WordHash("m")
    private val marks = Marks(hash)

    /** Rows, and a page with a title and one button behind each. */
    private class Rows(private val rows: List<String>, private val titles: Map<String, String>) : World() {
        private var page = ""

        fun list() = screen("com.tools") {
            text("Tools", box = Box(60, 170, 400, 250))
            list(id = "tools") { for (r in rows) row(id = "tool") { text(r) } }
        }

        fun behind(row: String) = screen("com.tools") {
            text(titles.getValue(row), box = Box(200, 170, 700, 250))
            text("Everything that was found stands here", box = Box(60, 500, 1000, 580))
            button("Begin now", id = "begin", box = Box(60, 700, 1000, 850))
        }

        override fun screen(now: Long): Screen = when (page) {
            "" -> screen("com.home") { icon("Tools") }
            "list" -> list()
            else -> behind(page)
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            when (a) {
                is Action.Open -> page = "list"

                is Action.Back -> page = "list"

                is Action.Press -> {
                    val name = Look(on).face(a.node).name ?: on.nodes.withIndex().first { (_, n) -> n.parent == a.node && n.text != null }.value.text
                    note("press $name")
                    if (name in titles) page = checkNotNull(name)
                }

                else -> note("$a")
            }
        }
    }

    private fun run(
        rows: List<String>,
        row: String,
        shown: Map<String, String>,
        today: Map<String, String>,
        wasLoading: Boolean = false,
    ): Pair<RunResult, List<String>> {
        val show = Rows(rows, shown)
        val list = show.list()
        val page = show.behind(row)
        val n = list.nodes.indices.first { i -> list.nodes[i].clickable && list.nodes.any { it.parent == i && it.text == row } }
        val print = Look(page).print(hash)
        val task = Task(
            "t",
            "Tools",
            listOf(
                Step("s1", StepKind.OPEN_APP, values = StepValues(appPackage = "com.tools", appName = "Tools")),
                Step("s2", StepKind.PICK_IN_LIST, MarkMaker.mark(list, n, hash, after = page), expected = Expected(newScreen = true, anyChange = true, screen = print)),
                Step("s3", StepKind.PRESS, marks.of(page, "Begin now").let { if (wasLoading) it.copy(heading = null) else it }),
            ),
            salt = "m",
            hasRun = true,
        )
        val w = Rows(rows, today)
        val phone = FakePhone(w).apply { onAsk = { _, _ -> listOf(RunEvent.Stop(now, StopReason.USER)) } }
        return phone.run(task) to w.log
    }

    @Test
    fun `a page that is called like a part of its row is the one from the show`() {
        val rows = listOf("Ping", "Start here: LAN Scan", "LAN Scan", "Lookup")
        val titles = mapOf("Start here: LAN Scan" to "LAN Scan", "LAN Scan" to "LAN Scan", "Ping" to "Ping", "Lookup" to "Lookup")
        val (_, log) = run(rows, "Start here: LAN Scan", titles, titles)
        assertThat(log).containsExactly("press Start here: LAN Scan", "press Begin now").inOrder()
    }

    @Test
    fun `a page that is called like another row is not`() {
        val rows = listOf("Ping", "Mia Berg", "Mia", "Lookup")
        val shown = mapOf("Mia Berg" to "Details", "Mia" to "Mia", "Ping" to "Ping", "Lookup" to "Lookup")
        // The rows moved under the finger, and the page of the other one opened.
        val (r, log) = run(rows, "Mia Berg", shown, shown + ("Mia Berg" to "Mia"))
        assertThat(log).doesNotContain("press Begin now")
        assertThat(r).isNotInstanceOf(RunResult.Done::class.java)
    }

    @Test
    fun `a page that got its title late in the show is no stranger`() {
        val rows = listOf("Ping", "Active risk detected", "Security", "Lookup")
        val titles = mapOf("Active risk detected" to "Security", "Security" to "Security", "Ping" to "Ping", "Lookup" to "Lookup")
        val (_, log) = run(rows, "Active risk detected", titles, titles, wasLoading = true)
        assertThat(log).containsExactly("press Active risk detected", "press Begin now").inOrder()
    }
}
