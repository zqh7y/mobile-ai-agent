package com.zqh7y.showonce.chat.parse

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

internal val englishPhrases = listOf(
    // New
    "new" to "new",
    "show something" to "new",
    "record" to "new",
    "watch me" to "new",
    "New task" to "new",
    "Show something new." to "new",
    "NEW" to "new",
    "recrod" to "new",
    "watch  me!" to "new",
    "i want to show you something" to "new",
    "learn this" to "new",
    "create a new task" to "new",

    // Run
    "run morning" to "run Morning",
    "morning" to "run Morning",
    "do wolt" to "run Wolt: go online?",
    "start 2" to "run #2",
    "Run Morning" to "run Morning",
    "run mornign" to "run Morning?",
    "launch work" to "run Work",
    "start the morning" to "run Morning",
    "please run morning" to "run Morning",
    "can you start work please" to "run Work",
    "wolt go online" to "run Wolt: go online",
    "Wolt: go online" to "run Wolt: go online",
    "go online" to "run Wolt: go online?",
    "MORNING." to "run Morning",
    "run утро" to "run Утро",
    "run gym" to "run unknown(gym)",
    "run" to "run -",
    "again" to "again",
    "do it again" to "again",

    // List
    "tasks" to "tasks",
    "my tasks" to "tasks",
    "all" to "tasks",
    "all tasks" to "tasks",
    "show my tasks" to "tasks",
    "taks" to "tasks",
    "what tasks do I have?" to "tasks",
    "list" to "tasks",

    // Steps
    "steps of morning" to "steps Morning",
    "what does morning do" to "steps Morning",
    "What does morning do?" to "steps Morning",
    "morning steps" to "steps Morning",
    "stpes of morning" to "steps Morning",
    "show me the steps of work" to "steps Work",
    "what's in work" to "steps Work",
    "open morning" to "more Morning",
    "show morning" to "more Morning",

    // Add
    "add to streaks" to "add Streaks",
    "streaks add a friend" to "add Streaks",
    "add a friend to streaks" to "add Streaks",
    "add Ben to streaks" to "add Streaks",
    "Add to streak" to "add Streaks",
    "streaks add Mia" to "add Streaks",
    "add someone" to "add -",

    // Rename
    "rename morning to work" to "rename Morning > work",
    "Rename Morning to My Early Shift" to "rename Morning > My Early Shift",
    "rename wolt go online to go to work" to "rename Wolt: go online > go to work",
    "renam morning to work" to "rename Morning > work",
    "rename morning" to "rename Morning > -",
    "rename morning to “Early”." to "rename Morning > Early",

    // Delete
    "delete morning" to "delete Morning",
    "remove work" to "delete Work",
    "Delete the task morning" to "delete Morning",
    "delte morning" to "delete Morning",
    "delete" to "delete -",
    "delete everything" to "delete everything",
    "i want to delete streaks" to "delete Streaks",

    // Time
    "morning every day at 8" to "time Morning daily 8:00",
    "work mon wed 7:30" to "time Work 1,3 7:30",
    "tomorrow 9:00" to "time - once 2026-12-26 9:00",
    "in 20 minutes" to "time - once 2026-12-25 10:20",
    "every day at 8 morning" to "time Morning daily 8:00",
    "run morning every day at 8:15" to "time Morning daily 8:15",
    "Morning every day at 8pm" to "time Morning daily 20:00",
    "morning daily 8 am" to "time Morning daily 8:00",
    "work on weekdays at 7.30" to "time Work 1,2,3,4,5 7:30",
    "work mon-fri 7:30" to "time Work 1,2,3,4,5 7:30",
    "work monday to thursday at 7" to "time Work 1,2,3,4 7:00",
    "work every tuesday at 9" to "time Work 2 9:00",
    "work on Monday at 9" to "time Work once or weekly 1 9:00",
    "streaks every evening at 9" to "time Streaks daily 21:00",
    "streaks tonight at 9" to "time Streaks once 2026-12-25 21:00",
    "morning tomorrow at 9 in the morning" to "time Morning once 2026-12-26 9:00",
    "morning evry day at 8" to "time Morning daily 8:00",
    "mornin every day at 8" to "time Morning? daily 8:00",
    "work in half an hour" to "time Work once 2026-12-25 10:30",
    "work in 2 hours" to "time Work once 2026-12-25 12:00",
    "in an hour and 15 minutes" to "time - once 2026-12-25 11:15",
    "set morning to 6:45" to "time Morning 6:45",
    "morning at noon every day" to "time Morning daily 12:00",
    "work on weekends at 10" to "time Work 6,7 10:00",
    "work every day except sunday at 8" to "time Work 1,2,3,4,5,6 8:00",
    "morning every day" to "time Morning daily",
    "wolt 27 december 9:00" to "time Wolt: go online? once 2026-12-27 9:00",
    "gym every day at 8" to "time unknown(gym) daily 8:00",
    "when does morning run?" to "when Morning",
    "When?" to "when -",
    "set the time" to "when -",
    "when does it run" to "when -",
    "change time" to "when -",
    "no time" to "no time -",
    "remove the time" to "no time -",
    "schedule morning" to "when Morning",

    // Remove time
    "morning no time" to "no time Morning",
    "stop doing morning every day" to "no time Morning",
    "don't run morning anymore" to "no time Morning",
    "don’t run morning every day" to "no time Morning",
    "morning without time" to "no time Morning",
    "stop running work" to "no time Work",

    // Planned
    "what is planned" to "planned all",
    "today" to "planned 2026-12-25",
    "what's planned?" to "planned all",
    "what is planned tomorrow" to "planned 2026-12-26",
    "schedule" to "planned all",
    "what is planed" to "planned all",

    // Tokens
    "tokens" to "tokens",
    "how much is left" to "tokens",
    "how many tokens do I have left?" to "tokens",
    "tokns" to "tokens",
    "whats left" to "tokens",

    // Plans
    "plans" to "plans",
    "price" to "plans",
    "upgrade" to "plans",
    "buy more tokens" to "plans",
    "how much does it cost?" to "plans",
    "upgarde" to "plans",

    // Settings
    "settings" to "open settings",
    "language russian" to "language russian",
    "dark" to "look dark",
    "setings" to "open settings",
    "dark mode" to "look dark",
    "light theme" to "look light",
    "switch to English" to "language english",
    "speak russian" to "language russian",
    "language" to "open settings",

    // Privacy
    "what do you see" to "privacy",
    "is it safe" to "privacy",
    "Is it private?" to "privacy",
    "is this app safe?" to "privacy",
    "how private is this" to "privacy",
    "is my data safe" to "privacy",
    "Is it safe?" to "privacy",
    "do you read my messages" to "privacy",
    "what do you see?" to "privacy",
    "privacy policy" to "open privacy",

    // Pause all
    "turn off" to "pause all",
    "pause everything" to "pause all",
    "Turn off." to "pause all",
    "pause" to "pause all",
    "turn on" to "turn on",

    // Export, import
    "save my tasks" to "open save",
    "load my tasks" to "open load",
    "export" to "open save",
    "import" to "open load",
    "back up my tasks" to "open save",

    // Report
    "something is wrong" to "report",
    "report" to "report",
    "it doesn't work" to "report",
    "somthing is wrong" to "report",
    "morning doesn't work" to "broken Morning",

    // Help and small talk
    "help" to "help",
    "what can you do" to "help",
    "What can you do?" to "help",
    "hlep" to "help",
    "?" to "help",
    "are you an AI" to "ai",
    "are you a robot?" to "ai",
    "clear the chat" to "clear",
    "practice" to "open practice",
    "hi" to "greeting",

    // Answers
    "yes" to "yes",
    "ok" to "yes",
    "No." to "no",
    "cancel" to "cancel",
    "never mind" to "cancel",
    "2" to "number 2",

    // Said in other ways, collected after the parser was written
    "show me everything" to "tasks",
    "can i see my tasks" to "tasks",
    "please delete the morning task" to "delete Morning",
    "remove morning from the list" to "delete Morning",
    "run it" to "run -",
    "run it again" to "again",
    "run morning again" to "run Morning",
    "run the second one" to "run #2",
    "run morning tomorrow at 8" to "time Morning once 2026-12-26 8:00",
    "start work now" to "run Work",
    "start work in 5 minutes" to "time Work once 2026-12-25 10:05",
    "every morning at 7 run morning" to "time Morning daily 7:00",
    "next friday at 9 work" to "time Work once 2027-01-01 9:00",
    "morning mon,wed,fri 9:00" to "time Morning 1,3,5 9:00",
    "morning once a week on monday at 8" to "time Morning 1 8:00",
    "morning monday every week at 7:00" to "time Morning 1 7:00",
    "morning every week on monday and friday at 7" to "time Morning 1,5 7:00",
    "morning weekly on sunday 9:15" to "time Morning 7 9:15",
    "cancel morning" to "no time Morning",
    "turn off morning" to "no time Morning",
    "what time does morning run" to "when Morning",
    "change morning to 9:00" to "time Morning 9:00",
    "edit morning" to "more Morning",
    "more" to "more -",
    "change it" to "more -",
    "rename work to delete everything" to "rename Work > delete everything",
    "how do i add a task" to "help",
    "add one more friend" to "add -",
    "another friend for streaks" to "add Streaks",
    "is this app free" to "plans",
    "cancel my subscription" to "plans",
    "how many steps left" to "tokens",
    "do you use the internet" to "privacy",
    "can you see my screen" to "privacy",
    "what is your name" to "ai",
    "turn off dark mode" to "look light",
    "i found a bug" to "report",
    "morning stopped working" to "broken Morning",
    "it pressed the wrong button" to "broken -",
    "that was wrong" to "broken -",
    "Wrong." to "broken -",
    "not what I wanted" to "broken -",
    "that wasn't right" to "broken -",
    "good morning" to "greeting",
    "stop!!!" to "pause all",
    "yes, delete it" to "yes",
    "no, don't" to "no",
    "ok, run morning" to "run Morning",
    "what's the plan for today" to "planned 2026-12-25",
    "delete my account" to "privacy",
    "delete number 2" to "delete #2",
)

/** Every command, and what people really type. */
class EnglishPhrasesTest {
    @Test
    fun `everything people type in English is understood`() {
        val p = parser()
        val wrong = englishPhrases.mapNotNull { (text, meant) -> p.said(text).takeIf { it != meant }?.let { "$text: $it instead of $meant" } }
        assertWithMessage(wrong.joinToString("\n")).that(wrong).isEmpty()
        assertWithMessage("at least 60 phrases").that(englishPhrases.size).isAtLeast(60)
    }

    @Test
    fun `capital letters, spaces and a mark at the end change nothing`() {
        val p = parser()
        for ((text, _) in englishPhrases) {
            val plain = p.said(text)
            for (other in listOf(text.uppercase(), "  $text  ", "$text.", "$text!", "$text…")) {
                assertWithMessage(other).that(p.said(other).lowercase()).isEqualTo(plain.lowercase())
            }
        }
    }
}
