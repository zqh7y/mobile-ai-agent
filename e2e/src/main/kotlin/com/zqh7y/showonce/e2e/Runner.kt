package com.zqh7y.showonce.e2e

import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import com.zqh7y.showonce.service.Link

/**
 * Switches the service off before the app is killed at the end. Otherwise Android thinks that the service crashed, and
 * doesn't start it again before the app is installed anew.
 */
class Runner : AndroidJUnitRunner() {
    override fun finish(resultCode: Int, results: Bundle?) {
        // The way through the shell is sometimes closed already.
        runOnMainSync { Link.service.value?.disableSelf() }
        Phone.until(10_000) { Link.service.value == null }
        super.finish(resultCode, results)
    }
}
