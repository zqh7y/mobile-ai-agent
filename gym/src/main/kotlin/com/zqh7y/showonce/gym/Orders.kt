package com.zqh7y.showonce.gym

import android.content.Context
import android.content.Intent
import androidx.core.content.edit

/**
 * Reads what adb wants to see. The last order is remembered: show-once opens the app from the launcher, without any
 * extras, and then the same screen has to be there.
 */
internal class Orders(private val context: Context) {
    private val memory by lazy { context.getSharedPreferences("order", Context.MODE_PRIVATE) }

    fun isOrder(intent: Intent): Boolean = intent.hasExtra(SCREEN)

    fun read(intent: Intent): GymRequest {
        if (!isOrder(intent)) return remembered()
        val request = GymRequest(
            screen = intent.getStringExtra(SCREEN).orEmpty(),
            kit = intent.getStringExtra(KIT)?.let { Kit.of(it) } ?: Kit.VIEWS,
            changes = changes(intent.getStringExtra(CHANGES).orEmpty()),
            seed = intent.number(SEED)?.toInt() ?: 1,
            lang = intent.getStringExtra(LANG)?.let { Lang.of(it) } ?: Lang.EN,
            delay = intent.number(DELAY),
        )
        require(request.screen in GymScreen.names) { "no such screen: ${request.screen}" }
        remember(request)
        return request
    }

    private fun changes(text: String): Set<Change> =
        text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { Change.of(it) }.toSet()

    /** adb has `--ei`, `--el` and `--es` for numbers. All of them are fine. */
    private fun Intent.number(name: String): Long? {
        if (!hasExtra(name)) return null
        val asText = getStringExtra(name)
        if (asText != null) return requireNotNull(asText.toLongOrNull()) { "$name is not a number: $asText" }
        return getLongExtra(name, getIntExtra(name, 0).toLong())
    }

    private fun remember(request: GymRequest) = memory.edit {
        putString(SCREEN, request.screen)
        putString(KIT, request.kit.key)
        // An app that was opened again after a crash doesn't crash again.
        putString(CHANGES, (request.changes - Change.CRASHED).joinToString(",") { it.key })
        putInt(SEED, request.seed)
        putString(LANG, request.lang.key)
        putLong(DELAY, request.delay ?: NO_DELAY)
    }

    private fun remembered() = GymRequest(
        screen = memory.getString(SCREEN, null) ?: GymScreen.names.first(),
        kit = Kit.of(memory.getString(KIT, null) ?: Kit.VIEWS.key),
        changes = changes(memory.getString(CHANGES, null).orEmpty()),
        seed = memory.getInt(SEED, 1),
        lang = Lang.of(memory.getString(LANG, null) ?: Lang.EN.key),
        delay = memory.getLong(DELAY, NO_DELAY).takeIf { it != NO_DELAY },
    )

    private companion object {
        const val SCREEN = "screen"
        const val KIT = "kit"
        const val CHANGES = "changes"
        const val SEED = "seed"
        const val LANG = "lang"
        const val DELAY = "delay"
        const val NO_DELAY = -1L
    }
}
