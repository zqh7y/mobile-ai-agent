package com.zqh7y.showonce.e2e

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.SystemClock
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.Sign
import java.util.Locale

/**
 * Somebody who uses an app that we didn't write. Finds things by the words on them, or by "@id" when it is a picture without
 * words. "Anna#2" is the second one with this name.
 */
class Finger(private val app: String) {
    /** What was pressed and written since [forget], in words. */
    val did = ArrayList<String>()

    /** How often the app asked "What did you press?" and the right answer wasn't among the choices. After that it wants the press again. */
    var others = 0
        private set

    fun forget() {
        did.clear()
        others = 0
        press = null
    }

    fun opens() {
        val at = Phone.shell("cmd package resolve-activity --brief -c android.intent.category.LAUNCHER $app").trim().lines().last()
        check('/' in at) { "$app isn't installed: $at" }
        Phone.shell("cmd statusbar collapse")
        // The way the home screen does it: an app that is open already comes back as it was.
        Phone.shell("am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $at")
        check(Phone.until(PATIENT) { Phone.isInFront(app) }) { "$app doesn't open" }
    }

    /** Whatever Android would ask him about at the first start. */
    fun allowsAll() {
        val all = Phone.shell("dumpsys package $app").lines().map { it.trim().substringBefore(':') }
        all.filter { it.startsWith("android.permission.") }.distinct().forEach { Phone.shell("pm grant $app $it") }
    }

    fun closes() {
        Phone.shell("am force-stop $app")
        SystemClock.sleep(1_000)
    }

    /** As new, with everything allowed that it needs. */
    fun empties(allowed: List<String>) {
        Phone.shell("pm clear $app")
        // From Android 13 on every app asks for this at its first start.
        if (Build.VERSION.SDK_INT >= 33) Phone.shell("pm grant $app android.permission.POST_NOTIFICATIONS")
        for (a in allowed) {
            if (a == ALL_FILES) Phone.shell("appops set --uid $app $a allow") else Phone.shell("pm grant $app android.permission.$a")
        }
    }

    /** Everything this app has saved, to be put back later. */
    fun keeps(name: String) {
        closes()
        Sms.script(places.mapIndexed { i, from -> "mkdir -p $KEPT; rm -rf $KEPT/$name-$i; cp -a $from $KEPT/$name-$i" }.joinToString("\n"))
        check(has(name)) { "the phone doesn't keep what $app has saved" }
    }

    fun has(name: String): Boolean = Phone.shell("ls -d $KEPT/$name-0").trim().endsWith("$name-0") && "No such file" !in Phone.shell("ls -d $KEPT/$name-0")

    /** As if nothing had happened since [keeps]. */
    fun returns(name: String) {
        closes()
        // The folder itself stays, only what is in it is put back. So it still belongs to the same app.
        Sms.script(
            places.mapIndexed { i, to -> "find $to -mindepth 1 -delete; cp -a $KEPT/$name-$i/. $to/; restorecon -R $to" }.joinToString("\n"),
        )
    }

    private val places = listOf("/data/user/0/$app", "/data/user_de/0/$app")

    fun press(what: String) = touch(what) { x, y -> Phone.tap(x, y) }

    fun hold(what: String) = touch(what) { x, y -> Phone.hold(x, y) }

    /** For pages that come only sometimes, like those of the first start. */
    fun pressIfThere(what: String, millis: Long = 4_000) {
        if (sees(what, millis)) press(what)
    }

    /** Something that a script found, whatever it is called. [seek] finds it again while the page moves. */
    fun press(name: String, long: Boolean = false, seek: () -> Phone.Word?) = touch(name, seek) { x, y -> if (long) Phone.hold(x, y) else Phone.tap(x, y) }

    /** A place on a page that tells nothing about itself, like in a game. */
    fun place(x: Int, y: Int) {
        if (OurApp.isShown) {
            Phone.until(FIRST_LOOK) { glassLies() }
            SystemClock.sleep(STILL)
            answers()
            Phone.until(FIRST_LOOK) { !Phone.isOursAt(x, y) }
        }
        press = Press(OurApp.orderCount, x, y)
        Phone.tap(x, y)
        did += "a place"
        afterwards()
    }

    /** Moves the page like somebody who looks further down, or to the page beside it. */
    fun moves(way: List<Int>) {
        if (OurApp.isShown) answers()
        val orders = OurApp.orderCount
        Phone.swipe(way[0], way[1], way[2], way[3], 400)
        if (OurApp.isShown) {
            OurApp.seenAfter(SystemClock.elapsedRealtime(), QUESTION)
            Phone.until(QUESTION) { OurApp.ordersSince(orders).lastOrNull() !is Order.Again }
            OurApp.answer(orders, NOWHERE, NOWHERE)
        }
        SystemClock.sleep(STILL)
    }

