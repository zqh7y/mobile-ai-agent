package com.zqh7y.showonce.e2e

import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import com.zqh7y.showonce.service.Events
import com.zqh7y.showonce.service.ShowOnceService
import org.junit.Test

/**
 * Not a test of the app, but a measurement: sometimes a web page is on the screen, and Android keeps saying that its middle is
 * empty, or that a row of a list has fewer things in it than the others. It counts how often, and which way makes the page
 * complete again. `WebFillTest times=80`.
 */
class WebFillTest {
    private val service: ShowOnceService get() = OurApp.service
    private val times = Phone.args.getString("times", "80").toInt()

    private val ways: Map<String, (AccessibilityNodeInfo) -> Unit> = linkedMapOf(
        "wait" to { _ -> SystemClock.sleep(2_000) },
        "refresh" to { n -> n.refresh() },
        "listen anew" to { _ ->
            listen(Events.NONE)
            SystemClock.sleep(300)
            listen(Events.ALL)
        },
        "look at it" to { n -> n.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) },
        "show it" to { n -> n.performAction(AccessibilityAction.ACTION_SHOW_ON_SCREEN.id) },
        "ask for all of it" to { n -> n.refreshWithExtraData(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY, Bundle()) },
        "look at its list" to { n -> n.parent?.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) },
        "scroll" to { n ->
            generateSequence(n) { it.parent }.firstOrNull { it.isScrollable }?.let {
                it.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                SystemClock.sleep(600)
                it.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            }
        },
    )

    @Test
    fun howOften() {
        val helped = HashMap<String, Int>()
        val tried = HashMap<String, Int>()
        var stuck = 0
        repeat(times) { n ->
            Phone.home()
            if (n % 2 == 0) Phone.shell("am force-stop ${Gym.PACKAGE}")
            listen(Events.ALL)
            val began = SystemClock.uptimeMillis()
            Gym.open(if (n % 4 < 3) "chat" else "permission", "web", seed = n % 9 + 1)
            var hole = hole()
            // Like the app itself: a look every tenth of a second.
            while (SystemClock.uptimeMillis() - began < 9_000) {
                SystemClock.sleep(100)
                hole = hole()
                if (hole == null && SystemClock.uptimeMillis() - began > 4_000) break
            }
            if (hole == null) return@repeat
            stuck++
            println("WEB $n: ${tell(hole)}")
            val names = ways.keys.toList()
            for (k in names.indices) {
                val name = names[(k + stuck) % names.size]
                val at = hole() ?: break
                tried.merge(name, 1, Int::plus)
                checkNotNull(ways[name])(at)
                if (Phone.until(1_500) { hole() == null }) {
                    helped.merge(name, 1, Int::plus)
                    println("WEB $n: \"$name\" helped as number ${k + 1}")
                    break
                }
                println("WEB $n: \"$name\" didn't help")
            }
        }
        listen(Events.NONE)
        println("WEB stuck $stuck of $times, tried $tried, helped $helped")
    }

    private fun listen(types: Int) {
        service.serviceInfo = service.serviceInfo.apply { eventTypes = types }
    }

    /** A big frame on the web page without anything in it. */
    private fun hole(): AccessibilityNodeInfo? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) service.clearCache() else service.serviceInfo = service.serviceInfo
        val root = service.windows.firstNotNullOfOrNull { w -> w.root?.takeIf { it.packageName == Gym.PACKAGE } } ?: return null
        return search(root, false) ?: poorRow(root)
    }

    private fun search(n: AccessibilityNodeInfo, onWeb: Boolean): AccessibilityNodeInfo? {
        val box = Rect().also(n::getBoundsInScreen)
        val web = onWeb || "WebView" in "${n.className}"
        if (web && n.childCount == 0 && n.text.isNullOrEmpty() && box.width() * box.height() * 3L > Phone.size.x * Phone.size.y) return n
        return (0 until n.childCount).firstNotNullOfOrNull { i -> n.getChild(i)?.let { search(it, web) } }
    }

    private fun rows(n: AccessibilityNodeInfo): List<AccessibilityNodeInfo> =
        (if (n.viewIdResourceName == "chat_row" && n.isVisibleToUser) listOf(n) else emptyList()) +
            (0 until n.childCount).flatMap { i -> n.getChild(i)?.let(::rows).orEmpty() }

    /** A row with fewer things in it than most others. */
    private fun poorRow(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val rows = rows(root)
        val most = rows.maxOfOrNull(::given) ?: return null
        return rows.firstOrNull { given(it) < minOf(most, 3) }
    }

    private fun given(n: AccessibilityNodeInfo): Int = (0 until n.childCount).count { n.getChild(it) != null }

    private fun tell(n: AccessibilityNodeInfo): String =
        "${n.viewIdResourceName} \"${n.text}\" / \"${n.contentDescription}\" says ${n.childCount} children, gives ${given(n)}: " +
            (0 until n.childCount).joinToString { i -> n.getChild(i)?.let { "${it.viewIdResourceName}=${it.text}(${it.childCount})" } ?: "nothing" }
}
