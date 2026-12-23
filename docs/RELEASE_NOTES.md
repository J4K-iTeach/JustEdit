<p align="center"><img src="https://raw.githubusercontent.com/J4K-iTeach/JustEdit/main/docs/justedit-logo.svg" width="120" alt="JustEdit Code Slash logo"></p>

## JustEdit V0.3.2 — Just edit. Fast, accurate, full-featured.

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

- **Premium icons, not hand-drawn**: every UI icon is now Google's
  official **Material Symbols Rounded** set (browsed and fetched
  from fonts.google.com/icons, Apache License 2.0), weight 500 -
  the same premium rounded style as Google's own apps. Real gear
  for Settings, real folder/file/save/search glyphs, proper
  back arrow, cloud backup/restore, and more, all optically
  consistent at every size
- **Update button hidden until it matters**: the download banner
  at the very bottom of the left menu now stays completely hidden
  and only appears when a newer GitHub release actually exists.
  No new release, no button. The check runs at most once an hour
  (and when you open the menu), can be turned off in
  Settings → Updates, and sends no file or personal data
- Panel headers (back arrow + title on one centered line) and the
  About version line fixes from V0.3.1 remain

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
- The optional update check is the app's only network use; turn it
  off anytime in Settings → Updates
- Permanently signed with the JustEdit release key; the keystore is
  kept private and is never committed to this repository
- Source, issues, and documentation:
  https://github.com/J4K-iTeach/JustEdit
