package com.zqh7y.showonce.brain.watch

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Did a press change anything, on a page that never stands still? */
class StillnessTest {
    /** A shop with a strip of adverts that moves on, a running time, and a button that counts. */
    private fun shop(advert: Int = 0, seconds: Int = 10, count: Int = 1, rows: Int = 0) = screen("com.shop", title = "Shop", width = 1080, height = 2000) {
        list(id = "strip", box = Box(0, 100, 1080, 400)) { text("Advert $advert", id = "advert", box = Box(40 + advert, 120, 900 + advert, 380)) }
        text("Left: 0:${seconds.toString().padStart(2, '0')} of 3:20", id = "time", box = Box(0, 420, 1080, 500))
        text("In the basket: $count", id = "count", box = Box(0, 520, 1080, 600))
        button("Add", id = "add", box = Box(0, 620, 500, 720))
        list(id = "list", box = Box(0, 800, 1080, 2000)) {
            listOf("Apples", "Bread", "Cheese", "Dates").drop(rows).forEachIndexed { i, n ->
                val top = 820 + i * 200
                row(id = "row", box = Box(0, top, 1080, top + 180)) {
                    text(n, id = "name", box = Box(40, top, 600, top + 100))
                    icon("", id = "more", box = Box(900, top, 1000, top + 100))
                }
            }
        }
    }

    private fun Screen.look() = Look(this)

    @Test
    fun `what moves by itself is no answer, and a number that counts is one`() {
        val s = Stillness()
        s.seen(shop(advert = 1).look(), 10_000, fingerAt = 0)
        s.seen(shop(advert = 2, seconds = 11).look(), 11_000, fingerAt = 0)
        // Once may be a page that gets its last picture.
        assertThat(s.isSame(shop(advert = 2).look(), shop(advert = 3).look())).isFalse()
        s.seen(shop(advert = 3, seconds = 12).look(), 12_000, fingerAt = 0)
        assertThat(s.isSame(shop(advert = 3, seconds = 12).look(), shop(advert = 7, seconds = 14).look())).isTrue()
        assertThat(s.isSame(shop(advert = 3).look(), shop(advert = 7, count = 2).look())).isFalse()
    }

    @Test
    fun `what changes after a finger is its answer, however often`() {
        val s = Stillness()
        for (n in 1..5) s.seen(shop(count = n).look(), 10_000L + n * 1_000, fingerAt = 9_900L + n * 1_000)
        assertThat(s.isSame(shop(count = 5).look(), shop(count = 6).look())).isFalse()
    }

    @Test
    fun `the same button in the row of somebody else isn't the same thing`() {
        val old = shop()
        val more = old.nodes.first { it.viewId?.endsWith("more") == true }.box
        val (x, y) = more.centerX to more.centerY
        assertThat(StillThere.at(x, y, old.look(), shop(advert = 4, seconds = 11).look())).isNotNull()
        // The list moved on by exactly one row.
        assertThat(StillThere.at(x, y, old.look(), shop(rows = 1).look())).isNull()
        assertThat(StillThere.at(x, y, old.look(), shop().copy(packageName = "com.other").look())).isNull()
    }
}
