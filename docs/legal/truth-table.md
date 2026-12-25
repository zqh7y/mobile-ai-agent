# Truth table

Every promise in the store texts, the disclosure page, the privacy policy and the terms has a test that proves it.
`./gradlew checkTruth` reads this table: a proof is a test (`Class: name of the test`) or a check (`:app:checkManifest`).
**open** means: the part of the app doesn't exist yet. The build for Google Play fails while one line is open.

| Nr | Promise | Where it is said | Proof |
|---|---|---|---|
| 1 | No internet access | disclosure, privacy, store | `:app:checkManifest` |
| 2 | Looks only while it watches or works | disclosure, privacy | `SleepTest: hearsAndReadsNothing` |
| 3 | Never saves passwords or one-time codes | disclosure, privacy | `StepMakerTest: passwords and codes are your turn and are never written down` |
| 4 | Doesn't watch or work in bank, wallet, password and authenticator apps when it recognizes them | privacy | `RunMachineTest: a bank in front ends the run` |
| 5 | Names of buttons and typed texts are encrypted on the phone | privacy | `StolenFileTest: no name and no text can be found in any file` |
| 6 | Words around a button can't be read back | privacy | `StolenFileTest: words around a button are only numbers, even for somebody who has the key` |
| 7 | No pictures of the screen | privacy | `:checkCode` |
| 8 | Runs are kept 90 days, chat 30 days | privacy | `CleaningTest: runs go after 90 days and the chat after 30, not a moment earlier or later`, `AppGraphTest: old runs and old lines of the chat go away right after the start, and then once a day` |
| 9 | "Delete everything" deletes everything | privacy | `CleaningTest: deleting everything leaves no file, no row and no key`, `AppGraphTest: after everything was deleted nothing is planned any more, and the app is as new` |
| 10 | Not in Android's cloud backup | privacy | `:app:checkManifest` |
| 11 | The problem report has no names and texts | privacy | `ReportTest: nothing from the phone gets into it` |
| 12 | The saved file is encrypted, a lost password can't be recovered | privacy | `TaskFileTest: no name and no text can be found in the file, and none in what is thrown or told`, `TaskFileTest: without the password there is nothing` |
| 13 | Never presses buttons that pay, when it recognizes them | terms, store | `RunMachineTest: money is the user's turn, the app never presses it`, `RunMachineTest: a button that became money since the show is the user's turn too` |
| 14 | Stop works at any moment | terms, store | `RunMachineTest: stop at every single moment, and nothing is pressed after it` |
| 15 | Never presses emergency buttons | texts in the app | `RunMachineTest: emergency buttons end the run` |
| 16 | One step costs one token, 100 every 5 hours for free | terms, plans | `TokensTest: a new phone is full`, `TokensTest: the window starts with the first run that costs something and ends five hours later`, `TokensTest: only steps of the app cost something` |
| 17 | A task that sends, posts or calls runs at most 50 times a day | terms, plans | `RunTest: what sends something runs fifty times a day and not more` |
| 18 | The first try of a new task is free | texts in the app | `RunTest: the first try is free until it went through once` |
| 19 | Failed runs cost nothing | texts in the app | `RunTest: every way to fail has its own words, and costs nothing` |
| 20 | Works only while the phone is unlocked and the screen is on | terms | `RunMachineTest: a problem before the start costs nothing and presses nothing` |
| 21 | No location, contacts, microphone or camera | privacy | `:app:checkManifest` |
| 22 | No plans and prices in the app while Google Play has no products | texts in the app | `ShopTest: nobody hears a word while nothing is for sale`, `SmallTalkTest: as long as nothing is sold, a question about the price is a question about tokens` |
