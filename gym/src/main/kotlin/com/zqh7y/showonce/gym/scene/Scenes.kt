package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.Lang

/** All screens, by the name used in adb commands. */
internal object Scenes {
    class Info(
        /** The language of this screen when it doesn't follow the request. */
        val home: Lang? = null,
        /** How long its pages usually load, in milliseconds. */
        val loads: Long = 0,
        val make: (World) -> Scene,
    )

    private val all: Map<String, Info> = linkedMapOf(
        "go_online" to Info { ShiftScene(it) },
        "messages" to Info { InboxScene(it) },
        "chat" to Info { ChatScene(it, startInside = false) },
        "chat_open" to Info { ChatScene(it, startInside = true) },
        "contacts" to Info { ContactsScene(it) },
        "form" to Info { FormScene(it) },
        "settings" to Info { SettingsScene(it) },
        "tabs" to Info { TabsScene(it) },
        "sheet" to Info { SheetScene(it) },
        "popup" to Info { VisitScene(it) },
        "slow" to Info(loads = 2_000) { TrainingScene(it) },
        "feed" to Info { FeedScene(it) },
        "calendar" to Info { CalendarScene(it) },
        "checkout" to Info { CheckoutScene(it) },
        "web_form" to Info { WebFormScene(it) },
        "map" to Info { MapScene(it) },
        "logged_out" to Info { LoginScene(it) { it.open(it.say(Common.HOME)) } },
        "versions" to Info { TicketScene(it) },
        "hebrew" to Info(home = Lang.HE) { ClinicScene(it) },
        "icons" to Info { PlayerScene(it, named = true) },
        "icons_nameless" to Info { PlayerScene(it, named = false) },
        "snackbar" to Info { NoteScene(it) },
        "nested" to Info { ShelvesScene(it) },
        "permission" to Info { PermissionScene(it) },
        "moving" to Info { LiveScene(it) },
        "sends" to Info { SendsScene(it) },
        "disabled" to Info { RulesScene(it) },
        "ads" to Info { AdsScene(it) },
        "chat_voice" to Info { ChatScene(it, startInside = false, voice = true) },
    )

    val names: List<String> = all.keys.toList()

    fun find(name: String): Info = requireNotNull(all[name]) { "no such screen: $name" }

    /**
     * Half of the Compose screens tell their test tags to accessibility services as view ids, and half of the web pages
     * have ids and real buttons. The others were made by people who never thought of it.
     */
    fun tellsTags(name: String): Boolean = names.indexOf(name) % 2 == 0
}
