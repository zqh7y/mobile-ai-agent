package com.zqh7y.showonce.service.read

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import org.junit.Test

/** A page that says nothing is mostly one that isn't there yet. */
class EyesTest {
    private var now = 0L
    private var hidden = false
    private var late = false
    private var nodes = List(20) { Node(box = Box(0, 0, 10, 10)) }
    private val eyes = Eyes({ Snapshot(Screen("shop", width = 100, height = 100, nodes = nodes, hidden = hidden), emptyList(), now, now, hides = false, late = late, split = false) }) { now }

    @Test
    fun `it is told once how reading goes`() {
        val told = ArrayList<String>()
        val s = Screen("shop", width = 100, height = 100, nodes = nodes)
        val eyes = Eyes({ Snapshot(s, emptyList(), now, now + 40, hides = true, late = late, split = false) }) { now }
        eyes.note = { told += it }
        repeat(5) { eyes.look() }
        late = true
        repeat(3) { eyes.look() }
        assertThat(told).containsExactly(
            "reads shop, doesn't tell its presses: 20 things in 40 ms",
            "reads shop, answers too slowly, doesn't tell its presses, waiting for it: 20 things in 40 ms (the one before 4 times more)",
        ).inOrder()
    }

    private fun at(seconds: Int): Snapshot? {
        now = seconds * 1_000L
        return eyes.look()
    }

    @Test
    fun `an app that starts slowly doesn't hide its screen`() {
        hidden = true
        assertThat((0..39).mapNotNull(::at)).isEmpty()
        hidden = false
        assertThat(at(39)?.screen?.hidden).isFalse()
    }

    @Test
    fun `a page that never says anything hides`() {
        hidden = true
        at(0)
        assertThat(at(40)?.screen?.hidden).isTrue()
    }

    @Test
    fun `every time it has all its time again`() {
        hidden = true
        at(0)
        hidden = false
        at(30)
        hidden = true
        assertThat((31..70).mapNotNull(::at)).isEmpty()
        assertThat(at(71)?.screen?.hidden).isTrue()
    }

    @Test
    fun `a page that never answers completely is taken as it is after five seconds`() {
        late = true
        assertThat((0..4).mapNotNull(::at)).isEmpty()
        assertThat(at(5)?.late).isTrue()
    }

    private fun web(vararg inside: Node) =
        listOf(Node(role = Role.WEB, box = Box(0, 0, 100, 100)), Node(parent = 0, text = "Chats", box = Box(0, 0, 100, 10)), Node(parent = 0, box = Box(0, 10, 100, 100))) + inside

    @Test
    fun `a web page whose list is still empty gets a moment to fill it`() {
        nodes = web()
        assertThat((0..1).mapNotNull(::at)).isEmpty()
        nodes = web(Node(parent = 2, text = "Anna", box = Box(0, 10, 100, 30)))
        assertThat(at(1)?.screen?.nodes?.last()?.text).isEqualTo("Anna")
    }

    @Test
    fun `a drawing on a web page is waited for only once`() {
        nodes = web()
        assertThat((0..1).mapNotNull(::at)).isEmpty()
        assertThat((2..9).mapNotNull(::at)).hasSize(8)
    }

    /** That is what Android gives while the app is still starting. */
    @Test
    fun `a page with nothing on it yet isn't taken for the page`() {
        late = true
        nodes = emptyList()
        assertThat((0..39).mapNotNull(::at)).isEmpty()
        late = false
        nodes = List(20) { Node(box = Box(0, 0, 10, 10)) }
        assertThat(at(39)?.screen?.nodes).hasSize(20)
    }
}
