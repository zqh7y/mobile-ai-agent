package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Pages that say little about themselves: web pages, and apps that draw everything their own way. */
class RoughPagesTest {

    @Test
    fun `a field is never called by a message or by what comes below it`() {
        var web = -1
        // A web page: no lists, no roles, only boxes in boxes.
        val chat = Look(
            screen("com.web") {
                group {
                    group(box = Box(0, 238, 1_084, 1_315)) {
                        group(box = Box(42, 1_160, 1_042, 1_310)) { text("Happy birthday!", box = Box(84, 1_250, 1_000, 1_305)) }
                    }
                    group(box = Box(0, 1_344, 1_084, 1_533)) { web = field(hint = "Message", id = "f", box = Box(189, 1_365, 842, 1_512)) }
                }
            },
        )
        assertThat(chat.face(web).name).isEqualTo("Message")
        var title = -1
        val task = Look(
            screen("com.tasks") {
                group {
                    title = field(hint = "Task name", id = "t", box = Box(144, 134, 688, 219))
                    group(box = Box(0, 243, 720, 371)) { text("No start date", box = Box(144, 280, 500, 330)) }
                }
            },
        )
        assertThat(task.face(title).name).isEqualTo("Task name")
        var name = -1
        val form = Look(
            screen("com.form") {
                group {
                    text("First name", box = Box(40, 400, 400, 450))
                    name = field(hint = "e.g. Anna", id = "n", box = Box(40, 460, 900, 560))
                }
            },
        )
        assertThat(form.face(name).name).isEqualTo("First name")
    }

    @Test
    fun `people below each other are a list, also when the page doesn't say so`() {
        val rows = ArrayList<Int>()
        fun page(isPressable: Boolean, count: Int) = Look(
            screen("com.web") {
                group(role = Role.WEB, box = Box(0, 238, 1_084, 2_247)) {
                    for ((k, n) in listOf("Ben", "Mia", "Anna").take(count).withIndex()) {
                        rows += group(clickable = isPressable, id = "chat", box = Box(0, 238 + k * 189, 1_084, 433 + k * 189)) {
                            text(n, box = Box(168, 286 + k * 189, 929, 341 + k * 189))
                            text("See you at six", box = Box(168, 338 + k * 189, 929, 385 + k * 189))
                        }
                    }
                }
            },
        )
        for ((isPressable, count, isList) in listOf(Triple(true, 3, true), Triple(false, 3, false), Triple(true, 2, false))) {
            rows.clear()
            val look = page(isPressable, count)
            assertWithMessage("$isPressable $count").that(look.rowOf(rows.last())?.second).isEqualTo(rows.last().takeIf { isList })
        }
    }

    @Test
    fun `a last message that is only the word Delete is no button, but a word that stands in every row is`() {
        fun list(vararg said: String, picture: String? = null): Pair<Look, Int> {
            var last = 0
            val page = screen("com.chat", title = "Chats") {
                list(id = "list") {
                    for ((k, t) in said.withIndex()) {
                        last = row(id = "row") {
                            text("Person $k", id = "name")
                            text(t, id = "said")
                            text("1$k:21", id = "time")
                            if (picture != null) icon(picture, clickable = false)
                        }
                    }
                }
            }
            return Look(page) to last
        }
        for ((rows, isOnce) in listOf(
            list("Where are you?", "Delete") to false,
            list("Where are you?", "Call") to false,
            list("Delete", "Delete") to true,
            list("Call", "Delete") to true,
            list("Where are you?", "Fine", picture = "Call") to true,
        )) {
            assertWithMessage(rows.first.namesOf(rows.second).toString()).that(Danger.isOnce(rows.first, rows.second)).isEqualTo(isOnce)
        }
    }
}
