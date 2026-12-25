package com.zqh7y.showonce.e2e

/** How the whole phone looks and speaks. */
object Looks {
    fun are(dark: Boolean, letters: String) {
        Phone.shell("cmd uimode night ${if (dark) "yes" else "no"}")
        Phone.shell("settings put system font_scale $letters")
    }

    fun usual() {
        are(dark = false, letters = "1.0")
        Phone.speak("en-US")
    }
}
