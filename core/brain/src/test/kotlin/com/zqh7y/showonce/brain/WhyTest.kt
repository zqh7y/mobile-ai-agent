package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Every decision says why: the signs, their points, and how many there could have been. */
class WhyTest {
    private val hash = WordHash("why")
    private val finder = Finder()

    private fun page(name: String = "Go online", id: String? = "go", news: String? = null, twice: Boolean = false): Pair<Screen, Int> {
        var node = -1
        val s = screen("com.taxi", title = "Shift") {
            text("Good morning")
            text("You are free")
            news?.let { button(it, id = "news") }
            node = button(name, id = id)
            if (twice) button(name, id = "other")
            icon("Settings", id = "settings")
        }
        return s to node
    }

    private fun step(): Step = page().let { (s, n) -> Step("s1", StepKind.PRESS, MarkMaker.mark(s, n, hash)) }

    private fun assertAddsUp(score: Double, why: List<Reason>) {
        assertThat(why).isNotEmpty()
        assertThat(why.map { it.sign }).containsNoDuplicates()
        for (r in why) {
            assertThat(r.points).isAtLeast(0.0)
            assertThat(r.points).isAtMost(r.of + 1e-9)
        }
        assertThat(why.sumOf { it.points } / why.sumOf { it.of }).isWithin(1e-9).of(score)
    }

    @Test
    fun `what was found says why, and the points add up`() {
        val (now, node) = page(id = "a7x", news = "Bonus week")
        val a = finder.find(now, step(), hash) as Answer.Found
        assertThat(a.node).isEqualTo(node)
        assertAddsUp(a.score, a.why)
        val signs = a.why.associateBy { it.sign }
        // The name is the same, so it has all its points. The id is another one, so it has none.
        assertThat(signs.getValue("text").points).isEqualTo(signs.getValue("text").of)
        assertThat(signs.getValue("id").points).isEqualTo(0.0)
        assertThat(signs.keys).containsAtLeast("place", "role", "path")
        assertThat(a.score).isLessThan(1.0)
    }

    @Test
    fun `everybody a question is about says why, too`() {
        // An update gave everything another id, and there are two of them now.
        val (now, _) = page(id = "a7x", twice = true)
        val a = finder.find(now, step(), hash) as Answer.Unsure
        assertThat(a.candidates).hasSize(2)
        for (c in a.candidates) assertAddsUp(c.score, c.why)
        assertThat(a.candidates.map { it.score }).isInOrder(reverseOrder<Double>())
    }
}
