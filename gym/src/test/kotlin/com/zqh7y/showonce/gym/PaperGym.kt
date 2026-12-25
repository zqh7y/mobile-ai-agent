package com.zqh7y.showonce.gym

import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.scene.Scenes
import com.zqh7y.showonce.gym.scene.World
import com.zqh7y.showonce.gym.stage.PageMaker
import java.time.LocalDate

/** The gym without a phone: only the pages as data. Fast enough to try thousands of them. */
internal class PaperGym(request: GymRequest, today: LocalDate = LocalDate.of(2026, 12, 25)) : World.Host {
    private class Timer(val due: Long, val action: () -> Unit)

    /** Scenes set timers while they are made, so these have to be there first. */
    private val timers = mutableListOf<Timer>()
    private var now = 0L
    private val info = Scenes.find(request.screen)
    private val world = World(request, info.home ?: request.lang, this, today)
    private val maker = PageMaker(world, info.make(world))

    constructor(screen: String, vararg changes: Change, seed: Int = 7, lang: Lang = Lang.EN) :
        this(GymRequest(screen, changes = changes.toSet(), seed = seed, lang = lang))

    val page: Page get() = maker.page()

    /** The target the way the log tells it. Paper has no edges, so only what isn't on the page is hidden. */
    val state: GymTarget.State
        get() = if (page.target()?.enabled == true) GymTarget.State.HERE else maker.hiddenTarget().state

    val things: List<Thing> get() = page.things().map { (thing, _) -> thing }

    val ids: List<String> get() = things.map { it.id }

    /** What a tester wants here, also when it is another button now. */
    val aimed: Thing? get() = page.target() ?: things.firstOrNull { it.id.endsWith(".opposite") }

    fun press(id: String) {
        checkNotNull(things.firstOrNull { it.id == id }) { "no $id in $ids" }.press()
        maker.pressed(id, refresh = {})
    }

    /** Lets time pass, in milliseconds, and does everything that is due until then. */
    fun passTime(millis: Long) {
        val end = now + millis
        while (true) {
            val next = timers.filter { it.due <= end }.minByOrNull { it.due } ?: break
            timers -= next
            now = next.due
            next.action()
        }
        now = end
    }

    /** Everything about the page. Functions are left out, because two of them are never equal. */
    fun told(): String = page.toString().replace(FUNCTION, "-")

    override fun refresh() = Unit

    override fun later(millis: Long, action: () -> Unit) {
        timers += Timer(now + millis, action)
    }

    override fun open(title: Say) = maker.openInner(title)

    override fun sent(to: String, text: String, row: String) = Unit

    private companion object {
        val FUNCTION = Regex("""[\w.$/]+@[0-9a-f]+""")
    }
}
