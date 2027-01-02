package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Big apps tell things about their pages that can't be. That must never end a show or a run. */
class OddPagesTest {
    @Test
    fun `a row without a size, or one that ends before it begins, is no row`() {
        for (odd in listOf(Box(0, 0, 0, 0), Box(540, 300, 0, 500), Box(0, 500, 540, 300), Box(0, 900, 300, 900))) {
            var word = 0
            val s = screen("com.shop", title = "Shop") {
                node(Node(role = Role.GROUP, box = Box(0, 0, 1_080, 200)))
                list(id = "tiles", box = Box(0, 200, 1_080, 2_000)) {
                    for (k in 0 until 4) {
                        group(clickable = true, box = Box(k % 2 * 540, 200 + k / 2 * 400, 540 + k % 2 * 540, 600 + k / 2 * 400)) {
                            text("Tile $k", box = Box(40 + k % 2 * 540, 240 + k / 2 * 400, 400 + k % 2 * 540, 300 + k / 2 * 400))
                        }
                    }
                    group(clickable = true, box = odd) { word = text("New", box = Box(40, 1_200, 300, 1_260)) }
                }
            }
            val look = Look(s)
            assertWithMessage("$odd").that(look.rowOf(word)).isNull()
            assertThat(look.print(WordHash("s")).texts).isNotEmpty()
        }
    }
}
