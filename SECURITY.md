# Security Policy

JustEdit is an offline text and code editor.

- Files are accessed only through the Android Storage Access Framework.
  The app never requests all-files access and only sees files and
  folders the user explicitly picks.
- The app makes no network connections, contains no ads, and includes
  no analytics or tracking SDKs.
- Drafts, recent-file lists, settings, and crash logs are stored in
  app-private storage. Android backup is disabled for the app.
- Binary files are never edited as text; they open as a read-only hex
  preview so their contents cannot be corrupted by a text save.

## Reporting a problem

Please report security issues privately to the maintainer through the
GitHub repository's security advisory feature, or by email to the
support address listed on the repository. Do not include private file
contents in a report; a description and steps to reproduce are enough.
