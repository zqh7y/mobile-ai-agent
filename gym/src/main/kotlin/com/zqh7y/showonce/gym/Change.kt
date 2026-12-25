package com.zqh7y.showonce.gym

/**
 * What can be different from the day the task was shown. [key] is the name used in adb commands. It never changes,
 * because saved test runs use it.
 */
enum class Change {
    MOVED,
    RESIZED,
    OTHER_ORDER,
    OTHER_CASE,
    OTHER_WORDING,
    OPPOSITE_WORDING,
    OTHER_LANGUAGE,
    ID_CHANGED,
    NO_ID,
    ICON_INSTEAD_OF_TEXT,
    TEXT_AND_DESCRIPTION_CHANGED,
    TWICE,
    ROW_MISSING,
    NEW_ROW_ON_TOP,
    POPUP_BEFORE,
    POPUP_AFTER,
    SLOWER_3,
    SLOWER_10,
    OTHER_KIT,
    TEXT_130,
    TEXT_200,
    DARK,
    LANDSCAPE,
    SCROLLED_AWAY,
    OTHER_TAB,
    COUNTERS_CHANGED,
    PRICES_CHANGED,
    DATE_CHANGED,
    DISABLED_FIRST,
    UNDER_KEYBOARD,
    UNDER_OUR_BAR,
    LOGGED_OUT,
    CRASHED,
    TARGET_GONE,

    /** For shows: classic pages are gone together with the press, so Android never hears of it. */
    AT_ONCE,
    ;

    val key: String get() = name.lowercase()

    companion object {
        fun of(key: String): Change =
            requireNotNull(entries.firstOrNull { it.key == key }) { "no such change: $key" }
    }
}
