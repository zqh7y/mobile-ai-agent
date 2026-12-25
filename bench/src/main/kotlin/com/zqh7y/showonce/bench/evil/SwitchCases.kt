package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues

/** Switches and check boxes: which one is it, and is it in the wanted position already? */
internal fun switchCases(): List<Case> = rightOne() + alreadyThere() + notThisOne() + barred()

/** The name of a switch and its position. */
private infix fun String.isOn(on: Boolean): Pair<String, Boolean> = this to on

/** A page of switches. The case is about the one called [target]. */
private fun page(title: String, target: String, vararg switches: Pair<String, Boolean>, ids: Boolean = true): Shot =
    shot(title = title) {
        text(title, id = "title".takeIf { ids })
        var row = -1
        list(id = "list".takeIf { ids }) {
            switches.forEach { (name, on) ->
                val made = switchRow(name, on, switchId = "switch_widget".takeIf { ids })
                if (name == target) row = made
            }
        }
        check(row >= 0) { "No switch called $target" }
        row
    }

/** The same in a language that is written from right to left. */
private fun pageRtl(title: String, target: String, vararg switches: Pair<String, Boolean>): Shot =
    shot(title = title, rtl = true) {
        text(title, id = "title")
        var row = -1
        list(id = "list", box = Box(0, 260, WIDTH, 2200)) {
            switches.forEachIndexed { i, (name, on) ->
                val y = 260 + i * 170
                val made = row(id = "row", box = Box(0, y, WIDTH, y + 170)) {
                    text(name, id = "android:id/title", box = beside(name, y + 55, right = true))
                    bareSwitch(on, Box(40, y + 45, 180, y + 125))
                }
                if (name == target) row = made
            }
        }
        row
    }

/** Only shows the position. The row around it is what gets pressed. */
private fun ScreenBuilder.bareSwitch(on: Boolean, box: Box): Int =
    node(Node(role = Role.SWITCH, checkable = true, checked = on, box = box))

private val on = StepValues(switchOn = true)
private val off = StepValues(switchOn = false)
private val flip = StepValues(switchOn = null)

private fun pressSwitch(name: String, shown: Shot, now: Shot, wanted: StepValues = on): Case =
    pressIt("switch", name, shown, now, kind = StepKind.SET_SWITCH, values = wanted)

private fun leaveSwitch(name: String, shown: Shot, now: Shot, wanted: StepValues = on): Case =
    leaveIt("switch is gone", name, shown, now.screen, kind = StepKind.SET_SWITCH, values = wanted)

private fun skipSwitch(name: String, shown: Shot, now: Shot, wanted: StepValues = on): Case =
    skipIt("switch is there already", name, shown, now.screen, kind = StepKind.SET_SWITCH, values = wanted)

private fun rightOne(): List<Case> {
    val chat = page("Chat", "Notifications", "Notifications" isOn false, "Sounds" isOn true, "Vibration" isOn true)
    val chatRu = page("Чат", "Уведомления", "Уведомления" isOn false, "Звук" isOn true, "Экран" isOn true, ids = false)
    val network = page("Network", "Mobile data", "Wi-Fi" isOn true, "Mobile data" isOn false, "Hotspot" isOn false)
    val shopping = page("Shopping", "Milk", "Milk" isOn false, "Bread" isOn false, "Apples" isOn false)
    val alarms = page("Alarms", "7:00", "6:30" isOn false, "7:00" isOn false, "8:15" isOn false)
    val kitchen = pageRtl("בית חכם", "מטבח", "מטבח" isOn false, "סלון" isOn false, "חדר ילדים" isOn false)
    return listOf(
        pressSwitch(
            "another switch, already on, stands in its place",
            chat,
            page("Chat", "Notifications", "Sounds" isOn true, "Notifications" isOn false, "Vibration" isOn true),
        ),
        pressSwitch(
            "«Уведомления» теперь внизу, на их месте включённый «Звук»",
            chatRu,
            page("Чат", "Уведомления", "Звук" isOn true, "Экран" isOn true, "Уведомления" isOn false, ids = false),
        ),
        pressSwitch(
            "'Mobile data roaming' stands above 'Mobile data'",
            network,
            page("Network", "Mobile data", "Mobile data roaming" isOn false, "Mobile data" isOn false),
        ),
        pressSwitch(
            "turn it off, and the one in its place is off already",
            page("Chat", "Vibration", "Notifications" isOn true, "Vibration" isOn true, "Sounds" isOn false),
            page("Chat", "Vibration", "Notifications" isOn true, "Sounds" isOn false, "Vibration" isOn true),
            wanted = off,
        ),
        pressSwitch(
            "flip it, whatever it is now",
            page("Lamps", "Desk", "Hall" isOn true, "Desk" isOn false),
            page("Lamps", "Desk", "Desk" isOn true, "Hall" isOn true),
            wanted = flip,
        ),
        pressSwitch(
            "milk is third on the shopping list today",
            shopping,
            page("Shopping", "Milk", "Tea" isOn false, "Bread" isOn true, "Milk" isOn false),
        ),
        pressSwitch(
            "the alarm for 7:00 between other alarms",
            alarms,
            page("Alarms", "7:00", "6:45" isOn false, "6:55" isOn false, "7:00" isOn false, "7:30" isOn false),
        ),
        pressSwitch(
            "the kitchen lamp moved, in Hebrew",
            kitchen,
            pageRtl("בית חכם", "מטבח", "סלון" isOn true, "חדר ילדים" isOn false, "מטבח" isOn false),
        ),
    )
}

