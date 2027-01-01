package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.AfterPress
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.LearnedMark
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import org.junit.Test

/** What an answer changes in a task, and how the last answer is taken back. */
class LearnerTest {
    private fun mark(text: String) = Mark("com.app", role = Role.BUTTON, text = text, place = Place(0.1f, 0.1f, 0.2f, 0.2f))

    private val open = Step("s1", StepKind.OPEN_APP, values = StepValues("com.app", "App"))
    private val go = Step("s2", StepKind.PRESS, mark("Go online"))
    private val alone = Task("t1", "Morning", listOf(open, go), state = TaskState.WORKS)

    /** Opens the row of each friend and presses the same button there. */
    private val pick = Step("s2", StepKind.PICK_IN_LIST, mark("Anna"), group = "g1")
    private val send = Step("s3", StepKind.PRESS, mark("Send"), group = "g1")
    private val friends = Task(
        "t2",
        "Streaks",
        listOf(open, pick, send),
        listOf(StepGroup("g1", listOf("Anna", "Ben").map { Member(it, marks = mapOf("s2" to mark(it))) })),
        TaskState.WORKS,
    )

    private fun Task.at(id: String, member: Int? = null) = flat.first { it.step.id == id && it.member == member }
    private fun Task.learn(text: String, now: Long, id: String = "s2", member: Int? = null) = Learner.learn(this, at(id, member), mark(text), now)
    private fun Task.worked(learned: Int?, now: Long, id: String = "s2", member: Int? = null) = Learner.worked(this, at(id, member), learned, now)

    private fun Task.known(id: String = "s2", member: Int? = null) = at(id, member).step.learned.map { it.mark.text }
    private fun Task.main(id: String = "s2", member: Int? = null) = at(id, member).step.mark?.text

    private fun back(t: Task, now: Long = 99): Task = checkNotNull(Learner.undoLast(t, now))

    // ---- "Yes, it worked" --------------------------------------------------------------------------------------------

    @Test
    fun `he says that it worked, and every time less has to be seen`() {
        val seen = go.copy(expected = Expected(newScreen = true, anyChange = true), mark = mark("Go online").copy(after = AfterPress(text = "Go offline")))
        val once = Learner.showsLess(alone.copy(steps = listOf(open, seen)), alone.at("s2").copy(step = seen))
        assertThat(once.at("s2").step.expected).isEqualTo(Expected(anyChange = true))
        assertThat(once.at("s2").step.mark?.after).isNull()
        assertThat(Learner.showsLess(once, once.at("s2")).at("s2").step.expected).isEqualTo(Expected())
    }

    @Test
    fun `what goes out has to be seen every time, when it was seen in the show`() {
        val out = go.copy(once = true, expected = Expected(anyChange = true))
        val t = alone.copy(steps = listOf(open, out))
        assertThat(Learner.showsLess(t, t.at("s2"))).isEqualTo(t)
        val quiet = t.copy(steps = listOf(open, out.copy(expected = Expected())))
        assertThat(Learner.showsLess(quiet, quiet.at("s2")).at("s2").step.expected).isEqualTo(Expected(silent = true))
    }

    // ---- Learning ---------------------------------------------------------------------------------------------------

    @Test
    fun `a shown button is one more way to find the step`() {
        val t = alone.learn("Start", 10)
        assertThat(t.main()).isEqualTo("Go online")
        assertThat(t.known()).containsExactly("Start")
        assertThat(t.steps[0]).isEqualTo(open)
        // Showing the same one again is nothing new.
        assertThat(t.learn("Start", 20).known()).containsExactly("Start")
    }

    @Test
    fun `at most three are kept, and the one that was useful the longest time ago goes first`() {
        val three = alone.learn("A", 10).learn("B", 20).learn("C", 30)
        assertThat(three.known()).containsExactly("A", "B", "C").inOrder()
        assertThat(three.learn("D", 40).known()).containsExactly("B", "C", "D").inOrder()
        // The oldest one has just been useful.
        assertThat(three.worked(0, 35).learn("D", 40).known()).containsExactly("A", "C", "D").inOrder()
    }

    @Test
    fun `three times in a row makes it the main one`() {
        val t = alone.learn("Start", 10)
        val twice = t.worked(0, 20).worked(0, 30)
        assertThat(twice.main()).isEqualTo("Go online")
        val now = twice.worked(0, 40)
        assertThat(now.main()).isEqualTo("Start")
        // The old one isn't forgotten. The app may change back.
        assertThat(now.known()).containsExactly("Go online")
        assertThat(now.at("s2").step.learned.single().lastUsed).isEqualTo(40)
    }

    @Test
    fun `whenever another one works, it begins at zero again`() {
        val t = alone.learn("Start", 10).learn("Begin", 11)
        val twice = t.worked(0, 20).worked(0, 30)
        for (other in listOf<Int?>(null, 1)) {
            val after = twice.worked(other, 40).worked(0, 50).worked(0, 60)
            assertThat(after.main()).isEqualTo("Go online")
            assertThat(after.worked(0, 70).main()).isEqualTo("Start")
        }
    }

