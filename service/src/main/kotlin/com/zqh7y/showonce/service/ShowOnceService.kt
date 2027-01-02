package com.zqh7y.showonce.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.run.StopReason
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.service.over.Announcement
import com.zqh7y.showonce.service.over.Notice
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.over.Paper
import com.zqh7y.showonce.service.over.TimeAnswer
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.read.AppKinds
import com.zqh7y.showonce.service.read.FrontApp
import com.zqh7y.showonce.service.read.ScreenReader
import com.zqh7y.showonce.service.run.Runner
import com.zqh7y.showonce.service.watch.Sensor
import com.zqh7y.showonce.service.watch.Show
import com.zqh7y.showonce.service.words.StepWords

/**
 * The part of the app that can see and press in other apps. It sleeps, hears nothing and reads nothing, until the user
 * shows something or starts a task.
 */
class ShowOnceService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var worker: Worker
    private lateinit var clock: Clock
    private lateinit var phone: Phone
    private lateinit var kinds: AppKinds
    private lateinit var reader: ScreenReader
    private lateinit var press: Press
    private lateinit var aloud: Aloud
    private var awake = false

    @Volatile
    private var noTouch = emptySet<String>()

    private var show: Show? = null
    private var runner: Runner? = null
    private var overlays: Overlays? = null
    private var sensor: Sensor? = null
    private var announcement: Announcement? = null
    private lateinit var notice: Notice

    /** For the promise that it sleeps: how many events came, how many screens were read. */
    @Volatile
    var events = 0L
        private set
    val screensRead: Long get() = reader.count

    /** For the promise that nothing is pressed after Stop, and that nothing stays on the screen. */
    val pressed: Long get() = press.count
    val windowsOnTop: Int get() = overlays?.count ?: 0

    val doing: Doing get() = if (show != null) {
        Doing.WATCHING
    } else if (runner != null) {
        Doing.WORKING
    } else {
        Doing.NOTHING
    }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            runner?.stop(StopReason.SCREEN_OFF)
            show?.finish(ShowEnd.LOCKED)
            // A phone that sleeps tells this late, when somebody looks at the question already. That one has nothing to do with it.
            if (phone.isDark()) announcement?.end(null)
        }
    }

    override fun onServiceConnected() {
        if (awake) return
        awake = true
        clock = PhoneClock(this)
        worker = Worker(main) { e -> main.post { broken(e) } }
        phone = Phone(this)
        aloud = Aloud(this)
        Guard.ownName = applicationInfo.loadLabel(packageManager).toString()
        kinds = AppKinds(packageManager)
        reader = ScreenReader(this, clock::running, ::forgetPages)
        press = Press(
            this,
            main,
            clock,
            mayPress = { runner?.mayPress == true && !phone.isDark() },
            noTouch = { noTouch },
            makeRoom = ::makeRoom,
            explores = aloud::isOn,
        )
        notice = Notice(this, ::stop)
        listen(Events.NONE)
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        Link.on(this, clock.running())
    }

    // ---- What the app asks for --------------------------------------------------------------------------------------

    /** Begins to watch. Returns false when something else is going on. [way] and [listener] are only for tests. */
    fun show(request: ShowRequest, way: Way = Way.BOTH, listener: ((Any) -> Unit)? = null): Boolean {
        if (!awake || doing != Doing.NOTHING) return false
        announcement?.end(null)
        val b = body(listener)
        show = Show(b, request, way) { shown ->
            show = null
            done()
            Link.host?.shown(shown)
        }.also {
            Link.does(Doing.WATCHING)
            tell(b, b.words.context.getString(R.string.note_watching))
            it.start()
        }
        return true
    }

    /** Begins to work. Tokens and texts were taken care of before. [listener] is only for tests. */
    fun run(request: RunRequest, listener: ((Any) -> Unit)? = null) {
        val end = { r: RunResult -> Link.host?.ran(request, r) }
        if (!awake || doing != Doing.NOTHING) {
            end(RunResult.Failed(FailReason.CANT_START, StartProblem.BUSY, 0, null, 0, emptyList(), 0, request.sent))
            return
        }
        announcement?.end(null)
        val b = body(listener)
        val note = { far: SoFar, saved: () -> Unit -> Link.host?.goesOut(far, saved) ?: saved() }
        val r = Runner(b, request, ::keyboard, learned = { Link.host?.learned(it) }, goesOut = note) { result ->
            sensor?.let(b.overlays::remove)
            sensor = null
            runner = null
            done()
            end(result)
        }
        runner = r
        Link.does(Doing.WORKING)
        tell(b, b.words.context.getString(R.string.note_working, request.task.name))
        feel(b, r)
    }

    /**
     * A planned time has come and the phone is free: counts down from ten. [answer] comes once,
     * null when something came in between. Returns false when it can't be shown.
     */
    fun countDown(name: String, answer: (TimeAnswer?) -> Unit): Boolean = announce(answer) { it.countDown(name) }

    /** A planned time was a while ago: one question for all these tasks. */
    fun askToRun(names: List<String>, answer: (TimeAnswer?) -> Unit): Boolean = announce(answer) { it.ask(names) }

    /** What was announced isn't due any more. Nobody has to answer it. */
    fun announceNoMore() {
        announcement?.end(null)
    }

    private fun announce(answer: (TimeAnswer?) -> Unit, how: (Announcement) -> Unit): Boolean {
        if (!awake || doing != Doing.NOTHING || announcement != null) return false
        val o = body(null).overlays
        Announcement(o, Link.host?.texts() ?: this, main, phone::isDark, ::isBusy, { aloud.time(it, withButtons = true) }) { a ->
            announcement = null
            if (overlays === o) overlays = null
            answer(a)
        }.also {
            announcement = it
            how(it)
        }
        return true
    }

    /**
     * Would a planned task disturb somebody? Asks only which windows there are and whose they are, not what is in them.
     * [then] comes on the main thread.
     */
    fun phoneNow(then: (PhoneNow) -> Unit) {
        if (!awake || phone.isLocked()) return then(PhoneNow.LOCKED)
        if (doing != Doing.NOTHING || announcement != null) return then(PhoneNow.BUSY)
        isBusy { busy ->
            then(
                if (phone.isLocked()) {
                    PhoneNow.LOCKED
                } else if (busy) {
                    PhoneNow.BUSY
                } else {
                    PhoneNow.FREE
                },
            )
        }
    }

    /** A call, an open keyboard, or the camera or a map in front. [then] comes on the main thread. */
    private fun isBusy(then: (Boolean) -> Unit) {
        if (phone.inCall()) return then(true)
        worker.now {
            val busy = try {
                val all = windows
                all.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } || FrontApp.of(all, ::forgetPages)?.let(phone::keepsBusy) == true
            } catch (_: RuntimeException) {
                true
            }
            main.post { then(busy) }
        }
    }

    /** The show is complete. Usually the user says so with the bubble. */
    fun finishShow() {
        show?.done()
    }

    /** Ends whatever is going on. Works at once. */
    fun stop() {
        runner?.stop()
        show?.finish(ShowEnd.CANCELLED)
        announcement?.end(null)
    }

    /** "Pause all": the service switches itself off, as if the user had done it in the settings of the phone. */
    fun switchOff() {
        stop()
        disableSelf()
    }

    /** Android moves a window a moment after it was told to. A finger that comes down earlier would still meet it. */
    private fun makeRoom(box: Box) {
        var moved = false
        worker.onMain { moved = overlays?.keepFree(box) == true }
        if (moved) Thread.sleep(MOVES)
    }

    // ---- From Android -----------------------------------------------------------------------------------------------

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        events++
        val e = event ?: return
        show?.watcher?.event(e)
        runner?.event(e)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        gone()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        gone()
        super.onDestroy()
    }

    private fun gone() {
        if (!awake) return
        awake = false
        Link.off(this)
        runner?.stop(StopReason.SERVICE_GONE)
        show?.finish(ShowEnd.SERVICE_GONE)
        announcement?.end(null)
        overlays?.clear()
        notice.take()
        try {
            unregisterReceiver(screenOff)
        } catch (_: IllegalArgumentException) {
            // It was never registered.
        }
        worker.quit()
    }

    /** The last thing that went wrong inside. Only tests ask for it, it is never written anywhere. */
    var trouble: RuntimeException? = null
        private set

    /** Something went wrong inside. Better stop than press something by mistake. */
    private fun broken(e: RuntimeException) {
        trouble = e
        // The words of an error can hold a word from the screen. Where it happened is enough.
        Link.hears?.invoke(Told("broke: ${e.javaClass.name} " + e.stackTrace.take(MOST_FRAMES).joinToString(" < ")))
        runner?.stop(StopReason.SERVICE_GONE)
        show?.finish(ShowEnd.BROKEN)
    }

    // ---- Small things -----------------------------------------------------------------------------------------------

    private fun body(listener: ((Any) -> Unit)?): Body {
        val settings = Link.host?.settings() ?: ServiceSettings()
        noTouch = settings.noTouch
        val words = StepWords(Link.host?.texts() ?: this)
        val o = Overlays(this, Paper(words.context, settings.ink))
        overlays = o
        return Body(
            main, worker, clock, phone, kinds, reader::read, press, o, words,
            Buzz(
                this,
                settings.vibrate,
            ),
            settings, ::listen, listener ?: Link.hears, aloud,
        )
    }

    /** A finger on the screen makes the run pause. So the run begins only when fingers are noticed. */
    private fun feel(b: Body, r: Runner) {
        press.listens(r)
        val s = Sensor(this, ready = { if (r === runner) r.start() }) { time, finger ->
            clock.ofEvent(time).let { if (!press.isOwnTouch(it, finger, by = r)) r.touched(it) }
        }
        val p = b.overlays.window(1, 1, LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or LayoutParams.FLAG_NOT_TOUCH_MODAL)
        p.gravity = Gravity.TOP or Gravity.START
        if (b.overlays.add(s, p)) sensor = s
    }

    private fun tell(b: Body, text: String) = notice.show(b.words.context, text, b.words.context.getString(R.string.choice_stop))

    private fun done() {
        notice.take()
        overlays?.clear()
        overlays = null
        listen(Events.NONE)
        Link.does(Doing.NOTHING)
    }

    /** Held while the settings of this service are read and written. Otherwise an old one could come back and keep it awake. */
    private val settingsLock = Any()

    private fun listen(types: Int) = synchronized(settingsLock) {
        val info = serviceInfo
        if (info != null && info.eventTypes != types) {
            info.eventTypes = types
            serviceInfo = info
        }
    }

    /** Up to Android 12 there is no word for it. There the copies go when a service sends its settings once more. */
    private fun forgetPages() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clearCache()
        } else {
            synchronized(settingsLock) { serviceInfo?.let { serviceInfo = it } }
        }
    }

    private fun keyboard(hidden: Boolean) {
        softKeyboardController.showMode = if (hidden) SHOW_MODE_HIDDEN else SHOW_MODE_AUTO
    }

    private companion object {
        /** Six pictures of the screen. */
        const val MOVES = 100L

        /** So many places are told of something that broke. */
        const val MOST_FRAMES = 12
    }
}
