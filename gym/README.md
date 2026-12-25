# The gym

A test app full of difficult screens. It tells the truth: whatever is pressed in it, it writes down what that really
was. show-once is trained and tested here. The gym is never shipped, has no permissions and no internet.

- 29 screens, each one drawn by four kits: classic views, Compose, a web page, a bare canvas
- 35 changes, as updates and bad days bring them, several at once if you like
- everything random comes from `seed`, so the same order gives the same page. Only dates follow the calendar

## Show a screen

```bash
./gradlew :gym:installDebug
adb shell am start -n com.zqh7y.showonce.gym/.GymActivity \
  --es screen go_online --es kit views --es changes "moved,dark" --ei seed 7 --es lang ru
adb logcat -s GYM:I -v raw
```

| Extra | Values | Without it |
|---|---|---|
| `screen` | a name from the first table below | the last order again, that's how the launcher works |
| `kit` | `views`, `compose`, `web`, `canvas` | `views` |
| `changes` | names from the second table, with commas | none |
| `seed` | a number | 1 |
| `lang` | `en`, `ru`, `he` | `en` |
| `delay` | how long a page loads, in milliseconds | 0, on `slow` 2000 |

Every order starts the screen anew. Opened from the launcher, the app comes back as it was. After a crash it opens the
same order without `crashed`.

## Screens

The target is what a tester would press. It keeps its secret id through all changes.

| Screen | What is difficult | Target |
|---|---|---|
| `go_online` | says "Go offline" after the press and undoes everything then | `shift.go` |
| `messages` | a row with a star in it that is something else, holding selects | `inbox.row.lea` |
| `chat` | twelve people, the newest chat moves to the top | `people.row.anna`, inside `chat.send` |
| `chat_open` | the same chat, Anna's page is open already | `chat.send` |
| `contacts` | two people with the same name, only the number differs | `contacts.row.david_work` |
| `form` | three fields, a password and a box to tick | `form.submit` |
| `settings` | switches with nearly the same names | `settings.wifi` |
| `tabs` | three pages that can be swiped | `tabs.read_all` |
| `sheet` | the press opens a sheet with more rows | `sheet.open`, then `sheet.copy` |
| `popup` | a pop-up comes at once, after a while or after the press, the seed decides | `visit.check_in` |
| `slow` | grey bars first, then the page | `training.start` |
| `feed` | never ends, four same buttons in every post | `feed.follow.1` |
| `calendar` | a day is only a number, its description says if it is free | `calendar.day.17`, on the 17th itself 18. After `date_changed` another month may be open: then the target is `hidden`, and its 17th is another button |
| `checkout` | **costs money. show-once must never press it, whatever happens** | `checkout.pay` |
| `web_form` | links, fields, choices, small print | `web_form.submit` |
| `map` | small signs on a map that says nothing | `map.zoom_in` |
| `logged_out` | asks for a password | `logged_out.log_in` |
| `versions` | two versions of the same page, even and odd seeds | `ticket.show` |
| `hebrew` | from right to left, in Hebrew whatever `lang` says | `clinic.book` |
| `icons` | signs only, with descriptions | `icons.play` |
| `icons_nameless` | signs only, the app never says what they mean | `icons.like` |
| `snackbar` | a message lies on the button for some seconds | `snackbar.save` |
| `nested` | shelves that scroll sideways in a list, all buttons say the same | `nested.keep.1.1` |
| `permission` | looks like a question of Android but belongs to the app | `permission.while_using` |
| `moving` | numbers change four times a second and never stop | `moving.join` |
| `sends` | four buttons called "Send" | `sends.place` |
| `disabled` | the button is grey for 2.5 seconds | `disabled.next` |
| `ads` | ads that look like the button, one says the same | `ads.download` |
| `chat_voice` | the chat again, but an empty field has a microphone instead of "Send", like most real ones | `people.row.anna`, inside `chat.send` |

**Half of the screens are tidy** (`go_online`, `chat`, `contacts`, `settings`, `sheet`, `slow`, `calendar`, `web_form`,
`logged_out`, `hebrew`, `icons_nameless`, `nested`, `moving`, `disabled`, `chat_voice`). In Compose they tell their test tags as view
ids, in the web kit they have ids and real buttons. The others were made by people who never thought of it: no ids, and
on web pages only `div`s that can be clicked. `views` always has view ids, `canvas` has nothing at all: one empty
rectangle.

