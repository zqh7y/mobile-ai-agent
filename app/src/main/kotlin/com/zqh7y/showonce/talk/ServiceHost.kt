package com.zqh7y.showonce.talk

import android.content.Context
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.phone.speaking
import com.zqh7y.showonce.phone.speech
import com.zqh7y.showonce.service.Host
import com.zqh7y.showonce.service.ServiceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the service hears from the app, and the other way round. */
class ServiceHost(private val app: Context, private val scope: CoroutineScope, private val store: Store, private val talk: Talk, private val ink: () -> Ink) :
    Host {
    override fun settings(): ServiceSettings = store.settings.value.let { ServiceSettings(ink(), it.speed, it.vibrate, it.noTouch, it.hiding) }

    override fun texts(): Context = app.speaking(speech(store.settings.value.language))

    override fun shown(r: Shown) = talk.tell(Event.ShowEnded(r))

    override fun ran(request: RunRequest, r: RunResult) = talk.tell(Event.RunEnded(request, r))

    /** Only the marks are new. Whatever the user changed about the task in the meantime stays. */
    override fun learned(t: Task) = talk.then { store.change { change(t.id) { it.copy(steps = t.steps, groups = t.groups) } } }

    /** Doesn't wait until the conversation has answered something else. A message is waiting for this. */
    override fun goesOut(far: SoFar, saved: () -> Unit) {
        scope.launch {
            store.change { running(far) }
            saved()
        }
    }

    override fun hides(packageName: String) = talk.then { store.change { settings { it.copy(hiding = it.hiding + packageName) } } }
}
