plugins {
    id("com.android.application")
}

android {
    compileSdk {
        version = release(libVersion("compileSdk").toInt()) { minorApiLevel = libVersion("compileSdkMinor").toInt() }
    }
    defaultConfig {
        minSdk = libVersion("minSdk").toInt()
        targetSdk = libVersion("targetSdk").toInt()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { AndroidTests.configure(it, project) }
        }
    }
    lint {
        abortOnError = true
        warningsAsErrors = true
        checkDependencies = false
        disable += AndroidLint.off
    }
    sourceSets.getByName("test") { kotlin.directories += "src/acceptance/kotlin" }
}

kotlin { compilerOptions { allWarningsAsErrors = true } }

dependencies {
    "testImplementation"(lib("junit"))
    "testImplementation"(lib("truth"))
    "testImplementation"(lib("robolectric"))
    "testImplementation"(lib("androidx-test-core"))
    "testImplementation"(lib("androidx-test-ext"))
}
