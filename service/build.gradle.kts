plugins {
    id("showonce.android-library")
}

android {
    namespace = "com.zqh7y.showonce.service"
    buildFeatures { resValues = false }
}

dependencies {
    api(project(":core:model"))
    api(project(":core:brain"))
    api(project(":core:pen"))
    implementation(libs.coroutines.android)
    implementation(libs.androidx.core)
    testImplementation(libs.coroutines.test)
    testImplementation(testFixtures(project(":core:model")))
}
