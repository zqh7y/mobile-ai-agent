plugins {
    id("showonce.jvm")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core:model"))
    api(project(":core:brain"))
    api(project(":core:tokens"))
    testImplementation(testFixtures(project(":core:model")))
}
