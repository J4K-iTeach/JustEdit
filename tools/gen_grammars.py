#!/usr/bin/env python3
"""Generate ORIGINAL simple TextMate grammars + JustEdit themes.

These grammars are written from scratch for JustEdit (keyword lists and
generic comment/string/number/function patterns). No VS Code grammar files
are copied. Regexes stay Joni-safe: no lookbehind, no \\G.
Output: app/src/main/assets/textmate/{languages.json,grammars/*.json,
justedit-light.json,justedit-dark.json}
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app/src/main/assets/textmate")

# id, display name, scope, line comment, block comment, keywords, constants, extra
LANGS = [
    ("python", "Python", "source.python", "#", None,
     "and as assert async await break class continue def del elif else except finally for from global if import in is lambda nonlocal not or pass raise return try while with yield",
     "True False None Ellipsis NotImplemented self cls", "decorator"),
    ("javascript", "JavaScript", "source.javascript", "//", ("/*", "*/"),
     "async await break case catch class const continue debugger default delete do else export extends finally for from function if import in instanceof let new of return static super switch this throw try typeof var void while yield",
     "true false null undefined NaN Infinity this", "template"),
    ("typescript", "TypeScript", "source.typescript", "//", ("/*", "*/"),
     "abstract any as async await boolean break case catch class const continue declare default delete do else enum export extends finally for from function if implements import in instanceof interface keyof let namespace never new number object of private protected public readonly return static string super switch this throw try type typeof unknown var void while",
     "true false null undefined NaN Infinity this", "template"),
    ("html", "HTML", "text.html.basic", None, ("<!--", "-->"),
     "", "", "html"),
    ("css", "CSS", "source.css", None, ("/*", "*/"),
     "important media keyframes font-face import charset supports",
     "inherit initial unset none auto", "css"),
    ("json", "JSON", "source.json", None, None,
     "", "true false null", "json"),
    ("java", "Java", "source.java", "//", ("/*", "*/"),
     "abstract assert break case catch class const continue default do else enum exports extends final finally for goto if implements import instanceof interface module native new package private protected public requires return static strictfp super switch synchronized this throw throws transient try var void volatile while yield record sealed permits",
     "true false null this super", "annotation"),
    ("kotlin", "Kotlin", "source.kotlin", "//", ("/*", "*/"),
     "as break class continue do else false for fun if in interface is null object package return super this throw true try typealias typeof val var when while by catch constructor delegate dynamic field finally get import init param property receiver set setparam where actual abstract annotation companion const crossinline data enum expect external final infix inline inner internal lateinit noinline open operator out override private protected public reified sealed suspend tailrec vararg",
     "true false null this it", "annotation"),
    ("php", "PHP", "source.php", "//", ("/*", "*/"),
     "abstract and array as break callable case catch class clone const continue declare default do echo else elseif empty enddeclare endfor endforeach endif endswitch endwhile extends final finally fn for foreach function global goto if implements include include_once instanceof insteadof interface isset list match namespace new or print private protected public require require_once return static switch throw trait try unset use var while xor yield",
     "true false null TRUE FALSE NULL this", "php"),
    ("c", "C", "source.c", "//", ("/*", "*/"),
     "auto break case char const continue default do double else enum extern float for goto if inline int long register restrict return short signed sizeof static struct switch typedef union unsigned void volatile while _Bool _Complex _Imaginary",
     "NULL true false", "preproc"),
    ("cpp", "C++", "source.cpp", "//", ("/*", "*/"),
     "alignas alignof and asm auto bool break case catch char char8_t char16_t char32_t class concept const consteval constexpr constinit continue co_await co_return co_yield decltype default delete do double dynamic_cast else enum explicit export extern false float for friend goto if inline int long mutable namespace new noexcept not nullptr operator or private protected public register reinterpret_cast requires return short signed sizeof static static_assert static_cast struct switch template this thread_local throw true try typedef typeid typename union unsigned using virtual void volatile wchar_t while",
     "true false nullptr NULL this", "preproc"),
    ("csharp", "C#", "source.csharp", "//", ("/*", "*/"),
     "abstract as base bool break byte case catch char checked class const continue decimal default delegate do double else enum event explicit extern false finally fixed float for foreach goto if implicit in int interface internal is lock long namespace new null object operator out override params private protected public readonly record ref return sbyte sealed short sizeof stackalloc static string struct switch this throw true try typeof uint ulong unchecked unsafe ushort using virtual void volatile while async await var dynamic nameof when where yield",
     "true false null this base", "annotation"),
    ("go", "Go", "source.go", "//", ("/*", "*/"),
     "break case chan const continue default defer else fallthrough for func go goto if import interface map package range return select struct switch type var",
     "true false iota nil", ""),
    ("rust", "Rust", "source.rust", "//", ("/*", "*/"),
     "as async await break const continue crate dyn else enum extern false fn for if impl in let loop match mod move mut pub ref return self Self static struct super trait true type unsafe use where while",
     "true false None Some Ok Err self Self", "annotation"),
    ("shell", "Shell", "source.shell", "#", None,
     "if then else elif fi case esac for while until do done in function select time coproc echo cd pwd export local readonly return exit shift source alias unalias set unset test read printf",
     "true false", "shell"),
    ("markdown", "Markdown", "source.markdown", None, ("<!--", "-->"),
     "", "", "markdown"),
    ("xml", "XML", "text.xml", None, ("<!--", "-->"),
     "", "", "html"),
    ("yaml", "YAML", "source.yaml", "#", None,
     "", "true false null True False Null TRUE FALSE NULL yes no on off", "yaml"),
    ("sql", "SQL", "source.sql", "--", ("/*", "*/"),
     "SELECT FROM WHERE INSERT INTO VALUES UPDATE SET DELETE CREATE TABLE DROP ALTER ADD PRIMARY KEY FOREIGN REFERENCES JOIN LEFT RIGHT INNER OUTER ON GROUP BY ORDER HAVING LIMIT OFFSET AS AND OR NOT NULL IS IN LIKE BETWEEN EXISTS CASE WHEN THEN ELSE END UNION ALL DISTINCT COUNT",
     "NULL TRUE FALSE", "sql"),
    ("ruby", "Ruby", "source.ruby", "#", ("=begin", "=end"),
     "alias and begin BEGIN break case class def defined do else elsif end END ensure false for if in module next nil not or redo rescue retry return self super then true undef unless until when while yield require include attr_accessor attr_reader attr_writer lambda proc",
     "true false nil self __FILE__ __LINE__", "ruby"),
    ("swift", "Swift", "source.swift", "//", ("/*", "*/"),
     "associatedtype class deinit enum extension fileprivate func import init inout internal let open operator private precedencegroup protocol public rethrows static struct subscript typealias var break case catch continue default defer do else fallthrough for guard if in repeat return throw switch where while as Any false is nil self Self super throws true try actor async await",
     "true false nil self Self super", "annotation"),
    ("dart", "Dart", "source.dart", "//", ("/*", "*/"),
     "abstract as assert async await break case catch class const continue covariant default deferred do dynamic else enum export extends extension external factory false final finally for Function get hide if implements import in interface is late library mixin new null of on operator part required rethrow return set show static super switch sync this throw true try type typedef var void while with yield",
     "true false null this super", "annotation"),
    ("lua", "Lua", "source.lua", "--", ("--[[", "]]"),
     "and break do else elseif end false for function goto if in local nil not or repeat return then true until while",
     "true false nil self _G _VERSION", ""),
    ("ini", "INI / Env", "source.ini", "#", None,
     "", "true false yes no on off", "ini"),
    ("dockerfile", "Dockerfile", "source.dockerfile", "#", None,
     "FROM RUN CMD LABEL MAINTAINER EXPOSE ENV ADD COPY ENTRYPOINT VOLUME USER WORKDIR ARG ONBUILD STOPSIGNAL HEALTHCHECK SHELL",
     "", "docker"),
    ("smali", "Smali", "source.smali", "#", None,
     "class super implements source field method end annotation registers locals param line prologue const-string const move return return-void return-object invoke-virtual invoke-static invoke-direct invoke-super invoke-interface new-instance check-cast instance-of array-length aget aput iget iput sget sput if-eqz if-nez if-ltz if-gez if-gtz if-lez goto switch packed-switch sparse-switch throw monitor-enter monitor-exit",
     "public private protected static final abstract synthetic constructor native strictfp transient volatile enum interface annotation bridge varargs", "smali"),
]


def esc_words(words):
    return r"\b(?:" + "|".join(words.split()) + r")\b"


def string_rule(quote, name):
    return {
        "name": name,
        "begin": quote,
        "end": quote,
        "patterns": [{"name": "constant.character.escape", "match": r"\\."}],
    }


def grammar(lang):
    lid, name, scope, line_c, block_c, keywords, constants, extra = lang
    patterns = []
    if block_c:
        patterns.append({
            "name": "comment.block",
            "begin": _lit(block_c[0]),
            "end": _lit(block_c[1]),
            "patterns": [],
        })
    if line_c:
        if lid == "ini":
            patterns.append({"name": "comment.line", "match": r"^\s*[#;].*$"})
        elif lid == "ruby":
            patterns.append({"name": "comment.line", "match": r"#.*$"})
        else:
            patterns.append({"name": "comment.line", "match": _lit(line_c) + r".*$"})

    if extra == "html":
        patterns += [
            {"match": r"(</?)([A-Za-z][A-Za-z0-9-]*)",
             "captures": {"1": {"name": "punctuation.definition.tag"},
                          "2": {"name": "entity.name.tag"}}},
            {"name": "entity.other.attribute-name",
             "match": r"\b[A-Za-z_:][-A-Za-z0-9_:.]*(?=\s*=)"},
            string_rule('"', "string.quoted.double"),
            string_rule("'", "string.quoted.single"),
        ]
    elif extra == "markdown":
        patterns += [
            {"name": "markup.heading", "match": r"^#{1,6}\s.*$"},
            {"name": "markup.bold", "match": r"\*\*[^*]+\*\*"},
            {"name": "markup.italic", "match": r"\*[^*\n]+\*"},
            {"name": "markup.inline.code", "match": r"`[^`\n]+`"},
            {"name": "markup.link", "match": r"\[[^\]]*\]\([^)]*\)"},
            {"name": "markup.quote", "match": r"^>\s.*$"},
        ]
    elif extra == "json":
        patterns += [
            {"name": "support.type.property-name",
             "match": r'"(?:[^"\\]|\\.)*"(?=\s*:)'},
            string_rule('"', "string.quoted.double"),
        ]
    elif extra == "ini":
        patterns += [
            {"name": "entity.name.section", "match": r"^\s*\[[^\]]*\]"},
            {"name": "support.type.property-name",
             "match": r"^\s*(?:export\s+)?[A-Za-z_][A-Za-z0-9_.-]*(?=\s*=)"},
            string_rule('"', "string.quoted.double"),
            string_rule("'", "string.quoted.single"),
        ]
    else:
        if lid == "python":
            patterns.append({
                "name": "string.quoted.docstring",
                "begin": '"""', "end": '"""', "patterns": []})
            patterns.append({
                "name": "string.quoted.docstring",
                "begin": "'''", "end": "'''", "patterns": []})
        patterns.append(string_rule('"', "string.quoted.double"))
        if lid not in ("c", "cpp", "go", "rust"):
            patterns.append(string_rule("'", "string.quoted.single"))
        else:
            patterns.append({"name": "string.quoted.single",
                             "match": r"'(?:\\.|[^'\\])'"})
        if extra == "template" or lid in ("go", "shell"):
            patterns.append(string_rule("`", "string.quoted.template"))

    if extra == "css":
        patterns += [
            {"name": "constant.other.color", "match": r"#[0-9A-Fa-f]{3,8}\b"},
            {"name": "support.type.property-name",
             "match": r"[A-Za-z-]+(?=\s*:)"},
            {"name": "entity.name.tag",
             "match": r"^\s*[.#]?[A-Za-z][A-Za-z0-9-]*"},
            {"name": "support.constant", "match": r"\b\d+(?:\.\d+)?(?:px|em|rem|%|vh|vw|s|ms|deg)?\b"},
        ]
    if extra == "yaml":
        patterns.append({"name": "support.type.property-name",
                         "match": r"^\s*-?\s*[A-Za-z0-9_.-]+(?=\s*:)"})
    if extra == "docker":
        patterns.append({"name": "keyword.control",
                         "match": r"^\s*(?:" + "|".join(keywords.split()) + r")\b"})
    if extra == "smali":
        patterns += [
            {"name": "keyword.control", "match": r"^\s*\.[a-z-]+"},
            {"name": "entity.name.type", "match": r"L[A-Za-z0-9_/$]+;"},
            {"name": "variable.parameter", "match": r"\b[vp]\d+\b"},
        ]
    if extra == "preproc":
        patterns.append({"name": "keyword.control.directive",
                         "match": r"^\s*#\s*[A-Za-z]+"})
    if extra in ("decorator", "annotation"):
        patterns.append({"name": "entity.name.function.decorator",
                         "match": r"@[A-Za-z_][A-Za-z0-9_.]*"})
    if extra in ("php", "shell"):
        patterns.append({"name": "variable.other",
                         "match": r"\$[A-Za-z_][A-Za-z0-9_]*"})
        if extra == "php":
            patterns.append({"name": "keyword.control", "match": r"<\?php|\?>"})
    if extra == "ruby":
        patterns += [
            {"name": "constant.language.symbol", "match": r":[A-Za-z_][A-Za-z0-9_]*"},
            {"name": "variable.other", "match": r"@@?[A-Za-z_][A-Za-z0-9_]*"},
        ]

    patterns.append({"name": "constant.numeric",
                     "match": r"\b0[xX][0-9A-Fa-f_]+\b|\b\d[\d_]*(?:\.\d[\d_]*)?(?:[eE][+-]?\d+)?\b"})
    if keywords and extra != "docker":
        pat = esc_words(keywords)
        if extra == "sql":
            pat = "(?i)" + pat
        patterns.append({"name": "keyword.control", "match": pat})
    if constants:
        patterns.append({"name": "constant.language", "match": esc_words(constants)})
    if extra not in ("html", "markdown", "json", "ini", "css"):
        patterns += [
            {"name": "entity.name.type",
             "match": r"\b[A-Z][A-Za-z0-9_]*\b"},
            {"name": "entity.name.function",
             "match": r"\b[A-Za-z_][A-Za-z0-9_]*(?=\s*\()"},
        ]
    return {"name": name, "scopeName": scope, "patterns": patterns}


def _lit(text):
    out = ""
    for ch in text:
        out += "\\" + ch if ch in r".+*?()|[]{}^$#&~-\\" else ch
    return out


def theme(dark):
    if dark:
        colors = {
            "editor.background": "#100E1C",
            "editor.foreground": "#ECE9FF",
            "editorLineNumber.foreground": "#6E6699",
            "editorLineNumber.activeForeground": "#A78BFA",
            "editor.selectionBackground": "#3B2A6B",
            "editorCursor.foreground": "#22D3EE",
            "editor.lineHighlightBackground": "#1D1838",
            "editorWhitespace.foreground": "#332B57",
            "editorIndentGuide.background": "#241D42",
            "editorIndentGuide.activeBackground": "#7C3AED",
        }
        tok = {
            "comment": ("#8B84B8", "italic"),
            "string": ("#FBBF24", None),
            "constant.numeric": ("#60A5FA", None),
            "constant.language": ("#22D3EE", None),
            "constant.character.escape": ("#F472B6", None),
            "keyword": ("#A78BFA", None),
            "entity.name.function": ("#22D3EE", None),
            "entity.name.type": ("#F0ABFC", None),
            "entity.name.tag": ("#A78BFA", None),
            "entity.name.section": ("#A78BFA", "bold"),
            "entity.other.attribute-name": ("#93C5FD", None),
            "support.type.property-name": ("#93C5FD", None),
            "support.constant": ("#60A5FA", None),
            "variable": ("#FCA5A5", None),
            "markup.heading": ("#A78BFA", "bold"),
            "markup.bold": ("#ECE9FF", "bold"),
            "markup.italic": ("#ECE9FF", "italic"),
            "markup.inline.code": ("#FBBF24", None),
            "markup.link": ("#22D3EE", "underline"),
            "punctuation": ("#9D94C7", None),
        }
    else:
        colors = {
            "editor.background": "#FFFFFF",
            "editor.foreground": "#1B1730",
            "editorLineNumber.foreground": "#9A92C2",
            "editorLineNumber.activeForeground": "#7C3AED",
            "editor.selectionBackground": "#DDD0FA",
            "editorCursor.foreground": "#0891B2",
            "editor.lineHighlightBackground": "#F3F0FF",
            "editorWhitespace.foreground": "#D8D2F0",
            "editorIndentGuide.background": "#E7E2FA",
            "editorIndentGuide.activeBackground": "#7C3AED",
        }
        tok = {
            "comment": ("#7A729E", "italic"),
            "string": ("#B45309", None),
            "constant.numeric": ("#2563EB", None),
            "constant.language": ("#0891B2", None),
            "constant.character.escape": ("#DB2777", None),
            "keyword": ("#7C3AED", None),
            "entity.name.function": ("#0891B2", None),
            "entity.name.type": ("#A21CAF", None),
            "entity.name.tag": ("#7C3AED", None),
            "entity.name.section": ("#7C3AED", "bold"),
            "entity.other.attribute-name": ("#1D4ED8", None),
            "support.type.property-name": ("#1D4ED8", None),
            "support.constant": ("#2563EB", None),
            "variable": ("#DC2626", None),
            "markup.heading": ("#7C3AED", "bold"),
            "markup.bold": ("#1B1730", "bold"),
            "markup.italic": ("#1B1730", "italic"),
            "markup.inline.code": ("#B45309", None),
            "markup.link": ("#0891B2", "underline"),
            "punctuation": ("#6B6390", None),
        }
    return {
        "name": "JustEdit Dark" if dark else "JustEdit Light",
        "type": "dark" if dark else "light",
        "colors": colors,
        "tokenColors": [
            {"scope": scope,
             "settings": dict(
                 {"foreground": fg},
                 **({"fontStyle": style} if style else {}))}
            for scope, (fg, style) in tok.items()
        ],
    }


def main():
    gdir = os.path.join(OUT, "grammars")
    os.makedirs(gdir, exist_ok=True)
    registry = {"languages": []}
    for lang in LANGS:
        lid, name, scope = lang[0], lang[1], lang[2]
        path = os.path.join(gdir, lid + ".tmLanguage.json")
        with open(path, "w", encoding="utf-8") as f:
            json.dump(grammar(lang), f, indent=1, ensure_ascii=False)
            f.write("\n")
        registry["languages"].append({
            "name": name,
            "scopeName": scope,
            "grammar": "textmate/grammars/" + lid + ".tmLanguage.json",
        })
        print("grammar", lid, scope)
    with open(os.path.join(OUT, "languages.json"), "w", encoding="utf-8") as f:
        json.dump(registry, f, indent=1)
        f.write("\n")
    for dark in (False, True):
        name = "justedit-dark.json" if dark else "justedit-light.json"
        with open(os.path.join(OUT, name), "w", encoding="utf-8") as f:
            json.dump(theme(dark), f, indent=1)
            f.write("\n")
        print("theme", name)


if __name__ == "__main__":
    main()
