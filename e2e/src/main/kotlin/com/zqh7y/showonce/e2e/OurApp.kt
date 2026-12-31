package com.zqh7y.showonce.e2e

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.run.Outcome
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Order
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.chat.About
import com.zqh7y.showonce.chat.Answer
import com.zqh7y.showonce.chat.Edits
import com.zqh7y.showonce.chat.Questions
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Host
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.ServiceSettings
import com.zqh7y.showonce.service.ShowOnceService
import com.zqh7y.showonce.service.Took
import com.zqh7y.showonce.service.watch.Asks
import com.zqh7y.showonce.service.words.StepWords
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Our own app, as the tests see it: the real service, and a host that only remembers what it is told. */
object OurApp : Host {
    const val ASKS = "the show asks what was pressed"
    const val ENDED = "the show ended with "
    var settings = ServiceSettings(speed = Speed.FAST, vibrate = false)
    private val shown = LinkedBlockingQueue<Shown>()

    /** "Done" waits for an answer to "What did you press?". */
    @Volatile
    private var asks: Asks? = null
    private val ran = LinkedBlockingQueue<RunResult>()
    val hiding = LinkedHashSet<String>()
    var learned: Task? = null

    @Volatile
    private var ready = false

    /** When the last look began that counted. */
    @Volatile
    private var took = 0L
    private val orders = ArrayList<Order>()

    /** What the watcher noticed or the runner did, for finding out why something went wrong. */
    val signs = ArrayList<Sign>()
    val log = ArrayList<String>()

    override fun settings() = settings
    override fun texts(): Context = speaking

    /** Whatever we say over other apps is said in this language. */
    var speaking: Context = Phone.context

    /** Hears everything the last run decided to do. */
    @Volatile
    var hears: (RunEffect) -> Unit = {}

    /** Nothing was pressed after all, because the page had changed in the last moment. */
    var letGo: () -> Unit = {}
    override fun shown(r: Shown) {
        shown += r
    }

    override fun ran(request: RunRequest, r: RunResult) {
        ran += r
    }

    override fun learned(t: Task) {
        learned = t
    }

    /** What would be left if the phone died now. */
    @Volatile
    var far: SoFar? = null

    override fun goesOut(far: SoFar, saved: () -> Unit) {
        this.far = far
        saved()
    }

    override fun hides(packageName: String) {
        hiding += packageName
    }

    val service: ShowOnceService
        get() {
            Link.host = this
            Link.service.value?.let { return it }
            Phone.shell("settings put secure enabled_accessibility_services ${Phone.context.packageName}/${ShowOnceService::class.java.name}")
            Phone.shell("settings put secure accessibility_enabled 1")
            check(Phone.until(30_000) { Link.service.value != null }) { "Android doesn't start the service" }
            // Our own app comes to the front by itself now, so that the user finds back. No test is about that page.
            Phone.until(40_000) { Phone.isInFront(Phone.context.packageName) }
            Phone.home()
            return checkNotNull(Link.service.value)
        }

    fun onMain(block: () -> Unit) = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    fun show(way: Way = Way.BOTH, fromHome: Boolean = false) {
        val s = service
        shown.clear()
        synchronized(signs) { signs.clear() }
        synchronized(orders) { orders.clear() }
        took = 0
        asks = null
        ready = false
        val hear = { x: Any ->
            when (x) {
                is Sign -> synchronized(signs) { signs += x }
                is Order -> synchronized(orders) { orders += x }
                is Took -> took = x.at
                is Asks -> asks = x
                READY -> ready = true
            }
        }
        onMain { check(s.show(ShowRequest(SALT, fromHome), way, hear)) { "the show doesn't start" } }
        // People wait for the red frame too. The first one after the start takes longest.
        Phone.until(90_000) { ready || (!isBusy && shown.isNotEmpty()) }
        check(ready) { "the red frame doesn't come, ${shown.peek()?.let { "$ENDED${it.end}" } ?: "and the show goes on"}" }
    }

    /** Waits until the watcher has understood what the page looks like after this moment. */
    fun seenAfter(at: Long, millis: Long = 8_000) = Phone.until(millis) { took > at }

    /** Somebody shows a task right now. */
    val isShown: Boolean get() = Link.doing.value == Doing.WATCHING

