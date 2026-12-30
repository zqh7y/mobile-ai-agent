package com.zqh7y.showonce.pages

import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.view.WindowManager
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.R
import com.zqh7y.showonce.WholeAppTest
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Theme
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.ServiceSettings
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import com.zqh7y.showonce.service.R as ServiceR

/** Every line of the settings is pressed in the finished app, and it counts at once. */
class SettingsInTheAppTest : WholeAppTest() {
    private val saved: Settings get() = graph.store.settings.value

    /** What the part that watches and works hears about it. */
    private val works: ServiceSettings get() = checkNotNull(Link.host).settings()

    private fun settings() {
        lives()
        opens()
        graph.places.open(Page.SETTINGS)
        finger.waitsFor(say(R.string.settings_title))
    }

    private fun <T> choose(line: Int, word: Int, now: T, what: () -> T) {
        finger.press(say(word), under = say(line))
        finger.until("$now") { what() == now }
        // Saved first, drawn a moment later.
        finger.until("$now is shown") { finger.isChosen(say(word), under = say(line)) }
    }

    /** A line with a switch. */
    private fun turn(line: Int, now: Boolean, what: () -> Boolean) {
        finger.press(say(line))
        finger.until("$now") { what() == now }
        finger.pass()
    }

    @Test
    fun `the language counts for the pages and for what stands on top of other apps`() {
        settings()
        finger.press("Русский")
        finger.until("Russian") { saved.language == Language.RUSSIAN }
        finger.waitsFor("Настройки")
        assertThat(checkNotNull(Link.host).texts().getString(ServiceR.string.choice_no)).isEqualTo("Нет")
        finger.press("English")
        finger.until("English") { saved.language == Language.ENGLISH }
        finger.waitsFor("Settings")
        assertThat(checkNotNull(Link.host).texts().getString(ServiceR.string.choice_no)).isEqualTo("No")
        choose(R.string.settings_language, R.string.settings_like_phone, Language.PHONE) { saved.language }
    }

    @Test
    fun `the look`() {
        settings()
        choose(R.string.settings_look, R.string.settings_dark, Theme.DARK) { saved.theme }
        assertThat(works.ink).isEqualTo(Ink.DARK)
        choose(R.string.settings_look, R.string.settings_light, Theme.LIGHT) { saved.theme }
        assertThat(works.ink).isEqualTo(Ink.LIGHT)
        choose(R.string.settings_look, R.string.settings_like_phone, Theme.PHONE) { saved.theme }
    }

    @Test
    fun `the speed and the vibration`() {
        settings()
        choose(R.string.settings_speed, R.string.settings_careful, Speed.CAREFUL) { works.speed }
        choose(R.string.settings_speed, R.string.settings_fast, Speed.FAST) { works.speed }
        choose(R.string.settings_speed, R.string.settings_normal, Speed.NORMAL) { works.speed }
        turn(R.string.settings_vibration, false) { works.vibrate }
        turn(R.string.settings_vibration, true) { works.vibrate }
    }

    @Test
    fun `with the lock nobody sees the app before the phone said yes`() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        settings()
        finger.press(say(R.string.settings_lock))
        finger.until("the lock") { saved.appLock }
        finger.until("no pictures of the app") { isSecret() }
        graph.lock.opened()
        finger.waitsFor(say(R.string.settings_title))
        turn(R.string.settings_lock, false) { saved.appLock }
        finger.until("pictures of the app") { !isSecret() }
    }

    private fun isSecret() = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    @Test
    fun `without a screen lock there is nothing to ask for, so the line isn't there`() {
        settings()
        assertThat(finger.readAll()).doesNotContain(say(R.string.settings_lock))
    }

    @Test
    fun `an app that is never touched is chosen, and taken away again`() {
        for (name in listOf("Chess", "Notes")) install("com.example.${name.lowercase()}", name)
        settings()
        finger.press(say(R.string.settings_no_touch))
        finger.waitsFor("Chess")
        finger.press("Chess")
        finger.until("chess is closed") { works.noTouch == setOf("com.example.chess") }
        finger.press("Notes")
        finger.until("both are closed") { works.noTouch == setOf("com.example.chess", "com.example.notes") }
        finger.press("Chess")
        finger.until("chess is open again") { works.noTouch == setOf("com.example.notes") }
    }

    private fun install(id: String, name: String) {
        val packages = shadowOf(app.packageManager)
        val start = ComponentName(id, "$id.Start")
        packages.installPackage(
            PackageInfo().apply {
                packageName = id
                applicationInfo = ApplicationInfo().apply {
                    packageName = id
                    nonLocalizedLabel = name
                }
            },
        )
        packages.addActivityIfNotPresent(start)
        packages.addIntentFilterForActivity(start, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
    }

    @Test
    fun `save asks for a password and then where the file goes`() {
        settings()
        finger.press(say(R.string.settings_save))
        finger.waitsFor(say(R.string.save_title))
        finger.write(say(R.string.save_password), "12345678")
        finger.press(say(R.string.save_go))
        var asked: Intent? = null
        finger.until("the window for the place") { shadowOf(activity).nextStartedActivityForResult?.also { asked = it.intent } != null }
        assertThat(asked?.action).isEqualTo(Intent.ACTION_CREATE_DOCUMENT)
    }

    @Test
    fun `load asks which file`() {
        settings()
        finger.press(say(R.string.settings_load))
        finger.waitsFor(say(R.string.load_title))
        finger.press(say(R.string.load_pick))
        assertThat(shadowOf(activity).nextStartedActivityForResult?.intent?.action).isEqualTo(Intent.ACTION_OPEN_DOCUMENT)
    }

    @Test
    fun `report opens the report`() {
        settings()
        finger.press(say(R.string.settings_report))
        finger.waitsFor(say(R.string.report_what))
    }

    @Test
    fun `everything is deleted only after a yes`() {
        settings()
        finger.press(say(R.string.settings_delete))
        assertThat(finger.sees(say(R.string.settings_delete_q))).isTrue()
        finger.press(say(ServiceR.string.choice_no))
        finger.pass()
        assertThat(finger.sees(say(R.string.settings_delete_q))).isFalse()
        assertThat(graph.store.tasks.value).hasSize(1)

        finger.press(say(R.string.settings_delete))
        finger.press(say(R.string.settings_delete_yes), under = say(R.string.settings_delete_q))
        finger.until("nothing is left") { graph.store.tasks.value.isEmpty() && saved == Settings() }
        finger.until("the chat") { graph.places.now.page == Page.CHAT }
    }

    @Test
    fun `whose app it is stands at the end`() {
        settings()
        val last = finger.readAll()
        assertThat(last).contains(say(R.string.legal_rights))
        assertThat(say(R.string.legal_rights)).startsWith("© 2")
    }
}
