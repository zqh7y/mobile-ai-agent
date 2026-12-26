package com.zqh7y.showonce

import com.zqh7y.showonce.data.KeySafe
import com.zqh7y.showonce.data.Secrets
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/** On the computer there is no Android Keystore. */
class MemorySafe : KeySafe {
    private var key: SecretKey? = null

    override fun find(): SecretKey? = key

    override fun make(): SecretKey = SecretKeySpec(Secrets.bytes(32), "AES").also { key = it }

    override fun delete() {
        key = null
        marked = false
    }

    private var marked = false

    override fun mark() {
        marked = true
    }

    override fun isMarked() = marked
}