    val orderCount: Int get() = synchronized(orders) { orders.size }

    /** What the watcher asked for since then. */
    fun ordersSince(count: Int): List<Order> = synchronized(orders) { orders.drop(count) }

    /** Presses one of our own words with a real finger, like the user would. */
    fun choose(word: String) {
        var at = where(word)
        check(
            Phone.until(20_000) {
                Phone.isOursAt(at.first, at.second) || false.also { at = where(word) }
            },
        ) { "no finger reaches \"$word\"\n${Phone.reachable()}" }
        // Nobody presses before the question can be read, and the app doesn't hear a press that comes so early. And nobody hits a word
        // that is still on its way.
        SystemClock.sleep(1_000)
        Phone.until(5_000) {
            val before = at
            SystemClock.sleep(250)
            at = where(word)
            at == before
        }
        Phone.tap(at.first, at.second)
    }

    /** Waits until we show this word, and tells where it is. */
    fun where(word: String, millis: Long = 20_000): Pair<Int, Int> = find(word, millis, ::middle)

    /** Do we show this word over other apps right now? */
    fun shows(word: String): Boolean {
        var found = false
        onMain { found = Ours.views().any { find(it, word) != null } }
        return found
    }

    /** Everything we say over other apps right now. */
    fun said(): List<String> {
        val all = ArrayList<String>()
        fun read(v: View) {
            if (v is TextView && v.isShown) all += v.text.toString()
            if (v is ViewGroup) for (i in 0 until v.childCount) read(v.getChildAt(i))
        }
        onMain { Ours.views().forEach(::read) }
        return all
    }

    /** Waits until somebody could read the question. */
    fun questionIsThere() {
        var at: Pair<Int, Int>? = null
        val there = Phone.until(20_000) {
            onMain {
                val sheet = if (Link.asking.value) Ours.views().firstOrNull { it.javaClass.simpleName == "BubbleView" } else null
                at = sheet?.takeIf { it.isLaidOut && it.width > 0 }?.let(::middle)
            }
            at?.let { (x, y) -> Phone.isOursAt(x, y) } == true
        }
        check(there) { "the question doesn't come" }
    }

    private fun middle(v: View): Pair<Int, Int> {
        val at = IntArray(2).also(v::getLocationOnScreen)
        return at[0] + v.width / 2 to at[1] + v.height / 2
    }

    /** Notes when a finger comes down on this word and when it is gone, as soon as Android tells us. */
    fun feel(word: String): Felt = Felt().also { f -> find(word, 20_000) { it.setOnTouchListener(f) } }

    class Felt : View.OnTouchListener {
        @Volatile
        var down = 0L

