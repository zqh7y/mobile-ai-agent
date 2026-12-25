package com.zqh7y.showonce.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * A value that can't be read. It says nothing about the value itself, because that could be somebody's name.
 *
 * @property forever the bytes were changed and never open again. Otherwise they are fine, but this version of the app doesn't
 * understand them. A later one may.
 */
internal class Unreadable(val forever: Boolean) : Exception()

/** Turns things into closed bytes for one spot of the database, and back. */
internal class Contents(private val seal: Seal) {
    fun <T> close(value: T, how: KSerializer<T>, spot: Spot): ByteArray {
        val bytes = Written.json(json, how, value).encodeToByteArray()
        // Android can't read back rows of more than two megabytes. Better not to save it than to lose it later.
        if (bytes.size > MOST_BYTES) throw TooBig()
        return seal.close(bytes, spot)
    }

    /** @throws Unreadable */
    fun <T> open(closed: ByteArray, how: KSerializer<T>, spot: Spot): T {
        val bytes = seal.open(closed, spot) ?: throw Unreadable(forever = true)
        return try {
            json.decodeFromString(how, bytes.decodeToString())
        } catch (_: SerializationException) {
            // Its message quotes the text, so it ends here.
            throw Unreadable(forever = false)
        } catch (_: IllegalArgumentException) {
            throw Unreadable(forever = false)
        }
    }

    class TooBig : Exception()

    private companion object {
        const val MOST_BYTES = 1_000_000

        /** What a newer version added is ignored. A changed meaning needs a new name, or old contents would be read wrongly. */
        val json = Json {
            ignoreUnknownKeys = true
            allowSpecialFloatingPointValues = true
        }
    }
}

internal object Written {
    /** Java and Android both see a whole emoji as one letter here, so this only finds halves. */
    private val half = Regex("[\\uD800-\\uDFFF]")

    /** Apps cut their texts in the middle of an emoji. Bytes can't hold half of one, but JSON can write it down. */
    fun <T> json(json: Json, how: KSerializer<T>, value: T): String {
        val text = json.encodeToString(how, value)
        return if (text.none { it.isSurrogate() }) text else half.replace(text) { "\\u" + it.value.single().code.toString(16) }
    }
}
