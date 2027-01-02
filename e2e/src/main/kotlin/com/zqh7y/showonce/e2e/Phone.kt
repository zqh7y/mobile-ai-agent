package com.zqh7y.showonce.e2e

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.app.UiAutomation
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import android.view.Surface
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The virtual phone. Touches go the same way as those of a real finger, through every window that lies on top. */
object Phone {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    /** Without this flag Android switches other accessibility services off as long as the test runs. */
    private val ui: UiAutomation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)

    /**
     * The test lives in the process of the app, and before Android 14 both share one memory of pages. Whenever the test hears that
     * something on a page changed, it locks that memory and asks the page again. When that page is ours, the app waits for the lock
     * and the test waits for the app, for five seconds. Android tells it even if it doesn't want to know, so what it hears waits
     * in a queue, and that is only emptied while the memory is empty, too. Android 8 has no such queue: it uses the main thread
     * of the app, and that one must never wait.
     */
    private val ears = Thread.getAllStackTraces().keys.filterIsInstance<HandlerThread>().singleOrNull { it.name == "UiAutomation" }
        ?.let { Handler(it.looper) }
    private var plug = CountDownLatch(0)

    @Synchronized
    private fun forgetPages() {
        // Setting anything makes Android forget its copies of the pages.
        ui.serviceInfo = ui.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
        if (ears == null) return
        plug.countDown()
        val next = CountDownLatch(1)
        val shut = CountDownLatch(1)
        ears.post {
            shut.countDown()
            next.await()
        }
        shut.await()
        plug = next
    }

    val context: Context get() = instrumentation.targetContext
    val args = InstrumentationRegistry.getArguments()

    /** The whole screen as it is held right now, bars included. */
    @Suppress("DEPRECATION")
    val size: Point get() = Point().also { context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(it) }

    fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(command)).bufferedReader().use { it.readText() }

    /** Runs until the reader stops it. */
    fun stream(command: String) = ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(command)).bufferedReader()

    /** @return when the finger left the screen. */
    fun tap(x: Int, y: Int, millis: Long = 70): Long = move(listOf(x.toFloat() to y.toFloat()), millis)

    fun hold(x: Int, y: Int) = tap(x, y, 800)

    /** Two quick ones on the same place. */
    fun twice(x: Int, y: Int) {
        val at = listOf(x.toFloat() to y.toFloat())
        move(at, 70)
        SystemClock.sleep(90)
        move(at, 70, settles = false)
    }

    fun swipe(fromX: Int, fromY: Int, toX: Int, toY: Int, millis: Long = 200) {
        val n = (millis / FRAME).toInt().coerceAtLeast(2)
        move((0..n).map { i -> fromX + (toX - fromX) * i.toFloat() / n to fromY + (toY - fromY) * i.toFloat() / n }, millis)
    }

    /** Rests on something until it comes along, carries it away and lets it go there. */
    fun carry(fromX: Int, fromY: Int, toX: Int, toY: Int) {
        val rests = (RESTS / FRAME).toInt()
        val n = (CARRIES / FRAME).toInt()
        val a = fromX.toFloat() to fromY.toFloat()
        val b = toX.toFloat() to toY.toFloat()
        val between = (0..n).map { i -> a.first + (b.first - a.first) * i / n to a.second + (b.second - a.second) * i / n }
        val all = List(rests) { a } + between + List(rests / 2) { b }
        move(all, all.size * FRAME)
    }

    /** A line through these places, at the same speed all the way. */
    fun draw(places: List<Pair<Int, Int>>, millis: Long) {
        val n = (millis / FRAME / (places.size - 1)).toInt().coerceAtLeast(2)
        val all = places.zipWithNext().flatMap { (a, b) ->
            (0 until n).map { i -> a.first + (b.first - a.first) * i.toFloat() / n to a.second + (b.second - a.second) * i.toFloat() / n }
        }
        move(all + places.last().let { it.first.toFloat() to it.second.toFloat() }, millis)
    }

    private fun move(points: List<Pair<Float, Float>>, millis: Long, settles: Boolean = true): Long {
        if (settles) settled()
        var down = SystemClock.uptimeMillis()
        // Our app pressed something in the same moment. Android then throws the finger away before anybody gets it, which can't happen
        // to a real one: "Down time went backwards".
        var refused = 0
        while (!send(down, down, MotionEvent.ACTION_DOWN, points.first()) && ++refused < REFUSED) {
            println("Android didn't take the finger at ${points.first()}, once more")
            SystemClock.sleep(FRAME * 2)
            down = SystemClock.uptimeMillis()
        }
        // Every event says when it should have happened. Otherwise a short press gets long on a slow virtual phone.
        points.drop(1).forEachIndexed { i, p ->
            until(down + (i + 1) * FRAME)
            send(down, down + (i + 1) * FRAME, MotionEvent.ACTION_MOVE, p)
        }
        val end = down + maxOf(millis, points.size * FRAME)
        until(end)
        send(down, end, MotionEvent.ACTION_UP, points.last())
        return end
    }

    /**
     * A slow virtual phone that has just started needs up to eight seconds to draw our first page, and nobody presses a page that isn't
     * there yet. How long the app was busy is written down by [Runner].
     */
    private fun settled() {
        val drawn = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post { drawn.countDown() }
        drawn.await(30, TimeUnit.SECONDS)
    }

    private fun until(at: Long) {
        val rest = at - SystemClock.uptimeMillis()
        if (rest > 0) SystemClock.sleep(rest)
    }

    /** @return false when Android didn't take it at all. */
    private fun send(down: Long, at: Long, action: Int, p: Pair<Float, Float>): Boolean {
        val e = MotionEvent.obtain(down, at, action, p.first, p.second, 1f, 1f, 0, 1f, 1f, touchScreen, 0)
        e.source = InputDevice.SOURCE_TOUCHSCREEN
        return ui.injectInputEvent(e, false).also { e.recycle() }
    }

    /** Touches of a real finger carry its number. The virtual Android 8 doesn't say which of its devices the touchscreen is. */
    private val touchScreen: Int by lazy {
        val all = InputDevice.getDeviceIds().toList()
        all.firstOrNull { InputDevice.getDevice(it)?.supportsSource(InputDevice.SOURCE_TOUCHSCREEN) == true } ?: all.firstOrNull { it > 0 } ?: 1
    }

    fun back() = ui.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)

    /** Goes back like a person: with the button of the bar below, or with a swipe from the edge. */
    fun backByFinger() {
        val button = words(nameless = true).flatten().firstOrNull { it.app == "com.android.systemui" && it.id.substringAfter('/') == "back" }
        if (button != null) tap(button.box.centerX(), button.box.centerY()) else swipe(1, size.y / 2, size.x / 2, size.y / 2, 180)
    }

    /** Writes into the field that has the cursor. The command of Android only knows English letters. */
    fun write(text: String) {
        if (text.all { it in ' '..'~' }) {
            shell("input text ${text.replace(" ", "%s")}")
            return
        }
        val with = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        // The keyboard may still be on its way, and the field moves with it.
        check(until(5_000) { ui.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, with) == true }) {
            "no field with the cursor takes a text"
        }
    }

    /** Something with words on the screen, the way a screen reader finds it. Pictures without words have only an [id]. */
    class Word(val text: String, val id: String, val box: Rect, val pressable: Boolean, val editable: Boolean, val checked: Boolean, val app: String)

    /**
     * The words of every window, the topmost window first.
     *
     * @param nameless also what can be pressed and has neither words nor an id
     */
    fun words(nameless: Boolean = false): List<List<Word>> {
        forgetPages()
        return ui.windows.map { w -> ArrayList<Word>().also { all -> w.root?.let { collect(it, false, nameless, all) } } }
    }

    /** Why nothing can be read: which windows there are, whether their app answers, and how long all of it takes. */
    fun windows(): String {
        val at = SystemClock.uptimeMillis()
        val all = ui.windows.map { w -> "${w.type} ${w.title} ${w.root?.let { "${it.packageName} ${it.childCount} visible=${it.isVisibleToUser}" }}" }
        return "$all in ${SystemClock.uptimeMillis() - at} ms, ${words().map { it.size }} words in ${SystemClock.uptimeMillis() - at} ms"
    }

    // Its successor only exists since Android 16.
    @Suppress("DEPRECATION")
    private fun collect(n: AccessibilityNodeInfo, pressable: Boolean, nameless: Boolean, into: MutableList<Word>) {
        // Compose sometimes says of a part of the page that nobody sees it, although everything inside is there to see.
        val isSeen = n.isVisibleToUser
        val can = pressable || n.isClickable && n.isEnabled
        // The grey words in an empty field are words as well.
        val first = sequenceOf(n.text, n.contentDescription, n.hintText).firstOrNull { !it.isNullOrBlank() }
        // On our bubble stands "1", and whoever hears it is told "1 step".
        val both = if (n.packageName == context.packageName) listOfNotNull(first, n.contentDescription) else listOfNotNull(first)
        val text = both.map { it.toString() }.distinct().joinToString(" ")
        val id = n.viewIdResourceName.orEmpty().substringAfter('/')
        if (isSeen && (text.isNotBlank() || n.isEditable || (nameless || id.isNotEmpty()) && n.isClickable)) {
            into += Word(text, id, Rect().also(n::getBoundsInScreen), can, n.isEditable, n.isChecked, "${n.packageName}")
        }
        for (i in 0 until n.childCount) n.getChild(i)?.let { collect(it, can, nameless, into) }
    }

    /** Where the keyboard begins, or the end of the screen when it is closed. */
    val keyboardTop: Int
        get() {
            forgetPages()
            val keys = ui.windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } ?: return size.y
            return Rect().also(keys::getBoundsInScreen).takeIf { it.height() > size.y / 10 }?.top ?: size.y
        }

    /**
     * Would a finger reach our own app here? People press what they see, but a window hears nothing before its first picture is
     * on the screen, and then the finger goes through it.
     */
    fun isOursAt(x: Int, y: Int): Boolean {
        val said = shell("dumpsys input").lines()
        val (px, py) = asListed(said, x, y)
        val window = said.firstOrNull { l ->
            val box = region.find(l)?.groupValues?.drop(1)?.map(String::toInt) ?: return@firstOrNull false
            val flags = flags.find(l)?.groupValues?.get(1)?.toLong(16) ?: 0
            // Since Android 13 the list has words where it had numbers.
            val hears = if ("inputConfig=" in l) deaf.none { it in l } else "visible=true" in l && flags and NOT_TOUCHABLE == 0L
            hears && px >= box[0] && py >= box[1] && px < box[2] && py < box[3]
        }
        val name = window?.let { name.find(it)?.groupValues?.get(1) } ?: return false
        return name == ourName || name.startsWith("${context.packageName}/")
    }

    /**
     * Where the list has this place. Some Androids may list everything as if the phone was never turned. The list itself shows it:
     * then the windows that fill the screen are upright in it while the phone lies.
     */
    private fun asListed(said: List<String>, x: Int, y: Int): Pair<Int, Int> {
        val now = size
        val whole = said.mapNotNull { frame.find(it)?.groupValues?.get(1) }
        val isUpright = now.x > now.y && "[0,0][${now.y},${now.x}]" in whole && "[0,0][${now.x},${now.y}]" !in whole
        if (!isUpright) return x to y
        val turned = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).rotation
        return if (turned == Surface.ROTATION_270) y to now.x - 1 - x else now.y - 1 - y to x
    }

    /** What Android says about the windows a finger can reach, for the error text. */
    fun reachable(): String {
        val said = shell("dumpsys input").lines()
        val windows = said.filter { "touchableRegion" in it }.take(14).joinToString("\n") { l ->
            val rest = listOf(frame, Regex("touchableRegion=\\S+"), Regex("inputConfig=[^,]+")).mapNotNull { it.find(l)?.value?.trim() }
            "${name.find(l)?.groupValues?.get(1)} ${rest.joinToString(" ")}"
        }
        return "the screen is $size\n" + said.filter { "Viewport" in it }.take(2).joinToString("\n") { it.trim().take(300) } + "\n" + windows
    }

    private val ourName by lazy { "${context.applicationInfo.loadLabel(context.packageManager)}" }
    private val region = Regex("touchableRegion=\\[(-?\\d+),(-?\\d+)]\\[(-?\\d+),(-?\\d+)]")
    private val frame = Regex("[ ,]frame=(\\[-?\\d+,-?\\d+]\\[-?\\d+,-?\\d+])")
    private val flags = Regex(" flags=0x([0-9a-f]+)")
    private val name = Regex("name='?(?:Window\\{)?\\S+ (?:u\\d+ )?(.+?)\\}?(?:'|, )")
    private val deaf = listOf("NOT_VISIBLE", "NOT_TOUCHABLE", "SPY", "NO_INPUT_CHANNEL")

    /** Goes to the home screen and waits until it is there. On a slow phone it would otherwise cover the app opened next. */
    fun home() {
        if (atHome()) return
        ui.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        check(until(30_000, ::atHome)) { "the home screen didn't come" }
    }

    private fun atHome() = isInFront(homeApp)

    fun isInFront(packageName: String) = shell("dumpsys activity activities").lines().any { "ResumedActivity" in it && "$packageName/" in it }

    private val homeApp: String by lazy {
        shell("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME").trim().lines().last().substringBefore('/')
    }

    /** The language of the whole phone, like "ru-RU". Needs `adb root`. */
    fun speak(language: String) {
        fun now() = context.resources.configuration.locales[0].toLanguageTag()
        if (now() == language) return
        val ours = instrumentation.context.applicationInfo.sourceDir + ":" + context.applicationInfo.sourceDir
        Sms.script("CLASSPATH=$ours app_process / ${Language::class.java.name} $language")
        check(until(60_000) { now() == language }) { "the phone still speaks ${now()}" }
    }

    // ---- For the tests that wear the app out ------------------------------------------------------------------------

    /** What Android itself counts for our process, in KB, and how many windows it holds. */
    class Memory(val all: Int, val java: Int, val native: Int, val windows: Int)

    fun memory(): Memory {
        // What this test heard and kept waiting isn't the memory of the app: 11,000 events after 200 runs on Android 13.
        forgetPages()
        Runtime.getRuntime().run {
            gc()
            runFinalization()
            gc()
        }
        val said = shell("dumpsys -t 60 meminfo ${context.packageName}")
        fun number(what: String) = Regex("$what:\\s+(\\d+)").find(said)?.groupValues?.get(1)?.toInt()
        val all = checkNotNull(number("TOTAL PSS") ?: number("TOTAL")) { "Android doesn't tell the memory: ${said.take(300)}" }
        return Memory(all, number("Java Heap") ?: -1, number("Native Heap") ?: -1, number("ViewRootImpl") ?: -1)
    }

    /** Windows of ours that lie over other apps, as Android's own list of windows has them. */
    fun oursOnTop(): List<String> = shell("dumpsys window windows").split(Regex("(?m)^\\s*Window #\\d+ ")).drop(1)
        .filter { "package=${context.packageName} " in it && overlay.containsMatchIn(it) }
        .map { it.lineSequence().first().trim().removeSuffix(":") }

    private val overlay = Regex("ty=(ACCESSIBILITY_OVERLAY|2032)\\b")

    /** Crashes and hangs of our process since then, by the clock of the phone. The list of Android outlives the process. */
    fun crashes(since: Long): List<String> {
        val lines = shell("logcat -b crash -d -v epoch").lines().filter { (it.trim().substringBefore(' ').toDoubleOrNull() ?: 0.0) * 1_000 >= since }
        return lines.indices.filter { "Process: ${context.packageName}," in lines[it] }
            .map { i -> lines.drop(i).take(3).joinToString(" ") { it.substringAfter("AndroidRuntime: ").trim() } }
    }

    /** Turns the phone by so many quarters and holds it like this. */
    fun turn(quarters: Int) = ui.setRotation(quarters)

    /** Turns it and waits until the screen has the new shape. */
    fun isTurned(quarters: Int): Boolean {
        val lies = quarters % 2 == 1
        val before = size
        val wasLying = lastTurn % 2 == 1
        turn(quarters)
        lastTurn = quarters
        return until(20_000) { if (lies == wasLying) size == before else size.x == before.y && size.y == before.x }
    }

    private var lastTurn = 0

    /** By buttons or by swipes. @return false when this Android doesn't have it. */
    fun navigate(byButtons: Boolean): Boolean {
        val all = shell("cmd overlay list").lines()
        val want = if (byButtons) "com.android.internal.systemui.navbar.threebutton" else "com.android.internal.systemui.navbar.gestural"
        if (all.none { it.trim().endsWith(want) }) return false
        shell("cmd overlay enable-exclusive --category $want")
        return until(20_000) { shell("cmd overlay list").lines().any { it.trim() == "[x] $want" } }
    }

    // ---- The lock ---------------------------------------------------------------------------------------------------

    private const val PIN = "2580"

    val isLocked: Boolean get() = context.getSystemService(KeyguardManager::class.java).isDeviceLocked

    fun setPin() {
        val said = shell("locksettings set-pin $PIN")
        check(context.getSystemService(KeyguardManager::class.java).isDeviceSecure) { "this phone takes no PIN: ${said.take(200)}" }
    }

    fun clearPin() {
        if (context.getSystemService(KeyguardManager::class.java).isDeviceSecure) shell("locksettings clear --old $PIN")
    }

    /** With the keys, like somebody does it. So Android tells everybody that the phone is in use again. */
    fun typePin() {
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        SystemClock.sleep(2_000)
        shell("input text $PIN")
        shell("input keyevent KEYCODE_ENTER")
        check(until(20_000) { !isLocked }) { "the PIN doesn't open the phone" }
    }

    /** Two apps next to each other, or one again. */
    fun split() = ui.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)

    fun light(on: Boolean) {
        shell("input keyevent ${if (on) "KEYCODE_WAKEUP" else "KEYCODE_SLEEP"}")
        if (on) shell("wm dismiss-keyguard")
    }

    /** Waits until it is true. Returns false when that took too long. */
    fun until(millis: Long, what: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + millis
        while (SystemClock.uptimeMillis() < end) {
            if (what()) return true
            SystemClock.sleep(25)
        }
        return what()
    }

    /** Results are read from here with adb. */
    val results: File by lazy { File(context.getExternalFilesDir(null), "e2e").apply { mkdirs() } }

    /** Always through [ui]: asking Android for another way to the screen cuts this one off, and then everything stands still. */
    fun shot(): android.graphics.Bitmap? = ui.takeScreenshot()

    fun picture(name: String) {
        val b = shot() ?: return
        File(results, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) }
        b.recycle()
    }

    private const val FRAME = 16L

    /** So long a finger rests on something before it comes along, and so long it carries it. */
    private const val RESTS = 800L
    private const val CARRIES = 700L
    private const val REFUSED = 5

    /** `WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE` */
    private const val NOT_TOUCHABLE = 0x10L
}
