package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.screen
import org.junit.Test

class PersonsTest {
    private fun chat(vararg title: String, window: String? = null) = Look(
        screen("com.chat", title = window) {
            title.forEachIndexed { i, t -> text(t, box = Box(200, 80 + i * 70, 900, 140 + i * 70)) }
            list(id = "messages", box = Box(0, 300, 1080, 2200)) { row(clickable = false) { text("Say hi to Ben") } }
            field("Message", box = Box(0, 2220, 900, 2380))
        },
    )

    @Test
    fun `the name is in the title`() {
        val right = listOf(
            arrayOf("Anna") to "Anna",
            arrayOf("Anna", "online") to "Anna",
            arrayOf("Anna, last seen today at 10:32") to "Anna",
            arrayOf("Chat with Anna") to "anna",
            arrayOf("Аня, была в сети 5 минут назад") to "Аня",
            arrayOf("Anna (2)") to "Anna",
            arrayOf("Dr. Levi") to "Dr. Levi",
            arrayOf("Anna 2") to "Anna 2",
            arrayOf("Anna 2, online") to "Anna 2",
            arrayOf("Back", "Anna") to "Anna",
            arrayOf("New letter", "To: Anna") to "Anna",
            arrayOf("Anna.") to "Anna.",
        )
        for ((t, name) in right) assertWithMessage("${t.toList()} is $name").that(Persons.isOpen(chat(*t), name)).isTrue()
        assertWithMessage("window title").that(Persons.isOpen(chat(window = "Anna"), "Anna")).isTrue()
    }

    @Test
    fun `somebody else is somebody else`() {
        val wrong = listOf(
            arrayOf("Anna K") to "Anna",
            arrayOf("Anna, Ben") to "Anna",
            arrayOf("Anna (work)") to "Anna",
            arrayOf("Dana") to "Dan",
            arrayOf("Mama Anna") to "Anna",
            arrayOf("Аня Работа") to "Аня",
            arrayOf("Chats") to "Anna",
            arrayOf("Anna 2") to "Anna",
            arrayOf("Room 12") to "Room",
            arrayOf("Room 14") to "Room 12",
            arrayOf("Anna.") to "Anna",
            arrayOf("Anna!") to "Anna",
            arrayOf(".Anna", "online") to "Anna",
            arrayOf("Anna") to "Anna.",
            // In a group stands what somebody does there.
            arrayOf("Family", "Анна печатает…") to "Анна",
            arrayOf("Family", "אנה מקלידה…") to "אנה",
            arrayOf("Family", "Anna, online") to "Anna",
            // His name is only in a message, not in the title.
            arrayOf("Anna") to "Ben",
        )
        for ((t, name) in wrong) assertWithMessage("${t.toList()} is not $name").that(Persons.isOpen(chat(*t), name)).isFalse()
    }

    /** The list calls her Anna. How does her chat call her? */
    private fun personIn(title: String?, window: String? = null, isPressed: Boolean = false, isPicture: Boolean = false): String? {
        val hash = WordHash("x")
        var anna = 0
        val people = screen("com.chat", title = "Messenger") {
            text("Messenger")
            list(id = "people") {
                anna = row(id = "row") { text("Anna", id = "name") }
                row(id = "row") { text("Ben", id = "name") }
            }
        }
        val pick = Step("1", StepKind.PICK_IN_LIST, MarkMaker.mark(Look(people), anna, hash), expected = Expected(newScreen = true))
        val open = screen("com.chat", title = window) {
            icon("Navigate up", box = Box(0, 80, 130, 210))
            icon("Call", box = Box(900, 80, 1_040, 210))
            val box = Box(180, 90, 800, 200)
            when {
                title == null -> Unit
                isPicture -> icon(title, clickable = false, box = box)
                isPressed -> button(title, box = box)
                else -> text(title, box = box)
            }
            text("online", box = Box(180, 200, 800, 250))
            field("Message", box = Box(0, 2_220, 900, 2_380))
        }
        return Persons.whose(Look(open), listOf(pick), hash)
    }

    @Test
    fun `a person is called by the title, and never by an arrow or a button`() {
        assertWithMessage("a title").that(personIn("Annie Cohen")).isEqualTo("Annie Cohen")
        assertWithMessage("a title that can be pressed").that(personIn("Annie Cohen", isPressed = true)).isEqualTo("Annie Cohen")
        assertWithMessage("a drawn title that is read aloud").that(personIn("Annie Cohen", isPicture = true)).isEqualTo("Annie Cohen")
        assertWithMessage("only the window says it").that(personIn(null, window = "Annie Cohen")).isEqualTo("Annie Cohen")
        assertWithMessage("the same name").that(personIn("Anna")).isEqualTo("Anna")
    }

    /** On a page that couldn't be read only the place was learned. Tomorrow somebody else may stand there. */
    @Test
    fun `behind a mere place the title says who it is`() {
        val open = Look(
            screen("com.chat") {
                button("Back", box = Box(0, 80, 130, 210))
                text("Anna", box = Box(180, 90, 800, 200))
                field("Message", box = Box(0, 2_220, 900, 2_380))
            },
        )
        val place = Step("1", StepKind.PRESS_PLACE, values = StepValues(appPackage = "com.chat", x = 0.5f, y = 0.3f))
        assertThat(Persons.whose(open, listOf(Step("0", StepKind.OPEN_APP), place), WordHash("x"))).isEqualTo("Anna")
    }

    @Test
    fun `when no name can be seen, the name of the list has to come back`() {
        for (window in listOf(null, "Messenger", "Chat")) assertWithMessage("window $window").that(personIn(null, window)).isEqualTo("Anna")
    }

    /** Many bars with a name can be pressed, too. Only what lies on top of the name came later. */
    @Test
    fun `a message that slides in doesn't change whose chat it is`() {
        val page = screen("com.chat") {
            group(clickable = true, box = Box(0, 60, 1080, 220)) { text("Ben", box = Box(180, 90, 700, 160)) }
            group(clickable = true, box = Box(20, 40, 1060, 260)) { text("Anna", box = Box(180, 60, 900, 130)) }
        }
        assertWithMessage("Anna").that(Persons.isOpen(Look(page), "Anna")).isFalse()
        val calm = screen("com.chat") { group(clickable = true, box = Box(0, 60, 1080, 220)) { text("Ben", box = Box(180, 90, 700, 160)) } }
        assertWithMessage("Ben").that(Persons.isOpen(Look(calm), "Ben")).isTrue()
    }

    private fun atTop(name: String?, picture: String?) = Look(
        screen("com.chat") {
            text("Chats", box = Box(40, 80, 700, 160))
            group(clickable = true, description = name, box = Box(940, 60, 1060, 180)) { icon(picture, clickable = false, box = Box(950, 70, 1050, 170)) }
            list(id = "chats", box = Box(0, 300, 1080, 2200)) { row { text("Ben") } }
        },
    )

    @Test
    fun `the own account is named on the button or on the picture in it`() {
        for ((name, picture) in listOf("Account: Dana" to null, null to "Account: Dana", null to "Аккаунт: Dana")) {
            assertWithMessage("$name $picture").that(Persons.account(atTop(name, picture))?.lowercase()).isEqualTo("dana")
        }
        for ((name, picture) in listOf(null to "Dana", "More" to "Account: Dana", null to null)) {
            assertWithMessage("$name $picture").that(Persons.account(atTop(name, picture))).isNull()
        }
    }
}
