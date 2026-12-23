package com.j4k.justedit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import io.github.rosemoe.sora.event.ContentChangeEvent;
import io.github.rosemoe.sora.event.SelectionChangeEvent;
import io.github.rosemoe.sora.text.CharPosition;
import io.github.rosemoe.sora.text.Content;
import io.github.rosemoe.sora.widget.CodeEditor;
import io.github.rosemoe.sora.widget.EditorSearcher;

/**
 * JustEdit V0.1 - original QuickEdit-style code editor.
 * Identity: ink indigo + violet + cyan (not J4K green). Same layout and
 * same violet brand color in light and dark.
 */
public class MainActivity extends Activity {
    private static final int REQ_OPEN = 1001;
    private static final int REQ_SAVE_AS = 1002;
    private static final int REQ_BACKUP_SETTINGS = 1003;
    private static final int REQ_RESTORE_SETTINGS = 1004;
    private static final int MAX_TABS = 12;

    private Settings settings;
    private Theme theme;
    private final List<Document> docs = new ArrayList<>();
    private Document active;
    private int untitledCounter = 1;

    private FrameLayout root;
    private LinearLayout topBar;
    private LinearLayout tabStrip;
    private FrameLayout editorFrame;
    private LinearLayout searchBar;
    private LinearLayout miniBar;
    private LinearLayout statusBar;
    private TextView titleView;
    private TextView statusLeft;
    private TextView statusRight;
    private EditText findInput;
    private EditText replaceInput;
    private Button caseButton;
    private Button regexButton;
    private boolean searchCaseSensitive;
    private boolean searchRegex;
    private View drawerScrim;
    private LinearLayout drawer;
    private AlertDialog progressDialog;

    /** Views recolored on theme change, by tag: text/muted/accent. */
    private final List<TextView> themedText = new ArrayList<>();
    private final List<EditText> themedInputs = new ArrayList<>();
    private final List<View> themedSurfaces = new ArrayList<>();

    private Document pendingSaveAs;
    private int pendingOpens;
    private Uri pendingSaveAsKeepUri;
    private static boolean draftOfferedThisProcess;
    private Document pendingCloseAfterSave;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable autosaveRunnable;

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        installCrashHandler();
        super.onCreate(savedInstanceState);
        settings = new Settings(this);
        theme = Theme.of(resolveDark());
        buildUi();
        applyChromeTheme();

        TextMateSetup.init(this, () -> {
            for (Document doc : docs) applyLanguage(doc);
        });

