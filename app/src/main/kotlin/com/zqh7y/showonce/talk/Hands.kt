package com.zqh7y.showonce.talk

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import com.zqh7y.showonce.MainActivity
import com.zqh7y.showonce.Places
import com.zqh7y.showonce.billing.Shop
import com.zqh7y.showonce.brain.run.FailReason
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.run.StartProblem
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.chat.Effect
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.phone.PhoneFacts
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.over.TimeAnswer
import com.zqh7y.showonce.time.TimeNotice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Does what the conversation decided, as far as it isn't about data. */
class Hands(
    private val app: Context,
    private val scope: CoroutineScope,
    private val places: Places,
    private val facts: PhoneFacts,
    private val store: Store,
    private val shop: Shop,
    private val notice: TimeNotice,
    private val phone: suspend () -> PhoneNow,
    private val tell: (Event) -> Unit,
) {
    /** While our own page is in front. For everything that needs a page to come from. */
    var front: MainActivity? = null

    /** Android takes up to ten seconds to say that a page is gone. That another one is on top of it is known at once. */
    private val isInFront: Boolean get() = front?.lifecycle?.currentState == Lifecycle.State.RESUMED

    /** @param because what happened before. */
    fun does(e: Effect, because: Event) {
        when (e) {
            is Effect.Show -> show(e.request)
            is Effect.Run -> run(e.request)
            is Effect.Open -> places.open(e.page, e.taskId)
            is Effect.CountDown -> countDown(e.taskId)
            is Effect.AskTime -> askTime(e.taskIds)
            Effect.ComeBack -> comeBack(because)
            Effect.OpenAccessibility -> openAccessibility()
            Effect.OpenAppInfo -> openAppInfo()
            Effect.SwitchOff -> Link.service.value?.switchOff()
            Effect.AskNotifications -> front?.askNotifications()
            is Effect.Buy -> front?.let { shop.buy(it, e.tier) }
            Effect.Restore -> shop.restore()
            Effect.OpenSubscriptions -> openSubscriptions()
            else -> Unit
        }
    }

    private fun show(request: ShowRequest) {
        if (Link.service.value?.show(request) != true) tell(Event.ShowEnded(Shown(emptyList(), ShowEnd.SERVICE_GONE)))
    }

    private fun run(request: RunRequest) {
        val service = Link.service.value
        if (service != null) return service.run(request)
        tell(Event.RunEnded(request, RunResult.Failed(FailReason.CANT_START, StartProblem.BUSY, 0, null, 0, emptyList(), 0, request.sent)))
    }

    private fun countDown(taskId: String) {
        val name = store.task(taskId)?.name ?: return
        if (Link.service.value?.countDown(name) { answer(listOf(taskId), it) } == true) announced = setOf(taskId)
    }

    /** On top of whatever is in front. If the user is in the middle of something, only a quiet notification comes. */
    private fun askTime(taskIds: List<String>) {
        val names = taskIds.mapNotNull { store.task(it)?.name }
        scope.launch {
            val now = phone()
            if (names.isEmpty() || now == PhoneNow.LOCKED) return@launch
            val asked = now == PhoneNow.FREE && Link.service.value?.askToRun(names) { answer(taskIds, it) } == true
            if (asked) announced = taskIds.toSet()
            if (asked) notice.take() else notice.show(speech(), names)
        }
    }

    /** He has only seen the notification, and now he is here himself. While he is busy it stays the way it is. */
    fun askAgain(taskIds: List<String>) {
        val names = taskIds.mapNotNull { store.task(it)?.name }
        scope.launch {
            if (names.isEmpty() || phone() != PhoneNow.FREE || !isDue) return@launch
            if (Link.service.value?.askToRun(names) { answer(taskIds, it) } == true) notice.take()
        }
    }

    /** A notification says that it is time for something, and nobody has answered yet. */
    val isDue: Boolean get() = notice.isThere

    /** What the bar on top of the other app is about. */
    private var announced = emptySet<String>()

    /** Whoever takes a time away, or runs the task by hand, isn't counted down for it any more. */
    fun onlyDue(taskIds: Set<String>) {
        if (announced.isNotEmpty() && announced.none { it in taskIds }) Link.service.value?.announceNoMore()
    }

    /** [names] are the tasks that still wait for a yes or a no. The notification says nothing else. */
    fun stillDue(names: List<String>) {
        if (names.isEmpty()) {
            notice.take()
        } else if (notice.isThere) {
            notice.show(speech(), names)
        }
    }

    /** When something came in between, nobody said anything. Then the time is still open and comes up again. */
    private fun answer(taskIds: List<String>, said: TimeAnswer?) {
        announced = emptySet()
        if (said != null) tell(Event.TimeAnswered(taskIds, run = said != TimeAnswer.NOT_TODAY, counted = said == TimeAnswer.RAN_OUT))
    }

    private fun speech(): Context = Link.host?.texts() ?: app

    /** Android lets apps come to the front by themselves when their accessibility service is switched on. */
    private fun comeBack(because: Event) {
        if (isInFront) return
        scope.launch {
            // Whoever watched a run wants to see how it ended.
            if (because is Event.RunEnded) delay(LOOK_MILLIS)
            val disturbs = app.getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
                app.getSystemService(AudioManager::class.java).mode in
                setOf(AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION)
            // Then the message waits in the chat.
            if (!disturbs && !isInFront) (Link.service.value ?: app).startActivity(home())
        }
    }

    private fun home() = Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * As close to our own switch as this phone allows. The two extras aren't promised by Android: phones that know them
     * jump to our line and light it up, all others simply open the list.
     */
    private fun openAccessibility() {
        val name = facts.service.flattenToString()
        val list = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).putExtra(LINE, name).putExtra(LINE_TOO, Bundle().apply { putString(LINE, name) })
        if (!open(list)) open(Intent(Settings.ACTION_SETTINGS))
    }

    private fun openAppInfo() {
        open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null)))
    }

    /** The page of Google Play where Plus is cancelled. Never in a browser. */
    private fun openSubscriptions() {
        val page = "https://play.google.com/store/account/subscriptions".toUri().buildUpon()
            .appendQueryParameter("sku", "plus").appendQueryParameter("package", app.packageName).build()
        if (!open(Intent(Intent.ACTION_VIEW, page).setPackage("com.android.vending"))) tell(Event.StoreOff)
    }

    private fun open(what: Intent): Boolean = try {
        (front ?: app).startActivity(what.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    private companion object {
        const val LOOK_MILLIS = 1_400L
        const val LINE = ":settings:fragment_args_key"
        const val LINE_TOO = ":settings:show_fragment_args"
    }
}
