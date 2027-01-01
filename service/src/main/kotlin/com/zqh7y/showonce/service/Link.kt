package com.zqh7y.showonce.service

import android.content.Context
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.pen.Ink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the user chose in the settings, as far as the service needs it. */
data class ServiceSettings(
    val ink: Ink = Ink.LIGHT,
    val speed: Speed = Speed.NORMAL,
    val vibrate: Boolean = true,
    /** Apps the user told us never to touch. */
    val noTouch: Set<String> = emptySet(),
    /** Apps that hide their presses, from earlier shows. */
    val hiding: Set<String> = emptySet(),
)

/** What the service asks and tells the rest of the app. All calls come on the main thread. */
interface Host {
    fun settings(): ServiceSettings

    /** Speaks the language the user chose for this app. */
    fun texts(): Context
    fun shown(r: Shown)
    fun ran(request: RunRequest, r: RunResult)

    /** The task learned something during a run. */
    fun learned(t: Task)

    /** Something is about to go out. It happens only after [saved] was called, or when that takes too long. */
    fun goesOut(far: SoFar, saved: () -> Unit)

    /** This app hides its presses. */
    fun hides(packageName: String)
}

enum class Doing { NOTHING, WATCHING, WORKING }

/** Where the app and its service meet. Both live in the same process. */
object Link {
    @Volatile
    var host: Host? = null

    /** Hears everything that is seen and done. Null in the finished app: nobody listens there. */
    @Volatile
    var hears: ((Any) -> Unit)? = null

    private val connected = MutableStateFlow<ShowOnceService?>(null)

    /** Null while the user hasn't switched it on, or the phone switched it off. */
    val service: StateFlow<ShowOnceService?> = connected

    /** When it was connected, in the time since the phone was started. A run from before that is over. */
    @Volatile
    var since: Long? = null
        private set

    private val busy = MutableStateFlow(Doing.NOTHING)
    val doing: StateFlow<Doing> = busy

    private val asks = MutableStateFlow(false)

    /** A question lies on top of another app and waits for an answer. */
    val asking: StateFlow<Boolean> = asks

    internal fun asks(now: Boolean) {
        asks.value = now
    }

    internal fun on(s: ShowOnceService, now: Long) {
        since = now
        connected.value = s
    }

    internal fun off(s: ShowOnceService) {
        if (connected.compareAndSet(s, null)) since = null
        busy.value = Doing.NOTHING
        asks.value = false
    }

    internal fun does(d: Doing) {
        busy.value = d
    }
}
