import checks.CheckCode
import checks.CheckModules
import checks.CheckOwner
import checks.CheckStore
import checks.CheckTexts
import checks.CheckTruth
import checks.EmulatorDays
import checks.OnVirtualPhone
import checks.PhoneTests
import checks.RealAppLab
import checks.SitePages
import checks.WideLab

// The checks that look at the whole project, and `verify`, which runs everything.

val ktlint: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes { attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED)) }
}

dependencies { ktlint(lib("ktlint-cli")) }

val kotlinFiles =
    listOf(
        "**/src/**/*.kt",
        "*.kts",
        "*/*.kts",
        "core/*/*.kts",
        "build-logic/src/**/*.kts",
        "!**/build/**",
        "!.*/**",
    )

tasks.register<JavaExec>("checkFormat") {
    group = "verification"
    description = "Every Kotlin file has the same form."
    classpath = ktlint
    mainClass = "com.pinterest.ktlint.Main"
    args(listOf("--relative", "--log-level=error") + kotlinFiles)
    val done = layout.buildDirectory.file("checks/format.txt")
    inputs.files(
        fileTree(rootDir) {
            include("**/*.kt", "**/*.kts", ".editorconfig")
            exclude("**/build/**", ".*/**", "**/.gradle/**")
        },
    ).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.file(done)
    doLast { done.get().asFile.apply { parentFile.mkdirs() }.writeText("ok\n") }
}

tasks.register<JavaExec>("format") {
    group = "formatting"
    description = "Puts every Kotlin file into the right form."
    classpath = ktlint
    mainClass = "com.pinterest.ktlint.Main"
    // Acceptance tests stay exactly as they were written.
    args(listOf("-F", "--relative", "--log-level=error") + kotlinFiles + "!**/src/acceptance/**")
}

fun sources(vararg what: String) = fileTree(rootDir) {
    include(*what)
    exclude("**/build/**", ".*/**", "gym/**", "e2e/**", "bench/**")
}

tasks.register<CheckCode>("checkCode") {
    root = layout.projectDirectory
    sources.from(
        sources(
            "app/src/**/*.kt",
            "service/src/**/*.kt",
            "data/src/**/*.kt",
            "billing/src/**/*.kt",
            "core/*/src/**/*.kt",
            "app/src/**/*.xml",
            "service/src/**/*.xml",
        ),
    )
    report = layout.buildDirectory.file("checks/code.txt")
}

tasks.register<CheckTexts>("checkTexts") {
    root = layout.projectDirectory
    resources.from(sources("*/src/main/res/values/*.xml", "*/src/main/res/values-ru/*.xml"))
    report = layout.buildDirectory.file("checks/texts.txt")
}

tasks.register<CheckModules>("checkModules") {
    root = layout.projectDirectory
    buildFiles.from(subprojects.map { it.file("build.gradle.kts") }.filter { it.exists() })
    report = layout.buildDirectory.file("checks/modules.txt")
}

// `-PforStore` is the build for Google Play: nothing may be open any more.
val forStore: Provider<Boolean> = providers.gradleProperty("forStore").map { true }.orElse(false)

tasks.register<CheckOwner>("checkOwner") {
    owner = layout.projectDirectory.file("config/owner.properties")
    strict = forStore
    report = layout.buildDirectory.file("checks/owner.txt")
}

tasks.register<CheckTruth>("checkTruth") {
    table = layout.projectDirectory.file("docs/legal/truth-table.md")
    tests.from(
        fileTree(rootDir) {
            include("**/src/test/**/*.kt", "**/src/acceptance/**/*.kt", "e2e/src/**/*.kt")
            exclude("**/build/**", ".*/**")
        },
    )
    strict = forStore
    report = layout.buildDirectory.file("checks/truth.txt")
}

tasks.register<CheckStore>("checkStore") {
    pages.from(sources("docs/play/store.*.md"))
    appName = layout.projectDirectory.file("app/src/main/res/values/name.xml")
    report = layout.buildDirectory.file("checks/store.txt")
}

tasks.register<SitePages>("site") {
    val here = layout.projectDirectory
    texts.from(listOf("privacy", "terms", "accessibility", "contact").flatMap { p -> listOf("en", "ru").map { here.file("docs/legal/$p.$it.md") } })
    store.from(sources("docs/play/store.*.md"))
    owner = here.file("config/owner.properties")
    appName = here.file("app/src/main/res/values/name.xml")
    letters = here.file("service/src/main/res/font/geologica.ttf")
    lettersLicence = here.file("config/licences/OFL-1.1.txt")
    strict = forStore
    into = here.dir("site")
}

// Need a virtual phone that is running already.
fun OnVirtualPhone.withOurApps() {
    val here = layout.projectDirectory
    dependsOn(":app:assembleDebug", ":gym:assembleDebug", ":e2e:assembleDebug")
    app = here.file("app/build/outputs/apk/debug/app-debug.apk")
    gym = here.file("gym/build/outputs/apk/debug/gym-debug.apk")
    tests = here.file("e2e/build/outputs/apk/debug/e2e-debug.apk")
    sdk = providers.environmentVariable("ANDROID_HOME").orElse(providers.environmentVariable("ANDROID_SDK_ROOT"))
    serial = providers.environmentVariable("ANDROID_SERIAL")
    root = here
}

tasks.register<EmulatorDays>("e2eShort") {
    description = "Forty days in the life of a task, with real fingers."
    withOurApps()
    days = "short"
    others = listOf("FingerTest")
}

tasks.register<EmulatorDays>("e2eFull") {
    description = "Every screen and every change, with real fingers. Takes hours."
    withOurApps()
    days = "full"
    others = listOf("FingerTest", "CircleTest", "SleepTest")
}

tasks.register<RealAppLab>("lab") {
    description = "Everyday tasks in real apps from F-Droid. Takes hours."
    withOurApps()
    apps = layout.projectDirectory.file("config/lab-apps.txt")
}

tasks.register<WideLab>("wide") {
    description = "Apps of all kinds that nobody prepared anything for: --tests \"set=1 part=1/10\"."
    withOurApps()
    apps = layout.projectDirectory.file("config/wide-apps.txt")
}

tasks.register<PhoneTests>("phoneTest") {
    description = "Any test on a virtual phone: --tests \"StopTest n=50; SleepTest\"."
    withOurApps()
    into = layout.buildDirectory.dir("phone")
}

tasks.register("checks") {
    group = "verification"
    description = "All quick checks without tests."
    dependsOn("checkFormat", "checkCode", "checkTexts", "checkModules", "checkTruth", "checkStore", "checkOwner")
}

tasks.register("verify") {
    group = "verification"
    description = "Everything that has to be green before a merge."
    dependsOn("checks")
}
