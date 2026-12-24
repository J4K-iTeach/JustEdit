<p align="center"><img src="https://raw.githubusercontent.com/J4K-iTeach/JustEdit/main/docs/justedit-logo.svg" width="120" alt="JustEdit Code Slash logo"></p>

## JustEdit V0.3.4 — Just edit. Fast, accurate, full-featured.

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

- **Save keeps your exact extension**: saving an untitled file now
  asks for the full file name first (for example `game.html` or
  `main.py`), then opens the location picker with that exact name.
  No more `game.html.txt` - previously the system picker was
  launched as plain text, so the storage provider appended `.txt`
  after whatever extension you typed. The same protection applies
  to Save As and to New File in File Station, including a rename
  safety net if a provider still appends an extension. Because the
  saved name is now really `.html`, the language switches to HTML
  and the violet Run button appears in the bottom bar
- **HTML DevTools, like a real browser**: the preview now has a
  **Preview** header with the file path, a loading progress bar,
  preview dark-mode toggle, open-in-browser for web pages, and a
  draggable floating wrench button (bottom right, with a red error
  badge) that slides up a DevTools panel - **Console** (live
  `console.log`/warning/error capture, JS error reporting,
  All/Info/Warning/Error filters, clear, copy, and a `>` prompt to
  run JavaScript expressions in the page), **Elements** (DOM tree
  snapshot), **Network** (every online request with method, status
  and timing, including fetch/XHR), **Resources** (loaded files
  with type and timing), and **Info** (title, URL, viewport,
  element/script/image counts). Everything stays on-device
- **Normal animations everywhere, no LITE feel**: every icon
  button, symbol chip, menu row and tab now presses with a smooth
  scale-and-spring, the drawer slides in, panels and the HTML
  preview fade-slide, menus pop, the Run button springs in when an
  HTML file becomes active, and the DevTools sheet slides up with
  its wrench button rotating - all short 140-300 ms motions so the
  app still feels fast
- Premium Material Symbols icons (62 fetched from Google Fonts,
  including the new DevTools wrench) and the
  hidden-until-a-new-release update download button remain

### Editor highlights

- Syntax highlighting for 26 languages, manual syntax selection,
  and shebang detection
- Search and replace with case-sensitive and regex options
- Encoding, BOM, and LF/CRLF line endings detected on open and
  preserved on save — your file is never silently rewritten
- Binary files open read-only as hex, never edited as text
- Tools: go to line, format JSON, sort/dedupe/trim lines, insert
  color and date/time, statistics, and more
- Light, dark, and follow-system themes with identical layout

### Notes

- Any file size opens: full editing up to 50 MB, Huge File Mode
  streaming viewer above that. Only device storage limits size.
  Huge mode is read-only; editing huge files is planned later
- Network use is only the optional update check (turn it off
  anytime in Settings → Updates) and online resources an HTML
  page loads when you tap Run
- Permanently signed with the JustEdit release key; the keystore is
  kept private and is never committed to this repository
- Source, issues, and documentation:
  https://github.com/J4K-iTeach/JustEdit
