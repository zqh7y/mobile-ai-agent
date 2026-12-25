import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

object AndroidTests {
    /** Robolectric settings shared by all Android modules. */
    fun configure(test: Test, project: Project) {
        test.useJUnit()
        test.maxHeapSize = "2g"
        test.testLogging { exceptionFormat = TestExceptionFormat.FULL }
        test.systemProperty("robolectric.graphicsMode", "NATIVE")
        test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
        // Robolectric downloads Android itself. Let it use the same server as the build.
        val mirror = project.providers.environmentVariable("SHOWONCE_MAVEN_MIRROR").orNull
        if (mirror != null) {
            test.systemProperty("robolectric.dependency.repo.url", mirror)
            test.systemProperty("robolectric.dependency.repo.id", "mirror")
        }
    }
}

object AndroidLint {
    val off = setOf(
        // These only nag about newer versions. We look them up ourselves.
        "GradleDependency",
        "NewerVersionAvailable",
        "AndroidGradlePluginVersion",
        "OldTargetApi",
        // Our own check of the texts knows which ones need several forms. "1000 tokens" always has the same number.
        "PluralsCandidate",
    )
}
