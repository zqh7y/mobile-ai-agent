package com.zqh7y.showonce.gym.kit.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.kit.GymKit
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Page
import org.json.JSONArray
import kotlin.math.roundToInt

/**
 * A web page inside the app, from its own assets. Nothing comes from the internet, the gym isn't even allowed to use
 * it. The page gets everything as JSON and tells back what was touched. [tidy]: a page made with care, see page.js.
 */
@SuppressLint("SetJavaScriptEnabled") // Only our own script runs here, there is no way to another page.
internal class WebKit(context: Context, look: Look, private val desk: Desk, tidy: Boolean) : GymKit {
    private val web = WebView(context)
    private val json = PageJson(context.resources, tidy)
    private val style = json.look(look)

    /** What has to wait until the script is there. */
    private val waiting = mutableListOf<() -> Unit>()
    private var ready = false
    private var closed = false

    override val view: View get() = web

    init {
        web.setBackgroundColor(look.page)
        web.settings.run {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
            setSupportZoom(false)
            // The text size of the phone stays when the test doesn't ask for another one.
            if (look.textScale != 1f) textZoom = (look.textScale * 100).roundToInt()
        }
        web.addJavascriptInterface(Phone(), "phone")
        web.loadUrl("file:///android_asset/gym/page.html")
    }

    override fun show(page: Page) {
        val script = "gym.show(${json.page(page)})"
        whenReady { web.evaluateJavascript(script, null) }
    }

    override fun boxes(done: (Map<String, Rect>) -> Unit) = whenReady {
        web.evaluateJavascript("gym.boxes()") { if (!closed) done(read(it)) }
    }

    /** Every line is a number and a box in pixels, counted from the corner of the page. */
    private fun read(answer: String): Map<String, Rect> {
        val lines = JSONArray(answer)
        val corner = IntArray(2).also { web.getLocationOnScreen(it) }
        return buildMap {
            for (i in 0 until lines.length()) {
                val line = lines.getJSONArray(i)
                val box = Rect(line.getInt(1), line.getInt(2), line.getInt(3), line.getInt(4))
                json.name(line.getInt(0))?.let { put(it, box.apply { offset(corner[0], corner[1]) }) }
            }
        }
    }

    override fun focusField() {
        web.requestFocus()
        whenReady { web.evaluateJavascript("gym.focus()", null) }
    }

    override fun close() {
        closed = true
        waiting.clear()
        // A page must not be thrown away while it is still in a window.
        (web.parent as? ViewGroup)?.removeView(web)
        web.destroy()
    }

    private fun whenReady(action: () -> Unit) {
        if (closed) return
        if (ready) action() else waiting += action
    }

    /** What the script can call. It calls from a thread of its own, everything else happens on the main thread. */
    @Suppress("unused") // Only the script uses these.
    private inner class Phone {
        @JavascriptInterface
        fun ready() = later {
            web.evaluateJavascript("gym.start($style)", null)
            ready = true
            waiting.forEach { it() }
            waiting.clear()
        }

        @JavascriptInterface
        fun press(number: Int) = later { json.name(number)?.let { desk.press(it) } }

        @JavascriptInterface
        fun hold(number: Int) = later { json.name(number)?.let { desk.hold(it) } }

        @JavascriptInterface
        fun type(number: Int, text: String) = later { json.name(number)?.let { desk.type(it, text) } }

        @JavascriptInterface
        fun turn(number: Int, to: Int) = later { json.pager(number)?.let { desk.turn(it, to) } }

        @JavascriptInterface
        fun end(number: Int) = later { json.list(number)?.onEnd?.invoke() }

        private fun later(action: () -> Unit) {
            web.post { if (!closed) action() }
        }
    }
}
