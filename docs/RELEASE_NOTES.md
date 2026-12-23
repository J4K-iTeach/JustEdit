<p align="center"><img src="https://raw.githubusercontent.com/J4K-iTeach/JustEdit/main/docs/justedit-logo.svg" width="120" alt="JustEdit Code Slash logo"></p>

## JustEdit V0.3.1 — Just edit. Fast, accurate, full-featured.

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

- **Update banner in the left menu**: when a newer release is
  published on GitHub, "Update available" appears pinned at the very
  bottom of the drawer (the three-line menu) — tap it to open the
  release page. The check runs at most every 6 hours, can be turned
  off in Settings → Updates, and sends no file or personal data.
  The drawer footer also shows your version and lets you check
  manually with one tap
- **Panel headers fixed**: the back arrow and the title (Settings,
  About, Storage Manager, Help, File Station, Properties) now sit
  on the same centered line, with a larger 18sp title
- **Icon system rebuilt** on the Material 24dp grid: one consistent
  stroke weight, glyphs inside the 20dp live area, optically
  centered — including a correctly centered back arrow, outline
  folder/file/save/storage icons, a smooth eye, a proper circular
  refresh arrow, and a new update icon. Drawer and panel icons use
  the standard 24dp size
- About page version line fixed (it showed a literal code instead
  of the separator dot) and now always shows the real app version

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
