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

    @Test
    fun `an app that isn't there or can't be read is a usual one`() {
        assertThat(kinds.hides("com.gone")).isFalse()
        install("com.locked", File(folder.root, "nothing.apk").path)
        assertThat(kinds.hides("com.locked")).isFalse()
        install("com.broken", File(folder.root, "broken.apk").apply { writeText("not a zip") }.path)
        assertThat(kinds.hides("com.broken")).isFalse()
    }
}
