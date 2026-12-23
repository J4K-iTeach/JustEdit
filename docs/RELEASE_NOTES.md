<p align="center"><img src="https://raw.githubusercontent.com/J4K-iTeach/JustEdit/main/docs/justedit-logo.svg" width="120" alt="JustEdit Code Slash logo"></p>

## JustEdit V0.2.0 — Just edit. Fast, accurate, full-featured.

A lightweight code editor for Android with 26-language syntax
highlighting, multiple tabs, a built-in File Station, regex search
and replace, and encoding-safe saving. No ads, no trackers, fully
offline. **Powered by J4K iTeach, Inc.**

### Download

- **`JustEdit.apk`** — one universal APK, about 3 MB
- Requires **Android 8.0 (API 26)** or higher
- **Permanently signed full release**
- Coming from V0.1.x? Uninstall the previous version once, then
  install V0.2.0; every later update installs over

### What's new

Big interface and system update based on first phone testing:

- **Icon-only top bar** — File, Edit, and Tools are icons, with
  original vector icons everywhere: menus, drawer, panels, File Station
- **Tools menu at the upper right**, directly under the three-dots
  button, with accurate checkmarks for Word wrap, Line numbers,
  Read only, and Show whitespace
- **One bottom navigation bar only** — undo, redo, symbol chips,
  search, save; file status moved to the top subtitle
- **File Station** — built-in file browser for your granted storage
  folder: breadcrumb, in-folder search, pin, rename, delete,
  new file and new folder; the system picker remains as fallback
- **Full-screen panels** — Settings, About, Help & shortcuts,
  Storage Manager, and Properties are full-screen containers,
  not floating dialogs
- **Storage Manager** — folder access, drafts, recent/pinned files,
  cache, and settings backup/restore in one place
- **Silent restore** — tabs and unsaved drafts come back exactly as
  left, with no restore questions and no exit confirmation
- **Normal text sizes**, a smaller app icon, and no dot on unsaved
  tabs (violet bold instead)

### Editor highlights

- Syntax highlighting for 26 languages, manual syntax selection,
  and shebang detection
- Search and replace with case-sensitive and regex options
- Encoding, BOM, and LF/CRLF line endings detected on open and
  preserved on save — your file is never silently rewritten
- Binary files open as a read-only hex preview, never edited as text
- Tools: go to line, format JSON, sort/dedupe/trim lines, insert
  color and date/time, statistics, and more
- Light, dark, and follow-system themes with identical layout

### Notes

- Files up to 50 MB open; files over 10 MB use Large mode
  (word wrap and autocomplete off) to stay responsive
- Permanently signed with the JustEdit release key; the keystore is
  kept private and is never committed to this repository
- Source, issues, and documentation:
  https://github.com/J4K-iTeach/JustEdit
