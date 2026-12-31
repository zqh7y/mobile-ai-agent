# The real app lab (25 and 26 December 2026)

Everyday tasks in real, free apps. Each one is shown once with a finger and then run on five "days".

**Where:** virtual phones on GitHub with hardware help, Android 11, 1080 x 2400, 4 GB. No accounts, only made-up people. The first
rounds on 25 December ran on a phone without hardware help and very slow, that's where "slow" in the table below comes from.

**How it is played** (`e2e/.../LabTest.kt`, tasks in `LabTasks.kt` and `NewerTasks.kt`):

- `gradlew lab` fetches the apps from F-Droid. Versions and checksums are fixed in `config/lab-apps.txt`.
- The app is led to its first page once. After that it is put back to this moment before every show and every day.
- Day 1: right after the show. Day 2: the app was closed. Day 3: other things in it. Day 4: dark, letters at 130%. Day 5: a day later.
- Whether it worked is read from what the app itself has saved (its database, its settings, its files), never from what ours says.
- "wrong" means: it pressed something that nobody showed, or twice, or the app has saved something else.
- When our app says "I missed that one" during the show, the show begins again, at most three times. The table says how often.
- The finger waits until our app has read the thing it wants to press, at most 20 seconds, because on a normal phone the page is read long
  before anybody presses. Before 20:02 UTC it didn't wait, or only for the first page.

## What the apps are built with

Looked up in the files of the apps, not guessed.

| App | Version | Built with |
|---|---|---|
| Clock (com.best.deskclock) | 2.41 | classic views |
| uHabits (org.isoron.uhabits) | 2.3.2 | classic views, the table of days is painted as one picture |
| Markor (net.gsantner.markor) | 2026.10.0 | classic views, preview as a web page |
| AntennaPod (de.danoeh.antennapod) | 3.13.0 | classic views, notes as a web page |
| Fossify Clock | 1.6.0 | classic views, single parts in Compose |
| Fossify Contacts | 1.6.0 | classic views, single parts in Compose |
| Fossify File Manager | 1.6.5 | classic views, single parts in Compose |
| Fossify Messages | 1.10.3 | classic views, single parts in Compose |
| Fossify Notes | 1.7.0 | classic views, single parts in Compose |
| Fossify Calendar | 1.12.2 | classic views, single parts in Compose |
| Tasks (org.tasks) | 15.14.2 | Compose, the list itself in classic views |
| Feeder (com.nononsenseapps.feeder) | 2.26.0 | Compose |
| Breezy Weather (org.breezyweather) | 6.2.3 | Compose |
| Joplin (net.cozic.joplin) | 3.7.14 | React Native, the editor is a web page |
| FOSS Browser (de.baumann.browser) | 25.2 | classic views around a web page |

Flutter is missing: the free apps built with it only come for processors this phone doesn't have.

Before the evening round the apps were translated ahead of time (`cmd package compile`), as real phones do it after an app was installed.
Fossify Notes then opened in 8 seconds instead of 17.

## Results

26 December, commit 75cb8c3, Android 11: **30 tasks in 15 apps, 150 days, 144 right (96.0%), 6 asked, 0 wrong.** 19 tasks in
English, 9 in Russian, 2 in Hebrew. The goal is 90% and 0 wrong. A third task in Hebrew is still missing.

| Round | Days | Right | Asked or not done | Wrong |
|---|---|---|---|---|
| Android 13, first round | 100 | 51 | 38 | 11 |
| Android 11, after the repairs | 105 | 93 | 10 | 2 |
| Android 11, commit e4fd45f | 115 | 110 | 5 | 0 |
| Android 11, commit 75cb8c3 | 150 | 144 | 6 | 0 |

One rule of the count changed on the way: when the app types the same text into the same field twice in a row and the field ends up right,
that is no longer "pressed twice". The two wrong ones of the second round were this case.

## What went wrong, and why

