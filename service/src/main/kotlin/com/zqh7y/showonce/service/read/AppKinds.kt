package com.zqh7y.showonce.service.read

import android.Manifest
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

    private val asked = HashMap<String, List<String>?>()

    /** What the app asks Android for. Null when nobody can tell. */
    private fun permissions(packageName: String): List<String>? = asked.getOrPut(packageName) {
        val info = try {
            packages.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        } catch (_: PackageManager.NameNotFoundException) {
            return@getOrPut null
        }
        @Suppress("DEPRECATION") // Apps of one maker may still share what they are allowed to do.
        if (info.sharedUserId != null) null else info.requestedPermissions.orEmpty().toList()
    }

    /** True for apps that Android never lets online, and that can't bill, call or send a text message either. And for games that can't bill. */
    @Synchronized
    fun isFree(packageName: String): Boolean {
        val isGame = isGame(packageName)
        return permissions(packageName)?.none { p -> BILLING in p || p in if (isGame) calling else costly } == true
    }

    /** True for apps that call themselves a game. */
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

    /** A game that can sell something. Without this permission no game gets money. Only when that can't be seen, it may. */
    @Synchronized
    fun isSellingGame(packageName: String): Boolean = isGame(packageName) && permissions(packageName)?.none { BILLING in it } != true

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
        /** Every shop for apps has one of its own, and all of them are called like this. */
        const val BILLING = "BILLING"
        val calling = setOf(
            Manifest.permission.SEND_SMS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.NFC,
            Manifest.permission.USE_SIP,
            "android.permission.CALL_PRIVILEGED",
            "android.permission.NFC_TRANSACTION_EVENT",
        )
        val costly = calling + Manifest.permission.INTERNET
        val marks = setOf(
            "libflutter.so", "libreactnativejni.so", "libreactnative.so", "libhermes.so", "index.android.bundle",
            "libunity.so", "libgodot_android.so", "libUE4.so", "libUnreal.so", "libcocos2dcpp.so", "libcocos2djs.so", "libcocos.so", "libgdx.so",
        )
    }
}
