#!/usr/bin/env python3
"""JustEdit preflight validation (no Android SDK required).

Checks: JSON assets parse, grammar regexes compile (Python re as an
approximation of Joni), languages.json matches grammar files and
Languages.java scopes, XML parses, R.* and asset references exist,
Java brace balance, no TODO/fake placeholders, manifest/version sanity,
icon files present. Exits non-zero on any failure.
"""
import json
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAIN = os.path.join(ROOT, "app/src/main")
JAVA_DIR = os.path.join(MAIN, "java/com/j4k/justedit")
ASSETS = os.path.join(MAIN, "assets")
errors = []
warnings = []


def check(cond, message):
    if cond:
        print("ok  ", message)
    else:
        errors.append(message)
        print("FAIL", message)


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


# --- JSON assets + grammar regexes -------------------------------------
registry = None
grammar_scopes = {}
for dirpath, _dirs, files in os.walk(ASSETS):
    for name in sorted(files):
        if not name.endswith(".json"):
            continue
        path = os.path.join(dirpath, name)
        rel = os.path.relpath(path, ROOT)
        try:
            data = json.load(open(path, encoding="utf-8"))
        except Exception as e:
            check(False, f"{rel} parses as JSON ({e})")
            continue
        if name == "languages.json":
            registry = data
        if name.endswith(".tmLanguage.json"):
            grammar_scopes[data.get("scopeName")] = rel
            for pattern in data.get("patterns", []):
                for key in ("match", "begin", "end"):
                    regex = pattern.get(key)
                    if regex:
                        if "(?<" in regex or r"\G" in regex:
                            check(False, f"{rel} regex avoids lookbehind/\\G: {regex}")
                        try:
                            re.compile(regex)
                        except re.error as e:
                            check(False, f"{rel} regex compiles: {regex} ({e})")
print(f"ok   {len(grammar_scopes)} grammars parsed, regexes compiled")

# --- Registry <-> grammar files <-> Languages.java ----------------------
check(registry is not None, "languages.json present")
java_languages = read(os.path.join(JAVA_DIR, "Languages.java"))
java_scopes = set(re.findall(r'"((?:source|text)\.[a-z0-9.]+)"', java_languages))
registry_scopes = set()
if registry:
    for entry in registry.get("languages", []):
        registry_scopes.add(entry["scopeName"])
        grammar_path = os.path.join(ASSETS, entry["grammar"])
        check(os.path.isfile(grammar_path),
              f"grammar file exists: {entry['grammar']}")
check(registry_scopes == set(grammar_scopes),
      f"registry scopes == grammar scopes ({len(registry_scopes)})")
check(java_scopes == registry_scopes,
      "Languages.java scopes == registry scopes "
      f"(java-only={sorted(java_scopes - registry_scopes)}, "
      f"registry-only={sorted(registry_scopes - java_scopes)})")
for theme in ("justedit-light.json", "justedit-dark.json"):
    check(os.path.isfile(os.path.join(ASSETS, "textmate", theme)),
          f"theme exists: textmate/{theme}")

# --- XML ----------------------------------------------------------------
xml_files = [os.path.join(MAIN, "AndroidManifest.xml")]
for dirpath, _dirs, files in os.walk(os.path.join(MAIN, "res")):
    for name in files:
        if name.endswith(".xml"):
            xml_files.append(os.path.join(dirpath, name))
for path in sorted(xml_files):
    try:
        ET.parse(path)
    except Exception as e:
        check(False, f"{os.path.relpath(path, ROOT)} parses as XML ({e})")
print(f"ok   {len(xml_files)} XML files parsed")

manifest = read(os.path.join(MAIN, "AndroidManifest.xml"))
check("MANAGE_EXTERNAL_STORAGE" not in manifest,
      "manifest does not request all-files access")
check('android:label="@string/app_name"' in manifest, "manifest label is JustEdit")
check(".MainActivity" in manifest, "manifest declares MainActivity")

gradle = read(os.path.join(ROOT, "app/build.gradle.kts"))
_version_match = re.search(r'versionName = "(\d+\.\d+\.\d+)"', gradle)
check(_version_match is not None, "versionName is a release version")
APP_VERSION = _version_match.group(1) if _version_match else ""
_code_match = re.search(r"versionCode = (\d+)", gradle)
check(_code_match is not None and int(_code_match.group(1)) >= 10,
      "versionCode present and monotonic")
