package com.zqh7y.showonce.phone

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.icu.text.Collator
import android.icu.util.Calendar
import android.os.Build
import android.os.UserManager
import android.provider.Settings
import android.security.advancedprotection.AdvancedProtectionManager
import android.text.format.DateFormat
import androidx.core.app.NotificationManagerCompat
import com.zqh7y.showonce.chat.Blocked
import com.zqh7y.showonce.chat.Brand
import com.zqh7y.showonce.pages.AppFace
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.ShowOnceService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** What the app has to know about the phone it is on. Nothing here is written down or leaves the phone. */
class PhoneFacts(private val app: Context) {
    /** By the setting of the phone, not by the language of the app. */
    val hours24: Boolean get() = DateFormat.is24HourFormat(app)

    val brand: Brand get() = when (Build.MANUFACTURER.lowercase(Locale.ROOT)) {
        "xiaomi", "redmi", "poco" -> Brand.XIAOMI
        "samsung" -> Brand.SAMSUNG
        else -> Brand.OTHER
    }

    /** Everything but the weekend, which is Friday and Saturday in Israel. Monday is 1. */
    val workDays: Set<Int> get() {
        val week = Calendar.getInstance(app.resources.configuration.locales[0]).weekData
        // The weekend runs from one day to another, and may go around the end of the week. Here Sunday is 1.
        val length = Math.floorMod(week.weekendCease - week.weekendOnset, DAYS) + 1
        val weekend = (0 until length).mapTo(HashSet()) { Math.floorMod(week.weekendOnset - 1 + it, DAYS) + 1 }
        return (1..DAYS).filterNot { it in weekend }.mapTo(HashSet()) { if (it == 1) DAYS else it - 1 }
    }

    /** What the user knows as "version". */
    val version: String get() = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()

    /** Every app that can be opened, by its name, without ourselves. Takes a moment. */
    fun apps(): List<AppFace> {
        val order = Collator.getInstance(app.resources.configuration.locales[0])
        val packages = app.packageManager
        return packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.applicationInfo }
            .filter { it.packageName != app.packageName }
            .distinctBy { it.packageName }
            .map { AppFace(it.packageName, packages.getApplicationLabel(it).toString()) }
            .sortedWith { a, b -> order.compare(a.name, b.name) }
    }

    /** What an app is called here, null when it isn't there. */
    fun appName(app: String): String? = try {
        this.app.packageManager.run { getApplicationLabel(getApplicationInfo(app, 0)).toString() }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    val mayNotify: Boolean get() = NotificationManagerCompat.from(app).areNotificationsEnabled() &&
        (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            )

    /** Our service, as the settings of the phone know it. */
    val service = ComponentName(app, ShowOnceService::class.java)

    /** The switch in the settings is on. That doesn't mean yet that the service runs. */
    val isEnabled: Boolean get() = Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().split(':')
        .any { ComponentName.unflattenFromString(it) == service }

    /** The service runs. Right after the app was started Android needs a moment to connect it. */
    suspend fun isOn(): Boolean = Link.service.value != null || isEnabled && withTimeoutOrNull(CONNECTS_MILLIS) { Link.service.first { it != null } } != null

    /** Why the switch can't be turned on, as far as an app can find out. */
    val blocked: Blocked? get() = when {
        isProtected() -> Blocked.PROTECTED
        isRestricted() -> Blocked.RESTRICTED
        isWork() -> Blocked.WORK
        else -> null
    }

    /** Android's Advanced Protection doesn't let apps like this one in. */
    private fun isProtected(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        return try {
            app.getSystemService(AdvancedProtectionManager::class.java)?.isAdvancedProtectionEnabled == true
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Since Android 13 an app that came as a file needs one more yes from the user. The phone notes that with a mark of
     * its own, but doesn't promise apps that they can read it. Then the way the app came here has to do.
     */
    @SuppressLint("WrongConstant")
    @Suppress("DEPRECATION")
    private fun isRestricted(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val mark = try {
            app.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(RESTRICTED_SETTINGS, app.applicationInfo.uid, app.packageName)
        } catch (_: IllegalArgumentException) {
            null
        }
        if (mark != null) return mark == AppOpsManager.MODE_ERRORED || mark == AppOpsManager.MODE_IGNORED
        val source = app.packageManager.getInstallSourceInfo(app.packageName).packageSource
        return source == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE || source == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE
    }

    /** In the part of a phone that a company looks after. */
    private fun isWork(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && app.getSystemService(UserManager::class.java).isManagedProfile

    private companion object {
        const val DAYS = 7
        const val CONNECTS_MILLIS = 2_000L
        const val RESTRICTED_SETTINGS = "android:access_restricted_settings"
    }
}
