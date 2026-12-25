package com.zqh7y.showonce.gym

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import com.google.common.truth.Truth.assertThat
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The app's half of the talk between the app and the page. The test plays the page, because there is no browser. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
internal class WebKitTest {
    private val phone = Phone.start()
    private val web: WebView get() = phone.windows().firstNotNullOf { it.find() }

    @After
    fun close() = phone.close()

    @Test
    fun `waits until the page is there`() {
        phone.show(GymRequest("settings", Kit.WEB))
        assertThat(shadowOf(web).lastLoadedUrl).isEqualTo("file:///android_asset/gym/page.html")
        assertThat(shadowOf(web).lastEvaluatedJavascript).isNull()
        page("ready")
        assertThat(shown().getString("title")).isEqualTo("Settings")
    }

    @Test
    fun `a press on a switch turns it on`() {
        open("settings")
        assertThat(find("Use Wi-Fi").has("on")).isFalse()
        page("press", numberOf("Use Wi-Fi"))
        assertThat(phone.pressed()).containsExactly("settings.wifi")
        assertThat(phone.log("switch").single().getBoolean("on")).isTrue()
        assertThat(find("Use Wi-Fi").getBoolean("on")).isTrue()
    }

    @Test
    fun `what is typed is in the log and stays on the page`() {
        open("form")
        page("type", numberOf("Password"), "1234")
        phone.later(300)
        assertThat(phone.log("type").single().getString("text")).isEqualTo("••••")
        page("press", numberOf("I agree to the rules"))
        assertThat(find("Password").getString("value")).isEqualTo("1234")
    }

    @Test
    fun `boxes are counted from the corner of the page`() {
        open("go_online")
        val number = numberOf("Go online")
        GymScreen.writeLayout()
        assertThat(shadowOf(web).lastEvaluatedJavascript).isEqualTo("gym.boxes()")
        shadowOf(web).lastEvaluatedJavascriptCallback?.onReceiveValue("[[$number,100,200,300,400]]")
        val corner = IntArray(2).also { web.getLocationOnScreen(it) }
        val thing = phone.log("layout").single().getJSONArray("things").getJSONObject(0)
        assertThat(thing.getString("id")).isEqualTo("shift.go")
        assertThat(thing.getJSONArray("box").toString())
            .isEqualTo("[${corner[0] + 100},${corner[1] + 200},${corner[0] + 300},${corner[1] + 400}]")
    }

    @Test
    fun `an unknown number does nothing`() {
        open("go_online")
        page("press", 9_999)
        page("turn", 9_999, 1)
        page("end", 9_999)
        assertThat(phone.pressed()).isEmpty()
    }

    @Test
    fun `another kit can be the web`() {
        val seed = generateSequence(1) { it + 1 }.first { seed ->
            phone.show(GymRequest("form", Kit.VIEWS, setOf(Change.OTHER_KIT), seed))
            phone.log("open").single().getString("kit") == "web"
        }
        assertThat(seed).isLessThan(20)
        page("ready")
        assertThat(shown().getString("title")).isEqualTo("New account")
    }

    private var last = JSONObject()

    private fun open(screen: String) {
        phone.show(GymRequest(screen, Kit.WEB))
        page("ready")
    }

    /** The newest version of the page that the app sent. */
    private fun shown(): JSONObject {
        val script = shadowOf(web).lastEvaluatedJavascript.orEmpty()
        if (script.startsWith("gym.show(")) last = JSONObject(script.removePrefix("gym.show(").removeSuffix(")"))
        return last
    }

    private fun find(text: String): JSONObject = checkNotNull(shown().find(text)) { "no $text in $last" }

    private fun numberOf(text: String): Int = find(text).getInt("n")

    /** Calls the app the way the script does. */
    private fun page(name: String, vararg values: Any) {
        val app = shadowOf(web).getJavascriptInterface("phone")
        val types = values.map { if (it is Int) Int::class.java else String::class.java }
        app.javaClass.getMethod(name, *types.toTypedArray()).apply { isAccessible = true }.invoke(app, *values)
        phone.settle()
    }

    private fun Any.find(text: String): JSONObject? = when (this) {
        is JSONObject -> takeIf { optString("text") == text && has("n") }
            ?: keys().asSequence().toList().firstNotNullOfOrNull { get(it).find(text) }

        is JSONArray -> (0 until length()).firstNotNullOfOrNull { get(it).find(text) }

        else -> null
    }

    private fun View.find(): WebView? = when (this) {
        is WebView -> this
        is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).find() }
        else -> null
    }
}
