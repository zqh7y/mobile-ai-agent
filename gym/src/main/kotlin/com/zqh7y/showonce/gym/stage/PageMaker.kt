package com.zqh7y.showonce.gym.stage

import com.zqh7y.showonce.gym.Change
import com.zqh7y.showonce.gym.GymTarget
import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.change.Rewriter
import com.zqh7y.showonce.gym.change.root
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.Words
import com.zqh7y.showonce.gym.page.rewriteThings
import com.zqh7y.showonce.gym.scene.Common
import com.zqh7y.showonce.gym.scene.LoginScene
import com.zqh7y.showonce.gym.scene.Popups
import com.zqh7y.showonce.gym.scene.Scene
import com.zqh7y.showonce.gym.scene.Scene.Companion.OPPOSITE
import com.zqh7y.showonce.gym.scene.World

/** Knows which page is on top right now: the login page, an inner page, or the one of the scene, and maybe a pop-up. */
internal class PageMaker(private val world: World, private val scene: Scene) {
    private val rewriter: Rewriter
    private var login: LoginScene? = null
    private var inner: Say? = null
    private var popup: Popups? = if (isMine(Change.POPUP_BEFORE)) popups(Change.POPUP_BEFORE) else null
    private var popupComes = isMine(Change.POPUP_AFTER)

    init {
        // The first page without any change tells what a tester wants here. After that the changes know what to change.
        val things = scene.page().things().map { it.first }
        val aimed = things.firstOrNull { it.target } ?: scene.elsewhere() ?: things.firstOrNull { it.id.endsWith(OPPOSITE) }
        world.aimAt(aimed)
        rewriter = Rewriter(world, scene.own, aimed?.root)
        if (isMine(Change.LOGGED_OUT)) login = LoginScene(world) { login = null }
    }

    private fun isMine(change: Change) = world.has(change) && change !in scene.own

    private fun popups(change: Change) = Popups(world, world.dice(change))

    fun page(): Page {
        val base =
            inner?.let { innerPage(it) } ?: login?.page()?.rewriteThings { it.copy(target = false) } ?: scene.page()
        val popup = popup?.over { popup = null }
        return rewriter.rewrite(if (popup == null) base else base.copy(overs = base.overs + popup))
    }

    fun openInner(title: Say) {
        inner = title
    }

    /** Something was pressed. Some pop-ups wait for that. */
    fun pressed(id: String, refresh: () -> Unit) {
        if (!popupComes || id.startsWith(Popups.KEY)) return
        popupComes = false
        world.later(500) {
            popup = popups(Change.POPUP_AFTER)
            refresh()
        }
    }

    fun back(): Boolean = when {
        popup != null -> true.also { popup = null }
        inner != null -> true.also { inner = null }
        login != null -> false
        else -> scene.back()
    }

    /** Where the target is when it can't be seen. */
    fun hiddenTarget(): GymTarget {
        val wanted = scene.page().target() ?: scene.elsewhere() ?: return GymTarget(null, GymTarget.State.GONE)
        val gone = world.has(Change.TARGET_GONE) || world.has(Change.OPPOSITE_WORDING)
        val stillThere = rewriter.rewrite(scene.page()).target() != null
        return GymTarget(wanted.id, if (gone && !stillThere) GymTarget.State.GONE else GymTarget.State.HIDDEN)
    }

    /** Grey bars where the text will be. */
    fun loadingPage() = Page(
        name = "loading",
        title = page().title,
        body = listOf(Picture(140)) + List(5) { Picture(20, width = if (it % 2 == 0) null else 220) } +
            Words(world.say(Common.LOADING), viewId = R.id.loading_text, centered = true),
    )

    private fun innerPage(title: Say) = Page(
        name = "inner",
        title = title,
        start = Thing(
            "inner.back",
            Kind.ICON,
            description = world.say(Common.BACK),
            icon = Icon.BACK,
            viewId = R.id.toolbar_back,
        ) { inner = null },
        body = listOf(Words(world.say(Common.NOTHING_HERE), viewId = R.id.text_info)),
    )
}
