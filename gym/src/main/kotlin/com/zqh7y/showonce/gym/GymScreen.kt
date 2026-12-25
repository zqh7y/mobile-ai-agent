package com.zqh7y.showonce.gym

import android.content.pm.ActivityInfo
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsCompat.Type
import com.zqh7y.showonce.gym.scene.Scenes
import com.zqh7y.showonce.gym.stage.Stage

/**
 * Shows the screens of the gym in any activity. Tests on the JVM use this directly, [GymActivity] uses it for adb.
 * Everything here belongs to the main thread, and only one screen is there at a time.
 */
object GymScreen {
    private var stage: Stage? = null

    /** All screens there are. */
    val names: List<String> get() = Scenes.names

    /** Shows a screen in the state of its first day. What was shown before is gone. */
    fun show(activity: ComponentActivity, request: GymRequest) {
        close()
        val new = Stage(activity, request)
        stage = new
        val window = activity.window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = !new.dark
            isAppearanceLightNavigationBars = !new.dark
        }
        activity.requestedOrientation =
            if (new.sideways) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val frame = FrameLayout(activity)
        // Takes the first focus, otherwise a field would get it and nobody asked for that.
        frame.isFocusableInTouchMode = true
        // No password manager may open its window above a page. Nobody could tell then what a press hit.
        frame.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        frame.addView(new.view)
        ViewCompat.setOnApplyWindowInsetsListener(frame) { _, insets ->
            val bars = insets.getInsets(Type.systemBars() or Type.displayCutout())
            val keyboard = if (new.keyboardCovers) 0 else insets.getInsets(Type.ime()).bottom
            frame.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, keyboard))
            WindowInsetsCompat.CONSUMED
        }
        // The gym draws its own title. The activity of a test may have one as well.
        activity.actionBar?.hide()
        activity.setContentView(frame)
        new.watch(window)
        new.start()
    }

    /** Everything that a finger could press right now. A web page answers too late, use the broadcast there. */
    fun layout(): List<GymThing> {
        var things = emptyList<GymThing>()
        stage?.layout { things = it }
        return things
    }

    /** What a tester would press now, or why there is nothing to press. */
    fun target(): GymTarget = stage?.target(layout()) ?: GymTarget(null, GymTarget.State.GONE)

    /** Goes back inside the gym. False when the first page is open. */
    fun back(): Boolean = stage?.back() ?: false

    fun close() {
        stage?.close()
        stage = null
    }

    internal fun writeLayout() {
        stage?.writeLayout()
    }
}