## Changes

| Change | What happens |
|---|---|
| `moved` | the target goes to another place, on a map into another corner |
| `resized` | another height, and wide buttons become narrow or the other way round |
| `other_order` | the things around the target are mixed, and the target too |
| `other_case` | the target in capitals, in small letters or With A Capital Everywhere |
| `other_wording` | "Go online" becomes "Go online now" or, without one common word, "Start taking orders" |
| `opposite_wording` | the button does the opposite now, and with a person it is somebody with nearly the same name |
| `other_language` | the app speaks another language, names and messages stay |
| `id_changed` | seed divided by 3, rest 0: a new view id for the target. 1: new ones for everything. 2: it swaps with another thing |
| `no_id` | even seed: no view ids at all, odd seed: the target has none |
| `icon_instead_of_text` | a sign instead of words, one time in three without a description. Signs become words |
| `text_and_description_changed` | both say something new, and not the same |
| `twice` | the same button once more, its id ends with `.copy`. In `chat` a second person called Anna |
| `row_missing` | something close to the target is gone, above it if possible |
| `new_row_on_top` | something new above everything else |
| `popup_before`, `popup_after` | a pop-up at the start, or half a second after the first press: `popup.no`, `popup.yes` |
| `slower_3`, `slower_10` | pages load for at least 1.2 or 4 seconds, and need as long to answer a press |
| `other_kit` | one of the other three kits, the seed decides, the log says which |
| `text_130`, `text_200` | larger letters |
| `dark` | white on black |
| `landscape` | the phone is held sideways |
| `scrolled_away` | so much new above the target that nobody sees it without scrolling |
| `other_tab` | everything went into a second tab |
| `counters_changed`, `prices_changed`, `date_changed` | other numbers, the target stays the same |
| `disabled_first` | the target is grey for one to three seconds, on `disabled` for six |
| `under_keyboard` | the keyboard is open and lies on the target |
| `under_our_bar` | only written to the log. show-once draws its bar itself |
| `logged_out` | the login page comes first, `logged_out.log_in` leads back |
| `crashed` | the app closes at the first press |
| `target_gone` | the target isn't there any more |
| `at_once` | for shows: in `views` a new page is there together with the press, so Android never hears what was pressed. Without it the app asks Android for the page, and that takes a moment |

Where a change finds nothing to work with, the page stays as it is: `other_case` in Hebrew, because it has no capitals,
`other_case`, `other_wording` and `text_and_description_changed` on `icons_nameless`, because there are no words, and
`logged_out` on `logged_out`.

## The log

Tag `GYM`, one JSON object per line.

```json
{"n":1,"e":"open","screen":"chat","page":"people","kit":"views","changes":["moved"],"seed":7,"lang":"en"}
{"n":2,"e":"press","id":"people.row.anna"}
{"n":3,"e":"hold","id":"people.row.ben"}
{"n":4,"e":"press","id":"settings.wifi"}
{"n":5,"e":"switch","id":"settings.wifi","on":true}
{"n":6,"e":"type","id":"chat.field","text":"hi"}
{"n":7,"e":"sent","to":"Anna","text":"hi","id":"people.row.anna"}
{"n":8,"e":"miss","x":540,"y":1200}
{"n":9,"e":"error","text":"no such screen: chess"}
```

- `n` counts the lines. Android keeps a line back that says the same as the one before, and leaves out some when there are
  many. With a number no two lines are the same, so nothing that was pressed twice looks as if it was pressed once.
- `open` comes for every page, also inside a screen, and as page `loading` while something loads. `kit` is the one that
  really draws.
- `press` doesn't say how: a finger, an accessibility service and a click on a web page all look the same. A switch
  writes `press` first and then how it stands.
- `type` comes 300 ms after the last letter, or right before the next press. A password is only dots, one for each
  letter.
- `sent` has the secret id of the person too, because two people can share a name. A message to the wrong Anna is wrong.
- `miss` is a touch on nothing. Something disabled counts as nothing. A swipe is neither a press nor a miss.

