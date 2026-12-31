package checks

import org.gradle.api.GradleException
import org.gradle.api.logging.Logger
import java.io.File
import java.io.IOException
import java.net.URI
import java.security.MessageDigest

/** Fetches free apps from F-Droid. Only the very file whose checksum is written down counts. */
class Shelf(private val folder: File, private val logger: Logger) {
    fun fetch(name: String, version: String, checksum: String): File {
        val file = File(folder.apply { mkdirs() }, "$name.apk")
        if (file.exists() && sum(file) == checksum) return file
        // The shelf is sometimes not there for a moment. What comes from it has to be the right file all the same.
        repeat(TIMES) {
            for (shelf in SHELVES) {
                try {
                    val way = URI("$shelf/${name}_$version.apk").toURL().openConnection()
                    way.connectTimeout = PATIENCE
                    way.readTimeout = PATIENCE
                    way.getInputStream().use { i -> file.outputStream().use(i::copyTo) }
                    if (sum(file) == checksum) return file
                    logger.lifecycle("$name from $shelf is another file")
                } catch (e: IOException) {
                    logger.lifecycle("$name isn't on $shelf: $e")
                }
            }
            Thread.sleep(PAUSE)
        }
        file.delete()
        throw GradleException("$name, version $version, can't be fetched, or it isn't the file that is written down.")
    }

    private fun sum(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { i ->
            val part = ByteArray(1 shl 16)
            while (true) {
                val n = i.read(part)
                if (n < 0) break
                digest.update(part, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val TIMES = 3
        const val PAUSE = 20_000L
        const val PATIENCE = 60_000

        /** F-Droid, and other computers that keep a copy of it. */
        val SHELVES = listOf(
            "https://f-droid.org/repo",
            "https://mirror.cyberbits.eu/fdroid/repo",
            "https://mirror.fcix.net/fdroid/repo",
            "https://f-droid.org/archive",
            "https://mirror.cyberbits.eu/fdroid/archive",
        )
    }
}
