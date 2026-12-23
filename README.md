# QDVC Markdown Notebook

A **quick and dirty, vibe-coded** (QDVC) notebook for folders of plain Markdown files, with a Linux desktop app and an Android app. Both open your notes where they already live and write edits straight back to the original files: there is no import step, no proprietary database and no lock-in, so one folder of notes can be kept in sync between devices with whatever tool you already use (Syncthing, Nextcloud, Git and so on).

Part of the [QDVC suite](https://github.com/qdvc-apps).

## Repository layout

| Folder | What's in it |
| --- | --- |
| [`gtk4/`](gtk4/) | The Linux desktop app: Python and PyGObject, with a GTK 3 front-end (MATE / GNOME 2-era look, the default) and a GTK 4 / libadwaita front-end (modern GNOME), sharing one GTK-free core. Also holds a sample workspace of notes for trying either app. |
| [`android/`](android/) | The Android app, labelled **MDNB** on the phone: Kotlin, Jetpack Compose and Material 3, using the Storage Access Framework to reach your folders. |
| [`ai-assistance-logs/`](ai-assistance-logs/) | Transcripts of the AI-assisted sessions behind the code (see [AI assistance](#ai-assistance) below). |

The two apps share no code: they are independent implementations of the same idea, kept in one repository so that features, docs and history live side by side. Each folder is a self-contained project with its own README, maintenance guide and `.gitignore`.

## The apps at a glance

| | Linux desktop (`gtk4/`) | Android (`android/`) |
| --- | --- | --- |
| Language and toolkit | Python 3.10+, GTK 3 or GTK 4 + libadwaita | Kotlin, Jetpack Compose, Material 3 |
| Opening notes | A folder on disk, from the command line or Ctrl+O | Any number of folders ("workspaces") through the system folder picker |
| Layout | Three panes: folder tree, note list with search, editor | Browse, View, Edit and Jump screens with a bottom bar |
| Editing | Monospace editor with Markdown highlighting, tabs, outline, read-only mode, preview, card view | Separate View and Edit modes, each with its own font and size; Markdown highlighted but never resized |
| Search | Titles and file contents | Titles and contents, from an on-device full-text index (Room, FTS4) |
| Themes | Follows the system GTK theme | Built-in light and dark themes (Everforest, Rose Pine, pure black and more) and custom fonts |
| Settings stored in | `~/.config/qdvc-markdown-notebook/` (YAML) | App-private DataStore |

## Getting started

Linux desktop, from the `gtk4/` folder (details and dependencies in [`gtk4/README.md`](gtk4/README.md)):

```bash
cd gtk4
python3 qdvc_markdown_notebook.py sample-workspace   # try it on the bundled notes
python3 qdvc_markdown_notebook.py --gtk4 ~/Notes     # GTK 4 / libadwaita front-end
scripts/build-app.sh --install                       # install to ~/.local with a menu entry and icon
python3 -m unittest discover -s tests -t .           # run the tests
```

Android, from the `android/` folder (needs a JDK 17 or newer and the Android SDK; details in [`android/README.md`](android/README.md)):

```bash
cd android
scripts/build-app.sh                                            # build the personal APK
scripts/build-app.sh --install --java-home ~/android-studio/jbr # install on your phone over Wi-Fi
```

By default the script builds the non-debuggable `personal` build, because a debug build runs interpreted on GrapheneOS; add `--debug` for the debuggable one. Or open `android/` (not the repository root) as a project in Android Studio Rabbit 2 (2026.2.2) or newer. The Android toolchain is Gradle 9.9.4, AGP 9.5.3 and Kotlin 2.4.21, the same as the other QDVC Android apps.

## Documentation

- Linux desktop: [`gtk4/README.md`](gtk4/README.md) (usage and install), [`gtk4/docs/MAINTENANCE.md`](gtk4/docs/MAINTENANCE.md) (architecture) and [`gtk4/docs/MAINTENANCE_GTK3_GTK4.md`](gtk4/docs/MAINTENANCE_GTK3_GTK4.md) (how the two front-ends map onto each other). The desktop app follows the [QDVC Python GTK app specification](https://github.com/qdvc-apps/qdvc-python-gtk-app-specification/).
- Android: [`android/README.md`](android/README.md) and [`android/docs/MAINTENANCE.md`](android/docs/MAINTENANCE.md).
- Platform gotchas met while building QDVC apps are collected in [QDVC Cursed Knowledge](https://github.com/qdvc-apps/qdvc-cursed-knowledge). Reports raised from this project go in `cursed-knowledge-reports/` before being filed there.

## AI assistance

This codebase is vibe-coded: written with substantial help from a large language model (Claude, Opus 4.8 and Opus 5.5), which the `qdvc` prefix says up front. The sessions are kept in [`ai-assistance-logs/`](ai-assistance-logs/), following the [vibe-coding recordkeeping specification](https://github.com/blairwang-online/vibecoding-recordkeeping-specification), so anyone can see how a change came about.

Log files are named `YYYY-MM-DD-claude-<PART>.md`, where `<PART>` says which app the session worked on (`GTK4` for the desktop app, `ANDROID` for the Android app); sessions on the whole repository leave the suffix off. The logs were written before the two apps were merged into this repository, so paths inside them (such as `vibe-coding/` or a root-level `README.md`) refer to the old, separate repositories and are left as they were.

AI-assisted commits start with `[AI-assisted]` and carry a `Co-authored-by:` trailer.
