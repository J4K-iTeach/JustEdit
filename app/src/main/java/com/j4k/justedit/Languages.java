package com.j4k.justedit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Language registry. IDs and scope names must match
 * tools/gen_grammars.py and assets/textmate/languages.json
 * (tools/validate.py checks this).
 */
final class Languages {
    static final class Lang {
        final String id;
        final String name;
        final String scope; // null = plain text
        final String[] extensions;

        Lang(String id, String name, String scope, String extensions) {
            this.id = id;
            this.name = name;
            this.scope = scope;
            this.extensions = extensions.isEmpty()
                    ? new String[0] : extensions.split(" ");
        }
    }

    static final Lang PLAIN = new Lang("plain", "Plain Text", null, "txt text log");

    static final List<Lang> ALL = new ArrayList<>();

    static {
        ALL.add(PLAIN);
        ALL.add(new Lang("python", "Python", "source.python", "py pyw pyi"));
        ALL.add(new Lang("javascript", "JavaScript", "source.javascript", "js mjs cjs jsx"));
        ALL.add(new Lang("typescript", "TypeScript", "source.typescript", "ts tsx mts cts"));
        ALL.add(new Lang("html", "HTML", "text.html.basic", "html htm xhtml"));
        ALL.add(new Lang("css", "CSS", "source.css", "css scss less"));
        ALL.add(new Lang("json", "JSON", "source.json", "json jsonc json5"));
        ALL.add(new Lang("java", "Java", "source.java", "java"));
        ALL.add(new Lang("kotlin", "Kotlin", "source.kotlin", "kt kts"));
        ALL.add(new Lang("php", "PHP", "source.php", "php"));
        ALL.add(new Lang("c", "C", "source.c", "c h"));
        ALL.add(new Lang("cpp", "C++", "source.cpp", "cpp cxx cc hpp hh hxx"));
        ALL.add(new Lang("csharp", "C#", "source.csharp", "cs"));
        ALL.add(new Lang("go", "Go", "source.go", "go"));
        ALL.add(new Lang("rust", "Rust", "source.rust", "rs"));
        ALL.add(new Lang("shell", "Shell", "source.shell", "sh bash zsh"));
        ALL.add(new Lang("markdown", "Markdown", "source.markdown", "md markdown"));
        ALL.add(new Lang("xml", "XML", "text.xml", "xml xsd svg plist"));
        ALL.add(new Lang("yaml", "YAML", "source.yaml", "yaml yml"));
        ALL.add(new Lang("sql", "SQL", "source.sql", "sql"));
        ALL.add(new Lang("ruby", "Ruby", "source.ruby", "rb rake gemspec"));
        ALL.add(new Lang("swift", "Swift", "source.swift", "swift"));
        ALL.add(new Lang("dart", "Dart", "source.dart", "dart"));
        ALL.add(new Lang("lua", "Lua", "source.lua", "lua"));
        ALL.add(new Lang("ini", "INI / Env", "source.ini", "ini cfg conf properties env toml"));
        ALL.add(new Lang("dockerfile", "Dockerfile", "source.dockerfile", "dockerfile"));
        ALL.add(new Lang("smali", "Smali", "source.smali", "smali"));
    }

    private Languages() {}

    static Lang byId(String id) {
        for (Lang lang : ALL) {
            if (lang.id.equals(id)) return lang;
        }
        return PLAIN;
    }

    /** Detect by special filename, extension, then shebang line. */
    static Lang detect(String fileName, String firstLine) {
        String name = fileName == null ? "" : fileName;
        String lower = name.toLowerCase(Locale.US);
        if (lower.equals("dockerfile") || lower.startsWith("dockerfile.")) {
            return byId("dockerfile");
        }
        if (lower.equals("makefile") || lower.equals("gnumakefile")) {
            return byId("shell");
        }
        if (lower.equals(".env") || lower.startsWith(".env.")
                || lower.equals(".gitignore") || lower.equals(".gitattributes")) {
            return byId("ini");
        }
        if (lower.equals("gemfile") || lower.equals("rakefile")) {
            return byId("ruby");
        }
        int dot = lower.lastIndexOf('.');
        if (dot >= 0 && dot < lower.length() - 1) {
            String ext = lower.substring(dot + 1);
            for (Lang lang : ALL) {
                for (String e : lang.extensions) {
                    if (e.equals(ext)) return lang;
                }
            }
        }
        if (firstLine != null && firstLine.startsWith("#!")) {
            String s = firstLine.toLowerCase(Locale.US);
            if (s.contains("python")) return byId("python");
            if (s.contains("node")) return byId("javascript");
            if (s.contains("php")) return byId("php");
            if (s.contains("ruby")) return byId("ruby");
            if (s.contains("lua")) return byId("lua");
            if (s.contains("sh")) return byId("shell");
        }
        return PLAIN;
    }
}
