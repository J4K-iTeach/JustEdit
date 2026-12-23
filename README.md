# JustEdit

A fast, stable text and code editor for Android.

**Version:** 0.1.1 (V0.1.1)
**Package:** `com.j4k.justedit`
**Powered by J4K iTeach, Inc.**

JustEdit has its own identity: ink indigo `#14102E`, violet `#7C3AED`
(the same brand color in light and dark), and cyan `#22D3EE` accents,
with the Code Slash logo. No ads, no trackers, works fully offline.
Your files never leave your device.

## Features

- Multiple tabs (up to 12); unsaved tabs show violet bold text and
  everything restores silently, exactly as left
- Syntax highlighting for 26 languages (Python, JavaScript, TypeScript,
  HTML, CSS, JSON, Java, Kotlin, PHP, C, C++, C#, Go, Rust, Shell,
  Markdown, XML, YAML, SQL, Ruby, Swift, Dart, Lua, INI/Env, Dockerfile,
  Smali) plus manual syntax selection and shebang detection
- Light, dark, and follow-system themes with identical layout
- Search and replace with case-sensitive and regex options
- Icon-only top bar, one bottom navigation bar (undo, redo, symbol
  chips, search, save), anchored upper-right tools menu with accurate
  view-toggle checkmarks, physical-keyboard shortcuts (Ctrl+S/O/N/F/Z/Y)
- File Station: built-in file browser for a user-granted storage folder
  (breadcrumb, in-folder search, pin, rename, delete, new file/folder),
  with recent/pinned files and the system picker as fallback
- Full-screen Settings, About, Help, Storage Manager, and Properties
  panels with original vector icons
- Tools: go to line, insert color, insert date/time, format JSON,
  sort lines, remove duplicate lines, trim trailing spaces,
  upper/lowercase, statistics and file properties
- Settings with backup and restore to a JSON file

## Accuracy and safety

- Encoding (UTF-8, UTF-16LE/BE, windows-1252 fallback), BOM, and
  LF/CRLF line endings are detected on open and preserved on save
- Binary files are never edited as text; they open as a read-only
  hex preview (first 256 KB)
- Files are accessed only through the Android Storage Access Framework:
  a folder you grant to File Station, or the system picker. JustEdit
  never requests all-files access
- Unsaved tabs are kept as private in-app drafts and restore silently
  on next launch, with no questions
- Crash logs are stored locally and can be copied from the next launch

## Limits in V0.1 (honest)

- Files up to 50 MB can be opened. Files over 10 MB use Large mode:
  word wrap and autocomplete are disabled so editing stays responsive
- No folder workspace, project-wide search, Git, FTP/SFTP, or cloud
  storage yet; these are planned for later versions
- Syntax grammars are original, lightweight TextMate grammars written
  for JustEdit. They cover comments, strings, numbers, keywords,
  types, and function names; they are not full language parsers

## Build

Requirements: JDK 17 and Gradle 9.3.1 (CI uses
`gradle/actions/setup-gradle@v4`). Android SDK platform 35.

```sh
gradle :app:assembleRelease
```

The editor engine is [Sora Editor](https://github.com/Rosemoe/sora-editor)
(`io.github.rosemoe:editor` and `language-textmate`, LGPL-2.1) with
core library desugaring enabled for Android versions below API 33.
There is no native code, so a single universal APK is produced.

### Signing

The first builds are **debug-signed** unless CI secrets provide a
permanent keystore (`JUSTEDIT_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`). A permanent keystore must be set before
public release so updates install over previous versions. Switching
from the debug signature to the permanent signature requires
uninstalling the debug-signed build once.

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
