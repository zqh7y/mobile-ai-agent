package com.zqh7y.showonce.service.read

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.screen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A button that is gone before we hear of its press is found by the words in the event. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SnapshotTest {
    private fun page(build: ScreenBuilder.() -> Unit) = Snapshot(screen(APP, build = build), emptyList(), 0, 0, hides = false, late = false, split = false)

    @Suppress("DEPRECATION")
    private fun event(vararg texts: String, description: String? = null, type: String = "android.widget.Button", app: String = APP) =
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_CLICKED).apply {
            packageName = app
            className = type
            contentDescription = description
            text.addAll(texts)
        }

    @Test
    fun `by its text, by its description, by the texts inside a row`() {
        var save = 0
        var bell = 0
        var anna = 0
        val p = page {
            save = button("Save")
            button("Delete")
            bell = icon("Notifications")
            icon("Search")
            list {
                anna = row {
                    text("Anna")
                    text("Hi there")
                }
                row {
                    text("Ben")
                    text("Hi there")
                }
            }
        }
        assertThat(p.pressed(event("Save"), null, changed = false)).isEqualTo(save)
        assertThat(p.pressed(event(description = "Notifications", type = "android.widget.ImageButton"), null, changed = false)).isEqualTo(bell)
        assertThat(p.pressed(event("Anna", "Hi there", type = "android.widget.LinearLayout"), null, changed = false)).isEqualTo(anna)
    }

    /** Word by word what Android 11 told on the emulator: pictures give their description as a text, too. */
    @Test
    fun `pictures say their description as a text`() {
        var bell = 0
        var library = 0
        val p = page {
            bell = icon("Notifications")
            list {
                library = row {
                    text("City library")
                    text("Your book is due on 31 December")
                    text("10:24")
                    icon("Add a star")
                }
                row {
                    text("School office")
                    text("Class trip on 31 December")
                    text("07:55")
                    icon("Add a star")
                }
            }
        }
        assertThat(p.pressed(event("Notifications", description = "Notifications", type = "android.widget.ImageButton"), null, changed = false)).isEqualTo(bell)
        val said = event("City library", "Your book is due on 31 December", "10:24", "Add a star", type = "android.widget.FrameLayout")
        assertThat(p.pressed(said, null, changed = false)).isEqualTo(library)
        assertThat(p.pressed(event("City library", "Your book is due on 31 December", type = "android.widget.FrameLayout"), null, changed = false)).isNull()
    }

    @Test
    fun `when two are alike it doesn't guess`() {
        val p = page {
            list {
                for (n in listOf("Anna", "Ben")) {
                    row(clickable = false) {
                        text(n)
                        button("Open")
                    }
                }
            }
        }
        assertThat(p.pressed(event("Open"), null, changed = false)).isNull()
    }

    @Test
    fun `the kind of button decides between two`() {
        var button = 0
        val p = page {
            button = button("Today")
            switch(checked = true, text = "Today")
        }
        assertThat(p.pressed(event("Today"), null, changed = false)).isEqualTo(button)
    }

    @Test
    fun `not something of another app, not something that can't be pressed, not something that isn't there`() {
        val p = page {
            button("Save")
            text("Title")
        }
        assertThat(p.pressed(event("Save", app = "com.other"), null, changed = false)).isNull()
        assertThat(p.pressed(event("Title", type = "android.widget.TextView"), null, changed = false)).isNull()
        assertThat(p.pressed(event("Send"), null, changed = false)).isNull()
        assertThat(p.pressed(event(), null, changed = false)).isNull()
    }

    @Test
    fun `the only button without a name is the one`() {
        var nameless = 0
        val p = page {
            button("Save")
            nameless = icon()
        }
        assertThat(p.pressed(event(type = "android.widget.ImageView"), null, changed = false)).isEqualTo(nameless)
    }

    // ---- The page changed since it was read, and the finger came at the same moment ------------------------------------

    private val rows = LinkedHashMap<String, Int>()

    /** Two rows, and the things behind them that Android knows. Lists use the same row again for somebody else. */
    @Suppress("DEPRECATION")
    private fun people(): Snapshot {
        val s = screen(APP) {
            list {
                for (n in listOf("Anna", "Ben")) rows[n] = row(id = "row") { text(n) }
            }
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Snapshot(s, s.nodes.map { AccessibilityNodeInfo.obtain(View(context)) }, 0, 0, hides = false, late = false, split = false)
    }

    private fun press(p: Snapshot, row: String, says: String, changed: Boolean) =
        p.pressed(event(says, type = "android.widget.LinearLayout"), p.live(rows.getValue(row)), changed)

    @Test
    fun `a row that shows somebody else by now isn't the one from before`() {
        val p = people()
        // The list moved, and the first row belongs to Ben now.
        assertThat(press(p, row = "Anna", says = "Ben", changed = true)).isEqualTo(rows["Ben"])
        // It belongs to somebody new.
        assertThat(press(p, row = "Anna", says = "Mia", changed = true)).isNull()
        assertThat(press(p, row = "Anna", says = "Anna", changed = true)).isEqualTo(rows["Anna"])
    }

    @Test
    fun `when nothing changed before the finger, the press itself changed the words`() {
        val p = people()
        assertThat(press(p, row = "Anna", says = "Anna, opened", changed = false)).isEqualTo(rows["Anna"])
    }

    @Suppress("DEPRECATION")
    @Test
    fun `of rows that are all alike the nearest one is no answer`() {
        val p = people()
        val moved = AccessibilityNodeInfo.obtain().apply {
            viewIdResourceName = "$APP:id/row"
            setBoundsInScreen(Rect(0, 5_000, 100, 5_100))
        }
        assertThat(p.find(moved)).isNull()
    }

    private companion object {
        const val APP = "com.example.app"
    }
}
