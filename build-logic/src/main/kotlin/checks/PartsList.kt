package checks

import groovy.json.JsonOutput
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The parts list that is saved with every release, in the usual form for it (CycloneDX 1.6): each library in the
 * finished app with its version, its licence and the checksum it was checked against. When a hole is found in a library
 * somewhere in the world, this file says in a minute whether we have it.
 */
@CacheableTask
abstract class PartsList : DefaultTask() {
    @get:Input
    abstract val id: Property<String>

    @get:Input
    abstract val version: Property<String>

    /** "group:name:version" of everything that ends up in the finished app. */
    @get:Input
    abstract val libraries: SetProperty<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val licences: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val checksums: RegularFileProperty

    @get:OutputFile
    abstract val list: RegularFileProperty

    init {
        group = "verification"
        description = "Writes the parts list of the finished app."
    }

    @TaskAction
    fun write() {
        val licence = licences.get().asFile.readLines().filter { '=' in it && !it.startsWith("#") }
            .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
        val sums = sums(checksums.get().asFile)
        val problems = Problems("partsList")
        val parts = libraries.get().sorted().map { l ->
            val (group, name, version) = l.split(':')
            // Some are only a paper that points to another library, so they have no file of their own.
            val sum = sums[l].orEmpty()
            if (l !in sums) problems.add("$l has no checksum in gradle/verification-metadata.xml")
            buildMap {
                put("type", "library")
                put("bom-ref", purl(group, name, version))
                put("group", group)
                put("name", name)
                put("version", version)
                if (sum.isNotEmpty()) put("hashes", sum.map { mapOf("alg" to "SHA-256", "content" to it) })
                licence["$group:$name"]?.let { put("licenses", listOf(mapOf("license" to mapOf((if (it in named) "name" else "id") to it)))) }
                put("purl", purl(group, name, version))
            }
        }
        problems.stopIfAny("New libraries: ./gradlew --write-verification-metadata sha256 verify")
        val app = mapOf("type" to "application", "bom-ref" to "${id.get()}@${version.get()}", "name" to id.get(), "version" to version.get())
        val all = mapOf("bomFormat" to "CycloneDX", "specVersion" to "1.6", "version" to 1, "metadata" to mapOf("component" to app), "components" to parts)
        list.get().asFile.apply { parentFile.mkdirs() }.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(all)) + "\n")
    }

    private fun purl(group: String, name: String, version: String) = "pkg:maven/$group/$name@$version"

    /** The checksum of the file that goes into the app: the .aar or .jar, not the papers around it. */
    private fun sums(file: File): Map<String, List<String>> {
        val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        return children(children(xml, "components").single(), "component").associate { c ->
            val key = listOf("group", "name", "version").joinToString(":") { c.getAttribute(it) }
            key to children(c, "artifact").filter { it.getAttribute("name").endsWith(".aar") || it.getAttribute("name").endsWith(".jar") }
                .flatMap { a -> children(a, "sha256").map { it.getAttribute("value") } }
        }
    }

    private fun children(e: Element, name: String): List<Element> =
        (0 until e.childNodes.length).map { e.childNodes.item(it) }.filterIsInstance<Element>().filter { it.tagName == name }

    private companion object {
        /** Licences without an official short name. */
        val named = setOf("Android-SDK")
    }
}