    private fun touch(what: String, seek: () -> Phone.Word? = { look(what) }, how: (Int, Int) -> Unit) {
        var w = find(what, seek)
        // Whatever still moves stands still after a moment.
        check(
            Phone.until(PATIENT) {
                SystemClock.sleep(STILL)
                val now = seek()
                (now != null && now.box == w.box).also { w = now ?: w }
            },
        ) { "\"$what\" doesn't stand still" }
        // On a real phone the page is read, and the glass lies on it, long before anybody presses. Here both can take many seconds.
        if (OurApp.isShown) {
            Phone.until(FIRST_LOOK) { wasRead(w) && glassLies() }
            SystemClock.sleep(STILL)
            answers()
        }
        val x = w.box.centerX()
        val y = w.box.centerY()
        // Our bubble goes out of the way as soon as the page is quiet. Everybody waits until they see what they want to press.
        if (OurApp.isShown) Phone.until(FIRST_LOOK) { !Phone.isOursAt(x, y) }
        press = Press(OurApp.orderCount, x, y)
        how(x, y)
        did += what
        afterwards()
    }

    /** Waits until our app has understood the press, and answers when it asks. */
    private fun afterwards() {
        if (OurApp.isShown) {
            OurApp.seenAfter(SystemClock.elapsedRealtime(), QUESTION)
            Phone.until(QUESTION) { OurApp.ordersSince(press?.orders ?: 0).lastOrNull() !is Order.Again }
            answers()
        } else {
            SystemClock.sleep(STILL)
        }
    }

    private class Press(val orders: Int, val x: Int, val y: Int)

    /** The last press, as long as nobody asked about it. */
    private var press: Press? = null

    /**
     * "What did you press?" On this phone the question can take many seconds. It is always about the last press, also when the finger
     * is on its way to the next one already.
     */
    private fun answers() {
        val p = press ?: return
        if (!OurApp.answer(p.orders, p.x, p.y)) return
        press = null
        val choices = OurApp.ordersSince(p.orders).filterIsInstance<Order.Which>().last()
        if (choices.nodes.none { choices.look.screen.nodes[it].box.contains(p.x, p.y) }) others++
    }

    /** People don't touch a list before it is there. */
    fun waitsFor(what: String) = check(sees(what, PATIENT)) { "\"$what\" doesn't come: ${reads()}" }

    /** Does the watcher know this place from its last look? */
    private fun wasRead(w: Phone.Word): Boolean {
        val last = synchronized(OurApp.signs) { OurApp.signs.filterIsInstance<Sign.Seen>().lastOrNull() } ?: return false
        val b = w.box
        return last.screen.packageName == w.app &&
            last.screen.nodes.any { it.box.left == b.left && it.box.top == b.top && it.box.right == b.right && it.box.bottom == b.bottom }
    }

    /** True when no glass is wanted, or when every glass that was wanted so far has come. */
    private fun glassLies(): Boolean {
        val wanted = OurApp.ordersSince(0).filterIsInstance<Order.Glass>()
        if (wanted.lastOrNull()?.on != true) return true
        val covers = synchronized(OurApp.signs) { OurApp.signs.filterIsInstance<Sign.Covered>() }
        return covers.count { it.on } - covers.count { !it.on } >= wanted.count { it.on }
    }

    /** Writes into the field that has the cursor. */
    fun write(text: String) {
        SystemClock.sleep(STILL)
        if (text.all { it in ' '..'~' }) Phone.write(text) else pastes(text)
        did += "=$text"
        if (OurApp.isShown) OurApp.seenAfter(SystemClock.elapsedRealtime()) else SystemClock.sleep(STILL)
    }

    /**
     * The command of Android only knows English letters. Changing the whole text of a field at once is no way out: Android tells
     * nobody about it, and no keyboard does it like that. People paste.
     */
    private fun pastes(text: String) {
        val board = Phone.context.getSystemService(ClipboardManager::class.java)
        board.setPrimaryClip(ClipData.newPlainText("", text))
        Phone.shell("input keyevent KEYCODE_PASTE")
        check(sees(text, PATIENT)) { "\"$text\" doesn't arrive in the field" }
    }

    fun back() {
        Phone.back()
        SystemClock.sleep(STILL)
    }

    fun sees(what: String, millis: Long = 0): Boolean = Phone.until(millis) { look(what, pressable = false) != null }

    /** Is this switch on, or this line ticked? */
    fun isOn(what: String, millis: Long = 5_000): Boolean = Phone.until(millis) { look(what, pressable = false)?.checked == true }

    /**
     * What the app itself has saved, one line for each row: the best proof that something was done, and done only once. It looks
     * into a copy, so the app doesn't notice.
     */
    fun knows(database: String, question: String): List<String> {
        val from = "/data/data/$app/$database"
        val answer = Sms.script(
            "rm -rf $COPY; mkdir -p $COPY; cp $from $from-wal $COPY/ 2>/dev/null; sqlite3 $COPY/${database.substringAfterLast('/')} \"$question\"",
        )
        return answer.lines().map(String::trim).filter(String::isNotEmpty)
    }

