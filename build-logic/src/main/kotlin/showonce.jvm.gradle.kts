// Plain Kotlin modules. No Android here, `checkModules` makes sure of it.
plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
        allWarningsAsErrors = true
    }
}

sourceSets {
    // Acceptance tests: written from the requirements, apart from the code they test.
    test { kotlin.srcDir("src/acceptance/kotlin") }
}

dependencies {
    "testImplementation"(lib("junit"))
    "testImplementation"(lib("truth"))
}

val part: Provider<String> = providers.gradleProperty("part")

tasks.withType<Test>().configureEach {
    useJUnit()
    // Test classes don't know each other, so two of them can run at once.
    maxParallelForks = if (Runtime.getRuntime().availableProcessors() >= 4) 2 else 1
    // -Ppart=2/4 runs the second quarter of the classes, so that four computers can share the work. All parts together run every test.
    part.orNull?.let { p ->
        val (k, n) = p.split('/').map(String::toInt)
        require(k in 1..n) { "there is no part $p" }
        inputs.property("part", p)
        filter.isFailOnNoMatchingTests = false
        exclude { f -> !f.isDirectory && Math.floorMod(f.name.substringBefore('.').substringBefore('$').hashCode(), n) != k - 1 }
    }
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
