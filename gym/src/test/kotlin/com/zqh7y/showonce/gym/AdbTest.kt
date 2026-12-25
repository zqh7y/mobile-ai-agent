package com.zqh7y.showonce.gym

import android.content.Intent
import android.graphics.Rect
import androidx.test.core.app.ApplicationProvider.getApplicationContext
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.gym.stage.GymLog
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/** The gym the way the emulator tests use it: orders with `am start`, questions with a broadcast, answers in logcat. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
internal class AdbTest {
    private var opened: Phone<GymActivity>? = null

    @After
    fun close() {
        opened?.run {
            controller.pause().stop().destroy()
            settle()
        }
        opened = null
    }

    /** `am start -n com.zqh7y.showonce.gym/.GymActivity`. There is never more than one gym at a time. */
    private fun start(extras: Intent.() -> Unit = {}): Phone<GymActivity> {
        close()
        ShadowLog.clear()
        val phone = Phone(Robolectric.buildActivity(GymActivity::class.java, order(extras)).setup())
        opened = phone
        phone.settle()
        return phone
    }

    private fun order(extras: Intent.() -> Unit): Intent =
        Intent(getApplicationContext(), GymActivity::class.java).apply(extras)

    private fun Phone<*>.askForLayout(): List<JSONObject> {
        ShadowLog.clear()
        activity.sendBroadcast(Intent("com.zqh7y.showonce.gym.LAYOUT"))
        settle()
        return log("layout")
    }

    @Test
    fun `shows what was ordered`() {
        val phone = start {
            putExtra("screen", "go_online")
            putExtra("kit", "views")
            putExtra("changes", "moved, dark")
            putExtra("seed", 7)
            putExtra("lang", "ru")
        }
        val line = phone.log("open").single()
        assertThat(line.getString("screen")).isEqualTo("go_online")
        assertThat(line.getString("kit")).isEqualTo("views")
        assertThat(line.getJSONArray("changes").toString()).isEqualTo("""["moved","dark"]""")
        assertThat(line.getInt("seed")).isEqualTo(7)
        assertThat(line.getString("lang")).isEqualTo("ru")
        assertThat(phone.texts()).contains("Выйти на линию")
    }

    @Test
    fun `without an order there is the last one`() {
        start {
            putExtra("screen", "calendar")
            putExtra("kit", "compose")
            putExtra("changes", "resized,crashed")
            putExtra("seed", 3)
            putExtra("lang", "he")
            putExtra("delay", 100)
        }
        val phone = start()
        phone.later(100)
        val line = phone.log("open").last()
        assertThat(line.getString("page")).isEqualTo("calendar")
        assertThat(line.getString("kit")).isEqualTo("compose")
        // Opened again after a crash it works, like real apps mostly do.
        assertThat(line.getJSONArray("changes").toString()).isEqualTo("""["resized"]""")
        assertThat(line.getInt("seed")).isEqualTo(3)
        assertThat(line.getString("lang")).isEqualTo("he")
    }

    @Test
    fun `a new order replaces the screen, the launcher doesn't`() {
        val phone = start { putExtra("screen", "form") }
        phone.controller.newIntent(order { putExtra("screen", "map") })
        phone.settle()
        assertThat(phone.log("open").map { it.getString("screen") }).containsExactly("form", "map").inOrder()
        phone.controller.newIntent(order {})
        phone.settle()
        assertThat(phone.log("open")).hasSize(2)
    }

    @Test
    fun `numbers can come as text`() {
        val phone = start {
            putExtra("screen", "form")
            putExtra("seed", "12")
            putExtra("delay", "300")
        }
        assertThat(phone.log("open").single().getInt("seed")).isEqualTo(12)
        assertThat(phone.log("open").single().getString("page")).isEqualTo("loading")
        phone.later(300)
        assertThat(phone.log("open").last().getString("page")).isEqualTo("form")
    }

    @Test
    fun `a wrong order is told and nothing crashes`() {
        val wrong = mapOf(
            "screen" to "chess",
            "kit" to "flutter",
            "changes" to "moved,upside_down",
            "lang" to "fr",
            "seed" to "seven",
        )
        for ((name, value) in wrong) {
            val phone = start {
                putExtra("screen", "form")
                putExtra(name, value)
            }
            val told = phone.log("error").single().getString("text")
            assertThat(told).contains(value.substringAfter(','))
            assertWithMessage(told).that(phone.log("open")).isEmpty()
        }
    }

    @Test
    fun `a broadcast tells what can be pressed`() {
        val phone = start { putExtra("screen", "chat_open") }
        val line = phone.askForLayout().single()
        assertThat(line.has("part")).isFalse()
        assertThat(line.getJSONObject("target").toString()).isEqualTo("""{"id":"chat.send","state":"here"}""")
        assertThat(things(listOf(line))).isEqualTo(GymScreen.layout())
    }

    @Test
    fun `long answers come in parts that logcat doesn't cut`() {
        val many = List(100) { i -> GymThing("feed.follow.$i", Rect(i, 2 * i, 3 * i, 4 * i), i == 50, i % 7 != 0) }
        GymLog(GymRequest("feed"), Kit.VIEWS).layout(many, GymTarget("feed.follow.50", GymTarget.State.HERE))
        val messages = ShadowLog.getLogsForTag("GYM").map { it.msg }
        assertThat(messages.maxOf { it.length }).isIn(3_000..3_500)
        val lines = messages.map { JSONObject(it) }
        assertThat(lines.map { it.getInt("part") }).isEqualTo((1..lines.size).toList())
        assertThat(lines.map { it.getInt("parts") }.distinct()).containsExactly(lines.size)
        assertThat(things(lines)).isEqualTo(many)
    }

    @Test
    fun `no two lines are the same, or Android would leave some of them out`() {
        val log = GymLog(GymRequest("chat"), Kit.VIEWS)
        repeat(3) { log.press("chat.send") }
        val messages = ShadowLog.getLogsForTag("GYM").map { it.msg }
        assertThat(messages).hasSize(3)
        assertThat(messages.toSet()).hasSize(3)
        assertThat(messages.map { JSONObject(it).getString("id") }.toSet()).containsExactly("chat.send")
    }

    private fun things(lines: List<JSONObject>): List<GymThing> = lines.flatMap { line ->
        val things = line.getJSONArray("things")
        (0 until things.length()).map { i ->
            things.getJSONObject(i).run {
                val (left, top, right, bottom) = getJSONArray("box").let { box -> List(4) { box.getInt(it) } }
                GymThing(getString("id"), Rect(left, top, right, bottom), getBoolean("target"), getBoolean("enabled"))
            }
        }
    }

    @Test
    fun `the answer says when the target is hidden or gone`() {
        val hidden = start {
            putExtra("screen", "go_online")
            putExtra("changes", "logged_out")
        }.askForLayout().single()
        assertThat(hidden.getJSONObject("target").toString()).isEqualTo("""{"id":"shift.go","state":"hidden"}""")
        val gone = start {
            putExtra("screen", "go_online")
            putExtra("changes", "target_gone")
        }.askForLayout().single()
        assertThat(gone.getJSONObject("target").toString()).isEqualTo("""{"id":"shift.go","state":"gone"}""")
    }

    @Test
    fun `back leaves inner pages first and then the app`() {
        val phone = start { putExtra("screen", "chat") }
        phone.tap("people.row.anna")
        phone.activity.onBackPressedDispatcher.onBackPressed()
        phone.settle()
        assertThat(phone.log("open").map { it.getString("page") }).containsExactly("people", "chat", "people").inOrder()
        assertThat(phone.activity.isFinishing).isFalse()
        phone.activity.onBackPressedDispatcher.onBackPressed()
        phone.settle()
        assertThat(phone.log("open")).hasSize(3)
        assertThat(phone.activity.isFinishing).isFalse()
    }

    /** The page keeps its state when the phone is turned, because the activity takes care of that itself. */
    @Test
    fun `turning the phone changes nothing on the page`() {
        val phone = start { putExtra("screen", "settings") }
        phone.tap("settings.wifi")
        val before = phone.activity
        phone.turn()
        assertThat(phone.activity).isSameInstanceAs(before)
        phone.tap("settings.wifi")
        assertThat(phone.log("switch").map { it.getBoolean("on") }).containsExactly(true, false).inOrder()
    }
}
