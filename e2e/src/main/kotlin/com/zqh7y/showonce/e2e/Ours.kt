package com.zqh7y.showonce.e2e

import android.annotation.SuppressLint
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.inspector.WindowInspector

/** The windows of our own process, as they really lie on the screen. */
object Ours {
    /** Only on the main thread. Android has an official way since version 10. Before that the list stands where it always stood. */
    fun views(): List<View> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) WindowInspector.getGlobalWindowViews() else oldViews()

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private fun oldViews(): List<View> {
        val all = Class.forName("android.view.WindowManagerGlobal")
        val one = all.getMethod("getInstance").invoke(null)
        val views = all.getDeclaredField("mViews").apply { isAccessible = true }.get(one) as List<*>
        return views.filterIsInstance<View>()
    }

    /** @param kind the name of its class: FrameView, DotView, Glass, BarView, SheetView, TextView for the word next to the dot. */
    class Window(val kind: String, val box: Rect) {
        override fun toString() = "$kind ${box.toShortString()}"
    }

    /** What lies over other apps, without our own pages. */
    fun windows(): List<Window> {
        val out = ArrayList<Window>()
        Rerun.onMain {
            for (v in views()) {
                if (!v.isLaidOut || v.width == 0 || v.javaClass.simpleName == "DecorView") continue
                val at = IntArray(2).also(v::getLocationOnScreen)
                out += Window(v.javaClass.simpleName, Rect(at[0], at[1], at[0] + v.width, at[1] + v.height))
            }
        }
        return out
    }
}
