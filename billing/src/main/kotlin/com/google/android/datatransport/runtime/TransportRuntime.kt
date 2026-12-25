package com.google.android.datatransport.runtime

import android.content.Context
import com.google.android.datatransport.Encoding
import com.google.android.datatransport.Event
import com.google.android.datatransport.Transformer
import com.google.android.datatransport.Transport
import com.google.android.datatransport.TransportFactory

/** Stands in for Google's sender of statistics and sends nothing. See `Nothing.kt`. */
interface Destination

class TransportRuntime private constructor() {
    fun newFactory(
        @Suppress("UNUSED_PARAMETER") destination: Destination,
    ): TransportFactory = object : TransportFactory {
        override fun <T> getTransport(
            name: String,
            type: Class<T>,
            encoding: Encoding,
            transformer: Transformer<T, ByteArray>,
        ) = object : Transport<T> {
            override fun send(event: Event<T>) = Unit
        }
    }

    companion object {
        private val nothing = TransportRuntime()

        @JvmStatic
        fun initialize(@Suppress("UNUSED_PARAMETER") context: Context) = Unit

        @JvmStatic
        fun getInstance(): TransportRuntime = nothing
    }
}