The recordings lie in the scratch folder of this session (`lab/found/<name>/`, each with a `why.txt`), not in the repository.
"Slow" means: a normal phone would see it less often. It counts as failed all the same.

| What happened | Why | Whose fault | Repaired | Recording |
|---|---|---|---|---|
| Tasks, "buy milk": the text "Buy milk" is missing in the task, nobody was told. The run pressed "Create new task" and "Save" and said it was done, but Tasks had saved nothing. 5 of 5 days | A complete look at the page (46 parts) was replaced by a later one that was cut off after 1.5 s (11 parts, without the field). Text for a field we don't know is dropped in silence | our app, slow | no | `typed-text-lost-in-compose` |
| Fossify Notes, "new note": the press on the plus is missing, nobody was told. The run stops at the text and asks. 5 of 5 days | The app reported the press 2.7 s after the finger. Later than 2.5 s it is dropped in silence | our app, slow | no | `late-press-silently-lost` |
| Fossify Notes: "What did you press?" offers only "Search", which is wrong | The first look at the page was cut off after 3 parts. For 12 s it wasn't read again, because nothing changed | our app, slow | no | `new-note-lost` |
| Fossify Clock: presses on the tabs and on the alarm switch are told as missed, 8 times in 9 shows ("alarm on the weekend": 2 more in 3) | The clock ticks, so the page changes between the last look and the finger. Then a press only counts when the words are still the same. But a switch already says its new word, "on", while the look says "off". A race that a quick phone can lose, too | our app | no | `switch-on-a-ticking-page`, `alarm-lost` |
| Fossify Messages: a swipe on a list that is still loading is asked about like a press ("Start a conversation"?) | The button for the empty list goes away when the list comes | our app | no | `swipe-on-a-loading-page` |
| Fossify Messages: "I missed that one" although all steps were learned | The text field was pressed before the page had been read. The text that follows explains the press, but that isn't used | our app and the test, slow | test only | `missed-although-nothing-is-missing` |
| Breezy Weather: the run pressed "Add a new location" | The test answered the question "What did you press?" for the wrong press | test | yes | `test-answered-the-wrong-question` |
| Fossify Messages, "on my way", day 3: it asked before the first press | The page said "No stored conversations" for 10 s, then the list came, still without rows. It asked with that very look, although it would have waited 45 s: "there is nothing to scroll" was noted on the page without a list and still counted when the list came. For one of several friends the same line would leave the friend out | our app, slow | no | `asks-while-the-list-comes` |
| Breezy Weather, "weather in Celsius": four menu items one after the other are learned as a group, "For Appearance, Units, Temperature unit and degrees Celsius:" with nothing after it. The runs were right | Two lists without an id count as the same list, so going deeper into a menu looks like the same step for four friends | our app | no | `menu-items-taken-for-friends` |
| Feeder, "news at night": the press on "Open menu" is told as missed at the first show | Feeder (Compose) doesn't tell Android what was pressed, and the menu covers the whole page. After this the app remembers it and puts its glass on. The test forgot that between two shows | nobody, and the test | test only | `menu-that-opens-over-itself` |
| Feeder again: still missed in the second and third show | The glass was ordered at once, but came onto the page 7 to 10 s later. The finger waits for it now. Our app shows by nothing that a press would be lost until then | our app and the test, slow | test only | `menu-that-opens-over-itself/again` |
| Fossify Notes, "bread is in the basket": it learned "you press Bread yourself", because of money, and asks on 5 of 5 days | The list is called "Покупки" (Shopping). That heading alone makes every press on the page a payment, although there is no price, no card and no word of paying | our app | no | `shopping-list-taken-for-paying` |
| Fossify Notes, "milk on the list", days 3 and 4: the last press ("OK") did nothing, also not the second time with a finger, and the run said it was done | "Nothing happened, but the next button is here already, so go on." The last step has no next one, and then the answer is always yes | our app | no | `done-although-the-last-press-did-nothing` |
| The same task: the Hebrew word is missing in the task | The test exchanged the text of the field, and Android tells nobody about that. No keyboard does it. It pastes now | test | yes | the same |
| The same task, days 1, 2 and 5: it asked at the first press | Fossify Notes opened another note than the day before | the app that was used; asking was right | - | the same |
| Loop Habits, "a new habit": "Yes or No" is told as missed at the first show | The app closes that page before Android tells about the press. "I missed that one" was right, and at the second show the glass was there | nobody | - | - |
| The web page, "a soup for tonight": the test broke three times | The browser warns about a page without a lock at every start, and our small website didn't understand a button without fields | test | yes | - |
| The phone died twice (21:47 and about 23:05) and took a play with it | The machine ran out of memory while big builds were running | the machine | - | - |
| The web page, "a soup for tonight": it can't even start, 5 of 5 days, "not installed" | For a moment no app had a window, only we had. That look without a name was taken for an app, and the task begins with "Open (nothing)" | our app, slow | no | `opens-an-app-without-a-name` |
| Joplin, "a note in Joplin": the step is called by one strange letter instead of "Add new" | The picture on the button is a letter of an icon font, and a text counts more than the description. Nothing was pressed wrongly | our app | no | `icon-letter-instead-of-its-name` |
| The same task: our test called the right press a wrong one | It compared "Add new" with that letter | test | yes | the same |
| Fossify Contacts, "Gina is a favourite", day 4 (bigger letters): it asked because of a pop-up | The middle of her row lies under the round "Dialpad" button of the same page. The rest of the row was free | our app | no | `row-under-a-round-button` |
| The same day: it leafed through "Favorites" and "Groups" before | The list was still without rows, so it looked for something to scroll and took the page that moves sideways | our app, slow | no | the same |
| Joplin, "the flowers are done", 5 of 5 days, commit e4fd45f: it said "done" and had ticked nothing | What is ticked moves to the end of the list. The box that moved up to its place was taken for the pressed one, so the task said "turn off" | our app | yes | `ticked-moves-away` |
| The same task, 5 of 5 days, commit 75cb8c3: it asked which box | The box is only named by its description, and the last check before the press didn't look at descriptions of switches | our app | yes, not seen on a phone yet | the same |
| AntennaPod, "the newest episode", day 3: it asked | The row is only named by a day, "Dec 21", and stood elsewhere. Nobody can know if this day or the newest one was meant | right as it is | no need | |
| AntennaPod, "the newest episode", day 3, 30 December, commit 1769da0: it played the episode of the show, though a newer one stood above it | Since that morning a day at the start of a row was passed over when other words stood beside it, and "1.4 MB" was taken for such words. So every row had the same name | our app | yes, seen on Android 16 and 17 with commit a0b15aa | `how big a file is doesn't say which one it is` |
| Messages, "hey" to five friends, 30 December, commit 1769da0, Android 16: on two of 12 days it asked if the first message went out | The page was full of the same "hey", and the app keeps an empty line below the newest one. So one more "hey" wasn't noticed | our app | yes, seen on Android 16 with commit a0b15aa | `an empty line below the newest message` |
| Fossify Notes, "milk on the list": couldn't be shown, three times | In Hebrew the title and the page below it belong to two different notes. The app does that itself | the app Notes | the task was taken out, "dentist in Hebrew" came instead | |
| Joplin, "the flowers are done", 5 of 5 days, commit 21d457f: ticked, and then it asked whether it worked | It looked at the box that had moved up to the old place | our app | yes, not seen on a phone yet | `a box with a name of its own moved away` |
| uHabits "watered today", Contacts "Dana is a favourite": couldn't be shown | The finger of the test didn't find the button | test | no | |

The column "Repaired" was written on 25 December. On 26 December all tasks above it were right on five of five days, except the ones in
the last lines.
