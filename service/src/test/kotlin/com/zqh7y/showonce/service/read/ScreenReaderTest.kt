package com.zqh7y.showonce.service.read

import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.service.TestService
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Pages without end and apps that hardly answer. On Android 9, because Robolectric knows no windows with
 * something in them on newer ones.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w360dp-h640dp-xhdpi")
class ScreenReaderTest {
    private val service = Robolectric.buildService(TestService::class.java).create().get()
    private var now = 1_000L

    /** How long the app needs for one thing on its page. */
    private var slow = 0L
    private val reader = ScreenReader(service, { now.also { now += slow } }) {}

    @Suppress("DEPRECATION")
    private fun node(text: String?, box: Rect): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        packageName = APP
        className = if (text == null) "android.widget.FrameLayout" else "android.widget.Button"
        this.text = text
        isVisibleToUser = true
        isEnabled = true
        isClickable = text != null
        setBoundsInScreen(box)
    }

    /** A root with so many buttons in it. */
    private fun page(buttons: Int, name: String = "Row", seen: Boolean = true): AccessibilityNodeInfo =
        node(null, Rect(0, 0, 720, 1_280)).also { root ->
            repeat(buttons) { i -> shadowOf(root).addChild(node("$name $i", Rect(0, i * 10, 720, i * 10 + 10)).apply { isVisibleToUser = seen }) }
        }

    @Suppress("DEPRECATION")
    private fun window(root: AccessibilityNodeInfo, number: Int, active: Boolean): AccessibilityWindowInfo = AccessibilityWindowInfo.obtain().apply {
        shadowOf(this).let {
            it.setType(AccessibilityWindowInfo.TYPE_APPLICATION)
            it.setId(number)
            it.setLayer(number)
            it.setActive(active)
            it.setBoundsInScreen(Rect(0, 0, 720, 1_280))
            it.setRoot(root)
        }
    }

    private fun show(vararg roots: AccessibilityNodeInfo) =
        shadowOf(service).setWindows(roots.mapIndexed { i, r -> window(r, i + 1, active = i == roots.lastIndex) })

    @Test
    fun `a page whose buttons have no ids hides its presses`() {
        show(page(3))
        assertThat(reader.read().hides).isTrue()
        // One button alone can be anything.
        show(page(1))
        assertThat(reader.read().hides).isFalse()
        val named = page(3)
        shadowOf(named).addChild(node("Save", Rect(0, 100, 720, 200)).apply { viewIdResourceName = "$APP:id/save" })
        show(named)
        assertThat(reader.read().hides).isFalse()
    }

    private fun withIds(ids: List<String>) = node(null, Rect(0, 0, 720, 1_280)).also { root ->
        ids.forEachIndexed { i, id -> shadowOf(root).addChild(node("Row $i", Rect(0, i * 10, 720, i * 10 + 10)).apply { viewIdResourceName = id }) }
    }

    /** Many big apps are packed like this, and no small one is. */
    @Test
    fun `an id that all things share is none`() {
        for (packed in listOf("$APP:id/0_resource_name_obfuscated", "$APP:id/(name removed)")) {
            show(withIds(listOf(packed, packed, packed)))
            val s = reader.read()
            assertThat(s.screen.nodes.mapNotNull { it.viewId }).isEmpty()
            // They are still the phone's own buttons, and those tell when they are pressed.
            assertThat(s.hides).isFalse()
        }
        val ids = listOf("$APP:id/save", "$APP:id/a", "1-row (new)")
        show(withIds(ids))
        assertThat(reader.read().screen.nodes.mapNotNull { it.viewId }).isEqualTo(ids)
    }

    /** One button with an id, and a part of the page with one more inside. */
    private fun mixed(kind: String, around: String = "android.widget.FrameLayout", data: List<String> = emptyList()): AccessibilityNodeInfo {
        val button = node("Follow", Rect(0, 400, 300, 500)).apply { availableExtraData = data }
        val part = node(null, Rect(0, 300, 720, 600)).apply { className = kind }
        val frame = node(null, Rect(0, 300, 720, 600)).apply { className = around }
        shadowOf(part).addChild(button)
        shadowOf(frame).addChild(part)
        return node(null, Rect(0, 0, 720, 1_280)).also { root ->
            shadowOf(root).addChild(node("Menu", Rect(0, 0, 100, 100)).apply { viewIdResourceName = "$APP:id/menu" })
            shadowOf(root).addChild(frame)
        }
    }

    /** In a finished app nothing is called Compose any more, and around the new page there is still the old one with its ids. */
    @Test
    fun `a part of the page that is drawn hides its presses, whatever it is called`() {
        show(mixed("android.view.View"))
        assertThat(reader.read().hides).isTrue()
        show(mixed("android.view.ViewGroup"))
        assertThat(reader.read().hides).isFalse()
        // A small web page is an ad, and it is made of such things, too.
        show(mixed("android.view.View", around = "android.webkit.WebView"))
        assertThat(reader.read().hides).isFalse()
        show(mixed("android.view.ViewGroup", data = listOf("androidx.compose.ui.semantics.id")))
        assertThat(reader.read().hides).isTrue()
    }

    /** Of an old menu Android tells nothing but the menu. The bar at the top must not look like a question that fills the screen. */
    @Test
    fun `a small menu alone doesn't make the screen small`() {
        val m = service.resources.displayMetrics
        val menu = window(node(null, Rect(0, 0, m.widthPixels / 2, m.heightPixels / 4)), 1, active = true)
        shadowOf(menu).setBoundsInScreen(Rect(0, 0, m.widthPixels / 2, m.heightPixels / 4))
        shadowOf(service).setWindows(listOf(menu))
        val s = reader.read().screen
        assertThat(s.width to s.height).isEqualTo(m.widthPixels to m.heightPixels)
    }

    /** While a page slides in, its window sticks out to the side. A place is counted from the screen, and not from that. */
    @Test
    fun `a page that is still sliding in doesn't change the size of the screen`() {
        val m = service.resources.displayMetrics
        for (aside in listOf(m.widthPixels / 10, -m.widthPixels / 10)) {
            val box = Rect(maxOf(aside, 0), 0, m.widthPixels + aside, m.heightPixels)
            val page = window(node(null, box), 1, active = true)
            shadowOf(page).setBoundsInScreen(box)
            shadowOf(service).setWindows(listOf(page))
            val s = reader.read().screen
            assertThat(s.width to s.height).isEqualTo(m.widthPixels to m.heightPixels)
        }
    }

    @Test
    fun `a page is read up to its two thousandth thing and not further`() {
        show(page(Screen.MAX_NODES + 1_000))
        val s = reader.read()
        assertThat(s.screen.nodes).hasSize(Screen.MAX_NODES)
        assertThat(s.screen.cut).isTrue()
        assertThat(s.late).isFalse()
        assertThat(s.screen.nodes.drop(1).map { it.text }).isEqualTo(List(Screen.MAX_NODES - 1) { "Row $it" })
        // Every one of them can still be pressed by its number.
        assertThat(s.live(Screen.MAX_NODES - 1)?.text.toString()).isEqualTo("Row ${Screen.MAX_NODES - 2}")
        assertThat(s.live(Screen.MAX_NODES)).isNull()
    }

    @Test
    fun `a page that just fits is whole`() {
        show(page(Screen.MAX_NODES - 1))
        val s = reader.read()
        assertThat(s.screen.nodes).hasSize(Screen.MAX_NODES)
        assertThat(s.screen.cut).isFalse()
    }

    @Test
    fun `the limit never cuts off a dialog on top of a page without end`() {
        show(page(Screen.MAX_NODES + 1_000), page(3, name = "Answer"))
        val s = reader.read().screen
        assertThat(s.cut).isTrue()
        assertThat(s.nodes).hasSize(Screen.MAX_NODES)
        assertThat(s.nodes.mapNotNull { it.text }.take(4)).containsExactly("Answer 0", "Answer 1", "Answer 2", "Row 0").inOrder()
    }

    @Test
    fun `an app that hardly answers doesn't take us with it`() {
        show(page(1_000))
        slow = 10
        val s = reader.read()
        assertThat(s.late).isTrue()
        assertThat(s.screen.cut).isTrue()
        assertThat(s.screen.nodes.size).isIn(100..200)
        assertWithMessage("how long it took").that(s.until - s.at).isIn(1_500L..1_600L)
        // The next page has all its time again.
        slow = 0
        val next = reader.read()
        assertThat(next.late).isFalse()
        assertThat(next.screen.cut).isFalse()
        assertThat(next.screen.nodes).hasSize(1_001)
    }

    @Test
    fun `an app that needs seconds for the first thing gives nothing at all`() {
        show(page(10))
        slow = 2_000
        val s = reader.read()
        assertThat(s.late).isTrue()
        assertThat(s.screen.cut).isTrue()
        assertThat(s.screen.nodes).isEmpty()
    }

    /** A shop on the web: everything down to the last line, and the button at the bottom of the screen comes last of all. */
    @Test
    fun `a long page gives all that can be seen before its time is over`() {
        val root = node(null, Rect(0, 0, 720, 1_280))
        repeat(60) { k ->
            val top = k * 200
            val card = node(null, Rect(0, top, 720, top + 200)).apply { isVisibleToUser = top < 1_280 }
            repeat(30) { i -> shadowOf(card).addChild(node("Line $k $i", Rect(0, top + i, 720, top + i + 1)).apply { isVisibleToUser = top < 1_280 }) }
            shadowOf(root).addChild(card)
        }
        shadowOf(root).addChild(node("Order list", Rect(0, 1_180, 720, 1_280)))
        show(root)
        slow = 1
        val s = reader.read()
        assertThat(s.late).isFalse()
        assertThat(s.screen.cut).isFalse()
        assertThat(s.screen.nodes.last().text).isEqualTo("Order list")
        assertThat(s.screen.nodes.count { it.visible && it.text.orEmpty().startsWith("Line") }).isEqualTo(7 * 30)
        // Something was left out, so words alone say nothing.
        assertThat(s.find(node("Line 2 3", Rect(0, 600, 720, 700)))).isNull()
    }

    @Suppress("DEPRECATION")
    private fun pressed(s: Snapshot, source: AccessibilityNodeInfo, comesAlong: Boolean = true, changed: Boolean = false): Int? = s.pressed(
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_CLICKED).apply {
            packageName = APP
            className = "android.widget.Button"
            text += source.text
        },
        source.takeIf { comesAlong },
        changed,
    )

    @Test
    fun `what was pressed behind the limit isn't taken for something else`() {
        val root = page(Screen.MAX_NODES + 1_000)
        show(root)
        val s = reader.read()
        assertThat(pressed(s, root.getChild(5))).isEqualTo(6)
        assertThat(pressed(s, root.getChild(Screen.MAX_NODES + 500))).isNull()
    }

    /** "Open", a group with so many buttons, and one more "Open" far below. */
    private fun twice(between: Int, seen: Boolean = true): AccessibilityNodeInfo = node(null, Rect(0, 0, 720, 1_280)).also { root ->
        shadowOf(root).addChild(node("Open", Rect(0, 0, 720, 100)))
        shadowOf(root).addChild(page(between, seen = seen))
        shadowOf(root).addChild(node("Open", if (seen) Rect(0, 5_000, 720, 5_100) else Rect(0, 1_000, 720, 1_100)))
    }

    @Test
    fun `the second one behind the limit isn't taken for the first`() {
        val root = twice(Screen.MAX_NODES + 10)
        show(root)
        val s = reader.read()
        assertThat(s.screen.cut).isTrue()
        for (changed in listOf(false, true)) {
            assertThat(pressed(s, root.getChild(0), changed = changed)).isEqualTo(1)
            assertThat(pressed(s, root.getChild(2), changed = changed)).isNull()
            // Without its source nobody knows which of the two it was.
            assertThat(pressed(s, root.getChild(0), comesAlong = false, changed = changed)).isNull()
        }
        assertThat(s.find(root.getChild(2))).isNull()
        // Android hands out new copies. The place says which one it is.
        assertThat(s.find(node("Open", Rect(0, 0, 720, 100)))).isEqualTo(1)
        assertThat(s.find(node("Open", Rect(0, 5_000, 720, 5_100)))).isNull()
    }

    @Test
    fun `on a page that was read completely the words are enough`() {
        val root = page(20)
        show(root)
        val s = reader.read()
        assertThat(pressed(s, root.getChild(5), comesAlong = false)).isEqualTo(6)
        assertThat(s.find(node("Row 5", Rect(0, 600, 720, 700)))).isEqualTo(6)
    }

    @Test
    fun `what nobody sees makes room for what is in sight`() {
        val root = twice(Screen.MAX_NODES + 10, seen = false)
        show(root)
        val s = reader.read()
        assertThat(s.screen.cut).isFalse()
        assertThat(s.screen.nodes.size).isAtMost(Screen.MAX_NODES)
        val open = s.screen.nodes.indices.filter { s.screen.nodes[it].text == "Open" }
        assertThat(open).hasSize(2)
        for (i in open) assertThat(s.live(i)?.text.toString()).isEqualTo("Open")
        assertThat(open.map { s.screen.nodes[it].child }).containsExactly(0, 2).inOrder()
        assertThat(open.map { s.screen.nodes[it].parent }.distinct()).containsExactly(0)
        assertThat(pressed(s, root.getChild(2))).isEqualTo(open[1])
        // Something was left out all the same, so words alone still say nothing.
        assertThat(pressed(s, root.getChild(1).getChild(3), comesAlong = false)).isNull()
        assertThat(s.find(node("Row 3", Rect(0, 600, 720, 700)))).isNull()
    }

    @Test
    fun `a page that never ends takes no more time than half of what an app gets`() {
        val root = twice(3 * Screen.MAX_NODES, seen = false)
        show(root)
        slow = 0
        var looks = 0
        val s = ScreenReader(service, { now.also { if (++looks > Screen.MAX_NODES) now += 100 } }) {}.read()
        assertThat(s.screen.cut).isTrue()
        // It isn't the app that was slow, and the page counts.
        assertThat(s.late).isFalse()
        assertThat(s.screen.nodes.count { it.text == "Open" }).isEqualTo(1)
        assertThat(s.until - s.at).isLessThan(1_500L)
    }

    private companion object {
        const val APP = "com.example.app"
    }

    @Test
    @Suppress("DEPRECATION")
    fun `between two apps the thin bar at the top is not taken for a question of the phone`() {
        val bar = AccessibilityWindowInfo.obtain().apply {
            shadowOf(this).let {
                it.setType(AccessibilityWindowInfo.TYPE_SYSTEM)
                it.setLayer(9)
                it.setBoundsInScreen(Rect(0, 0, 720, 48))
            }
        }
        // Android 13 tells no size for an app that is just opening.
        val opening = window(page(3), 1, active = true).apply { shadowOf(this).setBoundsInScreen(Rect(0, 0, 0, 0)) }
        for (windows in listOf(listOf(bar), listOf(bar, opening))) {
            shadowOf(service).setWindows(windows)
            val screen = reader.read().screen
            assertThat(screen.height).isAtLeast(1_200)
            assertThat(com.zqh7y.showonce.brain.Look(screen).isSystemAsking).isFalse()
        }
    }
}
