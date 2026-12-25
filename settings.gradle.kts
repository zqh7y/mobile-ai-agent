pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "show-once"

include(
    ":app",
    ":service",
    ":core:model",
    ":core:brain",
    ":core:chat",
    ":core:tokens",
    ":core:pen",
    ":data",
    ":billing",
    ":gym",
    ":bench",
    ":e2e",
)
