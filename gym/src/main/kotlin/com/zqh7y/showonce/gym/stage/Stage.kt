package com.zqh7y.showonce.gym.stage

import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewConfiguration
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat.Type
import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.GymRequest
import com.zqh7y.showonce.gym.GymTarget
import com.zqh7y.showonce.gym.GymThing
import com.zqh7y.showonce.gym.Kit
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.kit.GymKit
import com.zqh7y.showonce.gym.kit.makeKit
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Pages
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.scene.Scenes
import com.zqh7y.showonce.gym.scene.World

/** One screen while it is shown: it has the pages made, gives them to a kit, and writes down what happens to them. */
internal class Stage(private val activity: ComponentActivity, private val request: GymRequest) :
    Desk,
    World.Host {
    private val handler = Handler(Looper.getMainLooper())
    private val info = Scenes.find(request.screen)
    private val world = World(request, info.home ?: request.lang, this)
    private val pages = PageMaker(world, info.make(world))
    private val pace = Pace(request, info.loads)
    private val textScale = when {
        world.has(Change.TEXT_200) -> 2f
        world.has(Change.TEXT_130) -> 1.3f
        else -> 1f
    }
    private val look = Look(world.has(Change.DARK), world.ui.rtl, textScale)

    /** The change "built with another toolkit" picks one of the other three. */
    private val kitName = if (world.has(Change.OTHER_KIT)) {
        (Kit.entries - request.kit).random(world.dice(Change.OTHER_KIT))
    } else {
        request.kit
    }

    /**
     * A classic app opens a page a moment after the press, because it asks Android for it. So Android still hears what
     * was pressed. That is not the case when something is gone at once, like a dialog that closes.
     */
    private val asksAndroid = kitName == Kit.VIEWS && !world.has(Change.AT_ONCE)
    private val log = GymLog(request, kitName)
    private val typing = Typing(handler) { id, text -> log.type(id, text) }
    private val kit: GymKit = makeKit(kitName, activity, look, this, Scenes.tellsTags(request.screen))

    /** What the kit shows right now. While something loads, this is not yet the newest page. */
    private var page: Page? = null
    private var loading = false
    private var slowly = false
    private var crashes = world.has(Change.CRASHED)
    private var closed = false

    val view: View get() = kit.view
    val dark: Boolean get() = look.dark
    val sideways: Boolean get() = world.has(Change.LANDSCAPE)

    /** Nothing is lifted above the keyboard on such a page. */
    val keyboardCovers: Boolean get() = page?.keyboard == true

    fun start() {
        if (pace.load > 0) load() else refresh()
    }

    fun close() {
        closed = true
        handler.removeCallbacksAndMessages(null)
        kit.close()
    }

    override fun refresh() {
        if (closed || loading || slowly) return
        show(pages.page())
    }

    private fun show(next: Page) {
        val before = page
        page = next
        kit.show(next)
        if (before?.name != next.name) log.open(next.name)
        if (next.keyboard && before?.keyboard != true) openKeyboard(tries = 20)
    }

    /** Android only opens it when the window is in front and the field has the cursor, and both take a while. */
    private fun openKeyboard(tries: Int) {
        if (tries == 0 || page?.keyboard != true || keyboardBox(kit.view) != null) return
        kit.focusField()
        WindowCompat.getInsetsController(activity.window, kit.view).show(Type.ime())
        later(300) { openKeyboard(tries - 1) }
    }

    private fun load() {
        loading = true
        show(pages.loadingPage())
        later(pace.load) {
            loading = false
            refresh()
        }
    }

    override fun later(millis: Long, action: () -> Unit) {
        if (!closed) handler.postDelayed(action, millis)
    }

    override fun open(title: Say) = pages.openInner(title)

    override fun sent(to: String, text: String, row: String) = log.sent(to, text, row)

    override fun press(id: String) {
        typing.flush()
        log.press(id)
        val thing = find(id)?.takeIf { it.enabled } ?: return
        if (crashes) {
            crashes = false
            activity.finish()
            return
        }
        act {
            thing.press()
            pages.pressed(id) { refresh() }
        }
        if (thing.kind.hasState) log.switch(id, pages.page().find(id)?.on ?: !thing.on)
    }

    override fun hold(id: String) {
        typing.flush()
        log.hold(id)
        val hold = find(id)?.takeIf { it.enabled }?.hold ?: return
        act(hold)
    }

    /** Shows what was done: at once, or after the time a slow app needs. */
    private fun act(action: () -> Unit) {
        val before = page
        action()
        val next = pages.page()
        val leaves = before != null && next.place != before.place
        when {
            loading -> Unit

            leaves && pace.load > 0 -> load()

            pace.answer > 0 -> {
                slowly = true
                later(pace.answer) {
                    slowly = false
                    refresh()
                }
            }

            leaves && asksAndroid -> later(0) { refresh() }

            else -> refresh()
        }
    }

    override fun type(id: String, text: String) {
        val field = find(id)
        typing.changed(id, if (field?.password == true) hidden(text) else text)
        field?.type?.invoke(text)
        // No refresh. The field shows its text already, and a new page would only disturb the cursor. Except when a text
        // changes what can be pressed.
        val now = pages.page().things().map { it.first.id }
        if (field != null && now != page?.things()?.map { it.first.id }) refresh()
    }

    override fun turn(pages: Pages, to: Int) = act { pages.turn(to) }

    override fun back(): Boolean {
        typing.flush()
        var done = false
        act { done = pages.back() }
        return done
    }

    override fun opened(window: Window) = watch(window)

    /** Notices touches that land on nothing. Every window needs its own spy, dialogs too. */
    fun watch(window: Window) {
        val slop = ViewConfiguration.get(activity).scaledTouchSlop
        TouchSpy.watch(window, slop, look = { x, y, answer ->
            seen { things -> answer(things.any { it.enabled && it.box.contains(x, y) }) }
        }, miss = { x, y ->
            if (!closed) log.miss(x, y)
        })
    }

    private fun find(id: String): Thing? = page?.find(id)

    private fun Page.find(id: String): Thing? = things().firstOrNull { (thing, _) -> thing.id == id }?.first

    /** Finds everything that a finger could press right now. Of what is nearly gone behind an edge it can't. */
    fun layout(done: (List<GymThing>) -> Unit) = seen { things ->
        val least = LEAST_SEEN * activity.resources.displayMetrics.density
        done(things.filter { it.box.width() >= least && it.box.height() >= least })
    }

    private fun seen(done: (List<GymThing>) -> Unit) =
        kit.boxes { boxes -> done(page?.let { visible(it, boxes) }.orEmpty()) }

    fun writeLayout() = layout { log.layout(it, target(it)) }

    fun target(things: List<GymThing>): GymTarget {
        val seen = things.firstOrNull { it.target }
        return when {
            seen != null -> GymTarget(seen.id, if (seen.enabled) GymTarget.State.HERE else GymTarget.State.HIDDEN)
            else -> pages.hiddenTarget()
        }
    }

    private fun visible(page: Page, boxes: Map<String, Rect>): List<GymThing> {
        val top = page.overs.indexOfLast { it.modal } + 1
        val keyboard = keyboardBox(kit.view)
        return page.things().filter { (_, layer) -> layer >= top }.mapNotNull { (thing, layer) ->
            val box = boxes[thing.id]?.takeUnless { it.isEmpty } ?: return@mapNotNull null
            val above = page.overs.drop(layer).mapNotNull { boxes[GymKit.over(it.key)] } + listOfNotNull(keyboard)
            val covered = above.any { it.contains(box.centerX(), box.centerY()) }
            if (covered) null else GymThing(thing.id, box, thing.target, thing.enabled)
        }
    }

    private companion object {
        /** In dp, a third of a usual button. Less than that may be nothing but a round corner. */
        const val LEAST_SEEN = 16

        /** Not even a test needs to see a password. That something was typed is enough. */
        fun hidden(text: String) = "•".repeat(text.length)
    }
}
