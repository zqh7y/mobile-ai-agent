# Do It For Me

An Android app that learns a small task by watching you do it once. After that it does the task for you.

Press "Show something new", do the task in your usual apps, press the red dot. Next time you type its name in the chat,
tap it in the list, or give it a time of day, and the phone repeats what you did.

<p>
  <img src="app/src/test/pictures/chat-home-4.en-light.png" width="240" alt="The chat with four saved tasks">
  <img src="app/src/test/pictures/chat-name.en-light.png" width="240" alt="A new task gets its name">
  <img src="app/src/test/pictures/chat-q-date.en-light.png" width="240" alt="The app asks about a date">
</p>

## How it works

The app runs as an Android accessibility service. While you show a task, it remembers which buttons you pressed and what
was around them. When it repeats the task, it looks for the same buttons again, even if the page has changed in the
meantime. If it isn't sure, it asks you.

All of this is done by fixed rules on the phone. There is no server and no language model behind it.

Some limits are built in and can't be switched off:

- The app has no internet permission, so it can't send your data to anyone.
- When it recognizes a button that pays or buys something, it stops and leaves the press to you.
- Passwords and one-time codes don't belong in a task. The app leaves them out when it recognizes them.
- It stays out of banking, wallet and password apps when it recognizes them.
- A message goes to each person once per run, never twice.

## Status

In development, not released yet. It needs Android 8 or newer and speaks English and Russian.

The benchmark changes pages the way app updates do: buttons move, texts change, pop-ups appear. Out of 1,728 cases the app
found the right button in 95.4% and asked in the other 4.6%. It never pressed a wrong one. But it has learned from these
pages, so don't read that as a promise. On pages it had never seen it pressed the wrong button in 19 of 1,728 cases, and with
new kinds of pages in 43 of 2,160. Both are repaired. A third set stays unseen until the end. All tables are in
[docs/bench](docs/bench).

So far it has only been tested on emulators with Android 11, 13 and 16, not on real phones. After "Stop" nothing was pressed
any more in 150 tries.

Known problems, being worked on:

- In about a quarter of the test days on Android 13 the app stopped and asked where it could have gone on.
- If the last press of a task isn't understood, the app doesn't say so yet. Look at the steps before you save it.
- A touch right after a task has started may not pause it.

So please don't use it for anything important yet.

## Build

You need JDK 21 and the Android SDK.

```bash
./gradlew :app:assembleDebug   # the app, in app/build/outputs/apk/debug
./gradlew verify               # all checks and tests
```

Emulator tests, signing and the checksums of the libraries are described in [docs/building.md](docs/building.md).

## Modules

| Module | What it does |
|---|---|
| `app` | chat, pages, settings, planned tasks |
| `service` | accessibility service: watches, presses, draws the frame and the Stop button |
| `core/brain` | finds the button and decides whether to press, wait or ask |
| `core/chat` | understands what you type and decides what to answer |
| `core/tokens` | counts steps and works out when a planned task is due |
| `core/model`, `core/pen` | shared types, colours and hand-drawn lines |
| `data` | encrypted storage and task files |
| `billing` | Google Play purchases |
| `gym` | practice app with difficult screens, used by the tests |
| `bench`, `e2e` | benchmark for the brain, tests on an emulator |

## More

- [Privacy policy](docs/legal/privacy.en.md) (draft)
- [Reporting a security problem](SECURITY.md)
- [Changes](CHANGELOG.md)

## License

All rights reserved, see [LICENSE](LICENSE). You're welcome to read the code. Please ask before you use it.
