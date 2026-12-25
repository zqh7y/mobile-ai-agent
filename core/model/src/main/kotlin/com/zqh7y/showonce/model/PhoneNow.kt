package com.zqh7y.showonce.model

/** Can the phone be used for a run right now? */
enum class PhoneNow {
    /** In use, and nothing would be disturbed. */
    FREE,

    /** A call, an open keyboard, the camera, navigation, another run or a show. */
    BUSY,

    /** Locked, or the screen is off. */
    LOCKED,
}
