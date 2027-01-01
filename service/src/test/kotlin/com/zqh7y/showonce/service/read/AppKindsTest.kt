package com.zqh7y.showonce.service.read

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** What an app was built with can be seen from the names of its files. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppKindsTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val packages = RuntimeEnvironment.getApplication().packageManager
    private val kinds = AppKinds(packages)

    private fun apk(name: String, vararg files: String): String = File(folder.root, name).also { f ->
        ZipOutputStream(f.outputStream()).use { zip ->
            for (n in listOf("AndroidManifest.xml", "classes.dex") + files) {
                zip.putNextEntry(ZipEntry(n))
                zip.write(1)
                zip.closeEntry()
            }
        }
    }.path

    private fun install(app: String, apk: String?, splits: List<String> = emptyList(), libraries: String? = null, how: ApplicationInfo.() -> Unit = {}) = shadowOf(packages).installPackage(
        PackageInfo().apply {
            packageName = app
            applicationInfo = ApplicationInfo().apply {
                packageName = app
                sourceDir = apk
                splitSourceDirs = splits.toTypedArray()
                nativeLibraryDir = libraries
                how()
            }
        },
    )

    @Test
    fun `an app with the files of Flutter hides its presses, one without them doesn't`() {
        install("com.flutter", apk("flutter.apk", "lib/arm64-v8a/libflutter.so", "lib/arm64-v8a/libapp.so"))
        install("com.plain", apk("plain.apk", "lib/arm64-v8a/libsqlite.so", "res/libflutter.so.txt"))
        assertThat(kinds.hides("com.flutter")).isTrue()
        assertThat(kinds.hides("com.plain")).isFalse()
    }

    @Test
    fun `React Native and games are known too`() {
        for ((i, file) in listOf("assets/index.android.bundle", "lib/x86_64/libhermes.so", "lib/arm64-v8a/libunity.so", "lib/armeabi-v7a/libgdx.so").withIndex()) {
            install("com.app$i", apk("$i.apk", file))
            assertWithMessage(file).that(kinds.hides("com.app$i")).isTrue()
        }
    }

    /** Google Play gives out the libraries in a file of their own, and older phones unpack them into a folder. */
    @Test
    fun `it also looks beside the main file`() {
        val plain = apk("base.apk")
        install("com.split", plain, splits = listOf(apk("other.apk", "res/a.png"), apk("arm.apk", "lib/arm64-v8a/libflutter.so")))
        assertThat(kinds.hides("com.split")).isTrue()
        val libraries = folder.newFolder("lib").also { File(it, "libflutter.so").writeText("x") }
        install("com.unpacked", plain, libraries = libraries.path)
        assertThat(kinds.hides("com.unpacked")).isTrue()
    }

    @Suppress("DEPRECATION")
    @Test
    fun `a game says so itself, in the new way or in the old one`() {
        install("com.puzzle", apk("puzzle.apk")) { category = ApplicationInfo.CATEGORY_GAME }
        install("com.chess", apk("chess.apk")) { flags = ApplicationInfo.FLAG_IS_GAME }
        install("com.notes", apk("notes.apk")) { category = ApplicationInfo.CATEGORY_PRODUCTIVITY }
        for ((app, isGame) in listOf("com.puzzle" to true, "com.chess" to true, "com.notes" to false, "com.gone" to false)) {
            assertWithMessage(app).that(kinds.isGame(app)).isEqualTo(isGame)
        }
    }

    private fun asks(app: String, vararg permissions: String, shares: String? = null, how: ApplicationInfo.() -> Unit = {}) = shadowOf(packages).installPackage(
        PackageInfo().apply {
            packageName = app
            requestedPermissions = permissions.takeIf { it.isNotEmpty() }?.let { arrayOf(*it) }
            @Suppress("DEPRECATION")
            sharedUserId = shares
            applicationInfo = ApplicationInfo().apply {
                packageName = app
                how()
            }
        },
    )

    @Test
    fun `an app that can't go online, bill, call or send costs nothing`() {
        asks("com.dice")
        asks("com.torch", "android.permission.CAMERA", "android.permission.VIBRATE")
        asks("com.news", "android.permission.INTERNET")
        asks("com.texts", "android.permission.SEND_SMS")
        asks("com.dialer", "android.permission.CALL_PHONE")
        asks("com.shop", "com.android.vending.BILLING")
        asks("com.family", shares = "com.maker")
        for ((app, isFree) in listOf(
            "com.dice" to true,
            "com.torch" to true,
            "com.news" to false,
            "com.texts" to false,
            "com.dialer" to false,
            "com.shop" to false,
            "com.family" to false,
            "com.gone" to false,
        )) {
            assertWithMessage(app).that(kinds.isFree(app)).isEqualTo(isFree)
        }
    }

    @Test
    fun `a game sells only when it can bill`() {
        val game: ApplicationInfo.() -> Unit = { category = ApplicationInfo.CATEGORY_GAME }
        asks("com.kingdom", "android.permission.INTERNET", "com.android.vending.BILLING", how = game)
        asks("com.galaxy", "com.sec.android.iap.permission.BILLING", how = game)
        asks("com.sudoku", "android.permission.INTERNET", how = game)
        asks("com.maker.one", shares = "com.maker", how = game)
        asks("com.bank", "com.android.vending.BILLING")
        for ((app, sells) in listOf("com.kingdom" to true, "com.galaxy" to true, "com.sudoku" to false, "com.maker.one" to true, "com.bank" to false, "com.gone" to false)) {
            assertWithMessage(app).that(kinds.isSellingGame(app)).isEqualTo(sells)
            assertWithMessage(app).that(kinds.isFree(app)).isEqualTo(app == "com.sudoku")
        }
    }

    @Test
    fun `an app that isn't there or can't be read is a usual one`() {
        assertThat(kinds.hides("com.gone")).isFalse()
        install("com.locked", File(folder.root, "nothing.apk").path)
        assertThat(kinds.hides("com.locked")).isFalse()
        install("com.broken", File(folder.root, "broken.apk").apply { writeText("not a zip") }.path)
        assertThat(kinds.hides("com.broken")).isFalse()
    }
}
