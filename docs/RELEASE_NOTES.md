<p align="center"><img src="https://raw.githubusercontent.com/J4K-iTeach/JustEdit/main/docs/justedit-logo.svg" width="120" alt="JustEdit Code Slash logo"></p>

## JustEdit V0.3.0 — Just edit. Fast, accurate, full-featured.

A lightweight code editor for Android with 26-language syntax
highlighting, multiple tabs, a built-in File Station, regex search
and replace, and encoding-safe saving. No ads, no trackers, fully
offline. **Powered by J4K iTeach, Inc.**

### Download

- **`JustEdit.apk`** — one universal APK, about 3 MB
- Requires **Android 8.0 (API 26)** or higher
- **Permanently signed full release**
- Installs over V0.2.0; coming from V0.1.x, uninstall the previous
  version once first

### What's new

**Huge File Mode - open any file, MB or GB, no size limit:**

- Files over 50 MB now open in a streaming read-only viewer instead
  of being refused. The file is never loaded into RAM: bounded chunk
  cache, only visible lines rendered, background line indexing
- Streaming search with next/previous, wrap-around, case toggle,
  progress, and cancel - works even before indexing finishes
- Go to line, long-press to copy a line, copy page, font size
  controls, line-number gutter, fling scrolling, horizontal scroll
  for long lines
- Binary huge files open as a hex viewer (offset gutter, ASCII
  column) with go to offset and raw-byte search
- UTF-8 and UTF-16LE/BE (BOM) detected; CRLF handled
- Full editing stays as before up to 50 MB (Large mode over 10 MB)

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
- Permanently signed with the JustEdit release key; the keystore is
  kept private and is never committed to this repository
- Source, issues, and documentation:
  https://github.com/J4K-iTeach/JustEdit
