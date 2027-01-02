package com.zqh7y.showonce.own

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** What has to be known about a phone to try the same on another one. Nothing in here says whose phone it is. */
object Facts {
    fun of(context: Context, apps: Set<String>): List<String> {
        val m = context.resources.displayMetrics
        val c = context.resources.configuration
        return listOf(
            "phone ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), ${Build.DISPLAY}",
            "screen ${m.widthPixels}x${m.heightPixels}, ${m.densityDpi} dpi, letters ${c.fontScale}, ${c.locales.toLanguageTags()}",
        ) + (listOf(context.packageName) + apps).map { "app $it ${version(context, it)}" }
    }

    private fun version(context: Context, app: String): String = try {
        context.packageManager.getPackageInfo(app, 0).versionName.orEmpty()
    } catch (_: PackageManager.NameNotFoundException) {
        "unknown"
    }
}
