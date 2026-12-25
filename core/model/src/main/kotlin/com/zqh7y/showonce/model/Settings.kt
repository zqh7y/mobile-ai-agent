package com.zqh7y.showonce.model

import kotlinx.serialization.Serializable

@Serializable
enum class Language { PHONE, ENGLISH, RUSSIAN }

/** White page or black page. */
@Serializable
enum class Theme { PHONE, LIGHT, DARK }

/** How long the ring is shown before a press. */
@Serializable
enum class Speed(val ringMillis: Long) { CAREFUL(700), NORMAL(250), FAST(80) }

/** What the user chose, and what the app has to remember about itself. */
@Serializable
data class Settings(
    val language: Language = Language.PHONE,
    val theme: Theme = Theme.PHONE,
    val speed: Speed = Speed.NORMAL,
    val vibrate: Boolean = true,
    /** Ask for the phone's own screen lock before opening the app. */
    val appLock: Boolean = false,
    /** Apps the user told us never to touch. */
    val noTouch: Set<String> = emptySet(),
    /** Apps that hide their presses, noticed during earlier shows. */
    val hiding: Set<String> = emptySet(),
    /** When the user pressed "Agree and turn on", or 0. Without it the service never watches and never works. */
    val agreedAt: Long = 0,
)
