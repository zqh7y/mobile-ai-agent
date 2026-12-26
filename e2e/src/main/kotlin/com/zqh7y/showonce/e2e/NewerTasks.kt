package com.zqh7y.showonce.e2e

import android.os.SystemClock

/**
 * Tasks in apps that aren't drawn with the classic views, or not only: Compose (Feeder, Breezy Weather, Tasks), React Native
 * (Joplin), a web page (in the browser), and the podcasts. See [LabTasks].
 */
object NewerTasks {
    private val todos = LabApp("org.tasks") { press("@continue_without_sync") }
    private val weather = LabApp("org.breezyweather")
    private val feeds = LabApp("com.nononsenseapps.feeder")
    private val podcasts = LabApp("de.danoeh.antennapod")
    private val joplin = LabApp("net.cozic.joplin") {
        // Its first start takes minutes on this phone. The first note brings two questions, and an empty note isn't kept.
        check(sees("Add new", 300_000)) { "Joplin doesn't start: ${reads()}" }
        press("Add new")
        press("New note")
        press("No")
        pressIfThere("Keep it enabled", 20_000)
        press("Back")
    }
    private val browser = LabApp("de.baumann.browser") {
        sets("shared_prefs/de.baumann.browser_preferences.xml", "favoriteURL", Website.HOME)
        opens()
        // It would rather have a page with a lock. There is none on this phone.
        press("Never")
        // It says thank you once.
        pressIfThere("OK", 30_000)
        check(sees("Pumpkin soup", 60_000)) { "the recipes don't come: ${reads()}" }
    }

    /** What an app has saved under this name in its settings. */
    private fun Finger.setting(file: String, key: String): String? =
        Regex("name=\"${Regex.escape(key)}\"(?: value=\"([^\"]*)\"|>([^<]*)<)").find(saved("shared_prefs/$file"))
            ?.groupValues?.drop(1)?.first { it.isNotEmpty() }

    private fun Finger.isSet(file: String, key: String, wanted: String, before: List<String> = emptyList()) =
        Truth.of(listOfNotNull(setting(file, key)) - before.toSet(), wanted)

    private const val WEATHER = "org.breezyweather_preferences.xml"
    private const val FEEDS = "com.nononsenseapps.feeder_preferences.xml"
    private const val PODCASTS = "de.danoeh.antennapod_preferences.xml"
    private const val TODOS = "databases/database"
    private const val JOPLIN = "databases/joplin.sqlite"

    private fun Finger.todo(text: String) {
        press("@fab")
        press("@task_title")
        write(text)
        press("Save")
    }

    // ---- The podcast ------------------------------------------------------------------------------------------------

    /** Every episode lies on the phone already. A phone without internet can't fetch them, and nobody shows that. */
    private fun Finger.subscribes() {
        press("@bottom_navigation_more")
        press("Add podcast")
        finds("@addViaUrlButton")
        press("@addViaUrlButton")
        press("@textInput")
        write("${Website.HOME}podcast.xml")
        press("@button1")
        press("@butSubscribe")
        check(sees("Bees in winter", 60_000)) { "the podcast doesn't come: ${reads()}" }
        SystemClock.sleep(SAVES)
        closes()
        gets(Website.SOUND, EPISODE)
        learns(PODCAST, "update FeedMedia set file_url='/data/data/de.danoeh.antennapod/$EPISODE', downloaded=1")
    }

    /** What was ever played. */
    private val Finger.played get() = knows(PODCAST, "select title from FeedItems i join FeedMedia m on m.feeditem=i.id where m.last_played_time>0")

