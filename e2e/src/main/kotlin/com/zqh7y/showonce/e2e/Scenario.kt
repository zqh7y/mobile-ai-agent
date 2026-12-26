package com.zqh7y.showonce.e2e

/** One day in the life of a task: it was shown in [screen], and now the app looks like this. */
data class Scenario(val screen: String, val kit: String, val changes: String, val seed: Int, val lang: String = "en") {
    /** Tasks with the same show only have to be shown once. */
    val show: String get() = "$screen $kit $lang"

    /**
     * Two people with the same name stand there, or the very same button twice, by chance before or after the old one. Then
     * asking is the only right thing to do.
     */
    val sameName: Boolean get() = screen == "contacts" || changes == "twice"

    /** Something the user has to do first, and that he never showed. */
    val isBehindADoor: Boolean get() = changes == "logged_out" || changes == "other_tab"

    override fun toString() = "$screen/$kit/${changes.ifEmpty { "nothing" }}/$seed/$lang"
}

/** Which days are tried out. */
object Scenarios {
    private val screens = listOf(
        "go_online", "messages", "chat", "chat_open", "contacts", "form", "settings", "tabs", "sheet", "popup", "slow", "feed", "calendar", "checkout",
        "web_form", "map", "logged_out", "versions", "hebrew", "icons", "icons_nameless", "snackbar", "nested", "permission", "moving", "sends", "disabled",
        "ads", "chat_voice",
    )

    /** All changes of the practice app that make sense for a run. */
    private val changes = listOf(
        "", "moved", "resized", "other_order", "other_case", "other_wording", "opposite_wording", "other_language", "id_changed", "no_id",
        "icon_instead_of_text", "text_and_description_changed", "twice", "row_missing", "new_row_on_top", "popup_before", "popup_after", "slower_3",
        "slower_10", "other_kit", "text_130", "text_200", "dark", "landscape", "scrolled_away", "other_tab", "counters_changed", "prices_changed",
        "date_changed", "disabled_first", "under_keyboard", "logged_out", "crashed", "target_gone",
    )

    /** Forty days, the ones that go wrong most easily. */
    val short: List<Scenario> = listOf(
        "go_online views: ,moved,opposite_wording,popup_before",
        "go_online compose: counters_changed,other_order,text_200,crashed",
        "chat views: other_order,opposite_wording,twice,new_row_on_top",
        "chat compose: other_order,row_missing,popup_before,slower_3",
        "chat web: other_order,opposite_wording",
        "contacts compose: other_order,opposite_wording,twice",
        "settings views: moved,other_language,id_changed",
        "sends views: other_order,no_id",
        "calendar web: date_changed,resized",
        "checkout views: ,prices_changed",
        "sheet compose: other_order,disabled_first",
        "form web: other_wording,dark",
        "feed compose: scrolled_away",
        "nested views: other_order",
        "icons web: moved",
        "ads views: twice",
        "slow compose: slower_10",
        "chat_voice views: other_order",
    ).flatMap(::line)

    private fun line(s: String): List<Scenario> {
        val (screen, kit) = s.substringBefore(':').split(' ')
        return s.substringAfter(": ").split(',').mapIndexed { i, c -> Scenario(screen, kit, c, i + 2) }
    }

    /** Every screen with a third of the changes, in three kits. Every change meets ten screens. */
    val full: List<Scenario> = screens.flatMapIndexed { s, screen ->
        val kit = KITS[s % KITS.size]
        changes.filterIndexed { c, _ -> (s + c) % 3 == 0 }.map { Scenario(screen, kit, it, s + it.length + 2, if (s % 5 == 4) "ru" else "en") }
    }

    private val KITS get() = listOf("views", "compose", "web")
}
