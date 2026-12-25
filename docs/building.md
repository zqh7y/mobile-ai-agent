# Building

You need JDK 21 and the Android SDK with platform 37.2 and build tools 36. Android Studio brings the SDK. Java has to be in
the `PATH` or in `JAVA_HOME`, and `local.properties` has to say where the SDK is (Android Studio writes it when you open the project).
On Windows, clone into a short path without spaces, for example `C:\dev\show-once`.

| Command | What it does |
|---|---|
| `./gradlew :app:assembleDebug` | builds the app |
| `./gradlew verify` | formatting, project rules, unit tests, pictures, lint, benchmark, size |
| `./gradlew format` | formats all Kotlin files |
| `./gradlew :app:recordRoborazziDebug` | draws the pictures of the pages again after a change to the design |
| `./gradlew benchFull` | full benchmark, writes the table to `docs/bench` |
| `./gradlew e2eShort` | tests on a running emulator, with the practice app from `gym` |
| `./gradlew phoneTest --tests "StopTest n=50"` | one test class on a running emulator, results in `build/phone` |
| `./gradlew e2eFull` | the same with many more cases, takes hours |

Emulator tests never touch a real phone, even if one is connected.

## Emulator on Windows

If the emulator is very slow, turn on *Windows Hypervisor Platform*: press the Windows key, type "Windows features", open
**Turn Windows features on or off**, tick it and restart. `emulator -accel-check` tells you whether it works.

## Libraries

`gradle/verification-metadata.xml` holds the checksum of every file Gradle downloads. If a file was swapped, the build
stops. After adding or updating a library:

1. Run `./gradlew --write-verification-metadata sha256 verify`.
2. Look at the diff. Only the library you changed and what it needs should be in it.
3. Add its licence to `config/libraries.txt`.

`tools/find-holes.ps1` checks all libraries for known security holes at osv.dev.

## Release

1. Fill in `config/owner.properties`, but don't commit it. The release build stops while something is missing there.
2. Run `tools/make-upload-key.ps1` once. It creates the upload key outside of the project.
3. Run `tools/build-for-play.ps1`. It runs all checks and builds the signed bundle for Google Play.

The name of the app is in `app/src/main/res/values/name.xml` and nowhere else.