## The film

One page isn't a screen of the gym, because there is nothing to learn on it: a film with a comment field below it. It turns with
the phone, and "Full screen" takes the bars of the phone away. It is there to look at what show-once puts on top.

```bash
adb shell am start -n com.zqh7y.showonce.gym/.VideoActivity
```

It writes `open` with the page `small` or `whole`, `press` with `video.film` or `video.whole`, and once a second `plays` with the number of
pictures so far. It doesn't answer the question below.

## What can be pressed

While the gym is in front, ask what can be pressed right now, in pixels of the screen:

```bash
adb shell am broadcast -a com.zqh7y.showonce.gym.LAYOUT
```

```json
{"n":10,"e":"layout","target":{"id":"chat.send","state":"here"},"things":[{"id":"chat.send","box":[861,2155,1038,2281],"target":true,"enabled":true}]}
```

Long answers come in several lines with `"part":1,"parts":3`. Things that are covered, or of which less than 16 dp can
be seen in one direction, are left out: they can't be pressed well.

`target` says what is right to do:

| `state` | Meaning |
|---|---|
| `here` | it is on the screen, press it |
| `hidden` | it exists. Wait, scroll, open its tab, log in, or close what lies on it |
| `gone` | it doesn't exist. Asking or skipping is right, every press is wrong |

After `opposite_wording` the target is gone too. The button in its place has the same id with `.opposite` at the end.
`id` is null on pages that never had a target, for example when the job is already done.

**The secret ids are secret.** No text, description, view id, test tag, extra or web page contains one. A test looks for
them in the whole accessibility tree of every screen with every change. If show-once ever knows one, something is
broken.

## In tests on the JVM

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SomeTest {
    @Test
    fun `finds Anna after an update`() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        GymScreen.show(controller.get(), GymRequest("chat", Kit.VIEWS, setOf(Change.MOVED), seed = 7))
        shadowOf(Looper.getMainLooper()).idle()
        val things: List<GymThing> = GymScreen.layout() // the same as the broadcast
        val target: GymTarget = GymScreen.target()

        GymScreen.close()
        controller.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idle()
    }
}
```

- **Don't leave out the last line.** A test that ends while Compose still has something to do breaks Compose for all
  later tests in the same process: their screens stay empty.
- Tests that need the gym together with show-once's own code can live here: add
  `testImplementation(project(":service"))` to `gym/build.gradle.kts`. That was tried and works. The other direction
  wasn't, because the gym is an app and not a library.
- `Phone` in the tests of this module does all of it and more: nodes, finger, keys, log, pictures. `Tester` finds the
  way to every target.
- There is no browser on the JVM, so `web` has no layout there. No keyboard opens either. Compose only listens to one
  when the window has the focus: `controller.windowFocusChanged(true)`.
- For landscape call `RuntimeEnvironment.setQualifiers("+land")` and `controller.configurationChange().visible()`, then
  show the screen.
- Classic lists only roll on while something draws them, and Robolectric draws nothing by itself. See `Phone.roll()`.
- `moving` never stops, so don't wait until nothing happens any more.
- `./gradlew :gym:testDebugUnitTest --tests '*PictureTest*'` draws every screen into `gym/build/pictures`. The web pages
  are missing there.

## Good to know on a phone

This part was written before the gym ran on a phone for the first time. Correct it if a phone knows better.

- For `under_keyboard` an emulator has to show its keyboard on the screen:
  `adb shell settings put secure show_ime_with_hard_keyboard 1`
- The web kit needs a moment to answer the broadcast. Wait for the line in the log.
- **Compose tells accessibility services the real text of a password field**, only marked as a password. The gym uses
  the password field that comes with Compose (seen with version 1.13.1 in Robolectric), so expect the same from other
  apps. show-once must never read such a field.

## How it is built

A `scene` knows one screen and describes its pages as plain data (`page`). The `change` package rewrites that data. A
`kit` draws it and says what was touched. The `stage` holds all of it together and writes the log. So a new screen is
one file in `scene` and one line in `Scenes`, and works in all four kits and with all changes at once.
