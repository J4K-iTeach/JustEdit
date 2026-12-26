<div align="center">

<img src="docs/justedit-logo.svg" width="132" alt="JustEdit Code Slash logo">

# JustEdit

### Just edit. Fast, accurate, full-featured code editing for Android.

[![Version](https://img.shields.io/badge/version-V0.3.5-7C3AED)](https://github.com/J4K-iTeach/JustEdit/releases/tag/justedit-latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-14102E)](https://github.com/J4K-iTeach/JustEdit/releases/tag/justedit-latest)
[![APK size](https://img.shields.io/badge/APK-~3%20MB-22D3EE)](https://github.com/J4K-iTeach/JustEdit/releases/tag/justedit-latest)
[![License](https://img.shields.io/badge/license-MIT-7C3AED)](LICENSE)
[![Offline](https://img.shields.io/badge/no%20ads%20%C2%B7%20no%20trackers%20%C2%B7%20offline-14102E)](PRIVACY.md)

**[⬇ Download JustEdit V0.3.5](https://github.com/J4K-iTeach/JustEdit/releases/tag/justedit-latest)**

</div>

JustEdit is a lightweight yet full-featured text and code editor built
for accuracy and speed on real phones: 26-language syntax highlighting,
multiple tabs, a built-in File Station, regex search and replace,
encoding-safe saving, and Huge File Mode that opens files of
any size - MB or GB - by streaming.
No ads, no trackers — editing works fully offline and your files
never leave your device. Network use is only the optional GitHub
update check (Settings → Updates) and, when you tap Run on an HTML
file, any online resources that page itself references.

JustEdit has its own identity: the **Code Slash** logo, ink indigo
`#14102E`, violet `#7C3AED` (the same brand color in light and dark),
and cyan `#22D3EE` accents.

| | |
|---|---|
| **Version** | V0.3.5 |
| **Package** | `com.j4k.justedit` |
| **Requires** | Android 8.0 (API 26) or higher |
| **APK** | One universal APK, about 3 MB |
| **Powered by** | J4K iTeach, Inc. |

## Download and install

1. Open the [latest release](https://github.com/J4K-iTeach/JustEdit/releases/tag/justedit-latest).
2. Download **`JustEdit.apk`**.
3. Install it on your phone. Updates install over previous
   permanently signed versions.

> V0.3.5 is a **permanently signed full release** and installs over
> V0.2.0 and later. Coming from V0.1.x, uninstall the previous
> version once first; every later update installs over.

## Features

- Multiple tabs (up to 12); unsaved tabs show violet bold text and
  everything restores silently, exactly as left. Closing the last
  tab shows a clean empty state instead of spawning a duplicate
  untitled tab, and the same file never opens twice
- Word wrap that fits the screen (long code breaks at the edge),
  no keyboard auto-space/autocorrect while typing, and a readable
  status pill: `Ln 10, Col 21 • Plain Text • UTF-8 • LF • Saved`
- Syntax highlighting for 26 languages (Python, JavaScript, TypeScript,
  HTML, CSS, JSON, Java, Kotlin, PHP, C, C++, C#, Go, Rust, Shell,
  Markdown, XML, YAML, SQL, Ruby, Swift, Dart, Lua, INI/Env, Dockerfile,
  Smali) plus manual syntax selection and shebang detection
- Light, dark, and follow-system themes with identical layout
- Search and replace with case-sensitive and regex options
- **HTML Run + DevTools**: open a `.html` file (or pick HTML
  syntax) and a violet Run button appears in the bottom bar; tap it
  for a full-screen live preview of your current code, unsaved
  changes included, JavaScript on. CSS, JavaScript, images, fonts
  and linked pages **in the same folder** (including subfolders
  like `css/style.css`) load automatically, and an open tab's
  unsaved text wins over the file on disk. Hidden for every other
  language. The preview has a draggable floating wrench button
  opening a DevTools panel - Console (live log/warning/error
  capture, filters, copy, `>` JavaScript prompt), Elements (DOM
  snapshot), Network (requests with status/timing), Resources,
  and Info - plus a preview dark-mode toggle and loading bar
- **Smooth normal animations**: press-and-spring feedback on
  buttons, chips, menu rows and tabs; sliding drawer; fade-slide
  panels, search and preview; springing Run button and DevTools
  sheet. Short motions only, so it stays fast - never LITE-feeling
- Icon-only top bar, one bottom navigation bar (undo, redo, symbol
  chips, Run for HTML, search, save), anchored upper-right tools menu with accurate
  view-toggle checkmarks, physical-keyboard shortcuts (Ctrl+S/O/N/F/Z/Y/R)
- File Station: built-in file browser for a user-granted storage folder
  (breadcrumb, in-folder search, pin, rename, delete, new file/folder),
  with recent/pinned files in rounded containers in the left menu
  (capped at 5 rows with a View all panel, horizontal ••• actions
  per file) and the system picker as fallback
- Full-screen Settings, About, Help, Storage Manager, and Properties
  panels with premium Material Symbols Rounded icons by Google
  (Apache License 2.0, weight 500)
- **Update check**: the download button stays hidden and only
  appears at the very bottom of the left menu when a newer GitHub
  release exists; tap it to download. Optional, checked at most
  once an hour, and it sends no file or personal data
- Tools: go to line, insert color, insert date/time, format JSON,
  sort lines, remove duplicate lines, trim trailing spaces,
  upper/lowercase, statistics and file properties
- Settings with backup and restore to a JSON file
- **Huge File Mode**: files over 50 MB open in a streaming read-only
  viewer with no size limit - chunk-cached random access, background
  line indexing, streaming search (next/previous, wrap, cancel),
  go to line, copy line/page, and a hex viewer with go to offset for
  binary files. Only device storage limits the size

## Accuracy and safety

- Encoding (UTF-8, UTF-16LE/BE, windows-1252 fallback), BOM, and
  LF/CRLF line endings are detected on open and preserved on save
- Binary files are never edited as text; small ones open as a
  read-only hex preview, huge ones as a streaming hex viewer
- Files are accessed only through the Android Storage Access Framework:
  a folder you grant to File Station, or the system picker. JustEdit
  never requests all-files access
- Unsaved tabs are kept as private in-app drafts and restore silently
  on next launch, with no questions
- Crash logs are stored locally and can be copied from the next launch

## File sizes (honest)

- **Any file opens - MB or GB, no size limit.** Full editing works
  up to 50 MB (over 10 MB uses Large mode: word wrap and
  autocomplete off). Larger files open in Huge File Mode, a
  streaming read-only viewer: the file is never loaded into RAM,
  only visible lines are rendered, and search streams chunk by
  chunk. Editing huge files is not supported yet; viewing,
  searching, go to line/offset, and copying are.
- Huge mode detects UTF-8 and UTF-16LE/BE (BOM) text. Files in
  other encodings display with replacement characters there; open
  them in the editor (50 MB and under) for exact decoding
- No folder workspace, project-wide search, Git, FTP/SFTP, or cloud
  storage yet; these are planned for later versions
- Syntax grammars are original, lightweight TextMate grammars written
  for JustEdit. They cover comments, strings, numbers, keywords,
  types, and function names; they are not full language parsers

## Build

Requirements: JDK 17 and Gradle 9.3.1 (CI uses
`gradle/actions/setup-gradle@v4`). Android SDK platform 37.

```sh
gradle :app:assembleRelease
```

The editor engine is [Sora Editor](https://github.com/Rosemoe/sora-editor)
(`io.github.rosemoe:editor` and `language-textmate`, LGPL-2.1) with
core library desugaring enabled for Android versions below API 33.
There is no native code, so a single universal APK is produced.

### Signing

Release builds are **permanently signed only**, and the build
fails if the keystore is missing.
CI provides the permanent keystore through GitHub Secrets
(`JUSTEDIT_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
`KEY_PASSWORD`); the keystore itself is never committed to this repo.
Updates install over previous permanently-signed versions.

## Project layout

- `app/src/main/java/com/j4k/justedit/` - Java sources (single Activity,
  code-built Views, no Compose/Kotlin)
- `app/src/main/assets/textmate/` - generated grammars and themes
- `tools/gen_grammars.py` - regenerates grammars/themes
- `tools/gen_icons.py` - regenerates launcher/notification icons
- `tools/validate.py` - preflight checks (JSON, XML, references)

## License

JustEdit code is MIT licensed; see `LICENSE`. Third-party components
and their licenses are listed in `NOTICE.md`.
