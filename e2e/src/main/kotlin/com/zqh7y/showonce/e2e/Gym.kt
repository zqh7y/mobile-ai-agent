package com.zqh7y.showonce.e2e

import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import org.json.JSONObject
import kotlin.concurrent.thread

/** The practice app. It writes down what was really pressed, so the tests know the truth. */
object Gym {
    const val PACKAGE = "com.zqh7y.showonce.gym"

    class Truth(val at: Long, val json: JSONObject) {
        val kind: String get() = json.getString("e")
        val id: String? get() = json.optString("id").ifEmpty { null }
        override fun toString() = json.toString()
    }

    class Thing(val id: String, val box: Rect, val target: Boolean, val enabled: Boolean)

    class Page(val target: String?, val state: String, val things: List<Thing>) {
        operator fun get(id: String): Thing? = things.firstOrNull { it.id == id }
    }

    private val lines = ArrayList<Truth>()
    private var listening = false

    @Volatile
    private var isNew = false

    /** Not every phone empties its log when it is told to. What was written before our own first line is from another test. */
    private fun listen() {
        if (listening) return
        listening = true
        Phone.shell("logcat -c")
        val first = "begin-${SystemClock.elapsedRealtimeNanos()}"
        Phone.shell("log -p i -t GYM $first")
        thread(isDaemon = true) {
            Phone.stream("logcat -v raw -s GYM:I").forEachLine { l ->
                if (l.trim() == first) isNew = true
                if (isNew && l.startsWith("{")) synchronized(lines) { lines += Truth(SystemClock.uptimeMillis(), JSONObject(l)) }
            }
        }
        check(Phone.until(30_000) { isNew }) { "the log of the phone can't be read" }
    }

    fun forget() = synchronized(lines) { lines.clear() }

    fun all(): List<Truth> = synchronized(lines) { lines.toList() }

    /** Everything that was pressed, typed or sent. */
    fun truth(): List<Truth> = all().filter { it.kind !in setOf("open", "layout", "places") }

    /** @param alone our own app has to work by itself, without the tests listening to its service. */
    fun open(screen: String, kit: String = "views", changes: String = "", seed: Int = 1, lang: String = "en", delay: Long? = null, alone: Boolean = false) {
        // First the service: when it is switched on, our own app comes to the front.
        if (!alone) OurApp.service
        listen()
        forget()
        val i = Intent().setComponent(ComponentName(PACKAGE, "$PACKAGE.GymActivity")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("screen", screen).putExtra("kit", kit).putExtra("changes", changes).putExtra("seed", seed).putExtra("lang", lang)
        if (delay != null) i.putExtra("delay", delay)
        // Whatever was pulled down before would lie on the page.
        Phone.shell("cmd statusbar collapse")
        Phone.context.startActivity(i)
        again = {
            Phone.shell("am force-stop $PACKAGE")
            Phone.context.startActivity(i)
        }
        check(Phone.until(120_000) { all().any { it.kind == "open" || it.kind == "error" } }) { "the gym didn't open $screen" }
        all().firstOrNull { it.kind == "error" }?.let { error(it.toString()) }
    }

    /** The film that turns with the phone and can take the whole screen. */
    fun openFilm() {
        // Android explains the whole screen once, on a card that lies on the film and takes the finger.
        Phone.shell("settings put secure immersive_mode_confirmations confirmed")
        listen()
        forget()
        val i = Intent().setComponent(ComponentName(PACKAGE, "$PACKAGE.VideoActivity"))
        Phone.context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        check(Phone.until(60_000) { all().any { it.kind == "open" } }) { "the gym didn't open the film" }
        SystemClock.sleep(1_000)
    }

    /** A list whose entries can be carried to another place, and a sheet to draw on. */
    fun openBoard(entries: String) {
        listen()
        forget()
        val i = Intent().setComponent(ComponentName(PACKAGE, "$PACKAGE.BoardActivity")).putExtra("entries", entries)
        Phone.context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        check(Phone.until(60_000) { all().any { it.kind == "places" } }) { "the gym didn't open the board" }
        SystemClock.sleep(1_000)
    }

    /** Like the icon on the home screen. */
    fun openByIcon() {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName(PACKAGE, "$PACKAGE.GymActivity"))
        Phone.context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
    }

    private var again: (() -> Unit)? = null

    /** Where everything lies right now. A web page that stays white for a minute is opened once more, as a person would. */
    fun page(): Page = asked() ?: run {
        again?.invoke()
        again = null
        checkNotNull(asked()) { "the gym doesn't tell where things are" }
    }

    /** A line of the log can get lost, so it is asked again after a while. The first web page of a slow phone takes a minute. */
    private fun asked(): Page? {
        listen()
        return (1..QUESTIONS).firstNotNullOfOrNull { answered() }
    }

    private fun answered(): Page? {
        val before = all().count { it.kind == "layout" }
        Phone.context.sendBroadcast(Intent("$PACKAGE.LAYOUT").setPackage(PACKAGE))
        fun new() = all().filter { it.kind == "layout" }.drop(before)
        val told = Phone.until(15_000) { new().let { n -> n.isNotEmpty() && n.size >= n.first().json.optInt("parts", 1) } }
        if (!told) return null
        val parts = new()
        val target = parts.first().json.getJSONObject("target")
        val things = parts.flatMap { p ->
            val list = p.json.getJSONArray("things")
            (0 until list.length()).map { k ->
                val t = list.getJSONObject(k)
                val b = t.getJSONArray("box")
                Thing(t.getString("id"), Rect(b.getInt(0), b.getInt(1), b.getInt(2), b.getInt(3)), t.getBoolean("target"), t.getBoolean("enabled"))
            }
        }
        return Page(if (target.isNull("id")) null else target.getString("id"), target.getString("state"), things)
    }

    /** Waits until the page stopped moving. */
    fun quietPage(): Page {
        var last = page()
        repeat(20) {
            SystemClock.sleep(150)
            val now = page()
            if (now.things.map { it.id to it.box } == last.things.map { it.id to it.box } && now.things.isNotEmpty()) return now
            last = now
        }
        return last
    }

    private const val QUESTIONS = 4
}
