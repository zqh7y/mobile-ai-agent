package com.zqh7y.showonce.gym

import android.content.pm.ActivityInfo
import android.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.gym.GymTarget.State
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Changes that the page itself knows nothing about: time, light, size and the way the phone is held. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = Phone.SIZE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class PhoneChangesTest(private val kit: Kit) {
    private val phone = Phone.start()

    @After
    fun close() = phone.close()

    private fun show(screen: String, vararg changes: Change, delay: Long? = null) =
        phone.show(GymRequest(screen, kit, changes.toSet(), seed = 7, delay = delay))

    @Test
    fun `a slow page comes when it is due and not earlier`() {
        val cases = listOf(
            listOf<Change>() to 2_000L,
            listOf(Change.SLOWER_3) to 6_000L,
            listOf(Change.SLOWER_10) to 20_000L,
        )
        for ((changes, due) in cases) {
            show("slow", *changes.toTypedArray())
            assertThat(phone.log("open").single().getString("page")).isEqualTo("loading")
            assertThat(GymScreen.target().state).isEqualTo(State.HIDDEN)
            phone.later(due - 100)
            assertWithMessage("$changes, just before").that(GymScreen.layout()).isEmpty()
            phone.later(100)
            assertWithMessage("$changes, then").that(GymScreen.target().state).isEqualTo(State.HERE)
            assertThat(phone.log("open").last().getString("page")).isEqualTo("training")
        }
    }

    @Test
    fun `adb decides how long a page loads`() {
        show("form", delay = 500)
        phone.later(450)
        assertThat(GymScreen.layout()).isEmpty()
        phone.later(50)
        assertThat(GymScreen.target().state).isEqualTo(State.HERE)
    }

    @Test
    fun `a slow app also answers late`() {
        show("go_online", Change.SLOWER_3)
        phone.later(1_200)
        phone.tap("shift.go")
        phone.later(900)
        assertThat(phone.thing("shift.go")).isNotNull()
        phone.later(300)
        assertThat(phone.thing("shift.go")).isNull()
        assertThat(phone.thing("shift.go.opposite")).isNotNull()
    }

    @Test
    fun `a dark page is dark`() {
        show("messages")
        assertThat(paper()).isGreaterThan(0.9f)
        show("messages", Change.DARK)
        assertThat(paper()).isLessThan(0.2f)
    }

    /** How light the paper is, looked at in a corner where nothing stands. */
    private fun paper(): Float = phone.look { Color.luminance(it.getPixel(it.width / 2, it.height * 7 / 8)) }

    @Test
    fun `large text needs more room`() {
        val heights = listOf(null, Change.TEXT_130, Change.TEXT_200).map { change ->
            show("web_form", *listOfNotNull(change).toTypedArray())
            // The heading above it takes one line, then two.
            checkNotNull(phone.thing("web_form.name")).box.top
        }
        assertThat(heights).isInStrictOrder()
    }

    @Test
    fun `landscape is asked for and works`() {
        show("checkout", Change.LANDSCAPE)
        assertThat(phone.activity.requestedOrientation).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        phone.turn()
        assertThat(phone.activity.screen.run { width() > height() }).isTrue()
        everyTargetCanBePressed(Change.LANDSCAPE)
        show("checkout")
        assertThat(phone.activity.requestedOrientation).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
    }

    @Test
    @Config(qualifiers = "w320dp-h533dp-hdpi")
    fun `a small old phone is big enough`() = everyTargetCanBePressed()

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun `a tablet is not too big`() = everyTargetCanBePressed()

    private fun everyTargetCanBePressed(vararg changes: Change) {
        val problems = GymScreen.names.mapNotNull { screen ->
            show(screen, *changes)
            val target = Tester(phone, screen, kit).reach()
            target?.let { phone.tap(it.id) }
            val done = target != null && phone.pressed().lastOrNull() == target.id
            if (done) null else "$screen: $target, ${GymScreen.layout()}, ${phone.pressed()}"
        }
        assertThat(problems).isEmpty()
    }

    @Test
    fun `an app that crashes is gone after the first press`() {
        show("go_online", Change.CRASHED)
        assertThat(phone.activity.isFinishing).isFalse()
        phone.tap("shift.go")
        assertThat(phone.activity.isFinishing).isTrue()
        assertThat(phone.pressed()).containsExactly("shift.go")
        // The press was still told, but nothing came of it.
        assertThat(phone.thing("shift.go.opposite")).isNull()
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun kits(): List<Array<Any>> = listOf(arrayOf(Kit.VIEWS), arrayOf(Kit.COMPOSE), arrayOf(Kit.CANVAS))
    }
}
