# The small net

It answers one question: *which thing on this page is the button from the show?* It doesn't talk, write or decide what to do.
It looks at numbers only, never at pictures, and it knows no app and no word by name. That is why it also works in apps
nobody has ever tried.

## What it sees

Every thing on the page is compared with the button that was pressed in the show. That gives 113 numbers per thing:

- how alike the names, ids, neighbours and headlines are, by whole words and by three letters in a row
- what the name and the id mean, in the languages the app knows ("Save" and "Speichern"), and if the numbers in them are the same
- what stands beside it, on which side, and how rare that is on this page
- where both lie on the page and in the tree, in which list and row, how big they are, what kind of thing they are
- how many others have the same name, id or shape, in the show and today
- how much better this one fits than the best of the others
- how alike the two pages are

`Likeness.kt` and `Sights.kt` in [core/brain](../core/brain/src/main/kotlin/com/zqh7y/showonce/brain/eye) make these numbers.

## What it is

Three layers, 113 → 48 → 24 → 1, about 6,700 weights, 27 KB. Each thing gets a score, and "none of them" always has the score
0. A softmax over all of them says how sure it is. The frame of a button and the word on it count as one. `Eye.kt` runs it in the
app in plain Kotlin, without any library.

## When it may press

Fixed rules come first. The net is only asked where they don't know, only for harmless steps, and only once per step. It has to
be at least 95% sure, and the rules can still say no: another name, another number, something lying on top, two things with the
same name, or two that differ only in a number. It never sends anything to a person, and it never pays.

Where the rules say no, the page is the right one and the net is at least 80% sure, the app doesn't press. It points at the thing
and asks "Is it this one?", so nobody has to look for it alone.

## How good it is

Measured in apps it hasn't learned from: four times it learns from three quarters of 83 apps and is asked about the rest,
121,487 examples. "Gone" are those where the button isn't on the page any more.

| At least this sure | It finds the button | It picks a wrong one | Wrong when it is gone |
|---|---|---|---|
| 50% | 91.1% | 0.96% | 2.28% |
| 80% (points at it) | 89.2% | 0.45% | 1.07% |
| 90% | 87.3% | 0.26% | 0.58% |
| **95%** (presses it) | **84.5%** | **0.18%** | **0.34%** |
| 97% | 81.6% | 0.13% | 0.24% |

Only where the rules don't know, it finds 68.7% at 95%, and 0.19% are wrong. All these wrong ones are before the rules had
their say.

Why 95%: a wrong press is worse than a question, and the worst moment is when the right button isn't on the page at all. 95% is
about the lowest limit at which it then takes another one in less than 0.3% of the cases.

The version before this one saw 61 numbers and pressed from 90% on. Both were made without the same 42 apps and asked about the
same 60,559 examples of these apps:

| | Before, at 90% | Now, at 95% |
|---|---|---|
| Finds the button | 74.3% | 82.1% |
| Picks a wrong one | 0.69% | 0.17% |
| Wrong when the button isn't on the page | 0.30% | 0.14% |
| Wrong when the button was taken away | 2.38% | 0.44% |
| Wrong when it is called something else today | 1.43% | 0.97% |
| Wrong presses left after the rules, where only the net knew | 37 | 8 |

These examples are harder than those of the first version, so the older, higher numbers can't be compared with these. And the
pages are changed on purpose, often more than in real life: none of this says how many tasks work on a phone.

When it says 93%, it is right in 93 of 100 cases, and with 86% in 86 of 100, again in apps it doesn't know and only where the
rules don't know. Right after learning it is a little too sure of itself. `--judge` finds out by how much and puts that right.

What did help: a button that is gone counts three times as much as one that is still there, and a number that stands alone
("24:28" in the show, "04:48" today) is never taught as the same thing. The rules don't take it for the same either.

What was tried and didn't help in unknown apps, so it isn't here: a bigger net, three nets that vote, a layer
that looks at the whole page at once (the strongest of every sign, and attention), and giving hard examples more weight.

## Training

1. `Examples.kt` reads recorded pages of test apps and makes the examples. It takes a button, goes to the same page on "another
   day" and changes it the way apps change: a new version with other ids, another language, no names at all, a banner on top,
   other news in the list, rows that are new, gone or in another order, another screen size, two buttons that changed places, the
   button gone and another one in its place. Where nobody could say which one it is, nothing is learned.
2. `train.py` trains the net with numpy and writes the file for the app. A minute on a laptop is enough, and three with `--judge`.

```bash
python3 ai/train.py examples.bin core/brain/src/main/resources/showonce/eye.bin --judge
```

The recordings come from open-source apps on emulators. Nothing from a user's phone is in them. They are too big for this
repository.
