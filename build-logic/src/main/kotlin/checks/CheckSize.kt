package checks

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.util.Properties
import java.util.zip.ZipFile

/** The app has to stay light. Fails when the finished app weighs more than allowed, and shows what is heavy. */
@CacheableTask
abstract class CheckSize : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apks: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val limits: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    init {
        group = "verification"
        description = "How heavy the finished app is."
    }

    @TaskAction
    fun check() {
        val max = Properties().apply {
            limits.get().asFile.inputStream().use(::load)
        }.getProperty("apkMaxKb").trim().toLong()
        val problems = Problems("checkSize")
        val text = StringBuilder()
        for (apk in apks.get().asFile.walk().filter { it.extension == "apk" }) {
            val kb = (apk.length() + 1023) / 1024
            val heavy = ZipFile(apk).use { zip ->
                zip.entries().asSequence().groupBy {
                    if (it.name.endsWith(".dex")) "code" else it.name.substringBefore('/')
                }
                    .mapValues { (_, l) ->
                        l.sumOf { it.compressedSize } / 1024
                    }.entries.sortedByDescending { it.value }.take(6)
                    .joinToString { "${it.key} ${it.value} KB" }
            }
            text.appendLine("${apk.name}: $kb KB of $max KB. $heavy")
            if (kb > max) problems.add("${apk.name} weighs $kb KB, at most $max KB. $heavy")
        }
        if (text.isEmpty()) problems.add("no finished app found in ${apks.get().asFile}")
        problems.stopIfAny("Make it lighter, don't raise the limit.")
        report.get().asFile.writeText(text.toString())
        logger.lifecycle(text.toString().trim())
    }
}
