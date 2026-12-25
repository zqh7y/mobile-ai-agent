package com.zqh7y.showonce.gym

import android.view.accessibility.AccessibilityNodeInfo

/** Looks for secret ids in everything an accessibility service could read about a node. */
internal class Leaks(ids: List<String>) {
    /** Also written the way view ids are written: `chat.send` as `chat_send`. */
    private val secrets = ids.flatMap { listOf(it, it.replace('.', '_'), it.replace('.', '-'), it.replace('.', '/')) }

    fun find(node: AccessibilityNodeInfo): List<String> {
        // The text form of a node has nearly everything in it, the rest is asked for one by one.
        val told = listOfNotNull(
            node.toString(),
            node.text,
            node.contentDescription,
            node.stateDescription,
            node.hintText,
            node.tooltipText,
            node.paneTitle,
            node.error,
            node.viewIdResourceName,
            node.uniqueId,
            node.className,
        ) + node.actionList.mapNotNull { it.label } + node.extras.keySet().map { "$it=${extra(node, it)}" }
        return secrets.filter { secret -> told.any { it.contains(secret) } }
    }

    @Suppress("DEPRECATION") // The type of an extra isn't known here.
    private fun extra(node: AccessibilityNodeInfo, key: String): Any? = node.extras.get(key)
}
