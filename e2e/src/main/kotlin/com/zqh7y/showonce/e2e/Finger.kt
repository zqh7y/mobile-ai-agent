package com.zqh7y.showonce.e2e

import android.os.SystemClock
import java.util.Locale

/**
 * Somebody who uses an app that we didn't write. Finds things by the words on them, or by "@id" when it is a picture without
 * words. "Anna#2" is the second one with this name.
 */
class Finger(private val app: String) {
    /** What was pressed and written since [forget], in words. */
    val did = ArrayList<String>()

    fun forget() = did.clear()

    fun opens() {
        val at = Phone.shell("cmd package resolve-activity --brief -c android.intent.category.LAUNCHER $app").trim().lines().last()
        check('/' in at) { "$app isn't installed: $at" }
        // The way the home screen does it: an app that is open already comes back as it was.
        Phone.shell("am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $at")
        check(Phone.until(PATIENT) { Phone.isInFront(app) }) { "$app doesn't open" }
    }

    fun closes() {
        Phone.shell("am force-stop $app")
        SystemClock.sleep(1_000)
    }

    /** As new, with everything allowed that it needs. */
    fun empties(allowed: List<String>) {
        Phone.shell("pm clear $app")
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

    private fun touch(what: String, how: (Int, Int) -> Unit) {
        var w = find(what)
        // Whatever still moves stands still after a moment.
        check(
            Phone.until(PATIENT) {
                SystemClock.sleep(STILL)
                val now = look(what)
                (now != null && now.box == w.box).also { w = now ?: w }
            },
        ) { "\"$what\" doesn't stand still" }
        val x = w.box.centerX()
        val y = w.box.centerY()
        val orders = Rerun.orderCount
        how(x, y)
        did += what
        if (Rerun.isShown) {
            Rerun.seenAfter(SystemClock.elapsedRealtime())
            Rerun.answer(orders, x, y)
        } else {
            SystemClock.sleep(STILL)
        }
    }

    /** Writes into the field that has the cursor. */
    fun write(text: String) {
        SystemClock.sleep(STILL)
        Phone.write(text)
        did += "=$text"
        if (Rerun.isShown) Rerun.seenAfter(SystemClock.elapsedRealtime()) else SystemClock.sleep(STILL)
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
        for ((from, to) in listOf(3 to 1, 1 to 3)) {
            repeat(MOST_PAGES) {
                if (sees(what, 1_500)) return
                Phone.swipe(Phone.size.x / 2, Phone.size.y * from / 4, Phone.size.x / 2, Phone.size.y * to / 4, 500)
                if (Rerun.isShown) Rerun.seenAfter(SystemClock.elapsedRealtime()) else SystemClock.sleep(STILL)
            }
        }
        check(sees(what)) { "\"$what\" is nowhere on this page: ${reads()}" }
    }

    /** Everything that can be read on the page of this app. */
    fun reads(): List<String> = Phone.words().flatten().filter { it.app == app }.map { it.text }.filter { it.isNotBlank() }

    private fun find(what: String): Phone.Word {
        var w: Phone.Word? = null
        Phone.until(PATIENT) {
            w = look(what)
            w != null
        }
        return checkNotNull(w) { "\"$what\" isn't there. The page says: ${reads()}" }
    }

    private fun look(what: String, pressable: Boolean = true): Phone.Word? {
        val (name, number) = what.split('#').let { it[0] to (it.getOrNull(1)?.toInt() ?: 1) }
        val all = Phone.words().flatten().filter { w -> (w.pressable || !pressable) && w.app != Phone.context.packageName }
        val same = if (name.startsWith("@")) all.filter { it.id == name.drop(1) } else all.filter { clean(it.text) == clean(name) }
        return same.distinctBy { it.box }.getOrNull(number - 1)
    }

    private fun clean(s: String) = s.replace(Regex("[\\s\\u2066-\\u2069\\u200e\\u200f]+"), " ").trim().lowercase(Locale.ROOT)

    /** Something new in what the app has saved, put there while it is closed. */
    fun learns(database: String, change: String) {
        closes()
        val file = "/data/data/$app/$database"
        Sms.script("sqlite3 $file \"$change\"; chown --reference=$file $file-*; restorecon -R ${file.substringBeforeLast('/')}")
    }

    companion object {
        /** Not a permission but a switch of its own. */
        const val ALL_FILES = "MANAGE_EXTERNAL_STORAGE"

        /** Real apps take their time on a phone without a processor of its own. */
        private const val PATIENT = 60_000L
        private const val STILL = 700L
        private const val MOST_PAGES = 8
        private const val KEPT = "/data/local/tmp/kept"
        private const val COPY = "/data/local/tmp/copy"
    }
}