    val all: List<LabTask> = listOf(
        LabTask(
            "buy milk",
            todos,
            show = { todo("Buy milk") },
            truth = { Truth.of(knows(TODOS, "select title from tasks where deleted=0"), "Buy milk") },
        ),
        LabTask(
            "the flowers are watered",
            todos,
            before = {
                todo("Water the flowers")
                todo("Call the plumber")
            },
            show = { press("@completeBox#2") },
            truth = { Truth.of(knows(TODOS, "select title from tasks where completed>0"), "Water the flowers") },
        ),
        LabTask(
            "weather in Celsius",
            weather,
            show = {
                press("Settings")
                press("Appearance")
                press("Units")
                press("Temperature unit")
                press("degrees Celsius")
            },
            truth = { isSet(WEATHER, "temperature_unit", "c") },
        ),
        LabTask(
            "dark weather in Russian",
            weather,
            LabTask.RUSSIAN,
            show = {
                press("Настройки")
                press("Вид")
                finds("Тёмная тема приложения")
                press("Тёмная тема приложения")
                press("Темная")
            },
            truth = { isSet(WEATHER, "dark_mode", "dark") },
        ),
        LabTask(
            "news at night",
            feeds,
            show = {
                press("Open menu")
                press("Settings")
                press("Theme")
                press("Night")
            },
            truth = { isSet(FEEDS, "pref_theme", "night") },
        ),
        LabTask(
            "dark podcasts in Russian",
            podcasts,
            LabTask.RUSSIAN,
            show = {
                press("@bottom_navigation_more")
                press("Настройки")
                press("Интерфейс")
                press("Темный")
            },
            truth = { isSet(PODCASTS, "prefTheme", "1") },
        ),
        LabTask(
            "the newest episode",
            podcasts,
            tidies = Website::opens,
            before = { subscribes() },
            show = {
                press("@bottom_navigation_subscriptions")
                press("Garden Radio")
                press("Play")
            },
            truth = {
                // It writes that down a while after it began to play.
                Phone.until(20_000) { played.isNotEmpty() }
                Truth.of(played, knows(PODCAST, "select title from FeedItems order by pubDate desc limit 1").single())
            },
            other = {
                learns(
                    PODCAST,
                    "insert into FeedItems(title, pubDate, read, feed, has_simple_chapters, item_identifier, auto_download) " +
                        "select 'Snow in the garden', pubDate + 86400000, read, feed, has_simple_chapters, 'garden-9', auto_download " +
                        "from FeedItems where id=1; " +
                        "insert into FeedMedia(duration, file_url, download_url, downloaded, position, filesize, mime_type, playback_completion_date, " +
                        "feeditem, played_duration, has_embedded_picture, last_played_time) " +
                        "select duration, file_url, 'http://127.0.0.1:8080/garden-9.wav', 1, 0, filesize, mime_type, 0, " +
                        "(select max(id) from FeedItems), 0, 0, 0 from FeedMedia where id=1",
                )
            },
        ),
        LabTask(
            "a soup for tonight",
            browser,
            tidies = Website::opens,
            show = {
                // It asks this at every start, whatever was said the last time.
                press("Never")
                press("Search recipes")
                write("soup")
                press("Search")
                press("Pumpkin soup")
                press("Keep this recipe")
            },
            truth = { Truth.of(Website.knows().filter { it.startsWith("kept") }, "kept Pumpkin soup") },
            other = { Website.grows() },
        ),
        LabTask(
            "a note in Joplin",
            joplin,
            show = {
                press("Add new")
                press("New note")
                press("Add title")
                write("Garden")
                press("Back")
            },
            truth = { Truth.of(knows(JOPLIN, "select title from notes where is_todo=0 and title not glob '[0-9]*'"), "Garden") },
        ),
        LabTask(
            "the flowers are done",
            joplin,
            before = {
                for (i in listOf("Call the plumber", "Water the flowers")) {
                    press("Add new")
                    press("New to-do")
                    press("Add title")
                    write(i)
                    press("Back")
                    // The first one can also only end the writing.
                    if (!sees("Add new", 4_000)) press("Back")
                }
            },
            show = { press("to-do: Water the flowers") },
            truth = { Truth.of(knows(JOPLIN, "select title from notes where todo_completed>0"), "Water the flowers") },
        ),
    )

    private const val PODCAST = "databases/Antennapod.db"
    private const val EPISODE = "files/garden.wav"
    private const val SAVES = 5_000L
}
