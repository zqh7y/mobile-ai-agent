plugins {
    id("showonce.jvm")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core:model"))
    testImplementation(testFixtures(project(":core:model")))
}
