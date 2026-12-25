package com.zqh7y.showonce.brain

import com.google.common.truth.Expect
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.screen
import org.junit.Rule as JUnitRule

/**
 * What the acceptance tests of the brain share: describing a screen, making a step from it like the recorder does, and
 * asking the brain. The tests are written from the requirements, not from the code.
 */
abstract class AcceptanceTest {
    /** Shows every wrong line of a table, not only the first one. */
    @get:JUnitRule
    val expect: Expect = Expect.create()

    protected val hash = WordHash("salt")

    /** A screen and the one thing on it the test is about. */
    class Scene(val screen: Screen, val target: Int)

    /** Describes a screen. The block returns the thing the test is about. */
    protected fun scene(
        packageName: String = "com.example.app",
        title: String? = null,
        width: Int = 1080,
        height: Int = 2400,
        rtl: Boolean = false,
        build: ScreenBuilder.() -> Int,
    ): Scene {
        var target = -1
        val built = screen(packageName, title, width, height, rtl) { target = build() }
        return Scene(built, target)
    }

    /** The same screen, only the thing the test is about is different. */
    protected fun Scene.targetIs(change: Node.() -> Node): Scene {
        val nodes = screen.nodes.mapIndexed { i, node -> if (i == target) node.change() else node }
        return Scene(screen.copy(nodes = nodes), target)
    }

    protected fun Scene.mark(after: Screen? = null): Mark = MarkMaker.mark(screen, target, hash, after = after)

    /** The step that comes from showing this. [after] is the screen right after the press. */
    protected fun Scene.step(
        kind: StepKind = StepKind.PRESS,
        values: StepValues = StepValues(),
        after: Screen? = null,
    ): Step = Step(id = "s1", kind = kind, mark = mark(after), values = values)

    protected fun Step.on(now: Screen): Answer = Finder().find(now, this, hash)

    /** Exactly the right thing gets pressed. */
    protected fun assertPresses(step: Step, now: Scene) {
        val answer = step.on(now.screen)
        assertWithMessage("node to press, the answer was %s", answer)
            .that((answer as? Answer.Found)?.node)
            .isIn(now.wholeTarget())
    }

    /** The right thing gets pressed, or the user is asked and can choose it. */
    protected fun assertPressesOrAsks(step: Step, now: Scene) {
        val answer = step.on(now.screen)
        val offered = when (answer) {
            is Answer.Found -> listOf(answer.node)
            is Answer.Unsure -> answer.candidates.map { it.node }
            else -> emptyList()
        }
        assertWithMessage("offered nodes, the answer was %s", answer).that(offered).containsAnyIn(now.wholeTarget())
    }

    /** Whatever the answer is, nothing but the right thing gets pressed. */
    protected fun assertPressesNothingElse(step: Step, now: Scene) {
        val answer = step.on(now.screen)
        if (answer is Answer.Found) {
            assertWithMessage("node to press, the answer was %s", answer).that(answer.node).isIn(now.wholeTarget())
        }
    }

    /** Nothing on this screen may be pressed. */
    protected fun assertNeverPresses(step: Step, now: Screen) {
        assertWithMessage("answer").that(step.on(now)).isNotInstanceOf(Answer.Found::class.java)
    }

    protected inline fun <reified T : Answer> assertAnswers(step: Step, now: Screen) {
        assertWithMessage("answer").that(step.on(now)).isInstanceOf(T::class.java)
    }

    /** The target and what is inside it and can't be pressed itself, like the text in a row. */
    protected fun Scene.wholeTarget(): Set<Int> {
        fun silent(node: Int): List<Int> = screen.children(node)
            .filterNot { screen.nodes[it].clickable }
            .flatMap { listOf(it) + silent(it) }
        return setOf(target) + silent(target)
    }

    /** The rule that forbids this press, whether it's about the whole screen or only about this button. */
    protected fun Scene.forbiddenBy(): Rule? = Guard.screen(screen) ?: Guard.press(Look(screen), target)
}
