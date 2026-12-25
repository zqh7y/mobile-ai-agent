package com.zqh7y.showonce

import android.app.Application

open class App : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        // The service may be the reason why this process is started, so everything it needs is ready before it is.
        graph = make().also { it.start() }
    }

    /** A computer that runs the tests has no safe for keys and no Google Play. */
    protected open fun make(): AppGraph = AppGraph(this)
}
