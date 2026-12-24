# Chinese Writing

An Android app for learning to write Chinese characters by hand, with a pen on a tablet or a finger on a phone.
Made for Hunain Siddiqui, a university friend.

![A character with its stroke order, meaning, parts and words on a tablet](docs/screenshots/tablet-character.png)

| | | | |
| --- | --- | --- | --- |
| ![Start screen](docs/screenshots/phone-learn-new.png) | ![Character page](docs/screenshots/phone-character.png) | ![A corrected mistake](docs/screenshots/phone-practice-hint.png) | ![Tracing in the dark theme](docs/screenshots/phone-practice-dark.png) |

![Squared paper with a text to copy, in the dark theme](docs/screenshots/tablet-pad-dark.png)

## What it does

- **Teaches stroke order.** Animations for 9,574 simplified and traditional characters, stroke by stroke.
- **Checks your writing.** Every stroke is compared with the model, and mistakes are explained: wrong order,
  wrong direction, too short. Trace a character, follow its outline, or write it from memory.
- **Is made for pens.** Pressure, palm rejection, hover preview, the eraser end and the side button all work.
- **Brings characters back** just before you would forget them, with the
  [FSRS](https://github.com/open-spaced-repetition) scheduler.
- **Has courses** for absolute beginners, HSK 3.0 (2026 word list) and HSK 2.0.
- **Finds characters** by pinyin, by English meaning, or by drawing them, in any stroke order.
- **Gives you squared paper** for writing freely, with your own text to copy.
- **Works offline**, without an account, ads or tracking. Progress can be saved to a file and
  restored.
- **Backs up by itself**, if you like, to a folder you choose, and **merges progress** from two devices.
- **Listens.** The settings have a form for feedback, which is sent with your own email app.
- **Adapts** to phones, tablets, split screen, and the light or dark theme of the device.

It needs Android 8.0 or later. To install it, open `chinese-writing.apk` from the
[latest release](https://github.com/Andrics/ChineseWriting/releases/latest) on your device.

## Building

You need JDK 21 and the Android SDK. Open the project in Android Studio, or run:

```sh
./gradlew :app:installDebug              # build and install on a connected device
./gradlew test                           # unit and screen tests
./gradlew :app:connectedDebugAndroidTest # pen tests, on a device or emulator
./gradlew -PjvmOnly test                 # core and language tests only, without the Android SDK
```

The screen tests save screenshots to `app/build/screenshots`.

CI runs only the checks that a change needs, and publishes a new version only when the app changed.
[`tools/ci_changes.sh`](tools/ci_changes.sh) lists the files that don't affect the app. Any other file gets
every check.

### Signing

Android only updates an app with a build that was signed with the same key. CI signs what it publishes with a
permanent key from two repository secrets, `SIGNING_KEY` and `SIGNING_PASSWORD`. Without them, and in local
builds, the app has the debug key of the machine that built it. To change from one key to another, save a backup
in the settings, uninstall the app, install the new one and load the backup.

[`tools/create_signing_key.ps1`](tools/create_signing_key.ps1) makes the key on Windows and guides you through
storing it. Keep a copy of the key and its password somewhere safe, and never put them into the repository.

## How it is organized

| Module | What is in it |
| --- | --- |
| `core` | Everything that is the same for any script: stroke matching, practice sessions, review scheduling with FSRS, progress, handwriting search. Plain Kotlin. |
| `languages/chinese` | Everything that is specific to Chinese: data files, dictionary, pinyin search, courses. Plain Kotlin. |
| `app` | The Android app: screens, navigation, pen input, settings. |

### Adding a language

The app knows languages only through the
[`WritingSystem`](core/src/main/kotlin/io/github/andrics/chinesewriting/core/model/WritingSystem.kt) interface.

1. Add a module under `languages/` that implements it, with stroke data converted to `Glyph`s.
2. Add it to the list in [`AppContainer`](app/src/main/kotlin/io/github/andrics/chinesewriting/AppContainer.kt).
   Progress is already stored per writing system. What is missing is a screen to switch between them.

### Rebuilding the Chinese data

`tools/build_chinese_data.py` makes the data files from their sources. It needs only Python.

## Licenses

Stroke data, dictionary and word lists come from open projects with licenses of their own. See
[THIRD_PARTY.md](THIRD_PARTY.md).