    @Test
    fun `nothing learned and nothing to count leaves the task alone`() {
        assertThat(alone.worked(null, 20)).isSameInstanceAs(alone)
        val t = alone.learn("Start", 10)
        assertThat(t.worked(null, 20)).isSameInstanceAs(t)
        assertThat(t.worked(7, 20)).isSameInstanceAs(t)
    }

    // ---- For several people -----------------------------------------------------------------------------------------

    @Test
    fun `the row of one person is learned for this person only`() {
        val t = friends.learn("Benjamin", 10, member = 1)
        assertThat(t.known(member = 1)).containsExactly("Benjamin")
        assertThat(t.known(member = 0)).isEmpty()
        assertThat(t.steps).isEqualTo(friends.steps)

        val main = t.worked(0, 20, member = 1).worked(0, 30, member = 1).worked(0, 40, member = 1)
        assertThat(main.main(member = 1)).isEqualTo("Benjamin")
        assertThat(main.known(member = 1)).containsExactly("Ben")
        assertThat(main.main(member = 0)).isEqualTo("Anna")
    }

    @Test
    fun `a button that is the same for everybody is learned for everybody`() {
        val t = friends.learn("Send now", 10, id = "s3", member = 0)
        assertThat(t.known("s3", 0)).containsExactly("Send now")
        assertThat(t.known("s3", 1)).containsExactly("Send now")
        assertThat(t.groups).isEqualTo(friends.groups)
    }

    // ---- "That was wrong" --------------------------------------------------------------------------------------------

    @Test
    fun `nothing learned, nothing to take back`() {
        for (t in listOf(alone, friends)) {
            assertThat(Learner.last(t)).isNull()
            assertThat(Learner.undoLast(t, 99)).isNull()
        }
        // What only pops up sometimes may have been shown, too.
        val shown = alone.copy(steps = alone.steps + go.copy(id = "s3", sometimes = true))
        assertThat(Learner.last(shown)).isNull()
        assertThat(Learner.undoLast(shown, 99)).isNull()
    }

    @Test
    fun `only the last button is taken back, one after the other`() {
        val t = alone.learn("Start", 10).learn("Cancel", 20)
        assertThat(Learner.last(t)).isEqualTo(go.copy(learned = t.steps[1].learned, mark = mark("Cancel"), learnedAt = 20))
        val once = back(t)
        assertThat(once.known()).containsExactly("Start")
        assertThat(once.changed).isEqualTo(99)
        assertThat(once.state).isEqualTo(TaskState.WORKS)
        assertThat(back(once).copy(changed = 0)).isEqualTo(alone)
        assertThat(Learner.undoLast(back(once), 99)).isNull()
    }

    @Test
    fun `the last button of a person is taken back, and nobody else loses one`() {
        val t = friends.learn("Ann", 10, member = 0).learn("Send now", 20, id = "s3", member = 0).learn("Bella", 30, member = 1)
        assertThat(Learner.last(t)?.mark?.text).isEqualTo("Bella")
        val once = back(t)
        assertThat(once.known(member = 1)).isEmpty()
        assertThat(once.known(member = 0)).containsExactly("Ann")
        assertThat(once.known("s3", 1)).containsExactly("Send now")
        assertThat(Learner.last(once)?.mark?.text).isEqualTo("Send now")
        assertThat(back(once).known(member = 0)).containsExactly("Ann")
    }

    @Test
    fun `a learned pop-up is taken back as a whole step`() {
        val later = Step("p1", StepKind.PRESS, mark("Later"))
        val t = Learner.popup(alone.learn("Start", 10), alone.at("s2"), later, 20)
        assertThat(t.steps.map { it.id }).containsExactly("s1", "p1", "s2").inOrder()
        assertThat(Learner.last(t)?.id).isEqualTo("p1")
        val once = back(t)
        assertThat(once.steps.map { it.id }).containsExactly("s1", "s2").inOrder()
        assertThat(once.known()).containsExactly("Start")
        // The button was learned later than the pop-up.
        val other = Learner.popup(alone, alone.at("s2"), later, 10).learn("Start", 20)
        assertThat(Learner.last(other)?.id).isEqualTo("s2")
        assertThat(back(other).steps.map { it.id }).containsExactly("s1", "p1", "s2").inOrder()
    }

    @Test
    fun `a button that was the main one before is never what was learned last`() {
        val t = alone.learn("Start", 10).worked(0, 20).worked(0, 30).worked(0, 40)
        assertThat(t.at("s2").step.learned).containsExactly(LearnedMark(mark("Go online"), learnedAt = 0, lastUsed = 40))
        assertThat(Learner.last(t)).isNull()
        assertThat(Learner.undoLast(t, 99)).isNull()
    }
}
