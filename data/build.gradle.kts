plugins {
    id("showonce.android-library")
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.zqh7y.showonce.data"
    // The migration test builds old databases from the plans of their tables.
    sourceSets.getByName("test") { assets.directories += "schemas" }
}

room { schemaDirectory("$projectDir/schemas") }

dependencies {
    api(project(":core:model"))
    api(project(":core:tokens"))
    // Tasks from a file are asked once more what belongs to the user.
    implementation(project(":core:brain"))
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.coroutines.android)
    testImplementation(testFixtures(project(":core:model")))
    testImplementation(libs.coroutines.test)
    testImplementation(libs.room.testing)
}
