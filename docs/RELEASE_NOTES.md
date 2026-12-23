<p align="center"><img src="https://raw.githubusercontent.com/J4K-iTeach/JustEdit/main/docs/justedit-logo.svg" width="120" alt="JustEdit Code Slash logo"></p>

## JustEdit V0.3.3 — Just edit. Fast, accurate, full-featured.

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

- **HTML Run button**: when the active file's language is HTML
  (`.html`, `.htm`, or `.xhtml`, or HTML picked manually in Syntax),
  a violet **Run** (play) button appears in the bottom bar, beside
  Search and Save. For every other language it stays hidden - the
  bottom bar does not change at all
- Tap Run for a **full-screen live preview** of the code exactly as
  it is in the editor, unsaved changes included. JavaScript runs,
  inline CSS/JS and online resources the page references (CDN
  scripts, styles, images) load, pinch zoom works, links stay in
  the preview, and the refresh icon in the preview header runs your
  latest edits again. Back returns to the editor. Ctrl+R also runs
- The preview cannot read other files on your device: local-file
  access is disabled in the preview, so page script stays in its
  own page
- Premium Material Symbols icons and the hidden-until-a-new-release
  update download button from V0.3.2 remain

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
