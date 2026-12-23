# MDNB (QDVC Markdown Notebook for Android)

MDNB is a native Android app for opening folders of Markdown notes and viewing or
editing them, built with Kotlin and Jetpack Compose (Material 3).

Your notes stay where they are. You point the app at real folders on your
device through Android's system folder picker, and edits are written straight
back to the original `.md` / `.markdown` files — nothing is copied or locked
away in the app.

## Features

- **Workspaces** — open any number of device folders and browse their structure.
- **All notes & full-text search** — find any note across a workspace by title
  or contents, backed by a fast on-device index.
- **View & Edit** — read-only and editable views of a note, each with its own
  font and text size. Markdown is syntax-highlighted, never resized.
- **Jump** — quickly switch between all your open notes.
- **Haptic feedback** — short vibrations confirm taps that change the screen,
  with a firmer one when you commit or discard something. They follow your
  phone's own touch-feedback setting, and the app asks for no permissions.
- **Themes & fonts** — light/dark colour themes: Amber by default, with
  amber accents to match the app icon, plus Regular, Everforest, Rose Pine and an
  OLED pure-black. Also device fonts and custom font files.

## Requirements

- Android Studio Rabbit 2 (2026.2.2) or newer, to open the project
- Android SDK 34 and SDK Build Tools 36; minimum device API 26 (Android 8.0)
- A full JDK 17 or newer (with `javac`), such as Android Studio's bundled one

Toolchain: Gradle 9.9.4, Android Gradle Plugin 9.5.3 (with its built-in Kotlin
support, so there is no separate `kotlin-android` plugin), Kotlin 2.4.21
(pinned through the Compose compiler plugin), KSP 2.3.14 and Room 2.8.5, the
same as the other QDVC Android apps.

## Build & run

From this `android/` folder:

```sh
scripts/build-app.sh                   # build the personal APK
scripts/build-app.sh --install         # build, install on your phone over Wi-Fi, and open it
scripts/build-app.sh --install --debug # the debuggable build, only when you need the debugger
```

**Which build lands on the phone.** By default the script builds the
`personal` build type: the release code, not debuggable, signed with this
computer's automatic debug key (`~/.android/debug.keystore`, which the Android
Gradle Plugin creates by itself). That's deliberate. On GrapheneOS a debuggable
build runs interpreted, because the Android runtime gives debuggable apps no
ahead-of-time code and GrapheneOS turns the JIT off, so a debug build there is
noticeably slower than the app really is (Cursed Knowledge:
[On GrapheneOS, debug builds run interpreted](https://github.com/qdvc-apps/qdvc-cursed-knowledge/blob/357ac016271a2340edfcb3c25102f00296fa9cdc/reports/processed/2026-12-23-android-build-debug-builds-run-interpreted-on-grapheneos.md)).
Because both builds use the same key, either installs over the other and keeps
the app's settings. The key belongs to the computer: installing from a second
computer fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE` unless you copy
`~/.android/debug.keystore` across. In Android Studio, pick `personal` in the
**Build Variants** panel for the same build (the debugger can't attach to it).

After opening the app, the script checks it's still running a few seconds
later. If it isn't, it prints the phone's crash log (cleared just before
launch), since an app that crashes while starting simply closes, with nothing
on the phone to say why. With `--debug` on a phone whose JIT is off, it warns
that the build will run interpreted there.

`--install` uses wireless debugging (Android 11 or later). The first time, it
walks you through pairing: on the phone, turn on Settings > Developer options >
Wireless debugging, tap "Pair device with pairing code", and type the code the
script asks for. After that, the phone is found on the network by itself
whenever wireless debugging is on and both are on the same Wi-Fi. Reinstalling
keeps the app's settings, its list of workspace folders and your custom fonts.
See `scripts/build-app.sh --help` for the other options (`--debug`, `--serial`
for a USB phone or emulator, `--java-home`, `--pair`, `--no-launch`, `--clean`).
The script finds the Android SDK and a JDK 17 or later (a full JDK with
`javac`, not just a Java runtime): `JAVA_HOME` if that is one, otherwise
Android Studio's bundled JDK, otherwise the newest JDK installed. To choose
one yourself, pass `--java-home`; it takes priority over `JAVA_HOME`, and a
folder that isn't a JDK 17+ is refused with the reason rather than replaced:

```sh
scripts/build-app.sh --install --java-home ~/android-studio/jbr
```

It runs on macOS and Linux (including macOS's bash 3.2). Without the script,
`./gradlew assemblePersonal` (APK in `app/build/outputs/apk/personal/`) or
`./gradlew assembleDebug` (APK in `app/build/outputs/apk/debug/`) still work.
The script is shared with the other QDVC Android apps and should stay identical
to theirs apart from the app name, app ID and reinstall warning, so update
every copy together.

## Documentation

Maintaining or extending the code? See [`docs/MAINTENANCE.md`](docs/MAINTENANCE.md)
for the architecture, the design decisions behind the trickier parts, and where
to make common changes.

This app lives in the `android/` folder of the QDVC Markdown Notebook
repository, next to the Linux desktop app in [`../gtk4/`](../gtk4/). The AI
assistance logs behind it are in [`../ai-assistance-logs/`](../ai-assistance-logs/).