        @Volatile
        var up = 0L

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_DOWN) down = SystemClock.uptimeMillis()
            if (e.actionMasked == MotionEvent.ACTION_UP) up = SystemClock.uptimeMillis()
            return false
        }
    }

    fun word(id: Int): String = speaking.getString(id)

    private fun <T : Any> find(word: String, millis: Long, what: (View) -> T): T {
        var found: T? = null
        Phone.until(millis) {
            onMain { found = Ours.views().firstNotNullOfOrNull { find(it, word) }?.let(what) }
            found != null
        }
        return checkNotNull(found) { "we don't show \"$word\"" }
    }

    private fun find(v: View, word: String): View? {
        if (v is ViewGroup) return (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), word) }
        // A window that was just added has no place yet.
        if (!v.isClickable || !v.isShown || !v.isLaidOut || v.width == 0) return null
        // Long names are cut off.
        val shown = (v.contentDescription ?: (v as? TextView)?.text ?: return null).toString()
        return v.takeIf { shown == word || shown.endsWith("…") && word.startsWith(shown.dropLast(1)) }
    }

    /**
     * Answers "What did you press?" like somebody who knows where the finger was. Does nothing when nobody asked.
     * @return whether it was asked.
     */
    fun answer(since: Int, x: Int, y: Int): Boolean {
        // It counts, asks or says that it missed something. All of that takes a moment, and people wait for it.
        Phone.until(6_000) { ordersSince(since).any { it is Order.Count || it is Order.Which || it is Order.Missed } }
        val q = ordersSince(since).filterIsInstance<Order.Which>().lastOrNull() ?: return false
        val right = q.nodes.indexOfFirst { q.look.screen.nodes[it].box.contains(x, y) }
        val n = orderCount
        choose(if (right >= 0) q.names[right] else Phone.context.getString(com.zqh7y.showonce.service.R.string.choice_other))
        Phone.until(3_000) { orderCount > n }
        return true
    }

    /** Did the watcher ask for this? */
    fun ordered(what: (Order) -> Boolean): Boolean = synchronized(orders) { orders.any(what) }

    fun done(name: String = "Test", ends: Set<ShowEnd> = setOf(ShowEnd.DONE)): Task {
        learnt = steps(ends)
        val (steps, groups) = Groups.group(learnt)
        return answered(Task("t", name, steps, groups, salt = SALT))
    }

    /** Every step of the last show, before those that repeat are put together. */
    var learnt = emptyList<Step>()
        private set

    /** The buttons of the last show that the app wasn't sure about: they may cost something. */
    var doubted = emptyList<String>()
        private set

    /** After the show the chat asks once if they do. No task of a test pays, so the answer is what a person would say here: no. */
    private fun answered(t: Task): Task {
        val now = System.currentTimeMillis()
        val open = Questions.about(t, t.steps.mapTo(HashSet()) { it.id }, LocalDate.now(), now)
        val ask = open.ask.firstOrNull { it.about == About.COSTS }
        doubted = if (ask == null) emptyList() else t.steps.filter { it.doubt?.open?.isNotEmpty() == true }.map { it.mark?.name ?: "${it.kind}" }
        return if (ask == null) t else checkNotNull(Edits.answer(open.task, ask.stepId, Answer.COSTS_NOTHING, now)) { "no answer counts for $doubted" }
    }

    /** Ends the show. What was shown, one step after the other. */
    fun steps(ends: Set<ShowEnd> = setOf(ShowEnd.DONE)): List<Step> {
        onMain { service.finishShow() }
        return shownByHand(ends)
    }

    /** "Done" waits for an answer. It was something else, and then the show has to end. */
    fun answerOther(ends: Set<ShowEnd> = setOf(ShowEnd.DONE)): List<Step> {
        asks = null
        choose(Phone.context.getString(com.zqh7y.showonce.service.R.string.choice_other))
        return shownByHand(ends)
    }

    /** Ends a show in which fingers only pressed around. It may say that its end is missing. */
    fun endAnyhow() {
        onMain { service.finishShow() }
        val ends = setOf(ShowEnd.DONE, ShowEnd.END_LOST)
        // It may also ask what the last finger hit. That was something else.
        if (Phone.until(30_000) { shown.isNotEmpty() || asks != null } && shown.isEmpty()) answerOther(ends) else shownByHand(ends)
    }

    /** The same, when somebody pressed "Done" himself. */
    fun shownByHand(ends: Set<ShowEnd> = setOf(ShowEnd.DONE)): List<Step> {
        Phone.until(30_000) { shown.isNotEmpty() || asks != null }
        val r = shown.poll()
        if (r == null) {
            keep("show", signsAsText())
            error(asks?.let { "$ASKS: ${it.names}" } ?: "the show doesn't end")
        }
        keep("show", signsAsText())
        keep("orders", synchronized(orders) { orders.joinToString("\n") { "$it".take(200) } })
        service.trouble?.let { throw IllegalStateException("something broke inside the service", it) }
        check(r.end in ends) { "$ENDED${r.end}" }
        return r.steps
    }

    /** When the last run heard of a finger. The phone may have needed a while to tell it. */
    @Volatile
    var touchedAt = 0L
        private set

    /** What the last run wanted from the user. */
    @Volatile
    var asked: String? = null

    /** @param asks waits for an answer to a question. Otherwise the first question ends the run. */
    fun run(t: Task, seconds: Long = 60, sent: Set<String> = emptySet(), asks: Boolean = true): RunResult {
        start(t, sent, asks)
        return end(t, seconds)
    }

    fun start(t: Task, sent: Set<String> = emptySet(), asks: Boolean = true) {
        ran.clear()
        synchronized(log) { log.clear() }
        synchronized(pages) { pages.clear() }
        asked = null
        touchedAt = 0
        val s = service
        val hear = { x: Any ->
            synchronized(log) { log += short(x) }
            if (x is RunEvent.Looked) see(x.look.screen)
            if (x is RunEvent.Touched) touchedAt = SystemClock.uptimeMillis()
            if (x is RunEffect) hears(x)
            if (x is RunEvent.Acted && x.how == Outcome.CHANGED) letGo()
            val q = (x as? RunEffect.Ask)?.question?.let { it::class.simpleName } ?: "YourTurn".takeIf { x is RunEffect.YourTurn }
            if (q != null) asked = q
            if (q != null && !asks) Handler(Looper.getMainLooper()).postDelayed({ if (isBusy) s.stop() }, 500)
        }
        onMain { s.run(RunRequest(t, counted = true, sent = sent), hear) }
    }

    /** Stops the run and keeps what it saw. */
    fun breakOff(t: Task) {
        onMain { service.stop() }
        end(t)
    }

    /** Waits for the end of the run. */
    fun end(t: Task, seconds: Long = 60): RunResult {
        val s = service
        val r = ran.poll(seconds, TimeUnit.SECONDS)
        if (r == null) onMain { s.stop() }
        val all = synchronized(log) { log.toList() }
        keep("run", all.joinToString("\n"))
        // Why did it ask? On the PC the brain can be asked again about the same pages.
        if (r !is RunResult.Done) {
            keep("task", Json.encodeToString(t))
            keep("pages", synchronized(pages) { pages.joinToString("\n") { Json.encodeToString(it) } })
        }
        s.trouble?.let { throw IllegalStateException("something broke inside the service", it) }
        return r ?: error("the run doesn't end\n" + all.takeLast(12).joinToString("\n"))
    }

    /** The last pages the runner saw, without those that didn't change. */
    private val pages = ArrayDeque<Screen>()

    private fun see(s: Screen) = synchronized(pages) {
        if (pages.lastOrNull() != s) pages += s
        if (pages.size > PAGES) pages.removeFirst()
    }

    private var kept = 0

    /** What is tried right now, in the names of the files. Otherwise the next part of the tests writes over them. */
    var about = ""

    /** For looking at it afterwards on the PC. */
    fun keep(what: String, text: String) = java.io.File(Phone.results, "${about.ifEmpty { "${++kept}" }}-$what.txt").writeText(text)

    /** What the run that is going on has done until now. */
    fun keepLog() = keep("broken", synchronized(log) { log.joinToString("\n") })

    val isBusy: Boolean get() = Link.doing.value != Doing.NOTHING

    fun stop() = onMain { service.stop() }

    fun words(t: Task): List<String> = StepWords(Phone.context).let { w -> Sentences.of(t).map(w::of) }

    /** Everything that was noticed, one line each. Can be played again on the PC. */
    fun signsAsText(): String = synchronized(signs) { signs.joinToString("\n") { Json.encodeToString(it) } }

    /** Short enough for a test report. */
    fun signsInWords(): String = synchronized(signs) {
        signs.joinToString("\n") { s ->
            if (s is Sign.Seen) "${s.at} to ${s.until} Seen ${inWords(s.screen)} lag=${s.lag}" else "$s".take(200)
        }
    }

    private fun inWords(s: Screen): String {
        val first = s.nodes.mapNotNull { it.text ?: it.description }.take(10)
        return "${s.packageName} ${s.nodes.size} hidden=${s.hidden} $first"
    }

    private fun short(x: Any): String = when (x) {
        is RunEvent.Looked -> "${x.now} Looked ${inWords(x.look.screen)}"
        is RunEffect.Act -> "${SystemClock.elapsedRealtime()} Act ${x.action} for ${x.step?.id}"
        is RunEvent.Start -> "${x.now} Start"
        is RunEffect.Save -> "Save"
        is RunEffect.Ask -> "Ask ${x.question::class.simpleName}"
        is RunEffect.YourTurn -> "YourTurn ${x.reason} ${x.step.kind} ${x.step.id} ${x.step.doer} doubt=${x.step.doubt}"
        else -> "$x".take(200)
    }

    private const val SALT = "e2e"
    private const val PAGES = 12
    private const val READY = "ready"
}
