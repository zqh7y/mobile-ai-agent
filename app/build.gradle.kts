import checks.CheckLibraries
import checks.CheckManifest
import checks.CheckSize
import checks.LegalPages
import checks.ListLibraries
import checks.PartsList
import com.android.build.api.artifact.SingleArtifact

plugins {
    id("showonce.android-app")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.zqh7y.showonce"
    defaultConfig {
        applicationId = "com.zqh7y.showonce"
        // Google Play never takes a number twice, so tools/build-for-play.ps1 gives every file a higher one.
        versionCode = providers.gradleProperty("versionCode").map(String::toInt).getOrElse(1)
        versionName = "0.5.0"
    }
    buildFeatures { compose = true }
    androidResources { localeFilters += listOf("en", "ru") }
    // Google Play would leave out the language that the phone isn't set to. But the language can be chosen in the app.
    bundle { language { enableSplit = false } }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // The finished app, and it keeps the last runs for whoever looks for a mistake. Never for a store.
        create("own") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            versionNameSuffix = "-own"
            // What is kept about a run is read by a person.
            proguardFile("src/own/names.pro")
        }
    }
    // What writes the runs down needs no page of its own, so the tests can try it out, too.
    sourceSets {
        getByName("own") { kotlin.srcDir("src/own/record") }
        getByName("test") { kotlin.srcDir("src/own/record") }
    }
}

// The texts of docs/legal, inside the app word by word.
androidComponents {
    onVariants { variant ->
        val pages = tasks.register<LegalPages>("legalPages${variant.name.replaceFirstChar(Char::uppercase)}") {
            val root = rootProject.layout.projectDirectory
            texts.from(listOf("terms", "privacy", "accessibility", "contact").flatMap { p -> listOf("en", "ru").map { root.file("docs/legal/$p.$it.md") } })
            owner = root.file("config/owner.properties")
            appName = layout.projectDirectory.file("src/main/res/values/name.xml")
            libraries = root.file("config/libraries.txt")
            letters = root.file("config/licences/OFL-1.1.txt")
            apache = root.file("config/licences/Apache-2.0.txt")
        }
        variant.sources.res?.addGeneratedSourceDirectory(pages, LegalPages::into)
    }
}

// The finished app is looked at from outside: manifest, libraries, weight.
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        tasks.register<CheckManifest>("checkManifest") {
            manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
            report = layout.buildDirectory.file("checks/manifest.txt")
        }
        tasks.register<CheckSize>("checkSize") {
            apks = variant.artifacts.get(SingleArtifact.APK)
            limits = rootProject.layout.projectDirectory.file("config/limits.properties")
            report = layout.buildDirectory.file("checks/size.txt")
        }
        tasks.register<CheckLibraries>("checkLibraries") {
            libraries = variant.runtimeConfiguration.incoming.resolutionResult.rootComponent.map(CheckLibraries::below)
            known = rootProject.layout.projectDirectory.file("config/libraries.txt")
            report = layout.buildDirectory.file("checks/libraries.txt")
        }
        tasks.register<PartsList>("partsList") {
            val root = rootProject.layout.projectDirectory
            id = variant.applicationId
            version = variant.outputs.single().versionName
            libraries = variant.runtimeConfiguration.incoming.resolutionResult.rootComponent.map(CheckLibraries::below)
            licences = root.file("config/libraries.txt")
            checksums = root.file("gradle/verification-metadata.xml")
            list = layout.buildDirectory.file("checks/parts.json")
        }
        tasks.register<ListLibraries>("listLibraries") {
            libraries = variant.runtimeConfiguration.incoming.resolutionResult.rootComponent.map(CheckLibraries::below)
            list = layout.buildDirectory.file("checks/release-libraries.txt")
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:brain"))
    implementation(project(":core:chat"))
    implementation(project(":core:tokens"))
    implementation(project(":core:pen"))
    implementation(project(":service"))
    implementation(project(":data"))
    implementation(project(":billing"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.coroutines.test)
    debugImplementation(libs.compose.ui.test.manifest)
    // For the door of the test scripts, which is not in the finished app.
    debugImplementation(libs.serialization.json)
}
