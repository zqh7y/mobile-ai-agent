// Tests on a virtual phone: real touches, the real service, real screens. They run inside the debug app.
plugins {
    id("showonce.android-test")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.zqh7y.showonce.e2e"
    targetProjectPath = ":app"
}

dependencies {
    // These are in the app already.
    compileOnly(project(":service"))
    compileOnly(project(":core:model"))
    compileOnly(project(":core:brain"))
    compileOnly(project(":core:chat"))
    compileOnly(project(":core:pen"))
    compileOnly(project(":core:tokens"))
    compileOnly(project(":data"))
    compileOnly(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.androidx.test.runner)
    implementation(libs.junit)
    implementation(libs.truth)
}