        boolean handledIntent = handleIntent(getIntent());
        if (!handledIntent) {
            restoreSessionOrNew();
        }
        if (docs.isEmpty() && pendingOpens == 0) newUntitled();
        rebuildTabs();
        updateStatus();
        checkCrashLog();
        offerDraftRestore();
        scheduleAutosave();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveSession();
        if (settings.autosaveDraft()) saveAllDrafts();
    }

    @Override
    protected void onDestroy() {
        if (autosaveRunnable != null) handler.removeCallbacks(autosaveRunnable);
        for (Document doc : docs) {
            try {
                doc.editor.release();
            } catch (Throwable ignored) {
            }
        }
        docs.clear();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (drawer.getVisibility() == View.VISIBLE) {
            closeDrawer();
            return;
        }
        if (searchBar.getVisibility() == View.VISIBLE) {
            hideSearch();
            return;
        }
        boolean anyDirty = false;
        for (Document doc : docs) anyDirty |= doc.dirty;
        if (anyDirty) {
            new AlertDialog.Builder(this)
                    .setTitle("Unsaved changes")
                    .setMessage("Some tabs have unsaved changes. Drafts are kept "
                            + "in the app and offered on next launch. Exit anyway?")
                    .setPositiveButton("Exit", (d, w) -> finish())
                    .setNegativeButton("Stay", null)
                    .show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.isCtrlPressed()) {
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_S:
                    if (active != null) saveDocument(active, null);
                    return true;
                case KeyEvent.KEYCODE_O:
                    openFilePicker();
                    return true;
                case KeyEvent.KEYCODE_N:
                    newUntitled();
                    return true;
                case KeyEvent.KEYCODE_F:
                    showSearch();
                    return true;
                case KeyEvent.KEYCODE_Z:
                    if (active != null) active.editor.undo();
                    return true;
                case KeyEvent.KEYCODE_Y:
                    if (active != null) active.editor.redo();
                    return true;
                default:
                    break;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean resolveDark() {
        String mode = settings.themeMode();
        if (Settings.THEME_DARK.equals(mode)) return true;
        if (Settings.THEME_LIGHT.equals(mode)) return false;
        int night = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    private void installCrashHandler() {
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                File file = new File(getFilesDir(), "crash.txt");
                try (FileOutputStream out = new FileOutputStream(file)) {
                    String text = "JustEdit crash "
                            + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                                    .format(new Date())
                            + "\n\n" + sw;
                    out.write(text.getBytes(StandardCharsets.UTF_8));
                }
            } catch (Throwable ignored) {
            }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    private void checkCrashLog() {
        File file = new File(getFilesDir(), "crash.txt");
        if (!file.exists()) return;
        String text;
        try (InputStream in = new FileInputStream(file)) {
            text = new String(FileIO.readAll(in, 64 * 1024), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return;
        }
        final String crashText = text;
        new AlertDialog.Builder(this)
                .setTitle("JustEdit crashed last time")
                .setMessage(crashText.length() > 1200
                        ? crashText.substring(0, 1200) + "\n..." : crashText)
                .setPositiveButton("Copy log", (d, w) -> {
                    copyToClipboard("JustEdit crash log", crashText);
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                    toast("Crash log copied");
                })
                .setNegativeButton("Dismiss", (d, w) -> {
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                })
                .show();
    }

    // ------------------------------------------------------------------
    // UI construction (code-built Views, one layout for light + dark)
    // ------------------------------------------------------------------

    private int dp(float value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                value, getResources().getDisplayMetrics());
    }

    private TextView label(String text, float sizeSp, String tag) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sizeSp);
        view.setTag(tag);
        themedText.add(view);
        return view;
    }

    private Button barButton(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setMinWidth(dp(48));
        button.setMinimumWidth(dp(48));
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setTag("text");
        button.setOnClickListener(listener);
        themedText.add(button);
        return button;
    }

    private GradientDrawable roundedBg(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private void buildUi() {
        root = new FrameLayout(this);

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        root.addView(main, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // Top bar: drawer, title, File, Edit, overflow.
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        themedSurfaces.add(topBar);
        topBar.addView(barButton("\u2630", v -> openDrawer()));
        titleView = label("JustEdit", 17, "text");
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        topBar.addView(titleView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topBar.addView(barButton("File", v -> showFileMenu(v)));
        topBar.addView(barButton("Edit", v -> showEditMenu(v)));
        topBar.addView(barButton("\u22EE", v -> showToolsMenu(v)));
        main.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        // Tabs row.
        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        themedSurfaces.add(tabsScroll);
        tabStrip = new LinearLayout(this);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setPadding(dp(6), dp(4), dp(6), dp(4));
        tabsScroll.addView(tabStrip);
        main.addView(tabsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        // Editors.
        editorFrame = new FrameLayout(this);
        main.addView(editorFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildSearchBar(main);
        buildSymbolRow(main);

        // Bottom mini toolbar.
        miniBar = new LinearLayout(this);
        miniBar.setOrientation(LinearLayout.HORIZONTAL);
        miniBar.setGravity(Gravity.CENTER_VERTICAL);
        themedSurfaces.add(miniBar);
        miniBar.addView(barButton("Open", v -> openFilePicker()));
        miniBar.addView(barButton("Save", v -> {
            if (active != null) saveDocument(active, null);
        }));
        miniBar.addView(barButton("\u21B6", v -> {
            if (active != null) active.editor.undo();
        }));
        miniBar.addView(barButton("\u21B7", v -> {
            if (active != null) active.editor.redo();
        }));
        miniBar.addView(barButton("Find", v -> showSearch()));
        miniBar.addView(barButton("\u2190", v -> moveCursor(-1)));
        miniBar.addView(barButton("\u2192", v -> moveCursor(1)));
        main.addView(miniBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        // Status bar.
        statusBar = new LinearLayout(this);
        statusBar.setOrientation(LinearLayout.HORIZONTAL);
        statusBar.setGravity(Gravity.CENTER_VERTICAL);
        statusBar.setPadding(dp(12), 0, dp(12), 0);
        themedSurfaces.add(statusBar);
        statusLeft = label("", 12, "muted");
        statusRight = label("", 12, "accent");
        statusBar.addView(statusLeft, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusBar.addView(statusRight);
        main.addView(statusBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(30)));

        buildDrawer();
        setContentView(root);
    }

    private void buildSearchBar(LinearLayout main) {
        searchBar = new LinearLayout(this);
        searchBar.setOrientation(LinearLayout.VERTICAL);
        searchBar.setPadding(dp(8), dp(4), dp(8), dp(4));
        searchBar.setVisibility(View.GONE);
        themedSurfaces.add(searchBar);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        findInput = searchInput("Find");
        row1.addView(findInput, new LinearLayout.LayoutParams(
                0, dp(42), 1f));
        caseButton = barButton("Aa", v -> {
            searchCaseSensitive = !searchCaseSensitive;
            styleToggle(caseButton, searchCaseSensitive);
            runSearch();
        });
        regexButton = barButton(".*", v -> {
            searchRegex = !searchRegex;
            styleToggle(regexButton, searchRegex);
            runSearch();
        });
        row1.addView(caseButton);
        row1.addView(regexButton);
        row1.addView(barButton("\u2191", v -> searchStep(false)));
        row1.addView(barButton("\u2193", v -> searchStep(true)));
        row1.addView(barButton("\u2715", v -> hideSearch()));
        searchBar.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        replaceInput = searchInput("Replace");
        row2.addView(replaceInput, new LinearLayout.LayoutParams(
                0, dp(42), 1f));
        row2.addView(barButton("Replace", v -> replaceOne()));
        row2.addView(barButton("Replace all", v -> replaceAll()));
        searchBar.addView(row2);

        findInput.addTextChangedListener(new SimpleTextWatcher(this::runSearch));
        main.addView(searchBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private EditText searchInput(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setTextSize(14);
        input.setPadding(dp(10), 0, dp(10), 0);
        themedInputs.add(input);
        return input;
    }

    private void styleToggle(Button button, boolean on) {
        if (on) {
            button.setBackground(roundedBg(theme.accent, 8));
            button.setTextColor(theme.onAccent);
            button.setTag("onAccent");
        } else {
            button.setBackgroundColor(Color.TRANSPARENT);
            button.setTextColor(theme.text);
            button.setTag("text");
        }
    }

    private void buildSymbolRow(LinearLayout main) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        themedSurfaces.add(scroll);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] symbols = {"Tab", "{", "}", "(", ")", "[", "]", ";", "=", "<",
                ">", "/", "\\", "\"", "'", ":", "_", "-", "+", "*", "#", "$", "@"};
        for (String symbol : symbols) {
            Button button = barButton(symbol, v ->
                    insertAtCursor("Tab".equals(symbol) ? "\t" : symbol));
            button.setTypeface(Typeface.MONOSPACE);
            row.addView(button);
        }
        scroll.addView(row);
        main.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
    }

    private void buildDrawer() {
        drawerScrim = new View(this);
        drawerScrim.setBackgroundColor(Color.argb(120, 0, 0, 0));
        drawerScrim.setVisibility(View.GONE);
        drawerScrim.setOnClickListener(v -> closeDrawer());
        root.addView(drawerScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        drawer = new LinearLayout(this);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setVisibility(View.GONE);
        int width = Math.min(dp(320),
                (int) (getResources().getDisplayMetrics().widthPixels * 0.85f));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                width, ViewGroup.LayoutParams.MATCH_PARENT);
        params.gravity = Gravity.START;
        root.addView(drawer, params);
    }

    private void rebuildDrawer() {
        drawer.removeAllViews();
        drawer.setBackgroundColor(theme.surface);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(18), dp(22), dp(18), dp(18));
        header.setBackgroundColor(Theme.INK);
        TextView logo = new TextView(this);
        logo.setText("</>");
        logo.setTextSize(30);
        logo.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        logo.setTextColor(Theme.CYAN);
        header.addView(logo);
        TextView name = new TextView(this);
        name.setText("JustEdit");
        name.setTextSize(22);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(Color.WHITE);
        header.addView(name);
        TextView sub = new TextView(this);
        sub.setText("V0.1.0  \u00B7  Powered by J4K iTeach, Inc.");
        sub.setTextSize(12);
        sub.setTextColor(Color.rgb(0xC4, 0xB5, 0xFD));
        header.addView(sub);
        drawer.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(16));
        scroll.addView(list);
        drawer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        list.addView(drawerItem("New file", v -> {
            closeDrawer();
            newUntitled();
        }));
        list.addView(drawerItem("Open file", v -> {
            closeDrawer();
            openFilePicker();
        }));

        List<String[]> pinned = parseFileList(settings.pinned());
        if (!pinned.isEmpty()) {
            list.addView(drawerHeader("Pinned"));
            for (String[] entry : pinned) list.addView(fileRow(entry, true));
        }
        List<String[]> recent = parseFileList(settings.recent());
        list.addView(drawerHeader("Recent files"));
        if (recent.isEmpty()) {
            TextView empty = label("No recent files yet.", 13, "muted");
            empty.setPadding(dp(12), dp(6), dp(12), dp(6));
            empty.setTextColor(theme.muted);
            list.addView(empty);
        } else {
            int shown = 0;
            for (String[] entry : recent) {
                if (shown++ >= 10) break;
                list.addView(fileRow(entry, isPinned(entry[0])));
            }
        }

        list.addView(drawerHeader("JustEdit"));
        list.addView(drawerItem("Settings", v -> {
            closeDrawer();
            showSettings();
        }));
        list.addView(drawerItem("Help & shortcuts", v -> {
            closeDrawer();
            showHelp();
        }));
        list.addView(drawerItem("About", v -> {
            closeDrawer();
            showAbout();
        }));
    }

    private TextView drawerHeader(String text) {
        TextView view = new TextView(this);
        view.setText(text.toUpperCase(Locale.US));
        view.setTextSize(11);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(theme.accentText);
        view.setPadding(dp(12), dp(16), dp(12), dp(4));
        return view;
    }

    private Button drawerItem(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setTextColor(theme.text);
        button.setPadding(dp(12), dp(10), dp(12), dp(10));
        button.setOnClickListener(listener);
        return button;
    }

    private View fileRow(String[] entry, boolean pinned) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button name = drawerItem(entry[1], v -> {
            closeDrawer();
            openUri(Uri.parse(entry[0]), true);
        });
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        row.addView(name, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button pin = new Button(this);
        pin.setText(pinned ? "\u2605" : "\u2606");
        pin.setTextSize(16);
        pin.setAllCaps(false);
        pin.setBackgroundColor(Color.TRANSPARENT);
        pin.setMinWidth(dp(44));
        pin.setMinimumWidth(dp(44));
        pin.setOnClickListener(v -> {
            togglePin(entry[0], entry[1]);
            rebuildDrawer();
        });
        pin.setTextColor(pinned ? theme.accentText : theme.muted);
        row.addView(pin);
        row.setOnLongClickListener(v -> {
            showFileListActions(entry);
            return true;
        });
        name.setOnLongClickListener(v -> {
            showFileListActions(entry);
            return true;
        });
        return row;
    }

    private void showFileListActions(String[] entry) {
        boolean pinned = isPinned(entry[0]);
        new AlertDialog.Builder(this)
                .setTitle(entry[1])
                .setItems(new CharSequence[]{
                        "Open",
                        pinned ? "Unpin" : "Pin",
                        "Remove from recent"}, (d, which) -> {
                    if (which == 0) {
                        closeDrawer();
                        openUri(Uri.parse(entry[0]), true);
                    } else if (which == 1) {
                        togglePin(entry[0], entry[1]);
                        rebuildDrawer();
                    } else {
                        removeFromList(true, entry[0]);
                        rebuildDrawer();
                    }
                })
                .show();
    }

    private void openDrawer() {
        rebuildDrawer();
        drawerScrim.setVisibility(View.VISIBLE);
        drawer.setVisibility(View.VISIBLE);
        drawer.bringToFront();
    }

    private void closeDrawer() {
        drawerScrim.setVisibility(View.GONE);
        drawer.setVisibility(View.GONE);
    }

    private void applyChromeTheme() {
        root.setBackgroundColor(theme.bg);
        for (View view : themedSurfaces) view.setBackgroundColor(theme.surface);
        for (TextView view : themedText) {
            Object tag = view.getTag();
            if ("muted".equals(tag)) view.setTextColor(theme.muted);
            else if ("accent".equals(tag)) view.setTextColor(theme.accentText);
            else if ("onAccent".equals(tag)) view.setTextColor(theme.onAccent);
            else view.setTextColor(theme.text);
        }
        for (EditText input : themedInputs) {
            input.setBackground(roundedBg(theme.surface2, 8));
            input.setTextColor(theme.text);
            input.setHintTextColor(theme.muted);
        }
        styleToggle(caseButton, searchCaseSensitive);
        styleToggle(regexButton, searchRegex);
        if (getWindow() != null) {
            getWindow().setStatusBarColor(theme.surface);
            getWindow().setNavigationBarColor(theme.surface);
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (theme.dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            decor.setSystemUiVisibility(flags);
        }
        rebuildTabs();
        if (drawer.getVisibility() == View.VISIBLE) rebuildDrawer();
    }

    /** TextWatcher with a single callback, to keep search wiring short. */
    private static final class SimpleTextWatcher implements android.text.TextWatcher {
        private final Runnable callback;

        SimpleTextWatcher(Runnable callback) {
            this.callback = callback;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {}

        @Override
        public void afterTextChanged(android.text.Editable s) {
            callback.run();
        }
    }

    // ------------------------------------------------------------------
    // Documents and tabs
    // ------------------------------------------------------------------

    private Document createDocument(String name, String text, Uri uri,
                                    FileIO.Decoded decoded, String languageId,
                                    boolean dirty, boolean largeMode) {
        if (docs.size() >= MAX_TABS) {
            toast("Tab limit reached (" + MAX_TABS + "). Close a tab first.");
            return null;
        }
        Document doc = new Document(name);
        doc.uri = uri;
        if (decoded != null) {
            doc.encoding = decoded.encoding;
            doc.bom = decoded.bom;
            doc.lineEnding = decoded.lineEnding;
        } else {
            doc.encoding = settings.defaultEncoding();
        }
        doc.languageId = languageId == null ? "plain" : languageId;
        doc.largeMode = largeMode;

        CodeEditor editor = new CodeEditor(this);
        doc.editor = editor;
        configureEditor(doc);
        doc.loading = true;
        editor.setText(text == null ? "" : text);
        doc.loading = false;
        doc.dirty = dirty;
        try {
            editor.setSelection(0, 0);
        } catch (Throwable ignored) {
        }
        editorFrame.addView(editor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        docs.add(doc);
        activate(doc);
        saveSession();
        return doc;
    }

    private void configureEditor(Document doc) {
        CodeEditor editor = doc.editor;
        editor.setTypefaceText(Typeface.MONOSPACE);
        editor.setTextSize(settings.fontSize());
        editor.setWordwrap(settings.wordWrap() && !doc.largeMode);
        editor.setLineNumberEnabled(settings.lineNumbers());
        editor.setEditable(!doc.readOnly && !doc.hexPreview);
        applyWhitespaceSetting(editor);
        editor.subscribeEvent(ContentChangeEvent.class, (event, unsubscribe) -> {
            if (!doc.loading && !doc.hexPreview) {
                if (!doc.dirty) {
                    doc.dirty = true;
                    rebuildTabs();
                }
                if (doc == active) updateStatus();
            }
        });
        editor.subscribeEvent(SelectionChangeEvent.class, (event, unsubscribe) -> {
            if (doc == active) updateStatus();
        });
        applyLanguage(doc);
    }

    private void applyWhitespaceSetting(CodeEditor editor) {
        try {
            editor.setNonPrintablePaintingFlags(settings.showWhitespace()
                    ? CodeEditor.FLAG_DRAW_WHITESPACE_LEADING
                            | CodeEditor.FLAG_DRAW_LINE_SEPARATOR
                            | CodeEditor.FLAG_DRAW_WHITESPACE_IN_SELECTION
                    : 0);
        } catch (Throwable ignored) {
        }
    }

    private void applyLanguage(Document doc) {
        TextMateSetup.apply(doc.editor, Languages.byId(doc.languageId),
                theme.dark, !doc.largeMode);
    }

    private void applySettingsToEditors() {
        for (Document doc : docs) {
            doc.editor.setTextSize(settings.fontSize());
            doc.editor.setWordwrap(settings.wordWrap() && !doc.largeMode);
            doc.editor.setLineNumberEnabled(settings.lineNumbers());
            applyWhitespaceSetting(doc.editor);
        }
    }

    private void newUntitled() {
        String name = "untitled-" + (untitledCounter++) + ".txt";
        createDocument(name, "", null, null, "plain", false, false);
    }

    private void activate(Document doc) {
        active = doc;
        for (Document other : docs) {
            other.editor.setVisibility(other == doc ? View.VISIBLE : View.GONE);
        }
        titleView.setText(doc == null ? "JustEdit" : doc.name);
        rebuildTabs();
        updateStatus();
    }

    private void rebuildTabs() {
        if (tabStrip == null) return;
        tabStrip.removeAllViews();
        for (Document doc : docs) {
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.HORIZONTAL);
            tab.setGravity(Gravity.CENTER_VERTICAL);
            tab.setPadding(dp(10), dp(4), dp(2), dp(4));
            tab.setBackground(roundedBg(
                    doc == active ? theme.highlight : theme.surface2, 10));
            LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            tabParams.setMargins(0, 0, dp(6), 0);
            tab.setLayoutParams(tabParams);

            TextView name = new TextView(this);
            name.setText((doc.dirty ? "\u25CF " : "") + doc.name);
            name.setTextSize(13);
            name.setSingleLine(true);
            name.setMaxWidth(dp(150));
            name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            name.setTextColor(doc == active ? theme.accentText : theme.text);
            if (doc == active) name.setTypeface(Typeface.DEFAULT_BOLD);
            tab.addView(name);

            Button close = new Button(this);
            close.setText("\u2715");
            close.setTextSize(12);
            close.setAllCaps(false);
            close.setBackgroundColor(Color.TRANSPARENT);
            close.setTextColor(theme.muted);
            close.setMinWidth(dp(32));
            close.setMinimumWidth(dp(32));
            close.setPadding(0, 0, 0, 0);
            close.setOnClickListener(v -> requestClose(doc));
            tab.addView(close);

            tab.setOnClickListener(v -> activate(doc));
            tabStrip.addView(tab);
        }
        Button plus = new Button(this);
        plus.setText("+");
        plus.setTextSize(18);
        plus.setAllCaps(false);
        plus.setBackgroundColor(Color.TRANSPARENT);
        plus.setTextColor(theme.accentText);
        plus.setMinWidth(dp(44));
        plus.setMinimumWidth(dp(44));
        plus.setOnClickListener(v -> newUntitled());
        tabStrip.addView(plus);
    }

    private void requestClose(Document doc) {
        if (doc.dirty && !doc.hexPreview) {
            new AlertDialog.Builder(this)
                    .setTitle("Unsaved changes")
                    .setMessage(doc.name + " has unsaved changes.")
                    .setPositiveButton("Save", (d, w) -> {
                        pendingCloseAfterSave = doc;
                        saveDocument(doc, () -> {
                            if (pendingCloseAfterSave == doc) {
                                pendingCloseAfterSave = null;
                                closeDocument(doc);
                            }
                        });
                    })
                    .setNegativeButton("Discard", (d, w) -> closeDocument(doc))
                    .setNeutralButton("Cancel", null)
                    .show();
        } else {
            closeDocument(doc);
        }
    }

    private void closeDocument(Document doc) {
        int index = docs.indexOf(doc);
        if (index < 0) return;
        docs.remove(doc);
        editorFrame.removeView(doc.editor);
        try {
            doc.editor.release();
        } catch (Throwable ignored) {
        }
        deleteDraft(doc);
        if (docs.isEmpty()) {
            active = null;
            newUntitled();
        } else if (active == doc) {
            activate(docs.get(Math.min(index, docs.size() - 1)));
        } else {
            rebuildTabs();
            updateStatus();
        }
        saveSession();
    }

    private void updateStatus() {
        if (statusLeft == null) return;
        if (active == null) {
            statusLeft.setText("");
            statusRight.setText("");
            titleView.setText("JustEdit");
            return;
        }
        titleView.setText(active.name);
        int line = 1;
        int column = 1;
        int lines = 1;
        try {
            CharPosition pos = active.editor.getCursor().getLeft();
            line = pos.line + 1;
            column = pos.column + 1;
            lines = active.editor.getText().getLineCount();
        } catch (Throwable ignored) {
        }
        statusLeft.setText("Ln " + line + ", Col " + column
                + "  \u00B7  " + lines + " lines");
        String state = active.hexPreview ? "Hex preview"
                : active.readOnly ? "Read only"
                : active.dirty ? "Unsaved" : "Saved";
        statusRight.setText(Languages.byId(active.languageId).name
                + "  \u00B7  " + active.encoding
                + "  \u00B7  " + active.lineEnding
                + "  \u00B7  " + state);
    }

    private void moveCursor(int delta) {
        if (active == null) return;
        try {
            Content text = active.editor.getText();
            CharPosition pos = active.editor.getCursor().getLeft();
            int line = pos.line;
            int column = pos.column + delta;
            if (column < 0) {
                if (line == 0) return;
                line--;
                column = text.getColumnCount(line);
            } else if (column > text.getColumnCount(line)) {
                if (line >= text.getLineCount() - 1) return;
                line++;
                column = 0;
            }
            active.editor.setSelection(line, column);
            active.editor.requestFocus();
        } catch (Throwable ignored) {
        }
    }

    /** Selection as [startLine, startCol, endLine, endCol], ordered. */
    private int[] selectionRange(Document doc) {
        try {
            CharPosition left = doc.editor.getCursor().getLeft();
            CharPosition right = doc.editor.getCursor().getRight();
            if (left.line < right.line
                    || (left.line == right.line && left.column <= right.column)) {
                return new int[]{left.line, left.column, right.line, right.column};
            }
            return new int[]{right.line, right.column, left.line, left.column};
        } catch (Throwable t) {
            return new int[]{0, 0, 0, 0};
        }
    }

    private boolean hasSelection(Document doc) {
        int[] r = selectionRange(doc);
        return r[0] != r[2] || r[1] != r[3];
    }

    private int offsetOf(Content text, int line, int column) {
        int offset = 0;
        int maxLine = Math.min(line, text.getLineCount() - 1);
        for (int i = 0; i < maxLine; i++) {
            offset += text.getColumnCount(i) + 1; // + LF separator
        }
        return offset + Math.min(column, text.getColumnCount(maxLine));
    }

    private String selectedText(Document doc) {
        if (!hasSelection(doc)) return "";
        int[] r = selectionRange(doc);
        String all = doc.editor.getText().toString();
        int start = Math.min(offsetOf(doc.editor.getText(), r[0], r[1]), all.length());
        int end = Math.min(offsetOf(doc.editor.getText(), r[2], r[3]), all.length());
        return start <= end ? all.substring(start, end) : "";
    }

    private void insertAtCursor(String insert) {
        if (active == null || active.hexPreview || active.readOnly) return;
        try {
            Content text = active.editor.getText();
            int[] r = selectionRange(active);
            if (hasSelection(active)) {
                text.replace(r[0], r[1], r[2], r[3], insert);
            } else {
                text.insert(r[0], r[1], insert);
            }
            int newLine = r[0];
            int newColumn = r[1];
            for (int i = 0; i < insert.length(); i++) {
                if (insert.charAt(i) == '\n') {
                    newLine++;
                    newColumn = 0;
                } else {
                    newColumn++;
                }
            }
            active.editor.setSelection(newLine, newColumn);
            active.editor.requestFocus();
        } catch (Throwable t) {
            toast("Insert failed: " + t.getMessage());
        }
    }

    /** Replace the whole document as one undoable edit. */
    private void replaceWholeDocument(Document doc, String newText) {
        try {
            Content text = doc.editor.getText();
            int lastLine = text.getLineCount() - 1;
            int lastColumn = text.getColumnCount(lastLine);
            CharPosition pos = doc.editor.getCursor().getLeft();
            text.replace(0, 0, lastLine, lastColumn, newText);
            int line = Math.min(pos.line, text.getLineCount() - 1);
            int column = Math.min(pos.column, text.getColumnCount(line));
            doc.editor.setSelection(line, column);
        } catch (Throwable t) {
            toast("Edit failed: " + t.getMessage());
        }
    }

    private void copyToClipboard(String label, String text) {
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text));
        }
    }

    private String clipboardText() {
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null && clipboard.hasPrimaryClip()
                && clipboard.getPrimaryClip() != null
                && clipboard.getPrimaryClip().getItemCount() > 0) {
            CharSequence text = clipboard.getPrimaryClip().getItemAt(0)
                    .coerceToText(this);
            return text == null ? "" : text.toString();
        }
        return "";
    }

    // ------------------------------------------------------------------
    // Menus
    // ------------------------------------------------------------------

    private void popup(View anchor, String[] items, Set<String> checked,
                       java.util.function.Consumer<String> action) {
        PopupMenu menu = new PopupMenu(this, anchor);
        for (int i = 0; i < items.length; i++) {
            android.view.MenuItem item = menu.getMenu().add(0, i, i, items[i]);
            if (checked != null && checked.contains(items[i])) {
                item.setCheckable(true);
                item.setChecked(true);
            }
        }
        menu.setOnMenuItemClickListener(item -> {
            action.accept(items[item.getItemId()]);
            return true;
        });
        menu.show();
    }

    private void showFileMenu(View anchor) {
        popup(anchor, new String[]{
                "New file", "Open file", "Save", "Save as", "Reload from disk",
                "Rename", "Share", "Properties", "Close tab"}, null, choice -> {
            if (active == null) return;
            switch (choice) {
                case "New file": newUntitled(); break;
                case "Open file": openFilePicker(); break;
                case "Save": saveDocument(active, null); break;
                case "Save as": saveAs(active); break;
                case "Reload from disk": reloadDocument(active); break;
                case "Rename": renameDocument(active); break;
                case "Share": shareDocument(active); break;
                case "Properties": showProperties(active); break;
                case "Close tab": requestClose(active); break;
                default: break;
            }
        });
    }

    private void showEditMenu(View anchor) {
        popup(anchor, new String[]{
                "Undo", "Redo", "Cut", "Copy", "Paste", "Select all",
                "Insert color", "Insert date/time"}, null, choice -> {
            if (active == null) return;
            switch (choice) {
                case "Undo": active.editor.undo(); break;
                case "Redo": active.editor.redo(); break;
                case "Cut": cutSelection(); break;
                case "Copy": copySelection(); break;
                case "Paste": insertAtCursor(clipboardText()); break;
                case "Select all":
                    active.editor.dispatchKeyEvent(new KeyEvent(0, 0,
                            KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, 0,
                            KeyEvent.META_CTRL_ON));
                    break;
                case "Insert color": showInsertColor(); break;
                case "Insert date/time":
                    insertAtCursor(new SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
                    break;
                default: break;
            }
        });
    }

    private void showToolsMenu(View anchor) {
        Set<String> checked = new LinkedHashSet<>();
        if (settings.wordWrap()) checked.add("Word wrap");
        if (settings.lineNumbers()) checked.add("Line numbers");
        if (active != null && active.readOnly) checked.add("Read only");
        popup(anchor, new String[]{
                "Search & replace", "Go to line", "Syntax",
                "Word wrap", "Read only", "Line numbers",
                "Font size +", "Font size -",
                "Format JSON", "Sort lines", "Remove duplicate lines",
                "Trim trailing spaces", "Uppercase", "Lowercase",
                "Statistics", "Settings", "About"}, checked, choice -> {
            if (active == null) return;
            switch (choice) {
                case "Search & replace": showSearch(); break;
                case "Go to line": showGoToLine(); break;
                case "Syntax": showSyntaxPicker(); break;
                case "Word wrap":
                    settings.setWordWrap(!settings.wordWrap());
                    applySettingsToEditors();
                    break;
                case "Read only":
                    active.readOnly = !active.readOnly;
                    active.editor.setEditable(!active.readOnly && !active.hexPreview);
                    updateStatus();
                    break;
                case "Line numbers":
                    settings.setLineNumbers(!settings.lineNumbers());
                    applySettingsToEditors();
                    break;
                case "Font size +": changeFontSize(1f); break;
                case "Font size -": changeFontSize(-1f); break;
                case "Format JSON": formatJson(); break;
                case "Sort lines": sortLines(); break;
                case "Remove duplicate lines": removeDuplicateLines(); break;
                case "Trim trailing spaces": trimTrailingSpaces(); break;
                case "Uppercase": changeCase(true); break;
                case "Lowercase": changeCase(false); break;
                case "Statistics": showProperties(active); break;
                case "Settings": showSettings(); break;
                case "About": showAbout(); break;
                default: break;
            }
        });
    }

    private void changeFontSize(float delta) {
        float size = Math.max(10f, Math.min(28f, settings.fontSize() + delta));
        settings.setFontSize(size);
        applySettingsToEditors();
        toast("Font size " + (int) size + "sp");
    }

    private void cutSelection() {
        if (active == null || !hasSelection(active)) {
            toast("Nothing selected");
            return;
        }
        copyToClipboard("JustEdit", selectedText(active));
        if (!active.readOnly && !active.hexPreview) {
            int[] r = selectionRange(active);
            try {
                active.editor.getText().delete(r[0], r[1], r[2], r[3]);
                active.editor.setSelection(r[0], r[1]);
            } catch (Throwable ignored) {
            }
        }
    }

    private void copySelection() {
        if (active == null) return;
        String text = hasSelection(active)
                ? selectedText(active) : active.editor.getText().toString();
        copyToClipboard("JustEdit", text);
        toast(hasSelection(active) ? "Selection copied" : "Whole file copied");
    }

    // ------------------------------------------------------------------
    // File operations (SAF only; no broad storage permission)
    // ------------------------------------------------------------------

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQ_OPEN);
        } catch (Exception e) {
            toast("No file picker available: " + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            if (requestCode == REQ_SAVE_AS) {
                pendingCloseAfterSave = null;
                if (pendingSaveAs != null && pendingSaveAs.uri == null) {
                    pendingSaveAs.uri = pendingSaveAsKeepUri;
                }
                pendingSaveAs = null;
                pendingSaveAsKeepUri = null;
            }
            return;
        }
        if (requestCode == REQ_OPEN) {
            List<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    Uri uri = data.getClipData().getItemAt(i).getUri();
                    if (uri != null) uris.add(uri);
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            for (Uri uri : uris) {
                takePersistable(uri);
                openUri(uri, true);
            }
        } else if (requestCode == REQ_SAVE_AS && data.getData() != null) {
            Uri uri = data.getData();
            takePersistable(uri);
            if (pendingSaveAs != null) {
                Document doc = pendingSaveAs;
                pendingSaveAs = null;
                pendingSaveAsKeepUri = null;
                doc.uri = uri;
                doc.name = FileIO.displayName(getContentResolver(), uri);
                doc.languageId = Languages.detect(doc.name,
                        firstLineOf(doc)).id;
                applyLanguage(doc);
                addRecent(uri.toString(), doc.name);
                saveDocument(doc, () -> {
                    if (pendingCloseAfterSave == doc) {
                        pendingCloseAfterSave = null;
                        closeDocument(doc);
                    }
                });
                rebuildTabs();
                updateStatus();
                saveSession();
            }
        } else if (requestCode == REQ_BACKUP_SETTINGS && data.getData() != null) {
            writeTextToUri(data.getData(), settings.toJson(), "Settings backed up");
        } else if (requestCode == REQ_RESTORE_SETTINGS && data.getData() != null) {
            readTextFromUri(data.getData(), text -> {
                if (settings.fromJson(text)) {
                    theme = Theme.of(resolveDark());
                    applyChromeTheme();
                    applySettingsToEditors();
                    for (Document doc : docs) applyLanguage(doc);
                    toast("Settings restored");
                } else {
                    toast("That file is not a JustEdit settings backup");
                }
            });
        }
    }

    private String firstLineOf(Document doc) {
        String text = doc.editor.getText().toString();
        int nl = text.indexOf('\n');
        return nl >= 0 ? text.substring(0, nl) : text;
    }

    private void takePersistable(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (SecurityException e) {
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // Session-only access; Save As still works.
            }
        }
    }

    private void openUri(Uri uri, boolean addToRecent) {
        for (Document doc : docs) {
            if (uri.equals(doc.uri)) {
                activate(doc);
                return;
            }
        }
        if (docs.size() >= MAX_TABS) {
            toast("Tab limit reached (" + MAX_TABS + "). Close a tab first.");
            return;
        }
        String name = FileIO.displayName(getContentResolver(), uri);
        long size = FileIO.displaySize(getContentResolver(), uri);
        if (size > FileIO.MAX_BYTES) {
            showMessage("File too large",
                    name + " is " + (size / (1024 * 1024)) + " MB. JustEdit V0.1 "
                            + "opens files up to 50 MB so editing stays stable.");
            return;
        }
        pendingOpens++;
        showProgress("Opening " + name + "...");
        new Thread(() -> {
            try {
                byte[] bytes;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new java.io.IOException("Cannot open file");
                    bytes = FileIO.readAll(in, FileIO.MAX_BYTES);
                }
                FileIO.Decoded decoded = FileIO.decode(bytes);
                runOnUiThread(() -> {
                    hideProgress();
                    if (decoded.binary) {
                        offerHexPreview(name, uri, bytes);
                        return;
                    }
                    pendingOpens--;
                    boolean large = bytes.length > FileIO.LARGE_BYTES;
                    String firstLine = decoded.text;
                    int nl = firstLine.indexOf('\n');
                    if (nl >= 0) firstLine = firstLine.substring(0, nl);
                    Document doc = createDocument(name, decoded.text, uri, decoded,
                            Languages.detect(name, firstLine).id, false, large);
                    if (doc != null) {
                        doc.sizeBytes = bytes.length;
                        if (addToRecent) addRecent(uri.toString(), name);
                        if (large) {
                            toast("Large file mode: word wrap and autocomplete off");
                        }
                        updateStatus();
                    }
                    if (docs.isEmpty() && pendingOpens == 0) newUntitled();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    hideProgress();
                    pendingOpens--;
                    if (docs.isEmpty() && pendingOpens == 0) newUntitled();
                    showMessage("Cannot open file",
                            name + "\n\n" + e.getMessage());
                });
            }
        }, "justedit-open").start();
    }

    private void offerHexPreview(String name, Uri uri, byte[] bytes) {
        new AlertDialog.Builder(this)
                .setTitle("Binary file")
                .setMessage(name + " looks like a binary file. JustEdit will not "
                        + "edit it as text (that would corrupt it). Open a "
                        + "read-only hex preview instead?")
                .setPositiveButton("Hex preview", (d, w) -> {
                    pendingOpens--;
                    Document doc = createDocument(name + " (hex)",
                            FileIO.hexDump(bytes, name), uri, null,
                            "plain", false, bytes.length > FileIO.LARGE_BYTES);
                    if (doc != null) {
                        doc.hexPreview = true;
                        doc.readOnly = true;
                        doc.editor.setEditable(false);
                        doc.sizeBytes = bytes.length;
                        updateStatus();
                    }
                })
                .setNegativeButton("Cancel", (d, w) -> {
                    pendingOpens--;
                    if (docs.isEmpty() && pendingOpens == 0) newUntitled();
                })
                .setOnCancelListener(d -> {
                    pendingOpens--;
                    if (docs.isEmpty() && pendingOpens == 0) newUntitled();
                })
                .show();
    }

    private void saveDocument(Document doc, Runnable onSaved) {
        if (doc.hexPreview) {
            toast("Hex preview is read-only");
            pendingCloseAfterSave = null;
            return;
        }
        if (doc.readOnly) {
            toast("Read only is on. Turn it off in the tools menu to save.");
            pendingCloseAfterSave = null;
            return;
        }
        if (doc.uri == null) {
            pendingSaveAs = doc;
            pendingSaveAsKeepUri = null;
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType(FileIO.mimeForName(doc.name));
            intent.putExtra(Intent.EXTRA_TITLE, doc.name);
            try {
                startActivityForResult(intent, REQ_SAVE_AS);
            } catch (Exception e) {
                toast("No file picker available: " + e.getMessage());
            }
            return;
        }
        String text = doc.editor.getText().toString();
        Uri uri = doc.uri;
        showProgress("Saving " + doc.name + "...");
        new Thread(() -> {
            try {
                byte[] bytes = FileIO.encode(text, doc.encoding, doc.bom,
                        doc.lineEnding);
                try (OutputStream out = getContentResolver()
                        .openOutputStream(uri, "wt")) {
                    if (out == null) throw new java.io.IOException("Cannot write file");
                    FileIO.writeAll(out, bytes);
                }
                runOnUiThread(() -> {
                    hideProgress();
                    doc.dirty = false;
                    doc.sizeBytes = bytes.length;
                    deleteDraft(doc);
                    addRecent(uri.toString(), doc.name);
                    rebuildTabs();
                    updateStatus();
                    toast("Saved " + doc.name);
                    if (onSaved != null) onSaved.run();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    hideProgress();
                    pendingCloseAfterSave = null;
                    new AlertDialog.Builder(this)
                            .setTitle("Save failed")
                            .setMessage(doc.name + "\n\n" + e.getMessage()
                                    + "\n\nYour text is still in the editor. "
                                    + "Try Save As to another location.")
                            .setPositiveButton("Save as", (d, w) -> {
                                doc.uri = null;
                                saveDocument(doc, onSaved);
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                });
            }
        }, "justedit-save").start();
    }

    private void saveAs(Document doc) {
        if (doc.hexPreview) {
            toast("Hex preview cannot be saved");
            return;
        }
        Uri keep = doc.uri;
        doc.uri = null;
        pendingSaveAs = doc;
        pendingSaveAsKeepUri = keep;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(FileIO.mimeForName(doc.name));
        intent.putExtra(Intent.EXTRA_TITLE, doc.name);
        try {
            startActivityForResult(intent, REQ_SAVE_AS);
        } catch (Exception e) {
            doc.uri = keep;
            pendingSaveAs = null;
            pendingSaveAsKeepUri = null;
            toast("No file picker available: " + e.getMessage());
        }
    }

    private void reloadDocument(Document doc) {
        if (doc.uri == null) {
            toast("This tab has no file on disk yet");
            return;
        }
        Runnable reload = () -> {
            showProgress("Reloading " + doc.name + "...");
            Uri uri = doc.uri;
            new Thread(() -> {
                try {
                    byte[] bytes;
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        if (in == null) throw new java.io.IOException("Cannot open file");
                        bytes = FileIO.readAll(in, FileIO.MAX_BYTES);
                    }
                    FileIO.Decoded decoded = FileIO.decode(bytes);
                    runOnUiThread(() -> {
                        hideProgress();
                        if (decoded.binary) {
                            showMessage("Binary file",
                                    "The file on disk is now binary. Reload cancelled "
                                            + "so your text is not lost.");
                            return;
                        }
                        CharPosition pos = doc.editor.getCursor().getLeft();
                        doc.loading = true;
                        doc.editor.setText(decoded.text);
                        doc.loading = false;
                        doc.encoding = decoded.encoding;
                        doc.bom = decoded.bom;
                        doc.lineEnding = decoded.lineEnding;
                        doc.dirty = false;
                        doc.sizeBytes = bytes.length;
                        try {
                            int line = Math.min(pos.line,
                                    doc.editor.getText().getLineCount() - 1);
                            int column = Math.min(pos.column,
                                    doc.editor.getText().getColumnCount(line));
                            doc.editor.setSelection(line, column);
                        } catch (Throwable ignored) {
                        }
                        rebuildTabs();
                        updateStatus();
                        toast("Reloaded " + doc.name);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        hideProgress();
                        showMessage("Reload failed", e.getMessage());
                    });
                }
            }, "justedit-reload").start();
        };
        if (doc.dirty) {
            new AlertDialog.Builder(this)
                    .setTitle("Reload from disk?")
                    .setMessage("Unsaved changes in " + doc.name + " will be lost.")
                    .setPositiveButton("Reload", (d, w) -> reload.run())
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            reload.run();
        }
    }

    private void renameDocument(Document doc) {
        if (doc.uri == null) {
            showInput("Rename tab", doc.name, newName -> {
                if (!newName.trim().isEmpty()) {
                    doc.name = newName.trim();
                    doc.languageId = Languages.detect(doc.name, firstLineOf(doc)).id;
                    applyLanguage(doc);
                    rebuildTabs();
                    updateStatus();
                }
            });
            return;
        }
        showInput("Rename file", doc.name, newName -> {
            String trimmed = newName.trim();
            if (trimmed.isEmpty() || trimmed.equals(doc.name)) return;
            new Thread(() -> {
                try {
                    Uri renamed = DocumentsContract.renameDocument(
                            getContentResolver(), doc.uri, trimmed);
                    runOnUiThread(() -> {
                        if (renamed != null) doc.uri = renamed;
                        doc.name = trimmed;
                        doc.languageId = Languages.detect(doc.name,
                                firstLineOf(doc)).id;
                        applyLanguage(doc);
                        addRecent(doc.uri.toString(), doc.name);
                        rebuildTabs();
                        updateStatus();
                        saveSession();
                        toast("Renamed to " + trimmed);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> showMessage("Rename failed",
                            e.getMessage() + "\n\nSome locations do not allow "
                                    + "renaming from apps. Use Save As instead."));
                }
            }, "justedit-rename").start();
        });
    }

    private void shareDocument(Document doc) {
        String text = doc.editor.getText().toString();
        Intent intent = new Intent(Intent.ACTION_SEND);
        if (text.length() <= 100000) {
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_SUBJECT, doc.name);
            intent.putExtra(Intent.EXTRA_TEXT, text);
        } else if (doc.uri != null && !doc.dirty) {
            intent.setType(FileIO.mimeForName(doc.name));
            intent.putExtra(Intent.EXTRA_STREAM, doc.uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else {
            toast("File is large. Save it first, then share.");
            return;
        }
        try {
            startActivity(Intent.createChooser(intent, "Share " + doc.name));
        } catch (Exception e) {
            toast("No app available to share: " + e.getMessage());
        }
    }

    private boolean handleIntent(Intent intent) {
        if (intent == null) return false;
        String action = intent.getAction();
        if (Intent.ACTION_VIEW.equals(action) || Intent.ACTION_EDIT.equals(action)) {
            Uri uri = intent.getData();
            if (uri != null) {
                takePersistable(uri);
                openUri(uri, true);
                return true;
            }
        } else if (Intent.ACTION_SEND.equals(action)) {
            Uri stream = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (stream != null) {
                takePersistable(stream);
                openUri(stream, true);
                return true;
            }
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text != null) {
                String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
                String name = subject == null || subject.trim().isEmpty()
                        ? "shared.txt" : subject.trim();
                if (!name.contains(".")) name += ".txt";
                createDocument(name, text, null, null,
                        Languages.detect(name, text).id, true, false);
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Recent / pinned / session lists ("uri\tname" per line)
    // ------------------------------------------------------------------

    private List<String[]> parseFileList(String stored) {
        List<String[]> out = new ArrayList<>();
        if (stored == null || stored.isEmpty()) return out;
        for (String line : stored.split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0) {
                out.add(new String[]{line.substring(0, tab), line.substring(tab + 1)});
            }
        }
        return out;
    }

    private String serializeFileList(List<String[]> list) {
        StringBuilder sb = new StringBuilder();
        for (String[] entry : list) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(entry[0]).append('\t')
                    .append(entry[1].replace("\n", " ").replace("\t", " "));
        }
        return sb.toString();
    }

    private void addRecent(String uri, String name) {
        List<String[]> list = parseFileList(settings.recent());
        list.removeIf(entry -> entry[0].equals(uri));
        list.add(0, new String[]{uri, name});
        while (list.size() > 30) list.remove(list.size() - 1);
        settings.setRecent(serializeFileList(list));
    }

    private boolean isPinned(String uri) {
        for (String[] entry : parseFileList(settings.pinned())) {
            if (entry[0].equals(uri)) return true;
        }
        return false;
    }

    private void togglePin(String uri, String name) {
        List<String[]> list = parseFileList(settings.pinned());
        boolean removed = list.removeIf(entry -> entry[0].equals(uri));
        if (!removed) list.add(0, new String[]{uri, name});
        settings.setPinned(serializeFileList(list));
    }

    private void removeFromList(boolean recentList, String uri) {
        List<String[]> list = parseFileList(
                recentList ? settings.recent() : settings.pinned());
        list.removeIf(entry -> entry[0].equals(uri));
        if (recentList) settings.setRecent(serializeFileList(list));
        else settings.setPinned(serializeFileList(list));
    }

    private void saveSession() {
        if (settings == null) return;
        StringBuilder sb = new StringBuilder();
        for (Document doc : docs) {
            if (doc.uri != null && !doc.hexPreview) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(doc.uri.toString());
            }
        }
        settings.setSessionUris(sb.toString());
    }

    private void restoreSessionOrNew() {
        if (settings.resumeSession()) {
            String stored = settings.sessionUris();
            if (!stored.isEmpty()) {
                Set<String> seen = new LinkedHashSet<>(
                        Arrays.asList(stored.split("\n")));
                for (String uri : seen) {
                    if (!uri.trim().isEmpty()) {
                        openUri(Uri.parse(uri.trim()), false);
                    }
                }
                if (!seen.isEmpty()) return;
            }
        }
        newUntitled();
    }

    // ------------------------------------------------------------------
    // Search & replace
    // ------------------------------------------------------------------

    private void showSearch() {
        searchBar.setVisibility(View.VISIBLE);
        findInput.requestFocus();
        if (active != null && hasSelection(active)) {
            String selected = selectedText(active);
            if (!selected.contains("\n") && selected.length() <= 200) {
                findInput.setText(selected);
                findInput.setSelection(selected.length());
            }
        }
        runSearch();
    }

    private void hideSearch() {
        searchBar.setVisibility(View.GONE);
        if (active != null) {
            try {
                active.editor.getSearcher().stopSearch();
            } catch (Throwable ignored) {
            }
            active.editor.requestFocus();
        }
    }

    private boolean runSearch() {
        if (active == null || searchBar.getVisibility() != View.VISIBLE) {
            return false;
        }
        String query = findInput.getText().toString();
        try {
            if (query.isEmpty()) {
                active.editor.getSearcher().stopSearch();
                return false;
            }
            if (searchRegex) Pattern.compile(query);
            active.editor.getSearcher().search(query,
                    new EditorSearcher.SearchOptions(
                            !searchCaseSensitive, searchRegex));
            return true;
        } catch (PatternSyntaxException e) {
            toast("Invalid regex: " + e.getDescription());
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private void searchStep(boolean next) {
        if (active == null) return;
        if (!runSearch()) return;
        try {
            boolean found = next
                    ? active.editor.getSearcher().gotoNext()
                    : active.editor.getSearcher().gotoPrevious();
            if (!found) toast("No more matches");
            updateStatus();
        } catch (Throwable t) {
            toast("Search failed: " + t.getMessage());
        }
    }

    private void replaceOne() {
        if (active == null || active.readOnly || active.hexPreview) return;
        if (!runSearch()) return;
        try {
            active.editor.getSearcher().replaceCurrentMatch(
                    replaceInput.getText().toString());
            active.editor.getSearcher().gotoNext();
            updateStatus();
        } catch (Throwable t) {
            toast("Replace failed: " + t.getMessage());
        }
    }

    private void replaceAll() {
        if (active == null || active.readOnly || active.hexPreview) return;
        String query = findInput.getText().toString();
        if (query.isEmpty()) return;
        if (!runSearch()) return;
        String replacement = replaceInput.getText().toString();
        new AlertDialog.Builder(this)
                .setTitle("Replace all?")
                .setMessage("Replace every match of \"" + query + "\" with \""
                        + replacement + "\" in " + active.name + "?")
                .setPositiveButton("Replace all", (d, w) -> {
                    try {
                        active.editor.getSearcher().replaceAll(replacement);
                        toast("Replaced all matches");
                        updateStatus();
                    } catch (Throwable t) {
                        toast("Replace all failed: " + t.getMessage());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------------
    // Tools
    // ------------------------------------------------------------------

    private void showGoToLine() {
        if (active == null) return;
        int total = active.editor.getText().getLineCount();
        showInput("Go to line (1-" + total + ")", "", value -> {
            try {
                int line = Integer.parseInt(value.trim());
                line = Math.max(1, Math.min(total, line));
                active.editor.setSelection(line - 1, 0);
                active.editor.requestFocus();
                updateStatus();
            } catch (NumberFormatException e) {
                toast("Enter a line number");
            }
        });
    }

    private void showSyntaxPicker() {
        if (active == null) return;
        String[] names = new String[Languages.ALL.size()];
        int checked = 0;
        for (int i = 0; i < Languages.ALL.size(); i++) {
            names[i] = Languages.ALL.get(i).name;
            if (Languages.ALL.get(i).id.equals(active.languageId)) checked = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("Syntax")
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    active.languageId = Languages.ALL.get(which).id;
                    applyLanguage(active);
                    updateStatus();
                    d.dismiss();
                })
                .show();
    }

    private void showInsertColor() {
        String[] colors = {"#7C3AED", "#22D3EE", "#14102E", "#EF4444",
                "#F59E0B", "#FBBF24", "#22C55E", "#3B82F6", "#EC4899",
                "#FFFFFF", "#9CA3AF", "#000000"};
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(16), dp(8), dp(16), dp(8));
        AlertDialog[] holder = new AlertDialog[1];
        for (int row = 0; row < 3; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 4; col++) {
                String hex = colors[row * 4 + col];
                Button swatch = new Button(this);
                swatch.setBackground(roundedBg(Color.parseColor(hex), 10));
                swatch.setOnClickListener(v -> {
                    insertAtCursor(hex);
                    if (holder[0] != null) holder[0].dismiss();
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                        0, dp(52), 1f);
                p.setMargins(dp(4), dp(4), dp(4), dp(4));
                line.addView(swatch, p);
            }
            grid.addView(line);
        }
        EditText custom = new EditText(this);
        custom.setHint("#RRGGBB");
        custom.setSingleLine(true);
        grid.addView(custom);
        holder[0] = new AlertDialog.Builder(this)
                .setTitle("Insert color")
                .setView(grid)
                .setPositiveButton("Insert hex", (d, w) -> {
                    String hex = custom.getText().toString().trim();
                    if (!hex.startsWith("#")) hex = "#" + hex;
                    try {
                        Color.parseColor(hex);
                        insertAtCursor(hex.toUpperCase(Locale.US));
                    } catch (IllegalArgumentException e) {
                        toast("Invalid hex color, use #RRGGBB");
                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        holder[0].show();
    }

    private void formatJson() {
        if (active == null || active.hexPreview) return;
        String text = active.editor.getText().toString().trim();
        try {
            String formatted;
            if (text.startsWith("{")) {
                formatted = new JSONObject(text).toString(2);
            } else if (text.startsWith("[")) {
                formatted = new JSONArray(text).toString(2);
            } else {
                showMessage("Format JSON",
                        "This document does not start with { or [, so it is not JSON.");
                return;
            }
            replaceWholeDocument(active, formatted + "\n");
            active.languageId = "json";
            applyLanguage(active);
            updateStatus();
            toast("JSON formatted");
        } catch (Exception e) {
            showMessage("Invalid JSON", e.getMessage());
        }
    }

    private List<String> documentLines(Document doc, boolean[] trailingNewline) {
        String text = doc.editor.getText().toString();
        trailingNewline[0] = text.endsWith("\n");
        String body = trailingNewline[0]
                ? text.substring(0, text.length() - 1) : text;
        return new ArrayList<>(Arrays.asList(body.split("\n", -1)));
    }

    private void applyLines(Document doc, List<String> lines, boolean trailing) {
        replaceWholeDocument(doc,
                String.join("\n", lines) + (trailing ? "\n" : ""));
    }

    private void sortLines() {
        if (active == null || active.hexPreview || active.readOnly) return;
        boolean[] trailing = new boolean[1];
        List<String> lines = documentLines(active, trailing);
        lines.sort(String.CASE_INSENSITIVE_ORDER);
        applyLines(active, lines, trailing[0]);
        toast("Lines sorted A-Z");
    }

    private void removeDuplicateLines() {
        if (active == null || active.hexPreview || active.readOnly) return;
        boolean[] trailing = new boolean[1];
        List<String> lines = documentLines(active, trailing);
        List<String> unique = new ArrayList<>(new LinkedHashSet<>(lines));
        applyLines(active, unique, trailing[0]);
        toast("Removed " + (lines.size() - unique.size()) + " duplicate lines");
    }

    private void trimTrailingSpaces() {
        if (active == null || active.hexPreview || active.readOnly) return;
        boolean[] trailing = new boolean[1];
        List<String> lines = documentLines(active, trailing);
        for (int i = 0; i < lines.size(); i++) {
            lines.set(i, lines.get(i).replaceAll("[ \\t]+$", ""));
        }
        applyLines(active, lines, trailing[0]);
        toast("Trailing spaces trimmed");
    }

    private void changeCase(boolean upper) {
        if (active == null || active.hexPreview || active.readOnly) return;
        if (hasSelection(active)) {
            String selected = selectedText(active);
            insertAtCursor(upper
                    ? selected.toUpperCase(Locale.US)
                    : selected.toLowerCase(Locale.US));
        } else {
            new AlertDialog.Builder(this)
                    .setTitle(upper ? "Uppercase whole file?" : "Lowercase whole file?")
                    .setMessage("Nothing is selected, so this applies to all of "
                            + active.name + ".")
                    .setPositiveButton("Apply", (d, w) -> {
                        String text = active.editor.getText().toString();
                        replaceWholeDocument(active, upper
                                ? text.toUpperCase(Locale.US)
                                : text.toLowerCase(Locale.US));
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }
    }

    private void showProperties(Document doc) {
        String text = doc.editor.getText().toString();
        int lines = doc.editor.getText().getLineCount();
        int chars = text.length();
        int words = text.trim().isEmpty()
                ? 0 : text.trim().split("\\s+").length;
        long bytes = doc.sizeBytes >= 0 ? doc.sizeBytes
                : FileIO.encode(text, doc.encoding, doc.bom, doc.lineEnding).length;
        String message = "Name: " + doc.name
                + "\nLocation: " + (doc.uri == null ? "Not saved yet" : doc.uri)
                + "\nSize: " + bytes + " bytes"
                + "\nLines: " + lines
                + "\nCharacters: " + chars
                + "\nWords: " + words
                + "\nLanguage: " + Languages.byId(doc.languageId).name
                + "\nEncoding: " + doc.encoding + (doc.bom ? " (BOM)" : "")
                + "\nLine ending: " + doc.lineEnding
                + "\nState: " + (doc.hexPreview ? "Hex preview (read-only)"
                        : doc.dirty ? "Unsaved changes" : "Saved");
        showMessage("Properties", message);
    }

    // ------------------------------------------------------------------
    // Settings, help, about
    // ------------------------------------------------------------------

    private void showSettings() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(12), dp(20), dp(20));
        scroll.addView(list);

        list.addView(settingsHeader("Theme"));
        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] modes = {
                {Settings.THEME_SYSTEM, "System"},
                {Settings.THEME_LIGHT, "Light"},
                {Settings.THEME_DARK, "Dark"}};
        List<Button> themeButtons = new ArrayList<>();
        for (String[] mode : modes) {
            Button button = new Button(this);
            button.setText(mode[1]);
            button.setAllCaps(false);
            themeButtons.add(button);
            button.setOnClickListener(v -> {
                settings.setThemeMode(mode[0]);
                theme = Theme.of(resolveDark());
                applyChromeTheme();
                for (Document doc : docs) applyLanguage(doc);
                for (int i = 0; i < modes.length; i++) {
                    styleSegment(themeButtons.get(i),
                            modes[i][0].equals(settings.themeMode()));
                }
            });
            themeRow.addView(button, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        for (int i = 0; i < modes.length; i++) {
            styleSegment(themeButtons.get(i),
                    modes[i][0].equals(settings.themeMode()));
        }
        list.addView(themeRow);
        TextView themeNote = new TextView(this);
        themeNote.setText("Violet #7C3AED is the same brand color in light and dark.");
        themeNote.setTextSize(12);
        themeNote.setTextColor(theme.muted);
        list.addView(themeNote);

        list.addView(settingsHeader("Editor"));
        LinearLayout fontRow = new LinearLayout(this);
        fontRow.setOrientation(LinearLayout.HORIZONTAL);
        fontRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView fontLabel = new TextView(this);
        fontLabel.setText("Font size");
        fontLabel.setTextColor(theme.text);
        fontLabel.setTextSize(15);
        fontRow.addView(fontLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView fontValue = new TextView(this);
        fontValue.setText((int) settings.fontSize() + "sp");
        fontValue.setTextColor(theme.accentText);
        Button fontMinus = barButton("-", v -> {
            changeFontSize(-1f);
            fontValue.setText((int) settings.fontSize() + "sp");
        });
        Button fontPlus = barButton("+", v -> {
            changeFontSize(1f);
            fontValue.setText((int) settings.fontSize() + "sp");
        });
        fontRow.addView(fontMinus);
        fontRow.addView(fontValue);
        fontRow.addView(fontPlus);
        list.addView(fontRow);

        list.addView(settingsSwitch("Word wrap", settings.wordWrap(), value -> {
            settings.setWordWrap(value);
            applySettingsToEditors();
        }));
        list.addView(settingsSwitch("Line numbers", settings.lineNumbers(), value -> {
            settings.setLineNumbers(value);
            applySettingsToEditors();
        }));
        list.addView(settingsSwitch("Show whitespace", settings.showWhitespace(), value -> {
            settings.setShowWhitespace(value);
            applySettingsToEditors();
        }));

        list.addView(settingsHeader("Files"));
        list.addView(settingsSwitch("Autosave drafts", settings.autosaveDraft(),
                value -> settings.setAutosaveDraft(value)));
        Button interval = settingsButton(
                "Draft interval: " + settings.autosaveIntervalSec() + "s", v -> {
                    int current = settings.autosaveIntervalSec();
                    int next = current < 30 ? 30 : current < 60 ? 60
                            : current < 120 ? 120 : 15;
                    settings.setAutosaveIntervalSec(next);
                    ((Button) v).setText("Draft interval: " + next + "s");
                });
        list.addView(interval);
        list.addView(settingsSwitch("Resume session", settings.resumeSession(),
                value -> settings.setResumeSession(value)));
        Button encoding = settingsButton(
                "New file encoding: " + settings.defaultEncoding(), v -> {
                    String current = settings.defaultEncoding();
                    String next = "UTF-8".equals(current) ? "UTF-16LE"
                            : "UTF-16LE".equals(current) ? "windows-1252" : "UTF-8";
                    settings.setDefaultEncoding(next);
                    ((Button) v).setText("New file encoding: " + next);
                });
        list.addView(encoding);

        list.addView(settingsHeader("Backup"));
        list.addView(settingsButton("Backup settings to file", v -> {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, "justedit-settings.json");
            try {
                startActivityForResult(intent, REQ_BACKUP_SETTINGS);
            } catch (Exception e) {
                toast("No file picker available: " + e.getMessage());
            }
        }));
        list.addView(settingsButton("Restore settings from file", v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            try {
                startActivityForResult(intent, REQ_RESTORE_SETTINGS);
            } catch (Exception e) {
                toast("No file picker available: " + e.getMessage());
            }
        }));

        new AlertDialog.Builder(this)
                .setTitle("Settings")
                .setView(scroll)
                .setPositiveButton("Done", null)
                .show();
    }

    private void styleSegment(Button button, boolean selected) {
        if (selected) {
            button.setBackground(roundedBg(theme.accent, 10));
            button.setTextColor(theme.onAccent);
        } else {
            button.setBackground(roundedBg(theme.surface2, 10));
            button.setTextColor(theme.text);
        }
    }

    private TextView settingsHeader(String text) {
        TextView view = new TextView(this);
        view.setText(text.toUpperCase(Locale.US));
        view.setTextSize(11);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(theme.accentText);
        view.setPadding(0, dp(18), 0, dp(6));
        return view;
    }

    private View settingsSwitch(String text, boolean initial,
                                java.util.function.Consumer<Boolean> onChange) {
        Switch toggle = new Switch(this);
        toggle.setText(text);
        toggle.setTextSize(15);
        toggle.setTextColor(theme.text);
        toggle.setChecked(initial);
        toggle.setPadding(0, dp(8), 0, dp(8));
        toggle.setOnCheckedChangeListener((v, checked) -> onChange.accept(checked));
        return toggle;
    }

    private Button settingsButton(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setTextColor(theme.text);
        button.setPadding(0, dp(10), 0, dp(10));
        button.setOnClickListener(listener);
        return button;
    }

    private void showHelp() {
        showMessage("Help & shortcuts",
                "Open files with the Open button or from any file manager "
                        + "(choose JustEdit). Files are accessed only through "
                        + "the system picker - JustEdit never asks for "
                        + "all-files access.\n\n"
                        + "Keyboard: Ctrl+S save, Ctrl+O open, Ctrl+N new tab, "
                        + "Ctrl+F find, Ctrl+Z undo, Ctrl+Y redo.\n\n"
                        + "Encoding, BOM and LF/CRLF line endings are detected "
                        + "on open and preserved on save. Binary files open "
                        + "as a read-only hex preview, never as editable text.\n\n"
                        + "Files over 10 MB use Large mode (word wrap and "
                        + "autocomplete off). V0.1 opens files up to 50 MB.\n\n"
                        + "Unsaved tabs are kept as private drafts and offered "
                        + "for restore on next launch.");
    }

    private void showAbout() {
        showMessage("About JustEdit",
                "JustEdit V0.1.0\n"
                        + "Powered by J4K iTeach, Inc.\n\n"
                        + "A fast, stable text and code editor for Android. "
                        + "No ads, no trackers, works offline. Your files "
                        + "never leave your device.\n\n"
                        + "Editor engine: Sora Editor by Rosemoe, licensed "
                        + "under LGPL-2.1. Syntax highlighting uses TextMate "
                        + "grammars written for JustEdit.\n\n"
                        + "Package: com.j4k.justedit");
    }

    // ------------------------------------------------------------------
    // Drafts / autosave
    // ------------------------------------------------------------------

    private File draftsDir() {
        File dir = new File(getFilesDir(), "drafts");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    private void scheduleAutosave() {
        autosaveRunnable = () -> {
            if (settings.autosaveDraft()) saveAllDrafts();
            handler.postDelayed(autosaveRunnable,
                    Math.max(10, settings.autosaveIntervalSec()) * 1000L);
        };
        handler.postDelayed(autosaveRunnable,
                Math.max(10, settings.autosaveIntervalSec()) * 1000L);
    }

    private void saveAllDrafts() {
        for (Document doc : docs) {
            if (!doc.dirty || doc.hexPreview) continue;
            try {
                File textFile = new File(draftsDir(), "draft_" + doc.id + ".txt");
                try (FileOutputStream out = new FileOutputStream(textFile)) {
                    out.write(doc.editor.getText().toString()
                            .getBytes(StandardCharsets.UTF_8));
                }
                Properties meta = new Properties();
                meta.setProperty("name", doc.name);
                meta.setProperty("uri", doc.uri == null ? "" : doc.uri.toString());
                meta.setProperty("encoding", doc.encoding);
                meta.setProperty("bom", String.valueOf(doc.bom));
                meta.setProperty("lineEnding", doc.lineEnding);
                meta.setProperty("languageId", doc.languageId);
                File metaFile = new File(draftsDir(), "draft_" + doc.id + ".meta");
                try (FileOutputStream out = new FileOutputStream(metaFile)) {
                    meta.store(out, "JustEdit draft");
                }
            } catch (Exception ignored) {
                // Draft saving must never interrupt editing.
            }
        }
    }

    private void deleteDraft(Document doc) {
        //noinspection ResultOfMethodCallIgnored
        new File(draftsDir(), "draft_" + doc.id + ".txt").delete();
        //noinspection ResultOfMethodCallIgnored
        new File(draftsDir(), "draft_" + doc.id + ".meta").delete();
    }

    private void offerDraftRestore() {
        if (draftOfferedThisProcess) return;
        draftOfferedThisProcess = true;
        File[] metas = draftsDir().listFiles(
                (dir, name) -> name.endsWith(".meta"));
        if (metas == null || metas.length == 0) return;
        // Autosave has not run yet in this process, so every draft found
        // at launch belongs to a previous session.
        List<File> pending = new ArrayList<>(Arrays.asList(metas));
        new AlertDialog.Builder(this)
                .setTitle("Restore unsaved drafts?")
                .setMessage(pending.size() + " unsaved draft(s) from a previous "
                        + "session were found.")
                .setPositiveButton("Restore", (d, w) -> restoreDrafts(pending))
                .setNegativeButton("Discard", (d, w) -> {
                    for (File meta : pending) {
                        String base = meta.getName().replace(".meta", "");
                        //noinspection ResultOfMethodCallIgnored
                        new File(draftsDir(), base + ".txt").delete();
                        //noinspection ResultOfMethodCallIgnored
                        meta.delete();
                    }
                })
                .show();
    }

    private void restoreDrafts(List<File> metas) {
        for (File metaFile : metas) {
            try {
                Properties meta = new Properties();
                try (InputStream in = new FileInputStream(metaFile)) {
                    meta.load(in);
                }
                String base = metaFile.getName().replace(".meta", "");
                File textFile = new File(draftsDir(), base + ".txt");
                String text;
                try (InputStream in = new FileInputStream(textFile)) {
                    text = new String(FileIO.readAll(in, FileIO.MAX_BYTES),
                            StandardCharsets.UTF_8);
                }
                FileIO.Decoded decoded = new FileIO.Decoded();
                decoded.encoding = meta.getProperty("encoding", "UTF-8");
                decoded.bom = Boolean.parseBoolean(meta.getProperty("bom", "false"));
                decoded.lineEnding = meta.getProperty("lineEnding", "LF");
                String uriText = meta.getProperty("uri", "");
                Document doc = createDocument(
                        meta.getProperty("name", "untitled.txt"), text,
                        uriText.isEmpty() ? null : Uri.parse(uriText),
                        decoded, meta.getProperty("languageId", "plain"),
                        true, text.length() > FileIO.LARGE_BYTES);
                if (doc == null) break;
                //noinspection ResultOfMethodCallIgnored
                textFile.delete();
                //noinspection ResultOfMethodCallIgnored
                metaFile.delete();
            } catch (Exception ignored) {
                // One bad draft must not block the others.
            }
        }
        rebuildTabs();
        updateStatus();
    }

    // ------------------------------------------------------------------
    // Small helpers
    // ------------------------------------------------------------------

    private void writeTextToUri(Uri uri, String text, String successMessage) {
        new Thread(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new java.io.IOException("Cannot write file");
                out.write(text.getBytes(StandardCharsets.UTF_8));
                out.flush();
                runOnUiThread(() -> toast(successMessage));
            } catch (Exception e) {
                runOnUiThread(() -> showMessage("Write failed", e.getMessage()));
            }
        }, "justedit-write").start();
    }

    private void readTextFromUri(Uri uri, java.util.function.Consumer<String> onRead) {
        new Thread(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new java.io.IOException("Cannot open file");
                String text = new String(FileIO.readAll(in, 1024 * 1024),
                        StandardCharsets.UTF_8);
                runOnUiThread(() -> onRead.accept(text));
            } catch (Exception e) {
                runOnUiThread(() -> showMessage("Read failed", e.getMessage()));
            }
        }, "justedit-read").start();
    }

    private void showProgress(String message) {
        hideProgress();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        layout.setPadding(dp(24), dp(20), dp(24), dp(20));
        layout.addView(new ProgressBar(this));
        TextView text = new TextView(this);
        text.setText(message);
        text.setPadding(dp(16), 0, 0, 0);
        layout.addView(text);
        progressDialog = new AlertDialog.Builder(this)
                .setView(layout)
                .setCancelable(false)
                .create();
        progressDialog.show();
    }

    private void hideProgress() {
        if (progressDialog != null) {
            progressDialog.dismiss();
            progressDialog = null;
        }
    }

    private void showMessage(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message == null ? "" : message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showInput(String title, String initial,
                           java.util.function.Consumer<String> onSubmit) {
        EditText input = new EditText(this);
        input.setText(initial);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSelection(input.getText().length());
        int pad = dp(20);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(pad, dp(8), pad, 0);
        wrap.addView(input);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(wrap)
                .setPositiveButton("OK", (d, w) ->
                        onSubmit.accept(input.getText().toString()))
                .setNegativeButton("Cancel", null)
                .show();
        input.requestFocus();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
