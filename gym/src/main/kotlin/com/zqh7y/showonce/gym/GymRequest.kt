package com.zqh7y.showonce.gym

/** How a page is built. Real apps are built in these four ways too. */
enum class Kit {
    VIEWS,
    COMPOSE,
    WEB,
    CANVAS,
    ;

    val key: String get() = name.lowercase()

    companion object {
        fun of(key: String): Kit = requireNotNull(entries.firstOrNull { it.key == key }) { "no such kit: $key" }
    }
}

enum class Lang {
    EN,
    RU,
    HE,
    ;

    val key: String get() = name.lowercase()
    val rtl: Boolean get() = this == HE

    companion object {
        fun of(key: String): Lang = requireNotNull(entries.firstOrNull { it.key == key }) { "no such language: $key" }
    }
}

/**
 * What the gym shows: one screen, drawn by one kit, with some changes. The same request gives the same page, only dates
 * follow the calendar.
 */
data class GymRequest(
    /** One of [GymScreen.names]. */
    val screen: String,
    val kit: Kit = Kit.VIEWS,
    val changes: Set<Change> = emptySet(),
    val seed: Int = 1,
    val lang: Lang = Lang.EN,
    /** How long the page loads, in milliseconds. Null means as long as this screen usually needs. */
    val delay: Long? = null,
)
