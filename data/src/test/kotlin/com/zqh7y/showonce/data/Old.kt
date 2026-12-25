package com.zqh7y.showonce.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.File

/**
 * Real files of every version, in `resources/old/`, and next to them what they mean. People keep their phones and their files
 * for years, so all of them have to open forever. Once a version was published, its files are never changed again.
 *
 * Only what a task file means may change, when the brain learns that one more button is somebody's own turn. Then it is right
 * that a test fails, and what stands next to the file is written anew.
 */
internal object Old {
    /** With all fields, also those that have their usual value. Otherwise nobody would notice when the usual value changes. */
    val json = Json {
        encodeDefaults = true
        prettyPrint = true
        allowSpecialFloatingPointValues = true
    }

    fun file(name: String): ByteArray? = javaClass.getResourceAsStream("/old/$name")?.use { it.readBytes() }

    fun text(e: JsonElement): ByteArray = json.encodeToString(JsonElement.serializer(), e).encodeToByteArray()

    fun text(lines: List<String>): ByteArray = lines.joinToString("\n").encodeToByteArray()

    fun words(name: String): List<String> = checkNotNull(file(name)).decodeToString().lines()

    /**
     * Every field with its type, and every word that can stand in one. No example has all of them, but somewhere there is a file
     * for each. When one gets another name, those can't be read any more.
     */
    @OptIn(ExperimentalSerializationApi::class)
    fun words(vararg things: SerialDescriptor): List<String> {
        val all = LinkedHashSet<String>()
        fun type(d: SerialDescriptor): String = when (d.kind) {
            StructureKind.LIST -> "[${type(d.getElementDescriptor(0))}]"
            StructureKind.MAP -> "{${type(d.getElementDescriptor(0))}: ${type(d.getElementDescriptor(1))}}"
            else -> d.serialName.removeSuffix("?").substringAfterLast('.')
        } + if (d.isNullable) "?" else ""

        fun add(d: SerialDescriptor) {
            for (i in 0 until d.elementsCount) {
                val name = "${type(d).removeSuffix("?")}.${d.getElementName(i)}"
                val inside = d.getElementDescriptor(i)
                when (d.kind) {
                    SerialKind.ENUM -> all += name
                    StructureKind.CLASS -> if (all.add("$name: ${type(inside)}")) add(inside)
                    else -> add(inside)
                }
            }
        }
        things.forEach(::add)
        return all.toList()
    }

    /** Writes the files of a new version, and fails until somebody puts them into the resources. */
    fun missing(vararg files: Pair<String, ByteArray>): Nothing {
        val folder = File("build/old").apply { mkdirs() }
        for ((name, bytes) in files) File(folder, name).writeBytes(bytes)
        error("${files.map { it.first }} are missing. They are in data/${folder.path} now, put them into data/src/test/resources/old.")
    }

    /** Whatever was true then has to be true now. New fields may have joined. */
    fun different(then: String, now: JsonElement): List<String> = different(json.parseToJsonElement(checkNotNull(file(then)).decodeToString()), now, "")

    private fun different(then: JsonElement, now: JsonElement?, at: String): List<String> = when {
        then is JsonObject && now is JsonObject -> then.flatMap { (name, value) -> different(value, now[name], "$at.$name") }
        then is JsonArray && now is JsonArray && then.size == now.size -> then.indices.flatMap { different(then[it], now[it], "$at[$it]") }
        else -> if (then == now) emptyList() else listOf("$at was $then and is $now")
    }
}
