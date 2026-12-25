plugins {
    id("showonce.android-library")
}

android {
    namespace = "com.zqh7y.showonce.billing"
    defaultConfig { consumerProguardFiles("consumer-rules.pro") }
}

dependencies {
    api(project(":core:tokens"))
    implementation(libs.billing) {
        // The library brings a sender for usage statistics and parts of Google Play services, location among them. It
        // calls none of the services. Empty types in src/main/.../datatransport stand in for the sender.
        exclude(group = "com.google.android.datatransport")
        exclude(group = "com.google.firebase")
        exclude(group = "com.google.android.gms")
    }
    implementation(libs.coroutines.android)
    testImplementation(libs.coroutines.test)
}
