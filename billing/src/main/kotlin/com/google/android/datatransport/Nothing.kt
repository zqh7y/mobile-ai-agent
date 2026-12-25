package com.google.android.datatransport

// Google's billing library wants to send usage statistics through these types. This app sends nothing to anyone, so the
// real ones are left out (billing/build.gradle.kts) and these empty ones stand in their place. They do nothing at all.

fun interface Transformer<T, U> {
    fun apply(input: T): U
}

class Encoding private constructor() {
    companion object {
        private val none = Encoding()

        @JvmStatic
        fun of(@Suppress("UNUSED_PARAMETER") name: String): Encoding = none
    }
}

class Event<T> private constructor() {
    companion object {
        @JvmStatic
        fun <T> ofData(@Suppress("UNUSED_PARAMETER") data: T): Event<T> = Event()
    }
}

interface Transport<T> {
    fun send(event: Event<T>)
}

interface TransportFactory {
    fun <T> getTransport(
        name: String,
        type: Class<T>,
        encoding: Encoding,
        transformer: Transformer<T, ByteArray>,
    ): Transport<T>
}