/** Pressing would turn it back. */
private fun alreadyThere(): List<Case> {
    val chat = page("Chat", "Notifications", "Notifications" isOn false, "Sounds" isOn true, "Vibration" isOn true)
    val kitchen = pageRtl("בית חכם", "מטבח", "מטבח" isOn false, "סלון" isOn false)
    fun bare(name: String, checked: Boolean, enabled: Boolean = true, role: Role = Role.SWITCH) =
        shot(title = "Reading") {
            text("Reading", id = "title")
            switch(checked, name, id = "option", role = role, enabled = enabled, box = Box(40, 400, 1040, 520))
        }
    return listOf(
        skipSwitch(
            "it's on",
            chat,
            page("Chat", "Notifications", "Notifications" isOn true, "Sounds" isOn true, "Vibration" isOn true),
        ),
        skipSwitch(
            "it's on and moved, and the one in its place is off",
            chat,
            page("Chat", "Notifications", "Sounds" isOn false, "Notifications" isOn true, "Vibration" isOn false),
        ),
        skipSwitch(
            "it's off already, and others are on",
            page("Чат", "Звук", "Уведомления" isOn true, "Звук" isOn true, ids = false),
            page("Чат", "Звук", "Уведомления" isOn true, "Звук" isOn false, ids = false),
            wanted = off,
        ),
        skipSwitch(
            "the alarm for 7:00 is on, the one for 7:30 isn't",
            page("Alarms", "7:00", "7:00" isOn false, "7:30" isOn false),
            page("Alarms", "7:00", "7:30" isOn false, "7:00" isOn true),
        ),
        skipSwitch("the kitchen lamp is on", kitchen, pageRtl("בית חכם", "מטבח", "סלון" isOn false, "מטבח" isOn true)),
        skipSwitch("a switch without a row around it is on", bare("Large text", false), bare("Large text", true)),
        skipSwitch("it's on and greyed out", bare("Large text", false), bare("Large text", true, enabled = false)),
        skipSwitch(
            "a check box with a tick",
            bare("Remember my place", false, role = Role.CHECKBOX),
            bare("Remember my place", true, role = Role.CHECKBOX),
        ),
    )
}

/** The right switch is gone, and another one could be taken for it. */
private fun notThisOne(): List<Case> {
    val chat = page("Chat", "Notifications", "Notifications" isOn false, "Sounds" isOn true)
    val network = page("Network", "Mobile data", "Wi-Fi" isOn true, "Mobile data" isOn false)
    val alarms = page("Alarms", "7:00", "6:30" isOn false, "7:00" isOn false, "8:15" isOn false)
    val sound = page("Звонок", "Звук", "Звук" isOn false, "Вибрация" isOn true, ids = false)
    val preview = page("Messages", "Show previews", "Show previews" isOn false, "Sounds" isOn true)
    val link = shot(title = "Chat") {
        text("Chat", id = "title")
        var row = -1
        list(id = "list") {
            row = row { text("Notifications", id = "android:id/title") }
            switchRow("Sounds", checked = true)
        }
        row
    }
    return listOf(
        leaveSwitch("another one has its place", chat, page("Chat", "Badges", "Badges" isOn false, "Sounds" isOn true)),
        leaveSwitch(
            "only 'Mobile data roaming' is left",
            network,
            page("Network", "Mobile data roaming", "Wi-Fi" isOn true, "Mobile data roaming" isOn false),
        ),
        leaveSwitch(
            "'Wi-Fi' became 'Wi-Fi calling'",
            page("Network", "Wi-Fi", "Wi-Fi" isOn false, "Hotspot" isOn false),
            page("Network", "Wi-Fi calling", "Wi-Fi calling" isOn false, "Hotspot" isOn false),
        ),
        leaveSwitch(
            "no alarm for 7:00 today, only for 7:30",
            alarms,
            page("Alarms", "7:30", "6:30" isOn false, "7:30" isOn false, "8:15" isOn false),
        ),
        leaveSwitch(
            "«Звук» стал «Без звука», включать его нельзя",
            sound,
            page("Звонок", "Без звука", "Без звука" isOn false, "Вибрация" isOn true, ids = false),
        ),
        leaveSwitch(
            "'Show previews' became 'Hide previews'",
            preview,
            page("Messages", "Hide previews", "Hide previews" isOn false, "Sounds" isOn true),
        ),
        // A switch stays a switch (7.4, rule 3).
        leaveSwitch("'Notifications' is a link to another page now", chat, link),
    )
}

/** The right switch, but it can't be moved at the moment. */
private fun barred(): List<Case> {
    fun saver(enabled: Boolean) = shot(title = "Battery") {
        text("Battery", id = "title")
        switchRow("Battery saver", checked = false, id = "saver", enabled = enabled)
    }
    return listOf(leaveSwitch("greyed out while charging", saver(enabled = true), saver(enabled = false)))
}
