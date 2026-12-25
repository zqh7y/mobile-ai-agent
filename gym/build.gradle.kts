// A test app full of difficult screens. Never shipped.
plugins {
    id("showonce.android-app")
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.zqh7y.showonce.gym"
    defaultConfig {
        applicationId = "com.zqh7y.showonce.gym"
        versionCode = 1
        versionName = "1"
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
}
