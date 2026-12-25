package com.zqh7y.showonce.service

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.Signature
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A fake app has the name of the real one, but never its certificate. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27])
class PhoneTest {
    private val context = RuntimeEnvironment.getApplication()
    private val phone = Phone(context)

    @Before
    fun games() {
        install("com.game", "aabb")
        install("com.chat", "ccdd")
    }

    @Suppress("DEPRECATION")
    private fun install(app: String, by: String) {
        val packages = shadowOf(context.packageManager)
        packages.installPackage(
            PackageInfo().apply {
                packageName = app
                applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = app }
                signatures = arrayOf(Signature(by))
            },
        )
        val main = ComponentName(app, "$app.Main")
        packages.addActivityIfNotPresent(main)
        packages.addIntentFilterForActivity(main, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
    }

    private fun open(app: String, signer: String?) = Step("open $app", StepKind.OPEN_APP, values = StepValues(appPackage = app, appName = app, signer = signer))
    private val tap = Step("tap", StepKind.PRESS_PLACE, values = StepValues(appPackage = "com.game", x = 0.5f, y = 0.5f))
    private fun task(vararg steps: Step) = Task("t", "Play", steps.toList())

    @Test
    fun `a fake is noticed when a task only presses places`() {
        val real = phone.signer("com.game")
        assertThat(real).isNotNull()
        assertThat(phone.problem(task(open("com.game", real), tap), split = false)).isNull()
        assertThat(phone.problem(task(open("com.game", "of somebody else"), tap), split = false)).isEqualTo(StartProblem.CHANGED_APP)
    }

    /** The first button of an app may have been learned without its certificate. The next one still counts. */
    @Test
    fun `a button without a certificate doesn't hide the ones behind it`() {
        val page = screen("com.chat") { button("Go", box = Box(0, 0, 100, 100)) }
        fun press(signer: String?) = Step("p$signer", StepKind.PRESS, com.zqh7y.showonce.brain.MarkMaker.mark(page, 1, com.zqh7y.showonce.brain.WordHash("s"), signer))
        assertThat(phone.problem(task(open("com.chat", null), press(null), press("of somebody else")), split = false)).isEqualTo(StartProblem.CHANGED_APP)
        assertThat(phone.problem(task(open("com.chat", null), press(null), press(phone.signer("com.chat"))), split = false)).isNull()
    }

    @Test
    fun `an old task still runs, and from then on it knows its apps`() {
        val old = task(open("com.game", null), tap, open("com.chat", "known"))
        assertThat(phone.problem(task(open("com.game", null), tap), split = false)).isNull()
        val new = phone.signed(old)
        assertThat(new.steps.map { it.values.signer }).containsExactly(phone.signer("com.game"), null, "known").inOrder()
        assertThat(phone.signed(new)).isSameInstanceAs(new)
    }
}
