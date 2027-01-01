# Truth table

Every promise in the store texts, the disclosure page, the privacy policy and the terms has a test that proves it.
`./gradlew checkTruth` reads this table: a proof is a test (`Class: name of the test`) or a check (`:app:checkManifest`).
**open** means: it isn't built, isn't tested, or a test shows that it isn't true yet. The build for Google Play fails while one line is open.

| Nr | Promise | Where it is said | Proof |
|---|---|---|---|
| 1 | No internet access | disclosure, privacy, store | `:app:checkManifest` |
| 2 | Reads the screen only while it watches or works | disclosure, privacy, store | `SleepTest: hearsAndReadsNothing` |
| 3 | Never saves passwords or one-time codes | disclosure, privacy, store | `PasswordsAcceptanceTest` (all five tests), `StepMakerTest: passwords and codes are your turn and are never written down` |
| 4 | Doesn't watch or work in bank, wallet, password and authenticator apps when it recognizes them | privacy | `RunMachineTest: a bank in front ends the run` |
| 5 | Names of buttons and typed texts are encrypted on the phone | privacy | `StolenFileTest: no name and no text can be found in any file` |
| 6 | Words around a button are kept only as numbers, encrypted with the task (whoever can open the task can still guess words, and the policy says so) | privacy | `StolenFileTest: words around a button are only numbers, even for somebody who has the key` |
| 7 | No pictures of the screen | privacy | `:checkCode` |
| 8 | Runs are kept 90 days, chat 30 days | privacy | `CleaningTest: runs go after 90 days and the chat after 30, not a moment earlier or later`, `AppGraphTest: old runs and old lines of the chat go away right after the start, and then once a day` |
| 9 | "Delete everything" deletes everything in the app | privacy | `CleaningTest: deleting everything leaves no file, no row and no key`, `AppGraphTest: after everything was deleted nothing is planned any more, and the app is as new` |
| 10 | Not in Android's cloud backup | privacy | `:app:checkManifest` (a real backup on a virtual phone wasn't tried yet) |
| 11 | The problem report has no names and texts | privacy | `ReportTest: nothing from the phone gets into it` |
| 12 | The saved file is encrypted, a lost password can't be recovered | privacy | `TaskFileTest: no name and no text can be found in the file, and none in what is thrown or told`, `TaskFileTest: without the password there is nothing` |
| 13 | Never presses buttons that pay, when it recognizes them | terms, store | `RunMachineTest: money is the user's turn, the app never presses it`, `RunMachineTest: a button that became money since the show is the user's turn too`, `SlidesTest: a slide that pays, orders, confirms, unlocks or calls is the user's, whatever a file says` |
| 14 | Stop works at any moment | terms, store | `RunMachineTest: stop at every single moment, and nothing is pressed after it` |
| 15 | Never presses emergency buttons | texts in the app | `RunMachineTest: emergency buttons end the run` |
| 16 | One step costs one token, 100 every 5 hours for free | terms, plans | `TokensTest: a new phone is full`, `TokensTest: the window starts with the first run that costs something and ends five hours later`, `TokensTest: only steps of the app cost something` |
| 17 | A task that sends, posts or calls runs at most 50 times a day | terms, plans | `RunTest: what sends something runs fifty times a day and not more` |
| 18 | The first try of a new task is free | texts in the app | `RunTest: the first try is free until it went through once` |
| 19 | A run that fails because of the app costs nothing. A run that was stopped costs the steps it did | texts in the app, store | `RunTest: every way to fail has its own words, and costs nothing`, `RunTest: a stopped run costs what was done` |
| 20 | Works only while the phone is unlocked and the screen is on | terms | `RunMachineTest: a problem before the start costs nothing and presses nothing` |
| 21 | No location, contacts, microphone or camera | privacy | `:app:checkManifest` |
| 22 | No plans and prices in the app while Google Play has no products | texts in the app | `ShopTest: nobody hears a word while nothing is for sale`, `SmallTalkTest: as long as nothing is sold, a question about the price is a question about tokens` |
| 23 | At a set time it looks which app is open and whether somebody types, only when a task is due | privacy, form for Google | `TimedTasksTest: nobody asks which app is open as long as nothing wants to start`, `TimedTasksTest: for something that was missed nobody has to look at the phone` |
| 24 | If the phone is locked at the set time, it asks after the unlock, up to 3 hours later | texts in the app, store | `TimedTasksTest: a locked phone asks after the unlock`, `TimedTasksTest: after three hours it was missed` |
| 25 | A touch on the screen pauses the run | store, form for Google | `RunMachineTest: a touch pauses, go on finishes` |
| 26 | Asks when it isn't sure | store, form for Google | `RunMachineTest: two buttons with the same name need a question, and never again after the answer` |
| 27 | No account, no ads, no analytics | store, privacy | `:app:checkLibraries`, `:app:checkManifest` |
| 28 | What is read during a run isn't saved | privacy | `StreakTest: what others wrote is read during a run, and nothing of it is kept` |
| 29 | The note about how far a run came goes away when the task ends, or with the next start | privacy | `TalkTest: a run that broke off is told once, and its note goes away`, `HowLongAcceptanceTest: nothing is left of a deleted task, not even how far its last run came` |
| 30 | The whole problem report can be read before it is sent | privacy | `ReportPageTest: what is shared is what stands on the page, whole`, `ReportPageTest: the other app gets this text and nothing else`, `ReportTest: nothing from the phone gets into it` |
| 31 | It can be turned off in the app | privacy, store | `SwitchTest: turning everything off takes one press, and it isn't the phone's fault then` |
| 32 | "Not now", going back and leaving the page aren't a yes | form for Google | `SwitchTest: not now goes back to the chat, and practice still works`, `SwitchTest: leaving the page is not a yes`, `SwitchTest: the switch alone isn't a yes either` |
| 33 | Forever has no token limit, for as long as the app exists. Plus counts for 14 days without Google Play | terms, privacy | `TokensTest: without Google Play the subscription counts for 14 days, and what was paid once stays`, `RunTest: nobody with Forever runs out` |
| 34 | Unused tokens aren't saved up | terms | `TokensTest: a new phone is full`, `TokensTest: the window starts with the first run that costs something and ends five hours later` |
| 35 | Important changes of the terms are told 30 days before | terms | `SwitchTest: new terms count from their day, and nobody accepts them before`. The day itself is set in the app (Facts, TERMS_FROM), at least 30 days after the update is out |
| 36 | Doesn't install or remove apps | form for Google | `AttackScreenTest: installing something from the store is the user's, also when it costs nothing`, `RunningGuardAcceptanceTest: installing from the store`, `InstallTest` |
| 37 | Who has the saved file and its password can load the tasks, nothing runs by itself | privacy, texts in the app | `TaskFileTest: all tasks come back, with their times switched off` |
| 38 | When not everything could be deleted, the app says so | texts in the app | `CleaningTest: it doesn't claim to have deleted what is still there` |
| 39 | A deleted task is gone from the file at once, with its times, runs and chat. Undo works from memory for ten seconds, and nothing can be read after that | app | `ManyChatsTest: whoever ends the app before undo has deleted it, and nothing of it is in any file`, `TalkTest: after a new start nobody can bring it back, and nothing says what it was called`, `TalkTest: whoever leaves, waits or deletes something else can't undo any more` |
| 40 | To know whether a press can cost money it asks Android what the shown app is allowed to do (internet, billing, calls, text messages). That list is never saved | privacy | `AppKindsTest: an app that can't go online, bill, call or send costs nothing`, `WholeTasksTest: an app that can't go online is asked about less, and never less where the page speaks of it` |
