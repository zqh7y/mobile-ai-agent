package com.zqh7y.showonce.e2e

import android.os.SystemClock
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Task
import org.junit.After
import org.junit.Test

/**
 * Takes the pictures for Google Play from the real app (docs/play/pictures.md). It tests nothing, so nobody runs it by accident:
 * it needs `-e pictures yes`. `tools/store-pictures.py` puts the words above them.
 */
class StoreTest {
    private val lang = Phone.args.getString("lang", "en")
    private val user = User(lang)
    private val isWanted = Phone.args.getString("pictures") == "yes"

    @After
    fun tidy() {
        if (OurApp.isBusy) OurApp.stop()
    }

    private fun picture(name: String) = Phone.picture("$lang-$name")

    private fun show(screen: String): Task {
        Gym.open(screen, lang = lang)
        Gym.quietPage()
        OurApp.show()
        Hand.press(Hand.TARGET)
        return OurApp.done()
    }

    /** What the app shows over other apps. */
    @Test
    fun overOtherApps() {
        if (!isWanted) return
        OurApp.speaking = user.speaking
        Gym.open("go_online", lang = lang, seed = SEED)
        Gym.quietPage()
        OurApp.show()
        OurApp.seenAfter(SystemClock.elapsedRealtime())
        SystemClock.sleep(2_000)
        picture("show")
        Hand.press(Hand.TARGET)
        val online = OurApp.done()

        // The ring is there for less than a second.
        OurApp.settings = OurApp.settings.copy(speed = Speed.CAREFUL)
        Gym.open("go_online", lang = lang, seed = SEED)
        Gym.quietPage()
        Phone.home()
        var n = 0
        OurApp.hears = { e -> if (e is RunEffect.Act && e.ring > 0) Thread { repeat(4) { picture("works-${n++}") } }.start() }
        OurApp.run(online)
        SystemClock.sleep(3_000)
        OurApp.hears = {}

        // Two people have the same name, so it always asks.
        asksOrWaits("contacts", "asks")
        asksOrWaits("checkout", "pay")
    }

    private fun asksOrWaits(screen: String, name: String) {
        val task = show(screen)
        Gym.open(screen, lang = lang, seed = SEED)
        Gym.quietPage()
        Phone.home()
        OurApp.start(task)
        Phone.until(60_000) { OurApp.asked != null || !OurApp.isBusy }
        SystemClock.sleep(3_000)
        picture(name)
        OurApp.stop()
        OurApp.end(task)
    }

    /** Our own pages. The first start has to be over, with one task in the app. */
    @Test
    fun ourOwnPages() {
        if (!isWanted) return
        // "8:00" in both languages, whatever the phone does by itself.
        Phone.shell("settings put system time_12_24 24")
        user.opensTheApp()
        user.writes(if (lang == "ru") "Это безопасно?" else "Is it private?")
        user.sees(user.text("privacy"))
        withoutKeyboard("offline")
        val daily = if (lang == "ru") "запускай каждый день в 8 утра" else "run it every day at 8 am"
        user.writes(daily)
        SystemClock.sleep(4_000)
        withoutKeyboard("daily")
        // Closing the keyboard doesn't leave the chat in which the answer stands.
        user.sees(daily)
        check(!keyboard()) { "back doesn't close the keyboard" }
    }

    private fun keyboard(): Boolean = Phone.shell("dumpsys input_method").contains("mInputShown=true")

    private fun withoutKeyboard(name: String) {
        if (keyboard()) Phone.back()
        SystemClock.sleep(2_000)
        picture(name)
    }

    private companion object {
        const val SEED = 7
    }
}
