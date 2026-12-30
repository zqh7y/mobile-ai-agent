package com.zqh7y.showonce.e2e

import android.os.SystemClock
import android.provider.Settings
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.ShowOnceService
import org.junit.Test

/**
 * The whole first start, from "Hi" to the first task with a time, played with a finger. The app has to be
 * installed anew or emptied right before it, because nobody is new twice. Every page leaves a picture.
 */
class FirstStartTest {
    private val lang = Phone.args.getString("lang", "en")
    private val user = User(lang)

    /** way=straight: without the practice and without a "Not now". */
    private val isStraight = Phone.args.getString("way") == "straight"

    @Test
    fun fromHelloToTheFirstTask() {
        val began = SystemClock.uptimeMillis()
        if (lang != "en") chooseLanguage()
        user.run {
            opensTheApp()
            sees(text("hello"))
            picture("hello")
            if (isStraight) {
                presses(text("in_my_apps"))
            } else {
                presses(text("try_it"))
                sees(text("practice_ask"))
                for (i in listOf(2, 3, 1)) presses(text("page_dot", i))
                picture("practice")
                sees(text("practice_done"))
                picture("practised")
                presses(text("in_my_apps"))

                // Saying no is fine, and then the page comes once more.
                sees(text("disclosure_title"))
                picture("disclosure")
                presses(text("not_now"))
                sees(text("declined"))
                picture("declined")
                presses(text("turn_on"))
            }
            sees(text("disclosure_title"))
            presses(text("agree"))
            // The app says what to do and opens the settings itself. On a slow phone they cover the words before anybody
            // has read them, so the user looks back into the app, and then goes to the settings again.
            check(Phone.until(60_000) { Phone.isInFront(SETTINGS) }) { "the app doesn't open the settings" }
            // On a slow phone the settings are still coming, and would lie on top of our app again.
            check(
                Phone.until(60_000) {
                    opensTheApp()
                    Phone.until(5_000) { Phone.isInFront(Phone.context.packageName) } && !Phone.until(3_000) { Phone.isInFront(SETTINGS) }
                },
            ) { "our app doesn't come back" }
            sees(text("wait_for_switch", text("app_name")))
            picture("switch")
            Phone.shell("am start -a ${Settings.ACTION_ACCESSIBILITY_SETTINGS}")
            check(Phone.until(60_000) { Phone.isInFront(SETTINGS) }) { "the settings don't open" }
            turnOn()
            // The app comes back by itself.
            sees(text("on_first"))
            picture("on")
        }
        println("First start in $lang: ready after ${(SystemClock.uptimeMillis() - began) / 1000} s on this phone")
        val button = showsOneTask()
        user.run {
            sees(many("got_it", 2, 2))
            sees(text("ok"))
            picture("shown")
            presses(text("ok"))
            sees(text("try_free"))
            picture("name")
        }
        // The next day.
        Gym.open("go_online", lang = lang, alone = true)
        Gym.forget()
        user.run {
            opensTheApp()
            presses(text("choice_run"))
            sees(text("ok_q"))
            picture("tried")
            presses(text("choice_yes"))
            sees(text("saved"))
            picture("saved")
        }
        assertThat(Gym.truth().map { it.kind to it.id }).containsExactly("press" to button)
        println("First task in $lang after ${(SystemClock.uptimeMillis() - began) / 1000} s on this phone")
    }

    private fun chooseLanguage() {
        val english = User("en")
        english.opensTheApp()
        english.sees(english.text("hello"))
        english.writes("language ${if (lang == "ru") "russian" else lang}")
        user.sees(user.text("language_set"))
    }

    /** What the user does in the settings of his phone. */
    private fun turnOn() {
        Phone.shell("settings put secure enabled_accessibility_services ${Phone.context.packageName}/${ShowOnceService::class.java.name}")
        Phone.shell("settings put secure accessibility_enabled 1")
        check(Phone.until(30_000) { Link.service.value != null }) { "Android doesn't start the service" }
    }

    /** @return the secret id of the button that was pressed. */
    private fun showsOneTask(): String {
        user.records()
        // The sentence goes away after a few seconds. On a slow phone it is gone before a test can read it.
        user.sees(dot(0))
        user.picture("watching")
        Gym.open("go_online", lang = lang, alone = true)
        val page = Gym.quietPage()
        val id = checkNotNull(page.target)
        val box = checkNotNull(page[id]).box
        user.sees(dot(1))
        Phone.tap(box.centerX(), box.centerY())
        user.sees(dot(2))
        user.picture("two-steps")
        user.sees(user.text("choice_done"))
        user.picture("finish")
        user.presses(user.text("choice_done"))
        return id
    }

    /** The number on the bubble, as somebody hears it who can't see it. */
    private fun dot(steps: Int) = user.many("bubble_steps", steps, steps)

    private companion object {
        const val SETTINGS = "com.android.settings"
    }
}
