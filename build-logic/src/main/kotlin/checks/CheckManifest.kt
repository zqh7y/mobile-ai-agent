package checks

import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/** Reads the merged manifest of the finished app: only the known permissions, only the known open doors (spec 9.4). */
@CacheableTask
abstract class CheckManifest : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "Permissions, exported parts and backup rules of the finished app."
    }

    @TaskAction
    fun check() {
        val problems = Problems("checkManifest")
        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(manifest.get().asFile)
        fun all(
            tag: String,
        ): List<Element> = doc.getElementsByTagName(tag).let { l -> (0 until l.length).map { l.item(it) as Element } }
        fun Element.a(name: String): String = getAttributeNS("http://schemas.android.com/apk/res/android", name)

        val permissions = (all("uses-permission") + all("uses-permission-sdk-23")).map { it.a("name") }
        for (p in permissions) {
            if (allowedPermissions.none {
                    it.matches(p)
                }
            ) {
                problems.add("permission $p is not allowed")
            }
        }

        // Too few of them show only on a real phone: there an app that isn't named here doesn't exist for us.
        val seen = all("queries").flatMap { it.getElementsByTagName("*").let { l -> (0 until l.length).map(l::item) } }.map { it as Element }
            .filter { it.tagName != "intent" }
            .map { "${it.tagName} ${it.a("name").ifEmpty { it.a("scheme") }}" }.toSet()
        (seen - neededQueries).forEach { problems.add("the app must not look for other apps by \"$it\"") }
        (neededQueries - seen).forEach { problems.add("without the query \"$it\" Android hides these apps from us") }

        val app = all("application").single()
        if (app.a("allowBackup") != "false") problems.add("allowBackup must be false")
        if (app.a("dataExtractionRules").isEmpty()) problems.add("dataExtractionRules are missing")
        if (app.a("debuggable") == "true") problems.add("the finished app must not be debuggable")
        if (app.a("usesCleartextTraffic") == "true") problems.add("usesCleartextTraffic must not be on")

        for (tag in listOf("activity", "activity-alias", "service", "receiver", "provider")) {
            for (e in all(tag)) {
                if (e.a("exported") != "true") continue
                val name = e.a("name")
                val rule = allowedDoors[name]
                when {
                    rule == null -> problems.add("$tag $name is open to other apps")

                    rule.isNotEmpty() && e.a(
                        "permission",
                    ) != rule -> problems.add("$tag $name must be protected by $rule")
                }
            }
        }
        problems.stopIfAny("Read ${manifest.get().asFile}")
        report.get().asFile.writeText("permissions: ${permissions.sorted()}\n")
    }

    private companion object {
        val allowedPermissions = listOf(
            Regex("android\\.permission\\.POST_NOTIFICATIONS"),
            Regex("android\\.permission\\.RECEIVE_BOOT_COMPLETED"),
            Regex("android\\.permission\\.VIBRATE"),
            Regex("android\\.permission\\.QUERY_ADVANCED_PROTECTION_MODE"),
            Regex("com\\.android\\.vending\\.BILLING"),
            // The small internal one that androidx adds for its own receivers.
            Regex("com\\.zqh7y\\.showonce\\.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"),
        )

        /** By this the app may find other apps: what can be opened, home screens, camera, maps. */
        val neededQueries = setOf(
            "action android.intent.action.MAIN",
            "category android.intent.category.LAUNCHER",
            "category android.intent.category.HOME",
            "action android.media.action.STILL_IMAGE_CAMERA",
            "action android.media.action.VIDEO_CAMERA",
            "action android.intent.action.VIEW",
            "data geo",
            "data google.navigation",
            // Google's library for purchases looks for Google Play, and for Google's own app that tests purchases.
            "action com.android.vending.billing.InAppBillingService.BIND",
            "action com.google.android.apps.play.billingtestcompanion.BillingOverrideService.BIND",
        )

        /** The only parts other apps can reach, and the permission they need for it. */
        val allowedDoors = mapOf(
            "com.zqh7y.showonce.MainActivity" to "",
            "com.zqh7y.showonce.service.ShowOnceService" to "android.permission.BIND_ACCESSIBILITY_SERVICE",
            // Installs the profile that makes the app start faster. Only the system itself may call it.
            "androidx.profileinstaller.ProfileInstallReceiver" to "android.permission.DUMP",
        )
    }
}
