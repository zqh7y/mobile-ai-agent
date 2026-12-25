package com.zqh7y.showonce

import android.app.Application

class App : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        // The service may be the reason why this process is started, so everything it needs is ready before it is.
        graph = AppGraph(this).also { it.start() }
    }
}
