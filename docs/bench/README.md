# How the brain is measured

`./gradlew benchFull` writes `<date>-brain.md`. The short part, `benchShort`, runs in every `verify`. In both, one wrong press in any set is a red build.

| Set | What it is |
|---|---|
| holdout | 30% of the page types, chosen once by name. At least 95% right. It was opened on 25 December 2026 and its mistakes were repaired, so it is a test now and no longer an exam |
| fresh pages | written later without knowing the brain. Opened too, the same is true for them |
| evil set | pages made to fool the brain. At least 85% right. The first cases (up to commit a19e9f6) were written from the requirements and not from the code, as the note in `EvilSet.kt` says. The later ones came together with repairs of the brain (commits 787137e, e5371f4, e55e5a1, 96f6e73), so they are no outside opinion |
| over time | the page changes while the brain looks: 3 and 10 times slower, a pop-up later or in the last moment, an app that crashes. **The table of 25 December is wrong:** it counts every question as right. The right thing was pressed in 468 of 930 cases, 462 times it asked, 0 wrong. New numbers follow |
| real apps | pages collected on a virtual phone, `bench/pages/*.jsonl.gz`. 30% of the pages are kept for the exam. **None are collected yet** |
| third set | closed. `./gradlew :bench:run --args='third open'` opens it, once, at the end of phase 3. The first result is written down and never overwritten |

"Dark" from spec 13.2 has no cases: a dark page has the same things with the same names and places, and the brain sees no colours. It is tested on the virtual phone.

`./gradlew benchTune` writes `<date>-tune.md`. A better setting is only taken over when `benchFull` stays at 0 wrong.
