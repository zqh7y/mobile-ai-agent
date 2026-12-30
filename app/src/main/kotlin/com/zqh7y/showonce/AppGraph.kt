package com.zqh7y.showonce

import android.app.Application
import android.content.res.Configuration
import com.zqh7y.showonce.billing.GooglePlay
import com.zqh7y.showonce.billing.Shelf
import com.zqh7y.showonce.billing.Shop
import com.zqh7y.showonce.billing.ShopNews
import com.zqh7y.showonce.chat.Chat
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Conversation
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.Offers
import com.zqh7y.showonce.data.Opening
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.data.TaskFile
import com.zqh7y.showonce.model.PhoneNow
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.model.Theme
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.phone.Lock
import com.zqh7y.showonce.phone.PhoneFacts
import com.zqh7y.showonce.phone.look
import com.zqh7y.showonce.service.Aloud
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.PhoneClock
import com.zqh7y.showonce.talk.AllChats
import com.zqh7y.showonce.talk.Facts
import com.zqh7y.showonce.talk.Files
import com.zqh7y.showonce.talk.Hands
import com.zqh7y.showonce.talk.ServiceHost
import com.zqh7y.showonce.talk.Talk
import com.zqh7y.showonce.time.TimeNotice
import com.zqh7y.showonce.time.TimedTasks
import com.zqh7y.showonce.tokens.KnownPlan
import com.zqh7y.showonce.tokens.Tier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Everything the app is made of. There is one of it, for as long as Android keeps the app. */
class AppGraph(
    private val app: Application,
    val store: Store = Store(app),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    val clock: Clock = PhoneClock(app),
) {
    val phone = PhoneFacts(app)
    private val aloud = Aloud(app)
    val places = Places()
    val lock = Lock(clock::running)
    val shop: Shop = Shop(scope, GooglePlay(app), clock::wall, known = { store.tokens.value.plan }, ::keepPlan) { tell(event(it)) }
    val facts = Facts(store, clock, phone, tier = { shop.tier }, connected = { Link.since }) { offers(shop.shelf.value) }
    val hands = Hands(app, scope, places, phone, store, shop, TimeNotice(app), ::phoneNow, ::due, aloud) { tell(it) }
    val talk: Talk = Talk(scope, store, facts::now, Conversation::on, ::typed, { Talk.undoTime(aloud) }, does = hands::does)
    val chats = AllChats(scope, talk, store, Link.asking)
    val files = Files(app, scope, store, TaskFile(app.packageName, phone::appName), clock::wall, tell = ::tell)
    private val _notDeleted = MutableStateFlow(false)

    /** Everything should be deleted, but the phone didn't let go of something. */
    val notDeleted: StateFlow<Boolean> = _notDeleted.asStateFlow()
    val timed = TimedTasks(app, scope, store, clock, ::phoneNow) { talk.told(it) }

    fun tell(e: Event) = talk.tell(e)

    fun start() {
        Link.host = ServiceHost(app, scope, store, talk, ::ink)
        talk.start()
        scope.launch { followSwitch() }
        scope.launch { followWork() }
        timed.start()
        scope.launch { cleanDaily() }
        scope.launch { followDue() }
        scope.launch { followPlan() }
        scope.launch { followLook() }
    }

    /** Our own page came to the front. */
    fun opened() {
        lock.arrive()
        if (store.opening.value?.how == Opening.How.NOT_NOW) again()
        tell(Event.Opened)
        timed.look()
        asking?.cancel()
        asking = scope.launch { asksAgain() }
        shop.look()
    }

    private var asking: Job? = null

    /**
     * The keyboard of the app before may still be closing, or it stays for a while, and nobody is asked while a keyboard is
     * open. So it is tried until the question is there, as long as he is here. The chat has just told about it and says
     * nothing twice within seconds, so this doesn't go through the chat.
     */
    private suspend fun asksAgain() {
        // The notification itself may come a moment after him.
        var left = LOOKS
        while (hands.front != null && (hands.isDue || left-- > 0)) {
            hands.askAgain(talk.chat.value?.memory?.due.orEmpty().filter { it.asks }.map { it.taskId })
            delay(LOOK_MILLIS)
        }
    }

    /** Only here it is known how the words of the choices look in the language of this phone. */
    private fun typed(line: String, chat: Chat): Event {
        val words = ChatWords(Link.host?.texts() ?: app, phone.hours24)
        val today = clock.here().toLocalDate()
        return Conversation.typed(line, chat) { words.say(it, today) }
    }

    /** The phone didn't give out the file. The next time it may. */
    fun again() {
        scope.launch { store.open() }
    }

    /** The phone never gives out the file again, and the user has had enough. */
    fun startOver() {
        scope.launch {
            Link.service.value?.switchOff()
            _notDeleted.value = !store.deleteEverything()
        }
    }

    fun left() {
        lock.leave()
        talk.letGo()
        shop.rest()
    }

    private suspend fun followWork() {
        Link.doing.collect {
            lock.works(it != Doing.NOTHING)
            // Something planned may have waited for this.
            if (it == Doing.NOTHING) timed.look()
        }
    }

    private fun keepPlan(p: KnownPlan) = talk.then { store.change { tokens { it.copy(plan = p) } } }

    private fun offers(s: Shelf): Offers? = if (s.prices.isEmpty()) null else Offers(s.prices[Tier.PLUS], s.prices[Tier.FOREVER])

    private fun event(n: ShopNews): Event = when (n) {
        is ShopNews.Bought -> Event.Bought(n.tier, n.plusRenews)
        ShopNews.Pending -> Event.PaymentPending
        ShopNews.Off -> Event.StoreOff
        ShopNews.Nothing -> Event.NothingBought
        ShopNews.Ended -> Event.PlanEnded
    }

    private suspend fun phoneNow(): PhoneNow {
        // Without the switch nothing can run, just like on a locked phone.
        val service = Link.service.value ?: return PhoneNow.LOCKED
        return withTimeoutOrNull(ANSWERS_MILLIS) { suspendCancellableCoroutine { c -> service.phoneNow { if (c.isActive) c.resume(it) } } } ?: PhoneNow.BUSY
    }

    private fun due(): Set<String> = talk.chat.value?.memory?.due.orEmpty().mapTo(HashSet()) { it.taskId }

    private suspend fun followSwitch() {
        var was = false
        Link.service.map { it != null }.distinctUntilChanged().collect { on ->
            timed.listen(on)
            if (on) {
                tell(Event.SwitchedOn)
            } else if (was) {
                tell(Event.SwitchedOff)
            }
            was = on
        }
    }

    private suspend fun followLook() {
        // Before the file was read nobody knows what was chosen.
        store.opening.first { it != null && it.how != Opening.How.NOT_NOW }
        store.settings.map { it.theme }.distinctUntilChanged().collect(app::look)
    }

    /** The notification "It's time for ..." is only there as long as it is true. */
    private suspend fun followDue() = coroutineScope {
        launch { talk.chat.filterNotNull().map { chat -> chat.memory.due.mapTo(HashSet()) { it.taskId } }.distinctUntilChanged().collect(hands::onlyDue) }
        combine(talk.chat.filterNotNull(), store.tasks) { chat, tasks ->
            val due = chat.memory.due.filter { it.asks }.mapTo(HashSet()) { it.taskId }
            tasks.filter { it.id in due }.map { it.name }
        }.distinctUntilChanged().collect(hands::stillDue)
    }

    /** Old runs and old messages go away (docs/legal/data-table.md). */
    private suspend fun cleanDaily() {
        while (true) {
            store.clean(clock.wall())
            delay(DAY_MILLIS)
        }
    }

    /** Whoever plans tasks and never opens the app has paid all the same. Before the file was read nobody knows for what. */
    private suspend fun followPlan() {
        store.opening.first { it != null && it.how != Opening.How.NOT_NOW }
        while (true) {
            shop.check()
            if (hands.front == null) shop.rest()
            delay(DAY_MILLIS)
        }
    }

    suspend fun lastRuns(): List<RunRecord> = store.runs(newest = MOST_RUNS).first()

    /** Afterwards the app is as new, and that includes the switch: whoever wants it again agrees again. */
    fun deleteEverything() = talk.then {
        Link.service.value?.switchOff()
        _notDeleted.value = !store.deleteEverything()
        if (!_notDeleted.value) places.home()
        talk.begin()
    }

    fun ink(): Ink {
        val dark = when (store.settings.value.theme) {
            Theme.LIGHT -> false
            Theme.DARK -> true
            Theme.PHONE -> app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
        return if (dark) Ink.DARK else Ink.LIGHT
    }

    private companion object {
        /** So often it looks for a notification that isn't there yet. */
        const val LOOKS = 5
        const val LOOK_MILLIS = 1_500L
        const val MOST_RUNS = 100
        const val ANSWERS_MILLIS = 3_000L
        const val DAY_MILLIS = 24 * 60 * 60 * 1000L
    }
}