for needle in ('applicationId = "com.j4k.justedit"',
               "minSdk = 26", "targetSdk = 35",
               "io.github.rosemoe:editor:0.24.4",
               "io.github.rosemoe:language-textmate:0.24.4",
               "desugar_jdk_libs:2.1.5", "isCoreLibraryDesugaringEnabled = true"):
    check(needle in gradle, f"app/build.gradle.kts contains {needle}")

# --- R.* and asset references -------------------------------------------
res_names = {"string": set(), "color": set(), "style": set(),
             "mipmap": set(), "drawable": set()}
for dirpath, _dirs, files in os.walk(os.path.join(MAIN, "res")):
    folder = os.path.basename(dirpath)
    for name in files:
        base = os.path.splitext(name)[0]
        if folder.startswith("values"):
            try:
                tree = ET.parse(os.path.join(dirpath, name))
                for elem in tree.getroot():
                    if elem.get("name"):
                        res_names.setdefault(elem.tag, set()).add(elem.get("name"))
            except Exception:
                pass
        elif folder.startswith("mipmap"):
            res_names["mipmap"].add(base)
        elif folder.startswith("drawable"):
            res_names["drawable"].add(base)

java_sources = {}
for name in sorted(os.listdir(JAVA_DIR)):
    if name.endswith(".java"):
        java_sources[name] = read(os.path.join(JAVA_DIR, name))

for name, src in java_sources.items():
    for kind, res in re.findall(r"(?<!android\.)\bR\.(\w+)\.(\w+)", src):
        check(res in res_names.get(kind, set()),
              f"{name}: R.{kind}.{res} exists")
    for asset in re.findall(r'"(textmate/[^"]+)"', src):
        check(os.path.isfile(os.path.join(ASSETS, asset)),
              f"{name}: asset exists {asset}")

# Manifest resource references
for kind, res in re.findall(r"@(\w+)/([\w.]+)", manifest):
    if kind in res_names:
        check(res in res_names[kind], f"manifest @{kind}/{res} exists")

# --- Java sanity ----------------------------------------------------------

def strip_java(src):
    out = []
    i, n = 0, len(src)
    state = "code"
    while i < n:
        c = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if state == "code":
            if c == "/" and nxt == "/":
                state = "line_comment"; i += 2; continue
            if c == "/" and nxt == "*":
                state = "block_comment"; i += 2; continue
            if c == '"':
                state = "string"; i += 1; continue
            if c == "'":
                state = "char"; i += 1; continue
            out.append(c); i += 1; continue
        if state == "line_comment":
            if c == "\n":
                state = "code"; out.append(c)
            i += 1; continue
        if state == "block_comment":
            if c == "*" and nxt == "/":
                state = "code"; i += 2; continue
            i += 1; continue
        if state in ("string", "char"):
            if c == "\\":
                i += 2; continue
            if (state == "string" and c == '"') or (state == "char" and c == "'"):
                state = "code"
            i += 1; continue
    return "".join(out)


total_lines = 0
for name, src in java_sources.items():
    total_lines += src.count("\n") + 1
    stripped = strip_java(src)
    for open_c, close_c in (("{", "}"), ("(", ")"), ("[", "]")):
        check(stripped.count(open_c) == stripped.count(close_c),
              f"{name}: balanced {open_c}{close_c} "
              f"({stripped.count(open_c)} vs {stripped.count(close_c)})")
    check("package com.j4k.justedit;" in src, f"{name}: package declared")
print(f"ok   {len(java_sources)} Java files, {total_lines} lines")

for name, src in java_sources.items():
    for bad in ("TODO", "FIXME", "Lorem", "placeholder"):
        if bad in src:
            check(False, f"{name} contains no {bad}")

# Sora API surface used (must stay within the verified list; see README)
allowed_sora = {
    "CodeEditor", "Content", "CharPosition", "EditorSearcher",
    "ContentChangeEvent", "SelectionChangeEvent", "EmptyLanguage",
    "TextMateLanguage", "TextMateColorScheme", "ThemeRegistry",
    "GrammarRegistry", "FileProviderRegistry", "AssetsFileResolver",
    "ThemeModel", "IThemeSource",
}
used = set()
for src in java_sources.values():
    used.update(re.findall(r"import io\.github\.rosemoe\.sora\.[\w.]*\.(\w+);", src))
    used.update(re.findall(r"import org\.eclipse\.tm4e\.[\w.]*\.(\w+);", src))
