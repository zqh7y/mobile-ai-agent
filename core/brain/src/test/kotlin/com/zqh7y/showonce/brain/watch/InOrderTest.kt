package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InOrderTest {
    @Test
    fun `comes out in the order it happened`() {
        val o = InOrder<String>()
        o.add(300, "click")
        o.add(150, "finger")
        o.add(150, "second thing at the same moment")
        o.add(100, "page")
        assertThat(o.oldest).isEqualTo(100)
        assertThat(generateSequence { o.next() }.toList())
            .containsExactly("page", "finger", "second thing at the same moment", "click").inOrder()
        assertThat(o.oldest).isNull()
    }

    @Test
    fun `young things wait`() {
        val o = InOrder<String>()
        o.add(100, "page")
        o.add(300, "click")
        assertThat(o.next(at = 99)).isNull()
        assertThat(o.next(at = 299)).isEqualTo("page")
        assertThat(o.next(at = 299)).isNull()
        assertThat(o.next(at = 300)).isEqualTo("click")
    }
}
