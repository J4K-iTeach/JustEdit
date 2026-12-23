# Security Policy

JustEdit is a text and code editor that works fully offline.

- Files are accessed only through the Android Storage Access Framework.
  The app never requests all-files access and only sees files and
  folders the user explicitly picks.
- The app contains no ads and includes
  no analytics or tracking SDKs. Network use is only the optional
  GitHub update check (Settings > Updates), which sends no file
  contents or personal data, and the HTML Run preview loading
  online resources the previewed page itself references. The
  preview WebView has local-file and content access disabled, so
  page script cannot read device files.
- Drafts, recent-file lists, settings, and crash logs are stored in
  app-private storage. Android backup is disabled for the app.
- Binary files are never edited as text; they open as a read-only hex
  preview so their contents cannot be corrupted by a text save.

## Reporting a problem

Please report security issues privately to the maintainer through the
GitHub repository's security advisory feature, or by email to the
support address listed on the repository. Do not include private file
contents in a report; a description and steps to reproduce are enough.
