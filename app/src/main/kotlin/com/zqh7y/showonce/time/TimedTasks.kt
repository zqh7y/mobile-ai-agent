package com.zqh7y.showonce.time

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.tokens.Moment
import com.zqh7y.showonce.tokens.Timely
import com.zqh7y.showonce.tokens.Timetable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZonedDateTime

/**
 * Knows when to look whether a planned task has to run. What is due is decided by the [Timetable], and what
 * happens then by the conversation.
 *
 * It looks at every moment something may have changed: a time was set, the phone was unlocked, a run or a show is over,
 * the clock was changed. In between a timer waits for the next planned time, which is exact as long as somebody uses the
 * phone. For the case that Android has ended the app there is an alarm, too. It may come late, and that doesn't matter: a
 * phone nobody uses can't run a task anyway.
 *
 * @param phone what the phone is doing right now. Which app is open and whether somebody is typing is looked at only when
 * something wants to start. The rest of the time nobody looks.
 * @param tell gives an event to the conversation and comes back when it was answered.
 */
class TimedTasks(
    private val app: Context,
    private val scope: CoroutineScope,
    private val store: Store,
    private val clock: Clock,
    private val phone: suspend () -> PhoneNow,
    private val tell: suspend (Event) -> Unit,
) {
    private val wishes = Channel<CompletableDeferred<Unit>>(Channel.UNLIMITED)
    private var timer: Job? = null
    private var listens = false

    /** When somebody began to use the phone. Before the service was there nobody could know it. */
    private var since: ZonedDateTime? = null

    /** The same moment for a phone with a lock, by the clock that nobody can turn. */
    private var unlocked: Long? = null

    /** One for each, so nobody has to look at what was sent. */
    private val lightOn = heard {}
    private val lockOpened = heard { unlocked = clock.running() }

    private fun heard(what: () -> Unit) = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            since = clock.here()
            what()
            look()
        }
    }

    fun start() {
        scope.launch {
            for (first in wishes) {
                // Whoever asked in the meantime gets the same answer.
                val all = listOf(first) + generateSequence { wishes.tryReceive().getOrNull() }
                lookNow()
                all.forEach { it.complete(Unit) }
            }
        }
        scope.launch { store.plans.collect { look() } }
    }

    fun look() {
        wishes.trySend(CompletableDeferred())
    }

    /** Comes back when everything was looked at. */
    suspend fun looked() {
        val done = CompletableDeferred<Unit>()
        wishes.trySend(done)
        done.await()
    }

    /**
     * Android tells only living parts of an app that the phone is in use again. As long as the service is switched on,
     * the app is one. Without a screen lock nobody unlocks, so the light counts, too.
     *
     * The unlock is told by the lock screen, and that is an app of its own. So this has to be open to other apps. Only parts
     * of Android may send these two, and nothing is taken from them except that it is time to look.
     */
    fun listen(on: Boolean) {
        if (on == listens) return
        listens = on
        if (on) {
            since = clock.here()
            listenTo(Intent.ACTION_SCREEN_ON, lightOn)
            listenTo(Intent.ACTION_USER_PRESENT, lockOpened)
            look()
        } else {
            app.unregisterReceiver(lightOn)
            app.unregisterReceiver(lockOpened)
        }
    }

    private fun listenTo(what: String, how: BroadcastReceiver) {
        ContextCompat.registerReceiver(app, how, IntentFilter(what), ContextCompat.RECEIVER_EXPORTED)
    }

    private suspend fun lookNow() {
        store.open()
        val plans = store.plans.value
        val now = clock.here()
        val moment = Moment(clock.wall(), clock.running(), clock.boot())
        if (plans.none { Timetable.isOn(it, now, moment) }) return wait(null)
        val ran = store.doneSince(now.minusDays(2).toInstant().toEpochMilli())
        val tasks = store.tasks.value.associateBy { it.id }
        val done = { id: String -> ran[id].orEmpty() }

        fun at(state: PhoneNow) = Timetable.look(plans, now, state, done, sends = { tasks[it]?.warnBeforeRun == true }, moment, since)
        val wish = at(PhoneNow.FREE)
        val state = if (wish.wantsToStart) phone() else PhoneNow.FREE
        // Right after the unlock the lock, or the keyboard for its password, may still be going away. That isn't a busy user.
        val opens = state != PhoneNow.FREE && unlocked.let { it != null && clock.running() - it in 0 until OPENS_MILLIS }
        val timely = if (state == PhoneNow.FREE) wish else at(if (opens) PhoneNow.LOCKED else state)
        val soon = when {
            opens -> now.plusSeconds(1)

            // Should the question or the countdown be cut off by something, it is still open a minute later.
            state == PhoneNow.FREE && wish.wantsToStart -> now.plusMinutes(1)

            else -> null
        }
        wait(listOfNotNull(timely.again, soon).minOrNull())
        if (timely.isSomething) tell(Event.TimeCame(timely.start, timely.ask, timely.missed))
    }

    private val Timely.wantsToStart: Boolean get() = start.isNotEmpty() || ask.isNotEmpty()
    private val Timely.isSomething: Boolean get() = wantsToStart || missed.isNotEmpty()

    private fun wait(until: ZonedDateTime?) {
        timer?.cancel()
        val alarms = app.getSystemService(AlarmManager::class.java)
        val wake = PendingIntent.getBroadcast(app, 0, Intent(app, Waker::class.java), PendingIntent.FLAG_IMMUTABLE)
        if (until == null) return alarms.cancel(wake)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC, until.toInstant().toEpochMilli(), wake)
        timer = scope.launch {
            delay(Duration.between(clock.here(), until).toMillis().coerceAtLeast(0))
            look()
        }
    }

    private companion object {
        /** So long an open phone may still look as if it was locked or busy. */
        const val OPENS_MILLIS = 5_000L
    }
}
