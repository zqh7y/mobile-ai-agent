package com.zqh7y.showonce.gym

import androidx.activity.ComponentActivity
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.gym.kit.web.PageJson
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.scene.Scenes
import com.zqh7y.showonce.gym.scene.World
import com.zqh7y.showonce.gym.stage.PageMaker
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * What the web page gets to see. There is no browser on the JVM, so the pages are also written to `build/web`, where
 * a real one can open them together with the script from the assets.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
internal class WebPagesTest {
    private val resources = Robolectric.buildActivity(ComponentActivity::class.java).setup().get().resources

    private object Nobody : World.Host {
        override fun refresh() = Unit

        override fun later(millis: Long, action: () -> Unit) = Unit

        override fun open(title: Say) = Unit

        override fun sent(to: String, text: String, row: String) = Unit
    }

    private fun page(screen: String, change: Change?): Page {
        val info = Scenes.find(screen)
        val request = GymRequest(screen, Kit.WEB, setOfNotNull(change), seed = 7)
        val world = World(request, info.home ?: request.lang, Nobody)
        return PageMaker(world, info.make(world)).page()
    }

    @Test
    fun `no secret id gets into a web page`() {
        for (screen in GymScreen.names) {
            for (change in listOf(null) + Change.entries) {
                val page = page(screen, change)
                val text = PageJson(resources, tidy = true).page(page).toString()
                val told = page.things().map { it.first.id }.filter { it in text }
                assertWithMessage("$screen with ${change?.key}").that(told).isEmpty()
            }
        }
    }

    @Test
    fun `every number leads back to its thing`() {
        for (screen in GymScreen.names) {
            val page = page(screen, null)
            val json = PageJson(resources, tidy = true)
            val numbers = numbers(json.page(page))
            assertWithMessage(screen).that(numbers.mapNotNull { json.name(it) })
                .containsAtLeastElementsIn(page.things().map { it.first.id })
        }
    }

    @Test
    fun `a thing keeps its number as long as the page is there`() {
        val json = PageJson(resources, tidy = false)
        val before = json.page(page("settings", null)).toString()
        assertThat(json.page(page("settings", null)).toString()).isEqualTo(before)
    }

    @Test
    fun `careless pages have no ids`() {
        val page = page("form", null)
        assertThat(PageJson(resources, tidy = true).page(page).toString()).contains("input_email")
        assertThat(PageJson(resources, tidy = false).page(page).toString()).doesNotContain("input_email")
    }

    @Test
    fun `pages for a real browser`() {
        val folder = File("build/web").apply { mkdirs() }
        val changes = listOf(null, Change.DARK, Change.POPUP_BEFORE, Change.UNDER_KEYBOARD, Change.OTHER_LANGUAGE)
        for (screen in GymScreen.names) {
            for (change in changes) {
                val page = page(screen, change)
                val json = PageJson(resources, Scenes.tellsTags(screen))
                val look = Look(change == Change.DARK, rtl = page.title.lang == Lang.HE, textScale = 1f)
                val told = JSONObject().put("look", json.look(look)).put("page", json.page(page))
                val names = JSONObject()
                page.things().forEach { (thing, _) -> names.put(json.numberOf(thing.id).toString(), thing.id) }
                File(folder, "$screen.${change?.key ?: "plain"}.json").writeText(told.put("names", names).toString())
            }
        }
    }

    private fun PageJson.numberOf(id: String): Int = generateSequence(0) { it + 1 }.first { name(it) == id }

    /** All "n" in a JSON tree. */
    private fun numbers(node: Any?): List<Int> = when (node) {
        is JSONObject -> node.keys().asSequence().toList().flatMap { key ->
            if (key == "n") listOf(node.getInt(key)) else numbers(node.get(key))
        }

        is JSONArray -> (0 until node.length()).flatMap { numbers(node.get(it)) }

        else -> emptyList()
    }
}
