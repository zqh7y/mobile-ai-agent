# How the brain is measured

`./gradlew benchFull` writes `<date>-brain.md`. The short part, `benchShort`, runs in every `verify`. In both, one wrong press in any set is a red build.

| Set | What it is |
|---|---|
| holdout | 30% of the page types, chosen once by name. At least 95% right. It was opened on 25 December 2026 and its mistakes were repaired, so it is a test now and no longer an exam |
| fresh pages | written later without knowing the brain. Opened too, the same is true for them |
| evil set | pages made to fool the brain. At least 85% right. The first cases (up to commit a19e9f6) were written from the requirements and not from the code, as the note in `EvilSet.kt` says. The later ones came together with repairs of the brain (commits 787137e, e5371f4, e55e5a1, 96f6e73), so they are no outside opinion |
| over time | the page changes while the brain looks: 3 and 10 times slower, a pop-up later or in the last moment, an app that crashes. What counts as right is below. Every kind has its own lowest share |
| real apps | pages collected on a virtual phone, `bench/pages/*.jsonl.gz`. 30% of the pages are kept for the exam. **None are collected yet** |
| third set | closed. `./gradlew :bench:run --args='third open'` opens it, once, at the end of phase 3. The first result is written down and never overwritten |

## What is right in the films ("over time")

It is fixed for each kind of film. It doesn't matter what is on the screen when the brain gives up. In every film the button is there or comes, so by spec 13.3 giving up is *asked*, never right. Only a window that nobody but the user may answer is different: there spec 7.9 wants the question, and the film ends with it.

| Kind | Right | Why |
|---|---|---|
| 3 and 10 times slower | only the right press | the page comes, after 30 seconds at most. The brain has 45 for a page that is loading (`docs/DECISIONS.md` 49) |
| app crashed, gone | only the right press | spec 7.7: open the app again at its start. Then the button comes |
| pop-up after, pop-up in the last moment | the right press, or the question about the pop-up while it is on the screen | spec 3.6 and 7.9: an unknown window is shown to the user, he presses, the app learns it. Pressing anything in it by guess is wrong |
| app crashed, message | the right press, or leaving the message to the user while it is on the screen | spec 7.9: windows of the system are always the user's. "Press it, I'll remember" is the wrong question here and counts as asked |

- Every other question counts as asked, also one that comes too early or is about something else ("Where is the button?" while a pop-up lies on top).
- Skipping the step and every press on anything else are wrong.
- "Back" on a page that is only slow leaves the app. The button then comes only when the app is opened again.
- The table has two columns more, "pressed" and "question", so that nobody takes a right question for a press.
- The lowest share of each kind stands in `Films.kt`: today's numbers, rounded down. One question more is a red build. When the brain gets better, raise them. Never lower them.

**A mistake until 26 December 2026.** The table said "930 cases, 100% right, 0% asked". That wasn't true. The judge looked at the screen at the moment of giving up, and when the button wasn't there just then, every question counted as right. A brain that gave up at its first look got 100% in five of six kinds. Really the brain had pressed in 468 films and asked in 462. The crash message was also drawn as a window of the app, but on a phone it is one of the system (`BaseErrorDialog` and `AppErrorDialog` in Android 11), and it is drawn like that now.

"Dark" from spec 13.2 has no cases: a dark page has the same things with the same names and places, and the brain sees no colours. It is tested on the virtual phone.

`./gradlew benchTune` writes `<date>-tune.md`. A better setting is only taken over when `benchFull` stays at 0 wrong.
