package com.zqh7y.showonce.own

import com.zqh7y.showonce.App
import com.zqh7y.showonce.service.Link

/** The owner's own version: the same app, and it keeps the last runs so that he can show what went wrong. */
class OwnApp : App() {
    val kept: Kept by lazy { Kept(this) }

    override fun onCreate() {
        super.onCreate()
        Link.hears = Recorder(kept::keep, { Facts.of(this, it) })::hears
    }
}
