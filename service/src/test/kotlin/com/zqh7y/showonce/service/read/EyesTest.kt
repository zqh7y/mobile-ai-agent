package com.zqh7y.showonce.service.read

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import org.junit.Test

/** A page that says nothing is mostly one that isn't there yet. */
class EyesTest {
    private var now = 0L
    private var hidden = false
    private var late = false
    private var nodes = List(20) { Node(box = Box(0, 0, 10, 10)) }
    private val eyes = Eyes({ Snapshot(Screen("shop", width = 100, height = 100, nodes = nodes, hidden = hidden), emptyList(), now, now, hides = false, late = late, split = false) }) { now }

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