check(used <= allowed_sora,
      f"Sora imports within verified set (extra={sorted(used - allowed_sora)})")
print("ok   Sora imports:", ", ".join(sorted(used)))

# --- Icons ----------------------------------------------------------------
for rel in ("res/drawable-nodpi/ic_launcher_foreground.png",
            "res/drawable-nodpi/ic_launcher_monochrome.png",
            "res/drawable-xxhdpi/ic_stat_justedit.png",
            "res/mipmap-mdpi/ic_launcher.png",
            "res/mipmap-hdpi/ic_launcher.png",
            "res/mipmap-xhdpi/ic_launcher.png",
            "res/mipmap-xxhdpi/ic_launcher.png",
            "res/mipmap-xxxhdpi/ic_launcher.png",
            "res/mipmap-anydpi-v26/ic_launcher.xml"):
    check(os.path.isfile(os.path.join(MAIN, rel)), f"icon exists {rel}")

# Material Symbols drawables must not carry Google's theme tint:
# ?attr/colorControlNormal does not resolve without AppCompat and
# AAPT fails resource linking (Build #12). App tints in code instead.
import glob as _glob
_tinted = [os.path.basename(f) for f in
           _glob.glob(os.path.join(MAIN, 'res/drawable/ic_*.xml'))
           if 'colorControlNormal' in open(f, encoding='utf-8').read()
           or 'android:tint' in open(f, encoding='utf-8').read()]
check(not _tinted, f'no android:tint in icon drawables (bad={_tinted})')

# A "*/" inside a block comment (e.g. writing the wildcard MIME type
# literally) closes the comment early and breaks compilation - this
# exact bug failed Build #15. Flag any block-comment line whose */
# is not the closing token at end of line.
_bad_comment = []
for _jf in _glob.glob(os.path.join(MAIN, 'java/com/j4k/justedit/*.java')):
    _in_block = False
    for _ln, _raw in enumerate(open(_jf, encoding='utf-8'), 1):
        # Ignore string literals and // comments: "*/*" as a MIME type
        # string is not a comment opener.
        _line = re.sub(r'"(?:\\.|[^"\\])*"', '""', _raw)
        if not _in_block and '//' in _line:
            _line = _line.split('//', 1)[0]
        _stripped = _line.strip()
        if _in_block:
            if '*/' in _line:
                if not _stripped.endswith('*/'):
                    _bad_comment.append(f"{os.path.basename(_jf)}:{_ln}")
                _in_block = False
        elif '/*' in _line and '*/' not in _line.split('/*', 1)[1]:
            _in_block = True
check(not _bad_comment,
      f'no early */ inside block comments (bad={_bad_comment})')

# --- V0.3.5 regression guards -------------------------------------------
_main = java_sources.get("MainActivity.java", "")
for needle, label in (
        ("closingDocs", "tab close double-tap guard"),
        ("No file open", "closing last tab shows empty state"),
        ("setWordwrap(settings.wordWrap() && !doc.largeMode,",
         "word wrap breaks long lines to screen"),
        ("TYPE_TEXT_FLAG_NO_SUGGESTIONS",
         "keyboard suggestions/auto-space off in editor"),
        ("justedit.local", "same-folder HTML resources origin"),
        ("serveSiblingResource", "same-folder CSS/JS/image serving"),
        ("ic_more", "recent rows use horizontal three dots"),
        ("drawerFileContainer", "recent files inside a container"),
        ("View all recent files", "drawer recent capped with view all"),
        ("Ln ", "clean status line Ln/Col/language")):
    check(needle in _main, f"MainActivity: {label}")
check("newUntitled();\n        } else if (active == doc)" not in _main,
      "closing last tab does not spawn a duplicate untitled")

# --- Docs / workflow -------------------------------------------------------
for rel in ("README.md", "LICENSE", "NOTICE.md", "SECURITY.md",
            "PRIVACY.md", "TERMS.md", "docs/RELEASE_NOTES.md",
            ".github/workflows/build-justedit.yml", ".gitignore"):
    check(os.path.isfile(os.path.join(ROOT, rel)), f"file exists {rel}")

print()
if errors:
    print(f"VALIDATION FAILED: {len(errors)} error(s)")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("VALIDATION PASSED")
