package com.zqh7y.showonce.data

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import org.junit.Test

/** The Enter key sends a message just like "Send" does. A file must not be able to keep quiet about it. */
class SilentEnterTest {
    @Test
    fun `a file that types a message and presses Enter sends something, whatever it says`() {
        val app = "com.example.chat"
        val field = Mark(app, role = Role.FIELD, hint = "Message", place = Place(0f, 0.9f, 1f, 1f))
        val steps = listOf(
            Step("1", StepKind.OPEN_APP, values = StepValues(appPackage = app)),
            Step("2", StepKind.TYPE, field, values = StepValues(text = "hello")),
            Step("3", StepKind.ENTER, field, once = false),
        )
        val loaded = checkNotNull(Distrust(MadeUpShow.OWN, MadeUpShow::appName).task(Task("t", "Task", steps, salt = "salt"), now = 7))
        assertThat(loaded.steps.last().once).isTrue()
        assertThat(loaded.warnBeforeRun).isTrue()
    }
}
