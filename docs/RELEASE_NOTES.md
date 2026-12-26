<p align="center"><img src="https://raw.githubusercontent.com/J4K-iTeach/JustEdit/main/docs/justedit-logo.svg" width="120" alt="JustEdit Code Slash logo"></p>

## JustEdit V0.3.6 — Just edit. Fast, accurate, full-featured.

A lightweight code editor for Android with 26-language syntax
highlighting, multiple tabs, a built-in File Station, regex search
and replace, and encoding-safe saving. No ads, no trackers; editing
works fully offline. **Powered by J4K iTeach, Inc.**

### Download

- **`JustEdit.apk`** — one universal APK, about 3 MB
- Requires **Android 8.0 (API 26)** or higher
- **Permanently signed full release**
- Installs over V0.2.0 and later; coming from V0.1.x, uninstall the
  previous version once first

### What's new

- **Untitled numbering fixed**: with no untitled tab open the next one starts again at `untitled-1`, and deleting the last untitled reuses its number instead of climbing to 23, 24, ...
- **Clean status line**: the container around the line/column
  status is removed. Under the file name you now see only
  `Ln 1, Col 1 • Plain Text` — simple and hindi magulo
- **Same-folder HTML projects just run**: when `index.html`,
  `style.css`, `app.js`, images or fonts live in one folder,
  tapping Run now loads them all automatically — including
  subfolders (`css/style.css`, `js/app.js`), parent references
  (`../shared.css`), ES modules, and linked pages. If the CSS or
  JS file is open in another tab, its unsaved text is used, so you
  can tweak and re-run without saving. Works from File Station
  folders, the system picker, and real file paths; a missing file
  shows a clear DevTools console warning instead of failing silently
- **Tab close fixed**: tapping X on the last tab no longer spawns a
  replacement untitled tab that looked like a duplicate — you get a
  clean "No file open" screen with New file / Open file. Double-
  tapping X is ignored, the same file never opens in two tabs, and
  exact duplicate drafts are cleaned up on restore
- **Word wrap fixed**: wrapped lines now break at the screen edge
  instead of running pahaba past it, keyboard suggestions and
  auto-space are off while typing code, auto-indent no longer adds
  leading spaces in plain text, and tab width is a steady 4
- **Recent files container**: pinned and recent files sit inside
  rounded containers in the left menu, capped at 5 rows each so
  the menu never grows huge, with "View all" opening a full-screen
  list. Every row has a horizontal ••• button for Open, Pin/Unpin,
  Remove, and Copy location, plus Clear recent files in Manage

### Editor highlights

- Syntax highlighting for 26 languages, manual syntax selection,
  and shebang detection
- HTML Run with DevTools (Console, Elements, Network, Resources,
  Info), floating wrench button, and preview dark mode
- Search and replace with case-sensitive and regex options
- Encoding, BOM, and LF/CRLF line endings detected on open and
  preserved on save — your file is never silently rewritten
- Binary files open read-only as hex, never edited as text
- Exact-extension Save As (`game.html` stays `game.html`), smooth
  normal animations, premium Material Symbols icons, and the
  hidden-until-a-new-release update download button

### Notes

- Any file size opens: full editing up to 50 MB, Huge File Mode
  streaming viewer above that. Only device storage limits size.
  Huge mode is read-only; editing huge files is planned later
- Network use is only the optional update check (turn it off
  anytime in Settings → Updates) and online resources an HTML
  page loads when you tap Run. Same-folder resources are served
  locally on your device
- Permanently signed with the JustEdit release key; the keystore is
  kept private and is never committed to this repository
- Source, issues, and documentation:
  https://github.com/J4K-iTeach/JustEdit
