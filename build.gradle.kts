plugins {
    id("showonce.root")
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.roborazzi) apply false
}

// What `verify` needs from the modules.
tasks.named("verify") {
    dependsOn(
        ":core:model:test", ":core:brain:test", ":core:chat:test", ":core:tokens:test", ":core:pen:test",
        ":data:testDebugUnitTest", ":billing:testDebugUnitTest", ":service:testDebugUnitTest", ":gym:testDebugUnitTest",
        // Runs the tests of the app, too, and compares every page with its picture.
        ":app:verifyRoborazziDebug",
        ":bench:benchShort", ":app:lintRelease", ":service:lintRelease", ":data:lintRelease", ":billing:lintRelease",
        ":app:checkManifest", ":app:checkLibraries", ":app:checkSize", ":app:partsList",
    )
}
