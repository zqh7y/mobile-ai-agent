plugins {
    id("showonce.jvm")
    `java-test-fixtures`
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(libs.serialization.json)
}
