plugins {
    id("showonce.jvm")
    alias(libs.plugins.kotlin.serialization)
    application
}

dependencies {
    implementation(project(":core:brain"))
    implementation(testFixtures(project(":core:model")))
}

application { mainClass = "com.zqh7y.showonce.bench.MainKt" }

fun bench(name: String, what: String, vararg options: String) = tasks.register<JavaExec>(name) {
    group = "verification"
    description = what
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = application.mainClass
    args(*options)
    maxHeapSize = "2g"
    workingDir = rootDir
    // A benchmark is a measurement. It always runs again.
    outputs.upToDateWhen { false }
}

// `verify` runs the short benchmark, and with it the tests of the benchmark itself.

bench("benchShort", "A part of the brain benchmark and the evil set. Fails on one wrong press.", "short").configure { dependsOn("test") }
bench("benchFull", "The whole brain benchmark, writes docs/bench/.", "full")
bench("benchTune", "Tries many settings and prints the best three.", "tune")
