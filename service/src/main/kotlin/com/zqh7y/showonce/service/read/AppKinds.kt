package com.zqh7y.showonce.service.read

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

/**
 * Finds out what an app was built with, from the names of the files in it. Apps made with Flutter, React Native or a game
 * engine draw their buttons themselves and don't tell Android when one is pressed.
 */
class AppKinds(private val packages: PackageManager) {
    private val known = HashMap<String, Boolean>()
    private val games = HashMap<String, Boolean>()

    /** True for apps that call themselves a game. Most of those sell something. */
    @Synchronized
    fun isGame(packageName: String): Boolean = games.getOrPut(packageName) {
        val info = try {
            packages.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return@getOrPut false
        }
        @Suppress("DEPRECATION") // Older apps only say it in this way.
        info.category == ApplicationInfo.CATEGORY_GAME || info.flags and ApplicationInfo.FLAG_IS_GAME != 0
    }

    /** True for apps that usually hide their presses. Looked up once per app. */
    @Synchronized
    fun hides(packageName: String): Boolean = known.getOrPut(packageName) {
        val info = try {
            packages.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return@getOrPut false
        }
        if (File(info.nativeLibraryDir.orEmpty()).list().orEmpty().any(::isMark)) return@getOrPut true
        (listOfNotNull(info.sourceDir) + info.splitSourceDirs.orEmpty()).any(::looksLikeIt)
    }

    private fun looksLikeIt(apk: String): Boolean = try {
        ZipFile(apk).use { zip -> zip.entries().asSequence().any { isMark(it.name.substringAfterLast('/')) } }
    } catch (_: IOException) {
        false
    }

    private fun isMark(file: String): Boolean = file in marks

    private companion object {
        val marks = setOf(
            "libflutter.so", "libreactnativejni.so", "libreactnative.so", "libhermes.so", "index.android.bundle",
            "libunity.so", "libgodot_android.so", "libUE4.so", "libUnreal.so", "libcocos2dcpp.so", "libcocos2djs.so", "libcocos.so", "libgdx.so",
        )
    }
}
