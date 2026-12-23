package com.j4k.justedit;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.InputStream;

import io.github.rosemoe.sora.lang.EmptyLanguage;
import io.github.rosemoe.sora.langs.textmate.TextMateColorScheme;
import io.github.rosemoe.sora.langs.textmate.TextMateLanguage;
import io.github.rosemoe.sora.langs.textmate.registry.FileProviderRegistry;
import io.github.rosemoe.sora.langs.textmate.registry.GrammarRegistry;
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry;
import io.github.rosemoe.sora.langs.textmate.registry.model.ThemeModel;
import io.github.rosemoe.sora.langs.textmate.registry.provider.AssetsFileResolver;
import io.github.rosemoe.sora.widget.CodeEditor;
import org.eclipse.tm4e.core.registry.IThemeSource;

/**
 * One-time TextMate initialization on a background thread.
 *
 * Failure policy: any grammar/theme error leaves a fully working plain
 * text editor. Syntax highlighting must never crash editing or block
 * opening a file.
 */
final class TextMateSetup {
    private static volatile boolean ready;
    private static volatile boolean started;

    private TextMateSetup() {}

    static boolean isReady() {
        return ready;
    }

    static synchronized void init(Context context, Runnable onReady) {
        if (started) {
            if (ready && onReady != null) onReady.run();
            return;
        }
        started = true;
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                FileProviderRegistry.getInstance().addFileProvider(
                        new AssetsFileResolver(app.getAssets()));
                loadTheme(app, "textmate/justedit-light.json", "justedit-light", false);
                loadTheme(app, "textmate/justedit-dark.json", "justedit-dark", true);
                GrammarRegistry.getInstance().loadGrammars("textmate/languages.json");
                ready = true;
            } catch (Throwable t) {
                ready = false;
            }
            if (onReady != null) {
                new Handler(Looper.getMainLooper()).post(onReady);
            }
        }, "justedit-textmate-init").start();
    }

    private static void loadTheme(Context app, String path, String name, boolean dark)
            throws Exception {
        try (InputStream in = app.getAssets().open(path)) {
            ThemeModel model = new ThemeModel(
                    IThemeSource.fromInputStream(in, path, null), name);
            model.setDark(dark);
            ThemeRegistry.getInstance().loadTheme(model);
        }
    }

    /**
     * Apply theme + language to one editor. Safe to call before init
     * finishes (plain text until ready, then MainActivity re-applies).
     * Each editor gets its own Language instance, as Sora requires.
     */
    static void apply(CodeEditor editor, Languages.Lang lang, boolean dark,
                      boolean autocomplete) {
        if (editor == null) return;
        try {
            if (ready) {
                ThemeRegistry.getInstance().setTheme(
                        dark ? "justedit-dark" : "justedit-light");
                editor.setColorScheme(
                        TextMateColorScheme.create(ThemeRegistry.getInstance()));
            }
        } catch (Throwable ignored) {
            // Keep the editor's existing color scheme.
        }
        try {
            if (lang == null || lang.scope == null || !ready) {
                editor.setEditorLanguage(new EmptyLanguage());
            } else {
                editor.setEditorLanguage(
                        TextMateLanguage.create(lang.scope, autocomplete));
            }
        } catch (Throwable t) {
            try {
                editor.setEditorLanguage(new EmptyLanguage());
            } catch (Throwable ignored) {
                // Editor keeps whatever language it already had.
            }
        }
    }
}
