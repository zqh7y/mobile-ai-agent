package com.zqh7y.showonce.data

import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Settings
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random

/**
 * Makes things of any model class and fills every field, also fields that somebody adds later. What it makes is possible,
 * not sensible. The same [seed] always makes the same things.
 */
@OptIn(ExperimentalSerializationApi::class)
internal class Anything(seed: Int, private val most: Int = 3, private val text: (Random) -> String = ::strangeText) {
    private val random = Random(seed)
    private val json = Json { allowSpecialFloatingPointValues = true }

    fun task(id: String): Task = of(Task.serializer()).copy(id = id)

    fun plan(task: String): TimePlan = of(TimePlan.serializer()).copy(taskId = task)

    fun run(task: String, start: Long): RunRecord = of(RunRecord.serializer()).copy(taskId = task, start = start)

    fun settings(): Settings = of(Settings.serializer())

    fun tokens(): TokenState = of(TokenState.serializer())

    fun text(): String = text(random)

    fun <T> of(how: KSerializer<T>): T = json.decodeFromJsonElement(how, value(how.descriptor))

    private fun value(d: SerialDescriptor): JsonElement {
        if (d.isNullable && random.nextInt(5) == 0) return JsonNull
        return when (val kind = d.kind) {
            PrimitiveKind.BOOLEAN -> JsonPrimitive(random.nextBoolean())
            PrimitiveKind.INT -> JsonPrimitive(listOf(0, 1, -1, Int.MIN_VALUE, Int.MAX_VALUE, random.nextInt()).random(random))
            PrimitiveKind.LONG -> JsonPrimitive(listOf(0, 1, -1, Long.MIN_VALUE, Long.MAX_VALUE, random.nextLong()).random(random))
            PrimitiveKind.FLOAT -> JsonPrimitive(listOf(0f, -0f, 1f, Float.NaN, Float.NEGATIVE_INFINITY, Float.MIN_VALUE, random.nextFloat()).random(random))
            PrimitiveKind.STRING -> JsonPrimitive(text())
            SerialKind.ENUM -> JsonPrimitive(d.getElementName(random.nextInt(d.elementsCount)))
            StructureKind.CLASS -> JsonObject((0 until d.elementsCount).associate { d.getElementName(it) to value(d.getElementDescriptor(it)) })
            StructureKind.LIST -> JsonArray(List(random.nextInt(most + 1)) { value(d.getElementDescriptor(0)) })
            StructureKind.MAP -> JsonObject(List(random.nextInt(most + 1)) { text() to value(d.getElementDescriptor(1)) }.toMap())
            else -> error("no idea how to make a $kind")
        }
    }

    companion object {
        /** Everything people and apps really write, and some things only a broken app does: half an emoji, a zero, a mark that turns the line around. */
        private val pieces = listOf(
            "Send", "Отправить", "שלח", "إرسال", "送信", "👨‍👩‍👧", "é", "e\u0301", " ", "\u00A0", "\n", "\t", "\"", "\\", "\\u0041", "'", "</b>", "{}", "[", "%s", "$", "\u0000", "\u202E",
            "\u2028", "\uFEFF", "\uD83D", "\uDC4B", "\uFFFF",
        )

        fun strangeText(random: Random): String = buildString {
            repeat(random.nextInt(6)) { append(pieces.random(random)) }
            if (random.nextInt(50) == 0) append("long ".repeat(2_000))
        }
    }
}
