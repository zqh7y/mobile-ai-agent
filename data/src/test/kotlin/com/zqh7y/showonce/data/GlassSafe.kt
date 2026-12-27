package com.zqh7y.showonce.data

import java.security.ProviderException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/** A key safe one can look into, empty and break. */
internal class GlassSafe : KeySafe {
    var key: SecretKey? = null

    /** What it answers to the next questions instead of the truth. */
    val excuses = ArrayDeque<() -> SecretKey?>()

    /** The part that makes new keys is broken. */
    var makes = true

    /** The part that throws keys away is broken. */
    var deletes = true

    override fun find(): SecretKey? = excuses.removeFirstOrNull().let { excuse -> if (excuse != null) excuse() else key }

    override fun make(): SecretKey {
        if (!makes) throw ProviderException("no new keys today")
        return SecretKeySpec(Secrets.bytes(Seal.KEY_BYTES), "AES").also { key = it }
    }

    override fun delete() {
        if (!deletes) throw ProviderException("this key stays")
        key = null
        marked = false
    }

    private var marked = false

    override fun mark() {
        if (!makes) throw ProviderException("no new keys today")
        marked = true
    }

    override fun isMarked() = marked

    fun fail(times: Int) = repeat(times) { excuses += { throw ProviderException("busy") } }

    fun sayNothingIsThere(times: Int) = repeat(times) { excuses += { null } }
}
