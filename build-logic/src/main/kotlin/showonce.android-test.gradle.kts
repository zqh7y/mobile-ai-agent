plugins {
    id("com.android.test")
}

// Tests that run on a virtual phone, inside the debug app.
android {
    compileSdk {
        version = release(libVersion("compileSdk").toInt()) { minorApiLevel = libVersion("compileSdkMinor").toInt() }
    }
    defaultConfig {
        minSdk = libVersion("minSdk").toInt()
        targetSdk = libVersion("targetSdk").toInt()
        testInstrumentationRunner = "com.zqh7y.showonce.e2e.Runner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { disable += AndroidLint.off }
}

androidComponents {
    beforeVariants { it.enable = it.buildType == "debug" }
}

kotlin { compilerOptions { allWarningsAsErrors = true } }