    /**
     * Moves the page up until it is there, like people do. And then back down: what comes late at the top of a slow page is
     * gone past already.
     */
    fun finds(what: String) {
        if (OurApp.isShown) answers()
        for ((from, to) in listOf(3 to 1, 1 to 3)) {
            repeat(MOST_PAGES) {
                if (sees(what, 1_500)) return
                val orders = OurApp.orderCount
                Phone.swipe(Phone.size.x / 2, Phone.size.y * from / 4, Phone.size.x / 2, Phone.size.y * to / 4, 500)
                if (OurApp.isShown) {
                    OurApp.seenAfter(SystemClock.elapsedRealtime(), QUESTION)
                    Phone.until(QUESTION) { OurApp.ordersSince(orders).lastOrNull() !is Order.Again }
                    // Nothing was pressed, so none of the choices is right. A question would lie on top of the list.
                    OurApp.answer(orders, NOWHERE, NOWHERE)
                } else {
                    SystemClock.sleep(STILL)
                }
            }
        }
        if (sees(what)) return
        Phone.picture("nowhere")
        error("\"$what\" is nowhere on this page: ${reads()}. Windows: ${Phone.windows()}")
    }

    /** Everything that can be read on the page of this app. */
    fun reads(): List<String> = Phone.words().flatten().filter { it.app == app }.map { it.text }.filter { it.isNotBlank() }

    private fun find(what: String, seek: () -> Phone.Word?): Phone.Word {
        var w: Phone.Word? = null
        Phone.until(PATIENT) {
            w = seek()
            w != null
        }
        return checkNotNull(w) { "\"$what\" isn't there. The page says: ${reads()}. Windows: ${Phone.windows()}" }
    }

    /** [what] may also be "the line > 1": the first thing after the words of a line that can be pressed, for things without a name. */
    private fun look(what: String, pressable: Boolean = true): Phone.Word? {
        if (" > " in what) return beside(what.substringBefore(" > "), what.substringAfter(" > ").toInt())
        val (name, number) = what.split('#').let { it[0] to (it.getOrNull(1)?.toInt() ?: 1) }
        val all = Phone.words().flatten().filter { w -> (w.pressable || !pressable) && w.app != Phone.context.packageName }
        val same = if (name.startsWith("@")) all.filter { it.id == name.drop(1) } else all.filter { clean(it.text) == clean(name) }
        return same.distinctBy { it.box }.getOrNull(number - 1)
    }

    private fun beside(line: String, number: Int): Phone.Word? {
        val words = look(line, pressable = false)?.box ?: return null
        return Phone.words(nameless = true).flatten()
            .filter { it.pressable && it.app == app && it.box.left >= words.right && it.box.top < words.centerY() && it.box.bottom > words.centerY() }
            .distinctBy { it.box }.sortedBy { it.box.left }.getOrNull(number - 1)
    }

    private fun clean(s: String) = s.replace(Regex("[\\s\\u2066-\\u2069\\u200e\\u200f]+"), " ").trim().lowercase(Locale.ROOT)

    /** Something new in what the app has saved, put there while it is closed. */
    fun learns(database: String, change: String) {
        closes()
        val file = "/data/data/$app/$database"
        Sms.script("sqlite3 $file \"$change\"; chown $(stat -c %u:%g $file) $file*; restorecon -R ${file.substringBeforeLast('/')}")
    }

    /** What is in one of the files of the app, like its settings. */
    fun saved(file: String): String = Phone.shell("cat /data/data/$app/$file")

    /** A setting that nobody would change by hand in a test, like the first page of a browser. The app has to be closed. */
    fun sets(file: String, key: String, value: String) {
        val f = "/data/data/$app/$file"
        check(Phone.until(PATIENT) { "</map>" in saved(file) }) { "$app has no settings yet" }
        closes()
        Sms.script("sed -i '/name=\"$key\"/d; s|</map>|<string name=\"$key\">$value</string></map>|' $f; restorecon $f")
    }

    /** Puts a file of ours among those of the app, as if it had made it itself. */
    fun gets(from: String, file: String) {
        val to = "/data/data/$app/$file"
        val folder = to.substringBeforeLast('/')
        Sms.script("mkdir -p $folder; cp $from $to; chown $(stat -c %u:%g /data/data/$app) $folder $to; restorecon -R $folder")
    }

    companion object {
        /** Not a permission but a switch of its own. */
        const val ALL_FILES = "MANAGE_EXTERNAL_STORAGE"

        /** Real apps take their time on a phone without a processor of its own. */
        private const val PATIENT = 60_000L
        private const val STILL = 700L
        private const val FIRST_LOOK = 20_000L

        /** The longest that a question was seen to take was 11 seconds after the press. */
        private const val QUESTION = 25_000L
        private const val MOST_PAGES = 8
        private const val NOWHERE = -1
        private const val KEPT = "/data/local/tmp/kept"
        private const val COPY = "/data/local/tmp/copy"
    }
}
