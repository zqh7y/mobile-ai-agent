# The small net

It answers one question: *which thing on this page is the button from the show?* It doesn't talk, write or decide what to do.
It looks at numbers only, never at pictures, and it knows no app and no word by name. That is why it also works in apps
nobody has ever tried.

## What it sees

Every thing on the page is compared with the button that was pressed in the show. That gives 61 numbers per thing:

- how alike the names, ids, neighbours and headlines are
- where both lie on the page, how big they are, what kind of thing they are
- how much better this one fits than the best of the others
- how alike the two pages are

`Likeness.kt` and `Sights.kt` in [core/brain](../core/brain/src/main/kotlin/com/zqh7y/showonce/brain/eye) make these numbers.

## What it is

Three layers, 61 → 48 → 24 → 1, about 4,200 weights, 16.7 KB. Each thing gets a score, and "none of them" always has the score
0. A softmax over all of them says how sure it is. `Eye.kt` runs it in the app in plain Kotlin, without any library.

## When it may press

Fixed rules come first. The net is only asked where they don't know, only for harmless steps, and only once per step. It has to
be at least 90% sure, and the rules can still say no: another name, another number, something lying on top, two things with the
same name. It never sends anything to a person, and it never pays.

## How good it is

Measured in apps it hasn't learned from: four times it learns from three quarters of 83 apps and is asked about the rest.

| At least this sure | It finds the button | It picks a wrong one |
|---|---|---|
| 50% | 97.1% | 3.85% |
| 80% | 94.5% | 2.28% |
| **90%** (used) | **90.9%** | **1.63%** |
| 95% | 86.0% | 1.22% |

Only where the rules don't know, it finds 79.3% at 90%. The wrong ones are before the rules had their say. The pages for this are
changed on purpose, often harder than in real life, so these numbers don't say how many tasks work on a phone.

## Training

1. `Examples.kt` reads recorded pages of test apps and makes the examples. It takes a button, goes to the same page on "another
   day" and changes it: other ids, another language, a banner on top, two buttons that changed places, the button gone and
   another one in its place.
2. `train.py` trains the net with numpy and writes the file for the app. A minute on a laptop is enough.

```bash
python3 ai/train.py examples.bin core/brain/src/main/resources/showonce/eye.bin --judge
```

The recordings come from open-source apps on emulators. Nothing from a user's phone is in them. They are too big for this
repository.
