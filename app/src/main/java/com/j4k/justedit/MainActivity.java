package com.j4k.justedit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.UriPermission;
import android.content.res.Configuration;
import android.database.Cursor;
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
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import io.github.rosemoe.sora.event.ContentChangeEvent;
import io.github.rosemoe.sora.event.SelectionChangeEvent;
import io.github.rosemoe.sora.text.CharPosition;
import io.github.rosemoe.sora.text.Content;
import io.github.rosemoe.sora.widget.CodeEditor;
import io.github.rosemoe.sora.widget.EditorSearcher;

/**
 * JustEdit - original QuickEdit-style code editor.
 * Identity: ink indigo + violet + cyan (not J4K green). Same layout and
 * same violet brand color in light and dark.
 */
public class MainActivity extends Activity {
    private static final int REQ_OPEN = 1001;
    private static final int REQ_SAVE_AS = 1002;
    private static final int REQ_BACKUP_SETTINGS = 1003;
    private static final int REQ_RESTORE_SETTINGS = 1004;
    private static final int REQ_TREE = 1005;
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
    private LinearLayout emptyState;
    private LinearLayout searchBar;
    private LinearLayout bottomBar;
    private ImageButton runButton; // HTML only, hidden for other languages
    private FrameLayout previewOverlay;
    private TextView previewTitle;
    private TextView previewSubtitle;
    private WebView previewWeb;
    private ProgressBar previewProgress;
    private ImageButton previewDarkButton;
    private boolean previewDark;
    private long previewLoadStart;
    // HTML DevTools (Console / Elements / Network / Resources / Info)
    private LinearLayout devToolsSheet;
    private LinearLayout devContent;
    private LinearLayout devConsoleBar;
    private LinearLayout devInputBar;
    private ScrollView devScroll;
    private EditText devInput;
    private FrameLayout devFabWrap;
    private ImageButton devFab;
    private TextView devBadge;
    private final List<TextView> devTabViews = new ArrayList<>();
    private final List<TextView> devFilterViews = new ArrayList<>();
    private String devTab = "Console";
    private String devFilter = "All";
    private final List<String[]> devConsole = new ArrayList<>();
    private final List<String[]> devNetwork = new ArrayList<>();
    private final List<String[]> devResources = new ArrayList<>();
    private String devElements = "";
    private String devInfo = "";
    private int devErrorCount;
    private TextView titleView;
    private TextView subtitleView;
    private EditText findInput;
    private EditText replaceInput;
    private Button caseButton;
    private Button regexButton;
    private boolean searchCaseSensitive;
    private boolean searchRegex;
    private View drawerScrim;
    private LinearLayout drawer;
    // Full-screen panel overlay (Settings / About / Help / Storage /
    // File Station / Properties): own container, never a floating dialog.
    private LinearLayout panelOverlay;
    private TextView panelTitle;
    private LinearLayout panelActions;
    private LinearLayout panelContent;
    private String currentPanel; // null when no panel is open
    private Runnable panelRebuilder;
    private Runnable panelBackOverride;
    // File Station state
    private boolean fsAtHome = true;
    private final List<String[]> fsStack = new ArrayList<>(); // [docId, name]
    private List<FsEntry> fsEntries = new ArrayList<>();
    private String fsFilter = "";
    private boolean fsLoading;
    private boolean updateChecking;
    private String fsLoadedDocId;
    private boolean fsSkipNextLoad;
    private boolean fsLoadPending;
    private AlertDialog progressDialog;

    /** Views recolored on theme change, by tag: text/muted/accent. */
    private final List<TextView> themedText = new ArrayList<>();
    private final List<EditText> themedInputs = new ArrayList<>();
    private final List<View> themedSurfaces = new ArrayList<>();
    /** Icon views recolored on theme change, tag = text/muted/accent. */
    private final List<ImageView> themedIcons = new ArrayList<>();

    private Document pendingSaveAs;
    private String pendingSaveAsName; // exact name typed in Save As dialog
    private int pendingOpens;
    private Uri pendingSaveAsKeepUri;
    private Document pendingCloseAfterSave;
    private Runnable pendingSaveCallback;
    private final Set<Document> closingDocs =
            Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<String> pendingOpenUris = new LinkedHashSet<>();
    private Document previewDoc; // HTML doc whose folder feeds Run
    private int pendingDraftId = -1; // consumed by createDocument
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

        // Silent restore, never ask: unsaved drafts come back as unsaved
        // tabs, clean session files reopen, exactly as left.
        restoreDraftsSilently();
        boolean handledIntent = handleIntent(getIntent());
        if (!handledIntent) {
            restoreSessionTabs();
        }
        if (docs.isEmpty() && pendingOpens == 0) newUntitled();
        rebuildTabs();
        updateStatus();
        checkCrashLog();
        scheduleAutosave();
        maybeCheckForUpdates();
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
        // Leaving the screen always keeps session + drafts, silently.
        saveSession();
        saveAllDrafts();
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
        if (previewWeb != null) {
            try {
                previewWeb.destroy();
            } catch (Throwable ignored) {
            }
            previewWeb = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (previewOverlay != null
                && previewOverlay.getVisibility() == View.VISIBLE) {
            if (devToolsSheet != null
                    && devToolsSheet.getVisibility() == View.VISIBLE) {
                setDevToolsOpen(false);
            } else if (previewWeb != null && previewWeb.canGoBack()) {
                previewWeb.goBack();
            } else {
                closeHtmlPreview();
            }
            return;
        }
        if (currentPanel != null) {
            if (panelBackOverride != null) {
                Runnable back = panelBackOverride;
                panelBackOverride = null;
                back.run();
            } else if ("station".equals(currentPanel) && !fsAtHome) {
                fsGoUp();
            } else {
                closePanel();
            }
            return;
        }
        if (drawer.getVisibility() == View.VISIBLE) {
            closeDrawer();
            return;
        }
        if (searchBar.getVisibility() == View.VISIBLE) {
            hideSearch();
            return;
        }
        // No exit confirmation: drafts + session are already saved and
        // restore silently on next launch.
        saveSession();
        saveAllDrafts();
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
                    showFileStation();
                    return true;
                case KeyEvent.KEYCODE_N:
                    newUntitled();
                    return true;
                case KeyEvent.KEYCODE_F:
                    showSearch();
                    return true;
                case KeyEvent.KEYCODE_R:
                    if (isHtml(active)) {
                        runHtml();
                        return true;
                    }
                    break;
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
        button.setMinWidth(dp(44));
        button.setMinimumWidth(dp(44));
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setTag("text");
        button.setOnClickListener(listener);
        pressable(button, 0.94f);
        themedText.add(button);
        return button;
    }


    // ------------------------------------------------------------------
    // Animations: normal, smooth motion on every tap and surface -
    // press scale with a soft spring back, drawer/panel/preview slides,
    // menu fade. Short (140-260ms) so it never feels laggy.
    // ------------------------------------------------------------------

    private void pressable(View view) {
        pressable(view, 0.90f);
    }

    private void pressable(View view, float pressedScale) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(pressedScale).scaleY(pressedScale)
                            .setDuration(90)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(220)
                            .setInterpolator(new OvershootInterpolator(2.2f))
                            .start();
                    break;
                default:
                    break;
            }
            return false; // click / long-press still work normally
        });
    }

    private void fadeSlideIn(View view, float fromYDp, long durationMs) {
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(dp(fromYDp));
        view.animate().alpha(1f).translationY(0f)
                .setDuration(durationMs)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private int iconColor(String role) {
        if ("muted".equals(role)) return theme.muted;
        if ("accent".equals(role)) return theme.accentText;
        if ("onAccent".equals(role)) return theme.onAccent;
        return theme.text;
    }

    /** Tinted vector icon; recolored on theme change when themed=true. */
    private ImageView iconView(int res, String role, int sizeDp, boolean themed) {
        ImageView view = new ImageView(this);
        view.setImageResource(res);
        view.setColorFilter(iconColor(role));
        view.setTag(role);
        view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int px = dp(sizeDp);
        view.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        if (themed) themedIcons.add(view);
        return view;
    }

    /** Icon-only button: contentDescription + long-press label toast. */
    private ImageButton iconButton(int res, String label, String role,
                                   View.OnClickListener listener) {
        return iconButton(res, label, role, listener, true);
    }

    private ImageButton iconButton(int res, String label, String role,
                                   View.OnClickListener listener,
                                   boolean themed) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(res);
        button.setColorFilter(iconColor(role));
        button.setTag(role);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(10), dp(10), dp(10), dp(10));
        button.setContentDescription(label);
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        button.setOnClickListener(listener);
        button.setOnLongClickListener(v -> {
            toast(label);
            return true;
        });
        pressable(button);
        if (themed) themedIcons.add(button);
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

        // Top bar: menu icon, filename + status subtitle, File / Edit /
        // Tools as icon-only buttons.
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(4), 0, dp(4), 0);
        themedSurfaces.add(topBar);
        topBar.addView(iconButton(R.drawable.ic_menu, "Menu", "text",
                v -> openDrawer()));
        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        titleColumn.setGravity(Gravity.CENTER_VERTICAL);
        titleColumn.setPadding(dp(4), 0, dp(4), 0);
        titleView = label("JustEdit", 16, "text");
        titleView.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        // Status pill: readable at a glance, never faint tiny text.
        subtitleView = label("", 12.5f, "chip");
        subtitleView.setSingleLine(true);
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        subtitleView.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        subtitleView.setTextColor(theme.text);
        subtitleView.setBackground(roundedBg(theme.surface2, 8));
        subtitleView.setPadding(dp(8), dp(2), dp(8), dp(2));
        LinearLayout.LayoutParams subtitleParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleParams.setMargins(0, dp(2), 0, 0);
        subtitleView.setLayoutParams(subtitleParams);
        titleColumn.addView(titleView);
        titleColumn.addView(subtitleView);
        topBar.addView(titleColumn, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        topBar.addView(iconButton(R.drawable.ic_folder, "File", "text",
                v -> showFileMenu(v)));
        topBar.addView(iconButton(R.drawable.ic_edit, "Edit", "text",
                v -> showEditMenu(v)));
        topBar.addView(iconButton(R.drawable.ic_dots, "Tools", "text",
                v -> showToolsMenu(v)));
        main.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));

        // Tabs row.
        HorizontalScrollView tabsScroll = new HorizontalScrollView(this);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        themedSurfaces.add(tabsScroll);
        tabStrip = new LinearLayout(this);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setGravity(Gravity.CENTER_VERTICAL);
        tabStrip.setPadding(dp(6), dp(4), dp(6), dp(4));
        tabsScroll.addView(tabStrip);
        main.addView(tabsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));

        // Editors.
        editorFrame = new FrameLayout(this);
        main.addView(editorFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        buildEmptyState();

        buildSearchBar(main);
        buildBottomBar(main);
        buildDrawer();
        buildPanelOverlay();
        buildHtmlPreview();
        setContentView(root);
    }

    /** Shown when the last tab is closed - closing never spawns a
     *  replacement untitled tab that looks like a duplicate. */
    private void buildEmptyState() {
        emptyState = new LinearLayout(this);
        emptyState.setOrientation(LinearLayout.VERTICAL);
        emptyState.setGravity(Gravity.CENTER);
        emptyState.setPadding(dp(32), dp(32), dp(32), dp(32));
        emptyState.setVisibility(View.GONE);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setLayoutParams(new LinearLayout.LayoutParams(dp(72), dp(72)));
        emptyState.addView(logo);
        TextView title = label("No file open", 18, "text");
        title.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        title.setPadding(0, dp(16), 0, 0);
        title.setGravity(Gravity.CENTER);
        emptyState.addView(title);
        TextView sub = label("Create a new file or open one from "
                + "your folders.", 14, "muted");
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(18));
        emptyState.addView(sub);
        Button newButton = barButton("New file", v -> newUntitled());
        newButton.setBackground(roundedBg(theme.accent, 12));
        newButton.setTextColor(theme.onAccent);
        newButton.setTag("onAccent");
        newButton.setPadding(dp(22), dp(10), dp(22), dp(10));
        emptyState.addView(newButton);
        Button openButton = barButton("Open file",
                v -> showFileStation());
        openButton.setPadding(dp(22), dp(10), dp(22), dp(10));
        emptyState.addView(openButton);
        editorFrame.addView(emptyState, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /**
     * The one and only bottom navigation bar: undo, redo, divider,
     * scrollable symbol chips, Run (HTML only), search, save. No stacked
     * mini/status bars;
     * status lives in the top subtitle.
     */
    private void buildBottomBar(LinearLayout main) {
        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(2), 0, dp(2), 0);
        themedSurfaces.add(bottomBar);
        bottomBar.addView(iconButton(R.drawable.ic_undo, "Undo", "text", v -> {
            if (active != null) active.editor.undo();
        }));
        bottomBar.addView(iconButton(R.drawable.ic_redo, "Redo", "text", v -> {
            if (active != null) active.editor.redo();
        }));
        View divider = new View(this);
        divider.setBackgroundColor(theme.divider);
        divider.setTag("divider");
        themedSurfaces.add(divider);
        LinearLayout.LayoutParams dividerParams =
                new LinearLayout.LayoutParams(dp(1), dp(26));
        dividerParams.setMargins(dp(4), 0, dp(4), 0);
        bottomBar.addView(divider, dividerParams);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        String[] symbols = {"Tab", "{", "}", "(", ")", "[", "]", ";", "=",
                "<", ">", "/", "\\", "\"", "'", ":", "_", "-", "+", "*",
                "#", "$", "@"};
        for (String symbol : symbols) {
            TextView chip = new TextView(this);
            chip.setText(symbol);
            chip.setTextSize(14);
            chip.setTypeface(Typeface.MONOSPACE);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(10), dp(5), dp(10), dp(5));
            chip.setBackground(roundedBg(theme.surface2, 8));
            chip.setTag("chip");
            chip.setTextColor(theme.text);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            chipParams.setMargins(dp(2), 0, dp(2), 0);
            chip.setLayoutParams(chipParams);
            chip.setOnClickListener(v ->
                    insertAtCursor("Tab".equals(symbol) ? "\t" : symbol));
            pressable(chip, 0.92f);
            themedText.add(chip);
            chips.addView(chip);
        }
        scroll.addView(chips);
        bottomBar.addView(scroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        // Run appears only when the active language is HTML (.html/.htm/
        // .xhtml file, or HTML picked manually in Syntax). updateStatus()
        // owns its visibility; it starts hidden.
        runButton = iconButton(R.drawable.ic_play, "Run HTML", "accent",
                v -> runHtml());
        runButton.setVisibility(View.GONE);
        bottomBar.addView(runButton);
        bottomBar.addView(iconButton(R.drawable.ic_search, "Search", "text",
                v -> showSearch()));
        bottomBar.addView(iconButton(R.drawable.ic_save, "Save", "accent",
                v -> {
                    if (active != null) saveDocument(active, null);
                }));
        main.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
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
        row1.addView(iconButton(R.drawable.ic_up, "Previous match", "text",
                v -> searchStep(false)));
        row1.addView(iconButton(R.drawable.ic_down, "Next match", "text",
                v -> searchStep(true)));
        row1.addView(iconButton(R.drawable.ic_close, "Close search", "text",
                v -> hideSearch()));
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
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(20), dp(16), dp(16));
        header.setBackgroundColor(Theme.INK);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        header.addView(logo);
        LinearLayout headerText = new LinearLayout(this);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(dp(12), 0, 0, 0);
        TextView name = new TextView(this);
        name.setText("JustEdit");
        name.setTextSize(17);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setTextColor(Color.WHITE);
        headerText.addView(name);
        TextView sub = new TextView(this);
        sub.setText("V" + appVersion() + "  \u00B7  Powered by J4K iTeach, Inc.");
        sub.setTextSize(12);
        sub.setTextColor(Color.rgb(0xC4, 0xB5, 0xFD));
        headerText.addView(sub);
        header.addView(headerText);
        drawer.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(16));
        scroll.addView(list);
        drawer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        list.addView(drawerItem(R.drawable.ic_new_file, "New file", v -> {
            closeDrawer();
            newUntitled();
        }));
        list.addView(drawerItem(R.drawable.ic_folder_open, "Open file", v -> {
            closeDrawer();
            showFileStation();
        }));

        // Pinned + Recent live inside their own rounded containers and
        // are capped at 5 rows in the drawer, so many files can never
        // make the left menu huge. The rest are one tap away in the
        // full-screen Recent files panel.
        List<String[]> pinned = parseFileList(settings.pinned());
        if (!pinned.isEmpty()) {
            list.addView(drawerHeader("Pinned"));
            LinearLayout pinnedBox = drawerFileContainer();
            int shownPinned = 0;
            for (String[] entry : pinned) {
                if (shownPinned++ >= 5) break;
                pinnedBox.addView(fileRow(entry, true));
            }
            if (pinned.size() > 5) {
                pinnedBox.addView(viewAllRow(
                        "View all pinned (" + pinned.size() + ")"));
            }
            list.addView(pinnedBox);
        }
        List<String[]> recent = parseFileList(settings.recent());
        list.addView(drawerHeader("Recent files"));
        LinearLayout recentBox = drawerFileContainer();
        if (recent.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No recent files yet.");
            empty.setTextSize(13);
            empty.setPadding(dp(12), dp(10), dp(12), dp(10));
            empty.setTextColor(theme.muted);
            recentBox.addView(empty);
        } else {
            int shown = 0;
            for (String[] entry : recent) {
                if (shown++ >= 5) break;
                recentBox.addView(fileRow(entry, isPinned(entry[0])));
            }
            if (recent.size() > 5) {
                recentBox.addView(viewAllRow(
                        "View all recent files (" + recent.size() + ")"));
            }
        }
        list.addView(recentBox);

        list.addView(drawerHeader("JustEdit"));
        list.addView(drawerItem(R.drawable.ic_storage, "Storage Manager", v -> {
            closeDrawer();
            showStorageManager();
        }));
        list.addView(drawerItem(R.drawable.ic_settings, "Settings", v -> {
            closeDrawer();
            showSettings();
        }));
        list.addView(drawerItem(R.drawable.ic_help, "Help & shortcuts", v -> {
            closeDrawer();
            showHelp();
        }));
        list.addView(drawerItem(R.drawable.ic_info, "About", v -> {
            closeDrawer();
            showAbout();
        }));

        // Download banner pinned at the very bottom of the drawer -
        // but ONLY when a newer GitHub release exists. No new release,
        // no button: it stays completely hidden.
        if (updateAvailable()) {
            drawer.addView(drawerUpdateFooter());
        }
    }

    private String appVersion() {
        try {
            String version = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
            return version == null ? "0.3.5" : version;
        } catch (Exception e) {
            return "0.3.5";
        }
    }

    private static int compareVersions(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int va = i < pa.length ? parseVersionPart(pa[i]) : 0;
            int vb = i < pb.length ? parseVersionPart(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static int parseVersionPart(String part) {
        try {
            return Integer.parseInt(part.replaceAll("[^0-9].*$", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    private boolean updateAvailable() {
        String latest = settings.latestVersion();
        return !latest.isEmpty()
                && compareVersions(latest, appVersion()) > 0;
    }

    /**
     * Download banner at the very bottom of the drawer. Only ever
     * added when updateAvailable() is true - hidden otherwise.
     */
    private View drawerUpdateFooter() {
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(16), dp(12), dp(12), dp(12));
        footer.setBackgroundColor(Theme.VIOLET);
        footer.addView(iconView(R.drawable.ic_update, "onAccent", 24,
                false));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(14), 0, dp(8), 0);
        TextView title = new TextView(this);
        title.setTextSize(14);
        title.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        title.setText("Update available \u2014 V"
                + settings.latestVersion());
        title.setTextColor(Color.WHITE);
        TextView sub = new TextView(this);
        sub.setTextSize(12);
        sub.setText("Tap to download the new release");
        sub.setTextColor(Color.rgb(0xED, 0xE9, 0xFE));
        texts.addView(title);
        texts.addView(sub);
        footer.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        footer.addView(iconView(R.drawable.ic_chevron_right, "onAccent",
                20, false));
        footer.setOnClickListener(v -> {
            String url = settings.latestUrl();
            if (url == null || url.isEmpty()) {
                url = "https://github.com/J4K-iTeach/JustEdit"
                        + "/releases/tag/justedit-latest";
            }
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse(url)));
            } catch (Exception e) {
                toast("No browser available");
            }
        });
        return footer;
    }

    /** Automatic check at most once an hour, only if enabled. */
    private void maybeCheckForUpdates() {
        if (!settings.checkUpdates()) return;
        long age = System.currentTimeMillis() - settings.lastUpdateCheck();
        if (age >= 0 && age < 60L * 60 * 1000) return;
        checkForUpdates(false);
    }

    /**
     * Ask GitHub for the justedit-latest release and compare its version
     * with this build. Sends no file or personal data - a plain GET.
     * Result is cached; the drawer footer shows an available update.
     */
    private void checkForUpdates(boolean manual) {
        if (updateChecking) return;
        if (!manual && !settings.checkUpdates()) return;
        updateChecking = true;
        if (drawer != null && drawer.getVisibility() == View.VISIBLE) {
            rebuildDrawer();
        }
        new Thread(() -> {
            String version = null;
            String url = "";
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(
                        "https://api.github.com/repos/J4K-iTeach/JustEdit"
                                + "/releases/tags/justedit-latest")
                        .openConnection();
                connection.setConnectTimeout(6000);
                connection.setReadTimeout(6000);
                connection.setRequestProperty("Accept",
                        "application/vnd.github+json");
                connection.setRequestProperty("User-Agent",
                        "JustEdit/" + appVersion());
                if (connection.getResponseCode() == 200) {
                    StringBuilder body = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(
                                    connection.getInputStream(),
                                    StandardCharsets.UTF_8))) {
                        char[] buffer = new char[4096];
                        int read;
                        while ((read = reader.read(buffer)) > 0
                                && body.length() < 262144) {
                            body.append(buffer, 0, read);
                        }
                    }
                    JSONObject release = new JSONObject(body.toString());
                    Matcher matcher = Pattern.compile(
                            "V?(\\d+\\.\\d+\\.\\d+)")
                            .matcher(release.optString("name", ""));
                    if (matcher.find()) version = matcher.group(1);
                    url = release.optString("html_url", "");
                }
            } catch (Exception ignored) {
                // Offline or GitHub unreachable: keep the cached state.
            } finally {
                if (connection != null) connection.disconnect();
            }
            final String foundVersion = version;
            final String foundUrl = url;
            runOnUiThread(() -> {
                updateChecking = false;
                if (foundVersion != null) {
                    settings.setUpdateInfo(System.currentTimeMillis(),
                            foundVersion, foundUrl);
                }
                if (drawer != null
                        && drawer.getVisibility() == View.VISIBLE) {
                    rebuildDrawer();
                }
                if (manual) {
                    if (foundVersion == null) {
                        toast("Could not check - no connection to GitHub");
                    } else if (updateAvailable()) {
                        toast("Update available: V" + foundVersion
                                + " - see the bottom of the menu");
                    } else {
                        toast("JustEdit V" + appVersion()
                                + " is up to date");
                    }
                }
            });
        }, "justedit-update-check").start();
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

    /** Drawer row: icon + normal 14sp label. */
    private View drawerItem(int iconRes, String text,
                            View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.addView(iconView(iconRes, "accent", 24, false));
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(14);
        label.setTextColor(theme.text);
        label.setPadding(dp(14), 0, 0, 0);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(listener);
        return row;
    }

    /** Rounded container that groups pinned/recent rows in the drawer. */
    private LinearLayout drawerFileContainer() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundedBg(theme.surface2, 14));
        box.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(4), dp(2), dp(4), dp(6));
        box.setLayoutParams(params);
        return box;
    }

    private View viewAllRow(String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(8), dp(10));
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(13.5f);
        label.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        label.setTextColor(theme.accentText);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(iconView(R.drawable.ic_chevron_right, "accent", 20,
                false));
        row.setOnClickListener(v -> {
            closeDrawer();
            showRecentFiles();
        });
        pressable(row, 0.98f);
        return row;
    }

    /** Full-screen list of every pinned + recent file. */
    private void showRecentFiles() {
        openPanel("recent", "Recent files", () -> {
            clearPanel();
            List<String[]> pinned = parseFileList(settings.pinned());
            if (!pinned.isEmpty()) {
                panelSection("Pinned");
                LinearLayout card = panelCard();
                for (String[] entry : pinned) {
                    card.addView(fileRow(entry, true));
                }
            }
            List<String[]> recent = parseFileList(settings.recent());
            panelSection("Recent files");
            LinearLayout card = panelCard();
            if (recent.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText("No recent files yet. Files you open "
                        + "or save will appear here.");
                empty.setTextSize(13.5f);
                empty.setTextColor(theme.muted);
                empty.setPadding(dp(12), dp(12), dp(12), dp(12));
                card.addView(empty);
            } else {
                for (String[] entry : recent) {
                    card.addView(fileRow(entry, isPinned(entry[0])));
                }
            }
            if (!recent.isEmpty()) {
                panelSection("Manage");
                LinearLayout manage = panelCard();
                panelActionRow(manage, R.drawable.ic_trash,
                        "Clear recent files",
                        "Pinned files are kept", null, v ->
                        confirmClear("Clear recent files?",
                                "The recent list will be emptied. "
                                        + "Your files are not deleted.",
                                () -> {
                                    settings.setRecent("");
                                    refreshFileLists();
                                }));
            }
        });
    }

    private void refreshFileLists() {
        if (drawer != null && drawer.getVisibility() == View.VISIBLE) {
            rebuildDrawer();
        }
        if ("recent".equals(currentPanel) && panelRebuilder != null) {
            panelRebuilder.run();
        }
    }

    /**
     * One pinned/recent row inside its container: file icon, name,
     * language line, pin marker when pinned, and a horizontal
     * three-dots (•••) button for Open / Pin / Remove.
     */
    private View fileRow(String[] entry, boolean pinned) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(7), dp(2), dp(7));
        row.addView(iconView(fileIconFor(entry[1]), "accent", 22, false));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(4), 0);
        TextView name = new TextView(this);
        name.setText(entry[1]);
        name.setTextSize(14);
        name.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        name.setTextColor(theme.text);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        texts.addView(name);
        TextView sub = new TextView(this);
        sub.setText(Languages.detect(entry[1], "").name
                + (pinned ? "  \u00B7  Pinned" : ""));
        sub.setTextSize(11.5f);
        sub.setTextColor(theme.muted);
        sub.setSingleLine(true);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (pinned) {
            row.addView(iconView(R.drawable.ic_pin, "accent", 16, false));
        }
        ImageButton more = iconButton(R.drawable.ic_more,
                "More actions for " + entry[1], "muted",
                v -> showFileListActions(entry, v), false);
        more.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        more.setPadding(dp(8), dp(8), dp(8), dp(8));
        row.addView(more);
        row.setOnClickListener(v -> {
            closeDrawer();
            if (currentPanel != null) closePanel();
            openUri(Uri.parse(entry[0]), true);
        });
        row.setOnLongClickListener(v -> {
            showFileListActions(entry, row);
            return true;
        });
        pressable(row, 0.98f);
        return row;
    }

    private int fileIconFor(String name) {
        String languageId = Languages.detect(name, "").id;
        return "plain".equals(languageId)
                ? R.drawable.ic_file : R.drawable.ic_file_code;
    }

    private void showFileListActions(String[] entry, View anchor) {
        boolean pinned = isPinned(entry[0]);
        boolean inRecent = false;
        for (String[] e : parseFileList(settings.recent())) {
            if (e[0].equals(entry[0])) inRecent = true;
        }
        List<MenuEntry> items = new ArrayList<>();
        items.add(MenuEntry.item(R.drawable.ic_folder_open, "Open", () -> {
            closeDrawer();
            if (currentPanel != null) closePanel();
            openUri(Uri.parse(entry[0]), true);
        }));
        items.add(MenuEntry.item(R.drawable.ic_pin,
                pinned ? "Unpin" : "Pin", () -> {
                    togglePin(entry[0], entry[1]);
                    refreshFileLists();
                }));
        if (inRecent) {
            items.add(MenuEntry.item(R.drawable.ic_close,
                    "Remove from recent", () -> {
                        removeFromList(true, entry[0]);
                        refreshFileLists();
                    }));
        }
        if (pinned) {
            items.add(MenuEntry.item(R.drawable.ic_close,
                    "Remove from pinned", () -> {
                        removeFromList(false, entry[0]);
                        refreshFileLists();
                    }));
        }
        items.add(MenuEntry.item(R.drawable.ic_copy, "Copy location",
                () -> {
                    copyToClipboard("File location", entry[0]);
                    toast("Location copied");
                }));
        showAnchoredMenu(anchor, items);
    }

    private void openDrawer() {
        rebuildDrawer();
        maybeCheckForUpdates();
        drawerScrim.animate().cancel();
        drawerScrim.setAlpha(0f);
        drawerScrim.setVisibility(View.VISIBLE);
        drawerScrim.animate().alpha(1f).setDuration(220).start();
        drawer.animate().cancel();
        drawer.setVisibility(View.VISIBLE);
        drawer.setTranslationX(-drawer.getLayoutParams().width);
        drawer.animate().translationX(0f).setDuration(260)
                .setInterpolator(new DecelerateInterpolator()).start();
        drawer.bringToFront();
    }

    private void closeDrawer() {
        if (drawer.getVisibility() != View.VISIBLE) return;
        drawerScrim.animate().alpha(0f).setDuration(200)
                .withEndAction(() -> drawerScrim.setVisibility(View.GONE))
                .start();
        drawer.animate().translationX(-drawer.getLayoutParams().width)
                .setDuration(220)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    drawer.setVisibility(View.GONE);
                    drawer.setTranslationX(0f);
                }).start();
    }

    private void applyChromeTheme() {
        root.setBackgroundColor(theme.bg);
        for (View view : themedSurfaces) {
            if ("divider".equals(view.getTag())) {
                view.setBackgroundColor(theme.divider);
            } else {
                view.setBackgroundColor(theme.surface);
            }
        }
        for (TextView view : themedText) {
            Object tag = view.getTag();
            if ("muted".equals(tag)) view.setTextColor(theme.muted);
            else if ("accent".equals(tag)) view.setTextColor(theme.accentText);
            else if ("onAccent".equals(tag)) view.setTextColor(theme.onAccent);
            else view.setTextColor(theme.text);
            if ("chip".equals(tag)) {
                view.setBackground(roundedBg(theme.surface2, 8));
            }
        }
        for (ImageView view : themedIcons) {
            view.setColorFilter(iconColor(String.valueOf(view.getTag())));
        }
        for (EditText input : themedInputs) {
            input.setBackground(roundedBg(theme.surface2, 8));
            input.setTextColor(theme.text);
            input.setHintTextColor(theme.muted);
        }
        if (caseButton != null) styleToggle(caseButton, searchCaseSensitive);
        if (regexButton != null) styleToggle(regexButton, searchRegex);
        if (getWindow() != null) {
            getWindow().setStatusBarColor(theme.surface);
            getWindow().setNavigationBarColor(theme.surface);
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (theme.dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            decor.setSystemUiVisibility(flags);
        }
        if (panelOverlay != null) panelOverlay.setBackgroundColor(theme.bg);
        rebuildTabs();
        updateStatus();
        if (drawer != null && drawer.getVisibility() == View.VISIBLE) {
            rebuildDrawer();
        }
        if (currentPanel != null && panelRebuilder != null) {
            panelRebuilder.run();
        }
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
        if (uri != null && !name.endsWith(" (hex)")) {
            for (Document existing : docs) {
                if (uri.equals(existing.uri) && !existing.hexPreview) {
                    activate(existing);
                    return existing;
                }
            }
        }
        if (docs.size() >= MAX_TABS) {
            toast("Tab limit reached (" + MAX_TABS + "). Close a tab first.");
            return null;
        }
        Document doc = pendingDraftId >= 0
                ? new Document(name, pendingDraftId) : new Document(name);
        pendingDraftId = -1;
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
        editor.setTabWidth(4);
        // No keyboard suggestions/autocorrect: Samsung/Gboard were
        // auto-inserting spaces while typing code.
        editor.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        applyWordWrap(doc);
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
        // Auto-indent copies leading spaces on Enter - right for code,
        // wrong for plain text where it looks like spaces appear alone.
        try {
            doc.editor.getProps().autoIndent =
                    !"plain".equals(doc.languageId);
        } catch (Throwable ignored) {
        }
        TextMateSetup.apply(doc.editor, Languages.byId(doc.languageId),
                theme.dark, !doc.largeMode);
    }

    /**
     * Word wrap that really fits the screen: antiWordBreaking=false,
     * so long code/words break at the edge instead of running pahaba
     * past the screen (the old setWordwrap(true) default kept whole
     * words unbroken).
     */
    private void applyWordWrap(Document doc) {
        doc.editor.setWordwrap(settings.wordWrap() && !doc.largeMode,
                false);
    }

    private void applySettingsToEditors() {
        for (Document doc : docs) {
            doc.editor.setTextSize(settings.fontSize());
            applyWordWrap(doc);
            doc.editor.setLineNumberEnabled(settings.lineNumbers());
            applyWhitespaceSetting(doc.editor);
        }
    }

    private void newUntitled() {
        String name;
        boolean taken;
        do {
            name = "untitled-" + (untitledCounter++) + ".txt";
            taken = false;
            for (Document doc : docs) {
                if (name.equals(doc.name)) taken = true;
            }
        } while (taken);
        createDocument(name, "", null, null, "plain", false, false);
    }

    private void activate(Document doc) {
        active = doc;
        if (doc == null) {
            rebuildTabs();
            updateStatus();
            return;
        }
        for (Document other : docs) {
            other.editor.setVisibility(other == doc ? View.VISIBLE : View.GONE);
        }
        titleView.setText(doc == null ? "JustEdit" : doc.name);
        if (doc != null) {
            doc.editor.animate().cancel();
            doc.editor.setAlpha(0.55f);
            doc.editor.animate().alpha(1f).setDuration(160).start();
        }
        rebuildTabs();
        updateStatus();
    }

    private void rebuildTabs() {
        if (tabStrip == null) return;
        if (emptyState != null) {
            emptyState.setVisibility(docs.isEmpty()
                    ? View.VISIBLE : View.GONE);
            if (docs.isEmpty()) emptyState.bringToFront();
        }
        tabStrip.removeAllViews();
        for (Document doc : docs) {
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.HORIZONTAL);
            tab.setGravity(Gravity.CENTER_VERTICAL);
            tab.setPadding(dp(10), dp(2), dp(2), dp(2));
            tab.setBackground(roundedBg(
                    doc == active ? theme.highlight : theme.surface2, 10));
            LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            tabParams.setMargins(0, 0, dp(6), 0);
            tab.setLayoutParams(tabParams);

            TextView name = new TextView(this);
            // No dot/asterisk: unsaved = violet bold text only.
            name.setText(doc.name);
            name.setTextSize(13);
            name.setSingleLine(true);
            name.setMaxWidth(dp(150));
            name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            if (doc.dirty) {
                name.setTextColor(theme.accentText);
                name.setTypeface(Typeface.DEFAULT_BOLD);
            } else {
                name.setTextColor(doc == active ? theme.accentText : theme.text);
                if (doc == active) {
                    name.setTypeface(Typeface.create("sans-serif-medium",
                            Typeface.NORMAL));
                }
            }
            tab.addView(name);

            ImageButton close = new ImageButton(this);
            close.setImageResource(R.drawable.ic_close);
            close.setColorFilter(theme.muted);
            close.setBackgroundColor(Color.TRANSPARENT);
            close.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            close.setPadding(dp(7), dp(7), dp(7), dp(7));
            close.setContentDescription("Close " + doc.name);
            close.setLayoutParams(new LinearLayout.LayoutParams(dp(30), dp(30)));
            close.setOnClickListener(v -> requestClose(doc));
            tab.addView(close);

            tab.setOnClickListener(v -> activate(doc));
            tabStrip.addView(tab);
        }
        ImageButton plus = iconButton(R.drawable.ic_plus, "New tab", "accent",
                v -> newUntitled(), false);
        tabStrip.addView(plus);
    }

    private void requestClose(Document doc) {
        if (doc == null || !docs.contains(doc)) return;
        if (!closingDocs.add(doc)) return; // double-tap on X: ignore
        if (doc.dirty && !doc.hexPreview) {
            AlertDialog dialog = new AlertDialog.Builder(this)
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
                    .setNegativeButton("Discard",
                            (d, w) -> closeDocument(doc))
                    .setNeutralButton("Cancel",
                            (d, w) -> closingDocs.remove(doc))
                    .create();
            dialog.setOnCancelListener(d -> closingDocs.remove(doc));
            dialog.show();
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
        closingDocs.remove(doc);
        if (pendingCloseAfterSave == doc) pendingCloseAfterSave = null;
        if (docs.isEmpty()) {
            // Last tab closed: show the empty state. Never spawn a
            // fresh untitled that looks like the closed tab duplicated.
            active = null;
            rebuildTabs();
            updateStatus();
        } else if (active == doc) {
            activate(docs.get(Math.min(index, docs.size() - 1)));
        } else {
            rebuildTabs();
            updateStatus();
        }
        saveSession();
    }

    private void updateStatus() {
        if (subtitleView == null) return;
        if (active == null) {
            subtitleView.setText("No file open  \u2022  tap + or Open file");
            subtitleView.setTextColor(theme.text);
            titleView.setText("JustEdit");
            if (runButton != null) runButton.setVisibility(View.GONE);
            return;
        }
        if (runButton != null) {
            boolean show = isHtml(active);
            boolean wasVisible = runButton.getVisibility() == View.VISIBLE;
            runButton.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show && !wasVisible) {
                runButton.animate().cancel();
                runButton.setScaleX(0.5f);
                runButton.setScaleY(0.5f);
                runButton.setAlpha(0f);
                runButton.animate().scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration(280)
                        .setInterpolator(new OvershootInterpolator(2.4f))
                        .start();
            }
        }
        titleView.setText(active.name);
        int line = 1;
        int column = 1;
        try {
            CharPosition pos = active.editor.getCursor().left();
            line = pos.line + 1;
            column = pos.column + 1;
        } catch (Throwable ignored) {
        }
        String state = active.hexPreview ? "Hex preview"
                : active.readOnly ? "Read only"
                : active.dirty ? "Unsaved" : "Saved";
        subtitleView.setText("Ln " + line + ", Col " + column
                + "  \u2022  " + Languages.byId(active.languageId).name
                + "  \u2022  " + active.encoding
                + "  \u2022  " + active.lineEnding
                + "  \u2022  " + state);
        // Always full-strength text on the pill; unsaved turns violet
        // bold instead of fading to muted.
        subtitleView.setTextColor(active.dirty && !active.hexPreview
                ? theme.accentText : theme.text);
        subtitleView.setTypeface(Typeface.create("sans-serif-medium",
                active.dirty && !active.hexPreview
                        ? Typeface.BOLD : Typeface.NORMAL));
    }

    /** Selection as [startLine, startCol, endLine, endCol], ordered. */
    private int[] selectionRange(Document doc) {
        try {
            CharPosition left = doc.editor.getCursor().left();
            CharPosition right = doc.editor.getCursor().right();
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
            CharPosition pos = doc.editor.getCursor().left();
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

    /** One anchored-menu row: icon + label, optional checkmark state. */
    private static final class MenuEntry {
        final int iconRes;
        final String label;
        final Boolean checked; // null = not a toggle
        final Runnable action;
        final boolean header;

        private MenuEntry(int iconRes, String label, Boolean checked,
                          Runnable action, boolean header) {
            this.iconRes = iconRes;
            this.label = label;
            this.checked = checked;
            this.action = action;
            this.header = header;
        }

        static MenuEntry item(int iconRes, String label, Runnable action) {
            return new MenuEntry(iconRes, label, null, action, false);
        }

        static MenuEntry toggle(int iconRes, String label, boolean checked,
                                Runnable action) {
            return new MenuEntry(iconRes, label, checked, action, false);
        }

        static MenuEntry header(String label) {
            return new MenuEntry(0, label, null, null, true);
        }
    }

    /**
     * Custom popup anchored directly under the tapped button, aligned to
     * its right edge (three-dots menu opens at the upper right, never
     * center screen or bottom sheet). Rounded, scrollable, icon rows,
     * checkmark visible when a toggle is ON, empty space when OFF.
     */
    private void showAnchoredMenu(View anchor, List<MenuEntry> items) {
        showAnchoredMenu(anchor, items, false);
    }

    private void showAnchoredMenu(View anchor, List<MenuEntry> items,
                                  boolean alignLeft) {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(6), dp(6), dp(6), dp(6));
        list.setBackground(roundedBg(theme.surface, 14));

        PopupWindow popup = new PopupWindow(this);
        for (MenuEntry entry : items) {
            if (entry.header) {
                TextView header = new TextView(this);
                header.setText(entry.label.toUpperCase(Locale.US));
                header.setTextSize(11);
                header.setTypeface(Typeface.DEFAULT_BOLD);
                header.setTextColor(theme.accentText);
                header.setPadding(dp(12), dp(12), dp(12), dp(4));
                list.addView(header);
                continue;
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));
            row.addView(iconView(entry.iconRes, "accent", 20, false));
            TextView label = new TextView(this);
            label.setText(entry.label);
            label.setTextSize(14);
            label.setTextColor(theme.text);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setPadding(dp(12), 0, dp(8), 0);
            row.addView(label, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (entry.checked != null) {
                // Fixed-width check slot: checkmark when ON, empty when OFF.
                FrameLayout slot = new FrameLayout(this);
                slot.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
                if (entry.checked) {
                    ImageView check = iconView(R.drawable.ic_check,
                            "accent", 20, false);
                    FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                            dp(20), dp(20), Gravity.CENTER);
                    slot.addView(check, cp);
                }
                row.addView(slot);
            }
            row.setOnClickListener(v -> {
                popup.dismiss();
                if (entry.action != null) entry.action.run();
            });
            pressable(row, 0.98f);
            list.addView(row);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        int width = dp(272);
        int maxHeight = (int) (getResources().getDisplayMetrics().heightPixels
                * 0.78f);
        list.measure(View.MeasureSpec.makeMeasureSpec(width,
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        int height = Math.min(list.getMeasuredHeight(), maxHeight);
        popup.setContentView(scroll);
        popup.setWidth(width);
        popup.setHeight(height);
        popup.setFocusable(true);
        popup.setOutsideTouchable(true);
        popup.setBackgroundDrawable(roundedBg(theme.surface, 14));
        popup.setElevation(dp(8));
        popup.setAnimationStyle(android.R.style.Animation_Dialog);

        int[] location = new int[2];
        anchor.getLocationOnScreen(location);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int x = alignLeft ? location[0]
                : location[0] + anchor.getWidth() - width;
        x = Math.max(dp(8), Math.min(x, screenWidth - width - dp(8)));
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int y = location[1] + anchor.getHeight() + dp(4);
        if (y + height > screenHeight - dp(8)) {
            int above = location[1] - height - dp(4);
            y = above >= dp(8) ? above
                    : Math.max(dp(8), screenHeight - height - dp(8));
        }
        popup.showAtLocation(root, Gravity.TOP | Gravity.START, x, y);
    }

    private void showFileMenu(View anchor) {
        if (active == null) return;
        Document doc = active;
        List<MenuEntry> items = new ArrayList<>();
        items.add(MenuEntry.item(R.drawable.ic_new_file, "New file",
                this::newUntitled));
        items.add(MenuEntry.item(R.drawable.ic_folder_open, "Open file",
                this::showFileStation));
        items.add(MenuEntry.item(R.drawable.ic_save, "Save",
                () -> saveDocument(doc, null)));
        items.add(MenuEntry.item(R.drawable.ic_save_as, "Save as",
                () -> saveAs(doc)));
        items.add(MenuEntry.item(R.drawable.ic_reload, "Reload from disk",
                () -> reloadDocument(doc)));
        items.add(MenuEntry.item(R.drawable.ic_edit, "Rename",
                () -> renameDocument(doc)));
        items.add(MenuEntry.item(R.drawable.ic_share, "Share",
                () -> shareDocument(doc)));
        items.add(MenuEntry.item(R.drawable.ic_properties, "Properties",
                () -> showProperties(doc)));
        items.add(MenuEntry.item(R.drawable.ic_close, "Close tab",
                () -> requestClose(doc)));
        showAnchoredMenu(anchor, items);
    }

    private void showEditMenu(View anchor) {
        if (active == null) return;
        Document doc = active;
        List<MenuEntry> items = new ArrayList<>();
        items.add(MenuEntry.item(R.drawable.ic_undo, "Undo",
                () -> doc.editor.undo()));
        items.add(MenuEntry.item(R.drawable.ic_redo, "Redo",
                () -> doc.editor.redo()));
        items.add(MenuEntry.item(R.drawable.ic_cut, "Cut", this::cutSelection));
        items.add(MenuEntry.item(R.drawable.ic_copy, "Copy", this::copySelection));
        items.add(MenuEntry.item(R.drawable.ic_paste, "Paste",
                () -> insertAtCursor(clipboardText())));
        items.add(MenuEntry.item(R.drawable.ic_select_all, "Select all",
                () -> doc.editor.dispatchKeyEvent(new KeyEvent(0, 0,
                        KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, 0,
                        KeyEvent.META_CTRL_ON))));
        items.add(MenuEntry.item(R.drawable.ic_palette, "Insert color",
                this::showInsertColor));
        items.add(MenuEntry.item(R.drawable.ic_calendar, "Insert date/time",
                () -> insertAtCursor(new SimpleDateFormat(
                        "yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()))));
        showAnchoredMenu(anchor, items);
    }

    private void showToolsMenu(View anchor) {
        if (active == null) return;
        Document doc = active;
        List<MenuEntry> items = new ArrayList<>();
        items.add(MenuEntry.header("Tools"));
        items.add(MenuEntry.item(R.drawable.ic_search, "Search & replace",
                this::showSearch));
        items.add(MenuEntry.item(R.drawable.ic_hash, "Go to line",
                this::showGoToLine));
        items.add(MenuEntry.item(R.drawable.ic_code, "Syntax",
                () -> showSyntaxPicker(anchor)));
        items.add(MenuEntry.item(R.drawable.ic_properties, "Format JSON",
                this::formatJson));
        items.add(MenuEntry.item(R.drawable.ic_sort, "Sort lines",
                this::sortLines));
        items.add(MenuEntry.item(R.drawable.ic_dedupe,
                "Remove duplicate lines", this::removeDuplicateLines));
        items.add(MenuEntry.item(R.drawable.ic_trim, "Trim trailing spaces",
                this::trimTrailingSpaces));
        items.add(MenuEntry.item(R.drawable.ic_case, "Uppercase",
                () -> changeCase(true)));
        items.add(MenuEntry.item(R.drawable.ic_case, "Lowercase",
                () -> changeCase(false)));
        items.add(MenuEntry.item(R.drawable.ic_palette, "Insert color",
                this::showInsertColor));
        items.add(MenuEntry.item(R.drawable.ic_calendar, "Insert date/time",
                () -> insertAtCursor(new SimpleDateFormat(
                        "yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()))));
        items.add(MenuEntry.item(R.drawable.ic_chart, "Statistics",
                () -> showProperties(doc)));
        items.add(MenuEntry.header("View"));
        items.add(MenuEntry.toggle(R.drawable.ic_wrap, "Word wrap",
                settings.wordWrap(), () -> {
                    settings.setWordWrap(!settings.wordWrap());
                    applySettingsToEditors();
                }));
        items.add(MenuEntry.toggle(R.drawable.ic_hash, "Line numbers",
                settings.lineNumbers(), () -> {
                    settings.setLineNumbers(!settings.lineNumbers());
                    applySettingsToEditors();
                }));
        items.add(MenuEntry.toggle(R.drawable.ic_eye, "Read only",
                doc.readOnly, () -> {
                    doc.readOnly = !doc.readOnly;
                    doc.editor.setEditable(!doc.readOnly && !doc.hexPreview);
                    updateStatus();
                }));
        items.add(MenuEntry.toggle(R.drawable.ic_whitespace, "Show whitespace",
                settings.showWhitespace(), () -> {
                    settings.setShowWhitespace(!settings.showWhitespace());
                    applySettingsToEditors();
                }));
        items.add(MenuEntry.item(R.drawable.ic_font,
                "Font size: " + (int) settings.fontSize() + "sp",
                () -> showFontSizeMenu(anchor)));
        showAnchoredMenu(anchor, items);
    }

    private void showFontSizeMenu(View anchor) {
        List<MenuEntry> items = new ArrayList<>();
        items.add(MenuEntry.header("Font size"));
        for (int size = 11; size <= 20; size++) {
            final int value = size;
            items.add(MenuEntry.toggle(R.drawable.ic_font, value + "sp",
                    (int) settings.fontSize() == value, () -> {
                        settings.setFontSize(value);
                        applySettingsToEditors();
                        toast("Font size " + value + "sp");
                    }));
        }
        showAnchoredMenu(anchor, items);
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
                if (pendingCloseAfterSave != null) {
                    closingDocs.remove(pendingCloseAfterSave);
                }
                pendingCloseAfterSave = null;
                pendingSaveCallback = null;
                if (pendingSaveAs != null && pendingSaveAs.uri == null) {
                    pendingSaveAs.uri = pendingSaveAsKeepUri;
                }
                pendingSaveAs = null;
                pendingSaveAsKeepUri = null;
                pendingSaveAsName = null;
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
                String intended = pendingSaveAsName;
                pendingSaveAs = null;
                pendingSaveAsKeepUri = null;
                pendingSaveAsName = null;
                String created = FileIO.displayName(getContentResolver(), uri);
                if (intended != null && created.startsWith(intended + ".")) {
                    // Safety net: a provider still appended an extension
                    // (game.html.txt). Rename back to the exact typed
                    // name before saving, off the UI thread.
                    new Thread(() -> {
                        Uri finalUri = uri;
                        try {
                            Uri renamed = DocumentsContract.renameDocument(
                                    getContentResolver(), uri, intended);
                            if (renamed != null) finalUri = renamed;
                        } catch (Throwable ignored) {
                        }
                        Uri target = finalUri;
                        runOnUiThread(() -> finishSaveAs(doc, target));
                    }, "justedit-saveas-rename").start();
                } else {
                    finishSaveAs(doc, uri);
                }
            }
        } else if (requestCode == REQ_TREE && data.getData() != null) {
            Uri treeUri = data.getData();
            takePersistable(treeUri);
            settings.setStorageTreeUri(treeUri.toString());
            settings.setStorageLastFolder("");
            fsAtHome = false;
            fsStack.clear();
            fsStack.add(new String[]{
                    DocumentsContract.getTreeDocumentId(treeUri),
                    "Internal Storage"});
            fsFilter = "";
            if ("storage".equals(currentPanel)) {
                showStorageManager();
                toast("Storage folder granted");
            } else {
                showFileStation();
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

    /** Files over the full-editing cap open in Huge File Mode: a
     *  streaming read-only viewer with no size limit (MB or GB). */
    private void openHuge(Uri uri, String name, long size, boolean addToRecent) {
        if (addToRecent) addRecent(uri.toString(), name);
        closeDrawer();
        Intent intent = new Intent(this, HugeFileActivity.class);
        intent.putExtra(HugeFileActivity.EXTRA_URI, uri.toString());
        intent.putExtra(HugeFileActivity.EXTRA_NAME, name);
        intent.putExtra(HugeFileActivity.EXTRA_SIZE, size);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(intent);
    }

    private void openUri(Uri uri, boolean addToRecent) {
        if (uri == null) return;
        if (pendingOpenUris.contains(uri.toString())) return;
        for (Document doc : docs) {
            if (uri.equals(doc.uri)) {
                activate(doc);
                return;
            }
        }
        String name = FileIO.displayName(getContentResolver(), uri);
        long size = FileIO.displaySize(getContentResolver(), uri);
        if (size > FileIO.MAX_BYTES) {
            openHuge(uri, name, size, addToRecent);
            return;
        }
        if (docs.size() >= MAX_TABS) {
            toast("Tab limit reached (" + MAX_TABS + "). Close a tab first.");
            return;
        }
        pendingOpens++;
        pendingOpenUris.add(uri.toString());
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
                    pendingOpenUris.remove(uri.toString());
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
                });
            } catch (FileIO.TooLargeException e) {
                // Size was unknown up front; stream it in Huge mode.
                runOnUiThread(() -> {
                    hideProgress();
                    pendingOpens--;
                    pendingOpenUris.remove(uri.toString());
                    openHuge(uri, name, -1, addToRecent);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    hideProgress();
                    pendingOpens--;
                    pendingOpenUris.remove(uri.toString());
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
                })
                .setOnCancelListener(d -> {
                    pendingOpens--;
                })
                .show();
    }

    private void saveDocument(Document doc, Runnable onSaved) {
        if (doc.hexPreview) {
            toast("Hex preview is read-only");
            pendingCloseAfterSave = null;
            closingDocs.remove(doc);
            return;
        }
        if (doc.readOnly) {
            toast("Read only is on. Turn it off in the tools menu to save.");
            pendingCloseAfterSave = null;
            closingDocs.remove(doc);
            return;
        }
        if (doc.uri == null) {
            pendingSaveCallback = onSaved;
            promptSaveAs(doc, null, doc.name);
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
                    closingDocs.remove(doc);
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
        promptSaveAs(doc, doc.uri, doc.name);
    }

    /**
     * Ask for the exact file name (with extension) BEFORE the system
     * picker. Root cause of "game.html.txt": the picker was launched
     * with MIME text/plain (from untitled.txt), so when the user edited
     * the title to game.html in the system UI, the storage provider
     * appended its own .txt to match the MIME type. Asking here and
     * launching the picker with a wildcard MIME type keeps the
     * typed name exact -
     * game.html stays game.html, main.py stays main.py.
     */
    private void promptSaveAs(Document doc, Uri keepUri, String initial) {
        EditText input = new EditText(this);
        input.setText(initial);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setHint("game.html");
        input.setSelection(0, input.getText().length());
        int pad = dp(20);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(pad, dp(8), pad, 0);
        wrap.addView(input);
        AlertDialog saveDialog = new AlertDialog.Builder(this)
                .setTitle("Save as")
                .setMessage("Type the full file name with its extension, "
                        + "for example game.html or main.py. The name is "
                        + "kept exactly - no extra .txt is added.")
                .setView(wrap)
                .setPositiveButton("Choose location", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty() || name.contains("/")
                            || name.contains("\\")) {
                        toast("Enter a valid file name, for example game.html");
                        promptSaveAs(doc, keepUri, name);
                        return;
                    }
                    launchSaveAsPicker(doc, keepUri, name);
                })
                .setNegativeButton("Cancel", (d, w) -> {
                    pendingSaveCallback = null;
                    if (pendingCloseAfterSave == doc) {
                        pendingCloseAfterSave = null;
                    }
                    closingDocs.remove(doc);
                })
                .create();
        saveDialog.setOnCancelListener(d -> {
            pendingSaveCallback = null;
            if (pendingCloseAfterSave == doc) {
                pendingCloseAfterSave = null;
            }
            closingDocs.remove(doc);
        });
        saveDialog.show();
        input.requestFocus();
    }

    private void launchSaveAsPicker(Document doc, Uri keepUri, String name) {
        pendingSaveAs = doc;
        pendingSaveAsKeepUri = keepUri;
        pendingSaveAsName = name;
        doc.uri = null;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        // */* on purpose: a concrete MIME type makes some storage
        // providers append that type's extension to the title
        // (text/plain turned game.html into game.html.txt).
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(intent, REQ_SAVE_AS);
        } catch (Exception e) {
            doc.uri = keepUri;
            pendingSaveAs = null;
            pendingSaveAsKeepUri = null;
            pendingSaveAsName = null;
            pendingSaveCallback = null;
            if (pendingCloseAfterSave == doc) pendingCloseAfterSave = null;
            closingDocs.remove(doc);
            toast("No file picker available: " + e.getMessage());
        }
    }

    private void finishSaveAs(Document doc, Uri uri) {
        doc.uri = uri;
        doc.name = FileIO.displayName(getContentResolver(), uri);
        doc.languageId = Languages.detect(doc.name, firstLineOf(doc)).id;
        applyLanguage(doc);
        addRecent(uri.toString(), doc.name);
        Runnable callback = pendingSaveCallback;
        pendingSaveCallback = null;
        saveDocument(doc, () -> {
            if (callback != null) callback.run();
            if (pendingCloseAfterSave == doc) {
                pendingCloseAfterSave = null;
                closeDocument(doc);
            }
        });
        rebuildTabs();
        updateStatus();
        saveSession();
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
                        CharPosition pos = doc.editor.getCursor().left();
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
                } catch (FileIO.TooLargeException e) {
                    runOnUiThread(() -> {
                        hideProgress();
                        toast("File grew past 50 MB; opening Huge mode");
                        openHuge(uri, doc.name, -1, false);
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

    private void restoreSessionTabs() {
        if (!settings.resumeSession()) return;
        String stored = settings.sessionUris();
        if (stored.isEmpty()) return;
        // Skip files already restored as unsaved drafts.
        Set<String> draftUris = new LinkedHashSet<>();
        for (Document doc : docs) {
            if (doc.uri != null) draftUris.add(doc.uri.toString());
        }
        Set<String> seen = new LinkedHashSet<>(
                Arrays.asList(stored.split("\n")));
        for (String uri : seen) {
            String trimmed = uri.trim();
            if (!trimmed.isEmpty() && !draftUris.contains(trimmed)) {
                openUri(Uri.parse(trimmed), false);
            }
        }
    }

    // ------------------------------------------------------------------
    // Search & replace
    // ------------------------------------------------------------------

    private void showSearch() {
        searchBar.setVisibility(View.VISIBLE);
        fadeSlideIn(searchBar, -14, 200);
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
        searchBar.animate().cancel();
        searchBar.animate().alpha(0f).translationY(dp(-10))
                .setDuration(150)
                .withEndAction(() -> {
                    searchBar.setVisibility(View.GONE);
                    searchBar.setAlpha(1f);
                    searchBar.setTranslationY(0f);
                }).start();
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

    private void showSyntaxPicker(View anchor) {
        if (active == null) return;
        Document doc = active;
        List<MenuEntry> items = new ArrayList<>();
        items.add(MenuEntry.header("Syntax"));
        for (Languages.Lang language : Languages.ALL) {
            items.add(MenuEntry.toggle(R.drawable.ic_code, language.name,
                    language.id.equals(doc.languageId), () -> {
                        doc.languageId = language.id;
                        applyLanguage(doc);
                        updateStatus();
                    }));
        }
        showAnchoredMenu(anchor, items);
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



    // ------------------------------------------------------------------
    // HTML Run: full-screen WebView preview of the editor's current
    // content (unsaved changes included - what you see is what runs).
    // ------------------------------------------------------------------

    private boolean isHtml(Document doc) {
        return doc != null && !doc.hexPreview
                && "html".equals(doc.languageId);
    }

    // DevTools hook injected into the previewed page (after <head>, so
    // the doctype stays first): forwards console.*, JS errors, fetch and
    // XHR activity to the DevTools panel through a local bridge. The
    // bridge only receives log/network metadata for display in the app;
    // nothing is sent anywhere and it cannot read device files.
    private static final String DEV_HOOK_JS =
            "(function(){if(window.__justeditHook)return;"
            + "window.__justeditHook=true;var B=window.JustEditDevTools;"
            + "function send(l,a){try{var p=[];for(var i=0;i<a.length;i++){"
            + "var v=a[i];try{p.push(typeof v==='object'&&v!==null"
            + "?JSON.stringify(v):String(v))}catch(e){p.push(String(v))}}"
            + "B.log(l,p.join(' '))}catch(e){}}"
            + "['log','info','warn','error','debug'].forEach(function(l){"
            + "var o=console[l]?console[l].bind(console):function(){};"
            + "console[l]=function(){send(l==='warn'?'warning':l,arguments);"
            + "o.apply(null,arguments)}});"
            + "window.addEventListener('error',function(e){"
            + "send('error',[(e.message||'Script error')"
            + "+(e.filename?' ('+e.filename+':'+e.lineno+')':'')])});"
            + "window.addEventListener('unhandledrejection',function(e){"
            + "send('error',['Unhandled promise rejection: '"
            + "+(e.reason&&e.reason.message?e.reason.message:e.reason)])});"
            + "if(window.fetch){var of=window.fetch;"
            + "window.fetch=function(input,init){"
            + "var url=typeof input==='string'?input:(input&&input.url)||'';"
            + "var method=(init&&init.method)||(input&&input.method)||'GET';"
            + "var t=Date.now();return of.apply(this,arguments)"
            + ".then(function(r){try{B.network(method,url,String(r.status),"
            + "(Date.now()-t)+' ms')}catch(e){}return r})"
            + ".catch(function(err){try{B.network(method,url,'error',"
            + "(Date.now()-t)+' ms')}catch(e){}throw err})}}"
            + "var XO=XMLHttpRequest.prototype.open,"
            + "XS=XMLHttpRequest.prototype.send;"
            + "XMLHttpRequest.prototype.open=function(m,u){"
            + "this.__jeMethod=m;this.__jeUrl=u;"
            + "return XO.apply(this,arguments)};"
            + "XMLHttpRequest.prototype.send=function(){var x=this,"
            + "t=Date.now();x.addEventListener('loadend',function(){"
            + "try{B.network(x.__jeMethod||'GET',x.__jeUrl||'',"
            + "String(x.status||'error'),(Date.now()-t)+' ms')}catch(e){}});"
            + "return XS.apply(this,arguments)};"
            + "})();";

    private static final String DEV_SNAPSHOT_JS =
            "(function(){var B=window.JustEditDevTools;if(!B)return;"
            + "try{var lines=[],count=0;"
            + "function walk(el,d){if(!el||count>=300||d>7)return;count++;"
            + "var s='';for(var i=0;i<d;i++)s+='  ';"
            + "s+='<'+el.tagName.toLowerCase();"
            + "if(el.id)s+='#'+el.id;"
            + "if(el.className&&typeof el.className==='string'"
            + "&&el.className.trim())"
            + "s+='.'+el.className.trim().split(/\\s+/).join('.');"
            + "s+='>';if(el.children.length===0){"
            + "var t=(el.textContent||'').trim();"
            + "if(t)s+=' '+t.substring(0,60)}"
            + "lines.push(s);"
            + "for(var j=0;j<el.children.length;j++)"
            + "walk(el.children[j],d+1)}"
            + "walk(document.documentElement,0);"
            + "if(count>=300)lines.push('... (truncated at 300 elements)');"
            + "B.elements(lines.join('\\n'))}"
            + "catch(e){B.elements('Elements snapshot failed: '+e)}"
            + "try{var info=[];"
            + "info.push('Title: '+(document.title||'(none)'));"
            + "info.push('URL: '+location.href);"
            + "info.push('Ready state: '+document.readyState);"
            + "info.push('Viewport: '+window.innerWidth+' x '"
            + "+window.innerHeight+' (devicePixelRatio '"
            + "+window.devicePixelRatio+')');"
            + "info.push('Elements: '"
            + "+document.getElementsByTagName('*').length);"
            + "info.push('Scripts: '+document.scripts.length"
            + "+'   Stylesheets: '+document.styleSheets.length"
            + "+'   Images: '+document.images.length"
            + "+'   Links: '+document.links.length);"
            + "try{info.push('localStorage keys: '+localStorage.length)}"
            + "catch(e){}"
            + "info.push('User agent: '+navigator.userAgent);"
            + "B.info(info.join('\\n'))}"
            + "catch(e){B.info('Info failed: '+e)}"
            + "try{var res=performance.getEntriesByType('resource');"
            + "for(var k=0;k<res.length;k++){var r=res[k];"
            + "B.resource(r.name,r.initiatorType||'resource',"
            + "Math.round(r.duration)+' ms'"
            + "+(r.transferSize?' \\u00B7 '+r.transferSize+' B':''))}}"
            + "catch(e){}"
            + "})();";

    /** Local bridge: page -> DevTools panel display only. */
    public final class DevBridge {
        @JavascriptInterface
        public void log(String level, String message) {
            runOnUiThread(() -> addConsole(level, message));
        }

        @JavascriptInterface
        public void network(String method, String url, String status,
                            String detail) {
            runOnUiThread(() -> recordNetwork(method, url, status, detail));
        }

        @JavascriptInterface
        public void resource(String name, String type, String detail) {
            runOnUiThread(() -> addResource(name, type, detail));
        }

        @JavascriptInterface
        public void elements(String text) {
            runOnUiThread(() -> {
                devElements = text == null ? "" : text;
                if (devToolsSheet != null
                        && devToolsSheet.getVisibility() == View.VISIBLE
                        && "Elements".equals(devTab)) renderDevTools();
            });
        }

        @JavascriptInterface
        public void info(String text) {
            runOnUiThread(() -> {
                devInfo = text == null ? "" : text;
                if (devToolsSheet != null
                        && devToolsSheet.getVisibility() == View.VISIBLE
                        && "Info".equals(devTab)) renderDevTools();
            });
        }
    }

    private void buildHtmlPreview() {
        previewOverlay = new FrameLayout(this);
        previewOverlay.setVisibility(View.GONE);
        previewOverlay.setBackgroundColor(theme.bg);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4), 0, dp(4), 0);
        header.setBackgroundColor(theme.surface);
        header.setTag("panelHeader");
        themedSurfaces.add(header);
        header.addView(iconButton(R.drawable.ic_back, "Back to editor",
                "text", v -> closeHtmlPreview()));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setGravity(Gravity.CENTER_VERTICAL);
        titles.setPadding(dp(2), 0, dp(8), 0);
        previewTitle = label("Preview", 17, "text");
        previewTitle.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        previewTitle.setSingleLine(true);
        previewSubtitle = label("", 12, "muted");
        previewSubtitle.setSingleLine(true);
        previewSubtitle.setEllipsize(TextUtils.TruncateAt.START);
        titles.addView(previewTitle);
        titles.addView(previewSubtitle);
        header.addView(titles, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        previewDarkButton = iconButton(R.drawable.ic_dark,
                "Preview dark mode", "text", v -> togglePreviewDark());
        header.addView(previewDarkButton);
        header.addView(iconButton(R.drawable.ic_globe,
                "Open in browser", "text", v -> openPreviewExternal()));
        header.addView(iconButton(R.drawable.ic_refresh, "Run again",
                "accent", v -> loadHtmlPreview()));
        column.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));

        previewProgress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        previewProgress.setMax(100);
        previewProgress.setVisibility(View.GONE);
        column.addView(previewProgress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));

        previewWeb = new WebView(this);
        previewWeb.setBackgroundColor(theme.bg);
        WebSettings web = previewWeb.getSettings();
        web.setJavaScriptEnabled(true);
        web.setDomStorageEnabled(true);
        web.setLoadWithOverviewMode(true);
        web.setUseWideViewPort(true);
        web.setBuiltInZoomControls(true);
        web.setDisplayZoomControls(false);
        // The page is the user's own code. Local-file access stays off
        // (no file:// reads from page script); online resources the page
        // itself references (CDN CSS/JS/images) load normally.
        web.setAllowFileAccess(false);
        web.setAllowContentAccess(false);
        previewWeb.addJavascriptInterface(new DevBridge(),
                "JustEditDevTools");
        previewWeb.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int progress) {
                previewProgress.setProgress(progress);
                previewProgress.setVisibility(
                        progress >= 100 ? View.GONE : View.VISIBLE);
            }
        });
        previewWeb.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view,
                    WebResourceRequest request) {
                String scheme = request.getUrl().getScheme();
                if ("justedit.local".equals(request.getUrl().getHost())
                        || "file".equals(scheme)
                        || "http".equals(scheme) || "https".equals(scheme)
                        || "data".equals(scheme) || "about".equals(scheme)
                        || "blob".equals(scheme)) {
                    return false; // stay in the preview
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            request.getUrl()));
                } catch (Throwable t) {
                    toast("No app can open that link");
                }
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(
                    WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                String scheme = url.getScheme();
                // Same-folder resources (style.css, app.js, images,
                // fonts, other pages) are served from the HTML file's
                // own folder through a local origin. Runs on a
                // background thread, so file IO here is safe.
                if ("justedit.local".equals(url.getHost())) {
                    return serveSiblingResource(url.getPath(),
                            request.getMethod());
                }
                if ("file".equals(scheme)) {
                    return serveSiblingResource(url.getPath(),
                            request.getMethod());
                }
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    String method = request.getMethod();
                    String requestUrl = request.getUrl().toString();
                    runOnUiThread(() ->
                            recordNetwork(method, requestUrl, "", "resource"));
                }
                return null; // let the WebView load it normally
            }

            @Override
            public void onPageStarted(WebView view, String url,
                                      android.graphics.Bitmap favicon) {
                previewLoadStart = System.currentTimeMillis();
                String scheme = Uri.parse(url).getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    previewSubtitle.setText(url);
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                previewProgress.setVisibility(View.GONE);
                if (previewLoadStart > 0 && !"about:blank".equals(url)) {
                    long ms = System.currentTimeMillis() - previewLoadStart;
                    addConsole("info", "Loaded in " + ms + " ms");
                    previewLoadStart = 0;
                }
                if (previewDark) applyPreviewDark();
                requestDevSnapshot();
            }

            @Override
            public void onReceivedError(WebView view,
                    WebResourceRequest request, WebResourceError error) {
                String url = request.getUrl().toString();
                addConsole("error", "Failed to load " + url + " - "
                        + error.getDescription());
                recordNetwork(request.getMethod(), url, "error", "failed");
            }

            @Override
            public void onReceivedHttpError(WebView view,
                    WebResourceRequest request,
                    WebResourceResponse response) {
                String url = request.getUrl().toString();
                addConsole("warning", "HTTP " + response.getStatusCode()
                        + " " + url);
                recordNetwork(request.getMethod(), url,
                        String.valueOf(response.getStatusCode()), "http");
            }
        });
        column.addView(previewWeb, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        previewOverlay.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        buildDevToolsSheet();
        int sheetHeight = (int) (getResources().getDisplayMetrics()
                .heightPixels * 0.46f);
        FrameLayout.LayoutParams sheetParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, sheetHeight);
        sheetParams.gravity = Gravity.BOTTOM;
        previewOverlay.addView(devToolsSheet, sheetParams);

        buildDevFab();
        FrameLayout.LayoutParams fabParams = new FrameLayout.LayoutParams(
                dp(64), dp(64));
        fabParams.gravity = Gravity.BOTTOM | Gravity.END;
        fabParams.setMargins(0, 0, dp(14), dp(18));
        previewOverlay.addView(devFabWrap, fabParams);

        root.addView(previewOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Floating wrench button (bottom right, draggable) + error badge. */
    private void buildDevFab() {
        devFabWrap = new FrameLayout(this);
        devFab = new ImageButton(this);
        devFab.setImageResource(R.drawable.ic_devtools);
        devFab.setColorFilter(Color.WHITE);
        devFab.setBackground(roundedBg(theme.accent, 17));
        devFab.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        devFab.setPadding(dp(14), dp(14), dp(14), dp(14));
        devFab.setContentDescription("Developer tools");
        devFab.setElevation(dp(8));
        FrameLayout.LayoutParams fabInner = new FrameLayout.LayoutParams(
                dp(54), dp(54), Gravity.CENTER);
        devFabWrap.addView(devFab, fabInner);

        devBadge = new TextView(this);
        devBadge.setTextSize(11);
        devBadge.setTypeface(Typeface.DEFAULT_BOLD);
        devBadge.setTextColor(Color.WHITE);
        devBadge.setGravity(Gravity.CENTER);
        devBadge.setBackground(roundedBg(Color.rgb(0xDC, 0x26, 0x26), 10));
        devBadge.setVisibility(View.GONE);
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(20),
                Gravity.TOP | Gravity.END);
        badgeParams.setMargins(0, dp(2), dp(2), 0);
        devFabWrap.addView(devBadge, badgeParams);

        float[] down = new float[4];
        boolean[] moved = new boolean[1];
        devFab.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    down[0] = event.getRawX();
                    down[1] = event.getRawY();
                    down[2] = devFabWrap.getTranslationX();
                    down[3] = devFabWrap.getTranslationY();
                    moved[0] = false;
                    v.animate().scaleX(0.90f).scaleY(0.90f)
                            .setDuration(90).start();
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = event.getRawX() - down[0];
                    float dy = event.getRawY() - down[1];
                    if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) {
                        moved[0] = true;
                    }
                    if (moved[0]) {
                        int screenW = getResources().getDisplayMetrics()
                                .widthPixels;
                        int screenH = getResources().getDisplayMetrics()
                                .heightPixels;
                        devFabWrap.setTranslationX(Math.max(
                                -(screenW - dp(90)),
                                Math.min(0, down[2] + dx)));
                        devFabWrap.setTranslationY(Math.max(
                                -(screenH - dp(180)),
                                Math.min(0, down[3] + dy)));
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(new OvershootInterpolator(2.2f))
                            .start();
                    if (!moved[0]
                            && event.getActionMasked()
                                    == MotionEvent.ACTION_UP) {
                        setDevToolsOpen(devToolsSheet.getVisibility()
                                != View.VISIBLE);
                    }
                    return true;
                default:
                    return false;
            }
        });
        devFab.setOnLongClickListener(v -> {
            toast("Developer tools: Console, Elements, Network, "
                    + "Resources, Info. Drag to move.");
            return true;
        });
    }

    private void buildDevToolsSheet() {
        devToolsSheet = new LinearLayout(this);
        devToolsSheet.setOrientation(LinearLayout.VERTICAL);
        devToolsSheet.setVisibility(View.GONE);
        devToolsSheet.setElevation(dp(14));
        styleDevSheetBackground();

        LinearLayout tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER_VERTICAL);
        tabsRow.setPadding(dp(6), dp(6), dp(2), dp(2));
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        String[] names = {"Console", "Elements", "Network", "Resources",
                "Info"};
        for (String name : names) {
            TextView tab = new TextView(this);
            tab.setText(name);
            tab.setTextSize(14);
            tab.setPadding(dp(14), dp(8), dp(14), dp(8));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.setMargins(dp(2), 0, dp(2), 0);
            tab.setLayoutParams(tp);
            tab.setOnClickListener(v -> selectDevTab(name));
            pressable(tab, 0.94f);
            devTabViews.add(tab);
            tabs.addView(tab);
        }
        tabScroll.addView(tabs);
        tabsRow.addView(tabScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabsRow.addView(iconButton(R.drawable.ic_close,
                "Close developer tools", "muted",
                v -> setDevToolsOpen(false)));
        devToolsSheet.addView(tabsRow);

        devConsoleBar = new LinearLayout(this);
        devConsoleBar.setOrientation(LinearLayout.HORIZONTAL);
        devConsoleBar.setGravity(Gravity.CENTER_VERTICAL);
        devConsoleBar.setPadding(dp(4), 0, dp(4), 0);
        devConsoleBar.addView(iconButton(R.drawable.ic_block,
                "Clear console", "muted", v -> {
                    devConsole.clear();
                    devErrorCount = 0;
                    updateDevBadge();
                    renderDevTools();
                }));
        devConsoleBar.addView(iconView(R.drawable.ic_filter, "muted",
                20, false));
        String[] filters = {"All", "Info", "Warning", "Error"};
        for (String filter : filters) {
            TextView chip = new TextView(this);
            chip.setText(filter);
            chip.setTextSize(13);
            chip.setPadding(dp(11), dp(5), dp(11), dp(5));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.setMargins(dp(3), 0, dp(3), 0);
            chip.setLayoutParams(cp);
            chip.setOnClickListener(v -> {
                devFilter = filter;
                styleDevChips();
                renderDevTools();
            });
            pressable(chip, 0.92f);
            devFilterViews.add(chip);
            devConsoleBar.addView(chip);
        }
        View spacer = new View(this);
        devConsoleBar.addView(spacer, new LinearLayout.LayoutParams(
                0, 1, 1f));
        devConsoleBar.addView(iconButton(R.drawable.ic_copy,
                "Copy console", "muted", v -> copyDevConsole()));
        devToolsSheet.addView(devConsoleBar);

        devScroll = new ScrollView(this);
        devContent = new LinearLayout(this);
        devContent.setOrientation(LinearLayout.VERTICAL);
        devContent.setPadding(dp(10), dp(6), dp(10), dp(12));
        devScroll.addView(devContent);
        devToolsSheet.addView(devScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        devInputBar = new LinearLayout(this);
        devInputBar.setOrientation(LinearLayout.HORIZONTAL);
        devInputBar.setGravity(Gravity.CENTER_VERTICAL);
        devInputBar.setPadding(dp(14), dp(2), dp(4), dp(6));
        devInputBar.setBackgroundColor(theme.surface2);
        TextView prompt = new TextView(this);
        prompt.setText(">");
        prompt.setTextSize(17);
        prompt.setTypeface(Typeface.DEFAULT_BOLD);
        prompt.setTextColor(theme.accentText);
        devInputBar.addView(prompt);
        devInput = new EditText(this);
        devInput.setHint("JavaScript expression, e.g. document.title");
        devInput.setSingleLine(true);
        devInput.setTextSize(14);
        devInput.setTextColor(theme.text);
        devInput.setHintTextColor(theme.muted);
        devInput.setBackgroundColor(Color.TRANSPARENT);
        devInput.setPadding(dp(10), dp(8), dp(6), dp(8));
        devInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        devInput.setOnEditorActionListener((v, actionId, event) -> {
            runConsoleInput();
            return true;
        });
        devInputBar.addView(devInput, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        devInputBar.addView(iconButton(R.drawable.ic_play,
                "Run expression", "accent", v -> runConsoleInput()));
        devToolsSheet.addView(devInputBar);

        styleDevTabs();
        styleDevChips();
    }

    private void styleDevSheetBackground() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(theme.surface);
        float r = dp(18);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        devToolsSheet.setBackground(bg);
    }

    private void styleDevTabs() {
        for (TextView tab : devTabViews) {
            boolean selected = devTab.equals(tab.getText().toString());
            tab.setBackground(selected
                    ? roundedBg(theme.accent, 10) : null);
            tab.setTextColor(selected ? Color.WHITE : theme.muted);
            tab.setTypeface(selected ? Typeface.DEFAULT_BOLD
                    : Typeface.DEFAULT);
        }
    }

    private void styleDevChips() {
        for (TextView chip : devFilterViews) {
            boolean selected = devFilter.equals(chip.getText().toString());
            chip.setBackground(selected
                    ? roundedBg(theme.accent, 999)
                    : roundedBg(theme.surface2, 999));
            chip.setTextColor(selected ? Color.WHITE : theme.muted);
            chip.setTypeface(selected ? Typeface.DEFAULT_BOLD
                    : Typeface.DEFAULT);
        }
    }

    private void selectDevTab(String name) {
        devTab = name;
        styleDevTabs();
        renderDevTools();
        devContent.animate().cancel();
        devContent.setAlpha(0f);
        devContent.setTranslationX(dp(14));
        devContent.animate().alpha(1f).translationX(0f)
                .setDuration(200)
                .setInterpolator(new DecelerateInterpolator()).start();
        if (!"Console".equals(name) && !"Network".equals(name)) {
            requestDevSnapshot();
        }
    }

    private void setDevToolsOpen(boolean open) {
        if (devToolsSheet == null) return;
        int height = devToolsSheet.getLayoutParams().height;
        devToolsSheet.animate().cancel();
        if (open) {
            styleDevSheetBackground();
            styleDevTabs();
            styleDevChips();
            renderDevTools();
            devToolsSheet.setVisibility(View.VISIBLE);
            devToolsSheet.bringToFront();
            devFabWrap.bringToFront();
            devToolsSheet.setTranslationY(height);
            devToolsSheet.animate().translationY(0f).setDuration(300)
                    .setInterpolator(new DecelerateInterpolator()).start();
            devFab.animate().rotation(45f).setDuration(260)
                    .setInterpolator(new OvershootInterpolator(1.6f))
                    .start();
        } else {
            devToolsSheet.animate().translationY(height)
                    .setDuration(230)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        devToolsSheet.setVisibility(View.GONE);
                        devToolsSheet.setTranslationY(0f);
                    }).start();
            devFab.animate().rotation(0f).setDuration(260)
                    .setInterpolator(new OvershootInterpolator(1.6f))
                    .start();
        }
    }

    private void updateDevBadge() {
        if (devBadge == null) return;
        if (devErrorCount > 0) {
            devBadge.setText(devErrorCount > 99
                    ? "99+" : String.valueOf(devErrorCount));
            devBadge.setPadding(dp(6), 0, dp(6), 0);
            if (devBadge.getVisibility() != View.VISIBLE) {
                devBadge.setVisibility(View.VISIBLE);
                devBadge.setScaleX(0.4f);
                devBadge.setScaleY(0.4f);
                devBadge.animate().scaleX(1f).scaleY(1f)
                        .setDuration(260)
                        .setInterpolator(new OvershootInterpolator(2.6f))
                        .start();
            }
        } else {
            devBadge.setVisibility(View.GONE);
        }
    }

    private void resetDevTools() {
        devConsole.clear();
        devNetwork.clear();
        devResources.clear();
        devElements = "";
        devInfo = "";
        devErrorCount = 0;
        updateDevBadge();
        if (devToolsSheet != null
                && devToolsSheet.getVisibility() == View.VISIBLE) {
            renderDevTools();
        }
    }

    private void addConsole(String level, String message) {
        if (level == null) level = "log";
        if (message == null) message = "";
        if (message.length() > 2000) {
            message = message.substring(0, 2000) + "...";
        }
        String time = new SimpleDateFormat("HH:mm:ss", Locale.US)
                .format(new Date());
        devConsole.add(new String[]{level, message, time});
        while (devConsole.size() > 500) devConsole.remove(0);
        if ("error".equals(level)) {
            devErrorCount++;
            updateDevBadge();
        }
        if (devToolsSheet != null
                && devToolsSheet.getVisibility() == View.VISIBLE
                && "Console".equals(devTab)) {
            renderDevTools();
        }
    }

    private void recordNetwork(String method, String url, String status,
                               String detail) {
        if (url == null || url.isEmpty()) return;
        if (method == null || method.isEmpty()) method = "GET";
        if (status == null) status = "";
        // Merge fetch/XHR status into the intercepted resource entry.
        for (int i = devNetwork.size() - 1;
                i >= 0 && i >= devNetwork.size() - 60; i--) {
            String[] e = devNetwork.get(i);
            if (e[1].equals(url) && e[0].equalsIgnoreCase(method)
                    && (e[2].isEmpty() || status.isEmpty())) {
                if (!status.isEmpty()) e[2] = status;
                if (detail != null && !"resource".equals(detail)) {
                    e[3] = detail;
                }
                if (devToolsSheet != null
                        && devToolsSheet.getVisibility() == View.VISIBLE
                        && "Network".equals(devTab)) renderDevTools();
                return;
            }
        }
        devNetwork.add(new String[]{method.toUpperCase(Locale.US), url,
                status, detail == null ? "" : detail});
        while (devNetwork.size() > 300) devNetwork.remove(0);
        if (devToolsSheet != null
                && devToolsSheet.getVisibility() == View.VISIBLE
                && "Network".equals(devTab)) renderDevTools();
    }

    private void addResource(String name, String type, String detail) {
        if (name == null || name.isEmpty()) return;
        for (String[] e : devResources) {
            if (e[0].equals(name)) {
                e[1] = type;
                e[2] = detail;
                return;
            }
        }
        devResources.add(new String[]{name, type, detail});
        while (devResources.size() > 300) devResources.remove(0);
        if (devToolsSheet != null
                && devToolsSheet.getVisibility() == View.VISIBLE
                && "Resources".equals(devTab)) renderDevTools();
    }

    private void requestDevSnapshot() {
        if (previewWeb == null) return;
        try {
            previewWeb.evaluateJavascript(DEV_SNAPSHOT_JS, null);
        } catch (Throwable ignored) {
        }
    }

    private void copyDevConsole() {
        StringBuilder out = new StringBuilder();
        for (String[] e : devConsole) {
            if (!devFilterMatches(e[0])) continue;
            out.append(e[2]).append(" [").append(e[0]).append("] ")
                    .append(e[1]).append("\n");
        }
        if (out.length() == 0) {
            toast("Console is empty");
            return;
        }
        copyToClipboard("JustEdit console", out.toString());
        toast("Console copied");
    }

    private boolean devFilterMatches(String level) {
        if ("All".equals(devFilter)) return true;
        if ("Info".equals(devFilter)) {
            return "info".equals(level) || "log".equals(level)
                    || "debug".equals(level) || "result".equals(level)
                    || "input".equals(level);
        }
        if ("Warning".equals(devFilter)) return "warning".equals(level);
        if ("Error".equals(devFilter)) return "error".equals(level);
        return true;
    }

    private void runConsoleInput() {
        String expr = devInput.getText().toString().trim();
        if (expr.isEmpty() || previewWeb == null) return;
        devInput.setText("");
        addConsole("input", "> " + expr);
        String js = "(function(){try{var r=eval(" + JSONObject.quote(expr)
                + ");if(r===undefined)return 'undefined';"
                + "try{return typeof r==='object'&&r!==null"
                + "?JSON.stringify(r):String(r)}catch(e){return String(r)}}"
                + "catch(e){return 'Error: '+(e&&e.message?e.message:e)}})()";
        previewWeb.evaluateJavascript(js, value -> {
            String result = value;
            try {
                if (value != null && !"null".equals(value)) {
                    result = new JSONArray("[" + value + "]").getString(0);
                }
            } catch (Throwable ignored) {
            }
            if (result == null || "null".equals(result)) result = "null";
            addConsole(result.startsWith("Error:") ? "error" : "result",
                    result);
        });
    }

    private TextView devText(String text, float size, int color,
                             boolean mono, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (mono) view.setTypeface(Typeface.MONOSPACE);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextIsSelectable(true);
        return view;
    }

    private void devEntry(int color, String title, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(4), dp(7), dp(4), dp(7));
        View dot = new View(this);
        dot.setBackground(roundedBg(color, 4));
        LinearLayout.LayoutParams dotParams =
                new LinearLayout.LayoutParams(dp(8), dp(8));
        dotParams.setMargins(0, dp(5), dp(10), 0);
        row.addView(dot, dotParams);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(devText(title, 13, theme.text, true, false));
        if (sub != null && !sub.isEmpty()) {
            texts.addView(devText(sub, 11.5f, theme.muted, true, false));
        }
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        devContent.addView(row);
        View divider = new View(this);
        divider.setBackgroundColor(theme.divider);
        devContent.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));
    }

    private void devActionRow(String summary, String actionLabel,
                              Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(4), dp(4), dp(8));
        TextView text = devText(summary, 13, theme.muted, false, false);
        row.addView(text, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView button = new TextView(this);
        button.setText(actionLabel);
        button.setTextSize(13);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(theme.accentText);
        button.setBackground(roundedBg(theme.highlight, 999));
        button.setPadding(dp(14), dp(7), dp(14), dp(7));
        button.setOnClickListener(v -> action.run());
        pressable(button, 0.92f);
        row.addView(button);
        devContent.addView(row);
    }

    private void devEmpty(String text) {
        TextView view = devText(text, 13.5f, theme.muted, false, false);
        view.setPadding(dp(4), dp(18), dp(4), dp(18));
        view.setGravity(Gravity.CENTER);
        devContent.addView(view);
    }

    private int devLevelColor(String level) {
        if ("error".equals(level)) return Color.rgb(0xF8, 0x71, 0x71);
        if ("warning".equals(level)) return Color.rgb(0xFB, 0xBF, 0x24);
        if ("info".equals(level)) return Theme.CYAN;
        if ("result".equals(level)) return theme.accentText;
        if ("input".equals(level)) return theme.muted;
        return theme.text;
    }

    private void renderDevTools() {
        if (devContent == null) return;
        boolean console = "Console".equals(devTab);
        devConsoleBar.setVisibility(console ? View.VISIBLE : View.GONE);
        devInputBar.setVisibility(console ? View.VISIBLE : View.GONE);
        devContent.removeAllViews();
        if (console) {
            int shown = 0;
            for (String[] e : devConsole) {
                if (!devFilterMatches(e[0])) continue;
                devEntry(devLevelColor(e[0]), e[1],
                        e[2] + "  \u00B7  " + e[0]);
                shown++;
            }
            if (shown == 0) {
                devEmpty("No console messages yet.\nconsole.log(), "
                        + "warnings and JS errors from your page "
                        + "appear here.");
            }
            devScroll.post(() ->
                    devScroll.fullScroll(View.FOCUS_DOWN));
        } else if ("Network".equals(devTab)) {
            devActionRow(devNetwork.size() + " request(s)", "Clear", () -> {
                devNetwork.clear();
                renderDevTools();
            });
            if (devNetwork.isEmpty()) {
                devEmpty("No network requests yet.\nOnline CSS, JS, "
                        + "images and fetch/XHR calls appear here.");
            }
            for (String[] e : devNetwork) {
                int color = "error".equals(e[2])
                        || e[2].startsWith("4") || e[2].startsWith("5")
                        ? Color.rgb(0xF8, 0x71, 0x71)
                        : e[2].startsWith("2") || e[2].startsWith("3")
                        ? Color.rgb(0x34, 0xD3, 0x99) : Theme.CYAN;
                devEntry(color,
                        e[0] + (e[2].isEmpty() ? "" : "  " + e[2])
                                + (e[3].isEmpty() ? "" : "  \u00B7  " + e[3]),
                        e[1]);
            }
        } else if ("Resources".equals(devTab)) {
            devActionRow(devResources.size() + " resource(s)", "Refresh",
                    this::requestDevSnapshot);
            if (devResources.isEmpty()) {
                devEmpty("No resources recorded yet.\nTap Refresh after "
                        + "the page loads.");
            }
            for (String[] e : devResources) {
                devEntry(Theme.CYAN, e[0], e[1] + "  \u00B7  " + e[2]);
            }
        } else if ("Elements".equals(devTab)) {
            devActionRow("DOM tree snapshot", "Refresh",
                    this::requestDevSnapshot);
            if (devElements.isEmpty()) {
                devEmpty("No snapshot yet. Tap Refresh.");
            } else {
                devContent.addView(devText(devElements, 12, theme.text,
                        true, false));
            }
        } else { // Info
            devActionRow("Page information", "Refresh",
                    this::requestDevSnapshot);
            if (devInfo.isEmpty()) {
                devEmpty("No page info yet. Tap Refresh.");
            } else {
                devContent.addView(devText(devInfo, 13, theme.text,
                        true, false));
            }
        }
    }

    private void togglePreviewDark() {
        previewDark = !previewDark;
        previewDarkButton.setColorFilter(previewDark
                ? theme.accentText : theme.text);
        applyPreviewDark();
        toast(previewDark ? "Preview dark mode on"
                : "Preview dark mode off");
    }

    private void applyPreviewDark() {
        if (previewWeb == null) return;
        String js = "(function(on){var id='justedit-preview-dark';"
                + "var old=document.getElementById(id);"
                + "if(old)old.remove();"
                + "if(on){var st=document.createElement('style');st.id=id;"
                + "st.textContent='html{filter:invert(1) hue-rotate(180deg);"
                + "background:#111}img,video,canvas,iframe,picture"
                + "{filter:invert(1) hue-rotate(180deg)}';"
                + "(document.head||document.documentElement)"
                + ".appendChild(st)}})(" + previewDark + ")";
        try {
            previewWeb.evaluateJavascript(js, null);
        } catch (Throwable ignored) {
        }
    }

    private void openPreviewExternal() {
        String url = previewWeb == null ? null : previewWeb.getUrl();
        if (url != null && (url.startsWith("http://")
                || url.startsWith("https://"))) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse(url)));
                return;
            } catch (Throwable t) {
                toast("No browser available");
                return;
            }
        }
        toast("Local preview - this page has no web address yet. "
                + "Links inside it open in the preview.");
    }

    private void runHtml() {
        if (!isHtml(active)) return;
        previewTitle.setText("Preview");
        if (active.uri != null && "file".equals(active.uri.getScheme())
                && active.uri.getPath() != null) {
            previewSubtitle.setText(active.uri.getPath());
        } else if (active.uri != null) {
            previewSubtitle.setText(active.name);
        } else {
            previewSubtitle.setText(active.name + "  \u00B7  unsaved preview");
        }
        previewOverlay.setBackgroundColor(theme.bg);
        styleDevSheetBackground();
        devInputBar.setBackgroundColor(theme.surface2);
        styleDevTabs();
        styleDevChips();
        previewOverlay.setVisibility(View.VISIBLE);
        previewOverlay.bringToFront();
        fadeSlideIn(previewOverlay, 36, 260);
        devFabWrap.animate().cancel();
        devFabWrap.setScaleX(0.4f);
        devFabWrap.setScaleY(0.4f);
        devFabWrap.setAlpha(0f);
        devFabWrap.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setStartDelay(140).setDuration(320)
                .setInterpolator(new OvershootInterpolator(2.4f)).start();
        loadHtmlPreview();
    }

    /** Insert the DevTools hook after <head> (doctype stays first). */
    private String injectDevHook(String html) {
        String script = "<script>" + DEV_HOOK_JS + "</script>";
        Matcher head = Pattern.compile("(?i)<head[^>]*>").matcher(html);
        if (head.find()) {
            return html.substring(0, head.end()) + script
                    + html.substring(head.end());
        }
        Matcher htmlTag = Pattern.compile("(?i)<html[^>]*>").matcher(html);
        if (htmlTag.find()) {
            return html.substring(0, htmlTag.end()) + script
                    + html.substring(htmlTag.end());
        }
        return script + html;
    }


    // ------------------------------------------------------------------
    // Same-folder resources for HTML Run: index.html + style.css +
    // app.js + images in one folder just work, including subfolders
    // (css/style.css), parent references (../shared.css), ES modules,
    // fonts and linked pages. Sources, in order: an open tab with
    // that name (unsaved text wins), the granted File Station tree,
    // the document provider path, and a real file:// path.
    // ------------------------------------------------------------------

    private WebResourceResponse serveSiblingResource(String rawPath,
                                                     String method) {
        String rel = normalizeRelativePath(rawPath);
        if (rel == null || rel.isEmpty() || rel.endsWith("/")) {
            return siblingNotFound(rawPath, method);
        }
        byte[] bytes = readSiblingBytes(rel);
        if (bytes == null) return siblingNotFound(rel, method);
        String mime = mimeForPreview(rel);
        if ("text/html".equals(mime)) {
            String html = new String(bytes, StandardCharsets.UTF_8);
            bytes = injectDevHook(html).getBytes(StandardCharsets.UTF_8);
        }
        runOnUiThread(() -> recordNetwork(method,
                "https://justedit.local/" + rel, "200", "folder"));
        Map<String, String> headers = new HashMap<>();
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Cache-Control", "no-store");
        String encoding = mime.startsWith("text/")
                || mime.contains("javascript") || mime.contains("json")
                || mime.contains("xml") ? "UTF-8" : null;
        return new WebResourceResponse(mime, encoding, 200, "OK",
                headers, new ByteArrayInputStream(bytes));
    }

    private WebResourceResponse siblingNotFound(String path,
                                                String method) {
        String shown = path == null ? "" : path;
        runOnUiThread(() -> {
            recordNetwork(method, "https://justedit.local/" + shown,
                    "404", "folder");
            addConsole("warning", "Not found in this folder: " + shown
                    + " - keep it beside the HTML file, or open it "
                    + "from File Station so JustEdit can read the folder");
        });
        Map<String, String> headers = new HashMap<>();
        headers.put("Access-Control-Allow-Origin", "*");
        return new WebResourceResponse("text/plain", "UTF-8", 404,
                "Not Found", headers, new ByteArrayInputStream(
                ("Not found: " + shown)
                        .getBytes(StandardCharsets.UTF_8)));
    }

    /** Decode + normalize a request path, keeping leading ../ steps. */
    private String normalizeRelativePath(String rawPath) {
        if (rawPath == null) return null;
        String path = rawPath;
        try {
            path = URLDecoder.decode(path, "UTF-8");
        } catch (Exception ignored) {
        }
        // file:// absolute paths arrive whole; keep only the part
        // after the preview folder when it matches, else basename
        // resolution below still finds same-folder files.
        Document doc = previewDoc;
        if (doc != null && doc.uri != null
                && "file".equals(doc.uri.getScheme())
                && doc.uri.getPath() != null) {
            String folder = doc.uri.getPath();
            int slash = folder.lastIndexOf('/');
            if (slash > 0) {
                String prefix = folder.substring(0, slash + 1);
                if (path.startsWith(prefix)) {
                    path = path.substring(prefix.length());
                }
            }
        }
        while (path.startsWith("/")) path = path.substring(1);
        List<String> stack = new ArrayList<>();
        int parents = 0;
        for (String part : path.split("/")) {
            if (part.isEmpty() || ".".equals(part)) continue;
            if ("..".equals(part)) {
                if (!stack.isEmpty()) stack.remove(stack.size() - 1);
                else parents++;
            } else {
                stack.add(part);
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < parents; i++) out.append("../");
        for (int i = 0; i < stack.size(); i++) {
            if (i > 0) out.append('/');
            out.append(stack.get(i));
        }
        return out.toString();
    }

    private byte[] readSiblingBytes(String rel) {
        // 1) Open tab with this name: unsaved CSS/JS/HTML wins.
        String baseName = rel.substring(rel.lastIndexOf('/') + 1);
        Document fallbackTab = null;
        for (Document doc : new ArrayList<>(docs)) {
            if (doc.hexPreview || !baseName.equals(doc.name)) continue;
            if (sameFolder(doc, previewDoc)) {
                return doc.editor.getText().toString()
                        .getBytes(StandardCharsets.UTF_8);
            }
            if (fallbackTab == null && !rel.contains("/")) {
                fallbackTab = doc;
            }
        }
        if (fallbackTab != null) {
            return fallbackTab.editor.getText().toString()
                    .getBytes(StandardCharsets.UTF_8);
        }

        Document doc = previewDoc;
        if (doc == null || doc.uri == null) return null;
        Uri uri = doc.uri;

        // 2) Real file path.
        if ("file".equals(uri.getScheme()) && uri.getPath() != null) {
            File folder = new File(uri.getPath()).getParentFile();
            if (folder != null) {
                File target = new File(folder, rel);
                byte[] bytes = readFileBytes(target);
                if (bytes != null) return bytes;
            }
            return null;
        }
        if (!"content".equals(uri.getScheme())) return null;

        // 3) SAF document/tree: derive the sibling document id from
        // the HTML file's folder, then try path-like ids first and a
        // children scan for opaque provider ids.
        try {
            String docId = DocumentsContract.getDocumentId(uri);
            String parentId = parentDocumentId(docId);
            if (parentId == null) return null;
            String targetId = joinDocumentId(parentId, rel);
            Uri treeUri = DocumentsContract.isTreeUri(uri) ? uri
                    : storageTreeUri();
            List<Uri> candidates = new ArrayList<>();
            if (treeUri != null && DocumentsContract.isTreeUri(treeUri)) {
                candidates.add(DocumentsContract
                        .buildDocumentUriUsingTree(treeUri, targetId));
            }
            candidates.add(DocumentsContract.buildDocumentUri(
                    uri.getAuthority(), targetId));
            for (Uri candidate : candidates) {
                byte[] bytes = readUriBytes(candidate);
                if (bytes != null) return bytes;
            }
            if (treeUri != null && DocumentsContract.isTreeUri(treeUri)) {
                Uri found = findInTree(treeUri, parentId, rel);
                if (found != null) return readUriBytes(found);
            }
        } catch (Throwable ignored) {
            // Provider refused: 404 with a clear console message.
        }
        return null;
    }

    private boolean sameFolder(Document a, Document b) {
        if (a == null || b == null) return false;
        if (a == b) return true;
        if (a.uri == null || b.uri == null) return false;
        try {
            if ("file".equals(a.uri.getScheme())
                    && "file".equals(b.uri.getScheme())) {
                String pa = a.uri.getPath();
                String pb = b.uri.getPath();
                if (pa == null || pb == null) return false;
                int sa = pa.lastIndexOf('/');
                int sb = pb.lastIndexOf('/');
                return sa > 0 && sb > 0
                        && pa.substring(0, sa).equals(pb.substring(0, sb));
            }
            String ida = DocumentsContract.getDocumentId(a.uri);
            String idb = DocumentsContract.getDocumentId(b.uri);
            String parentA = parentDocumentId(ida);
            return parentA != null && parentA.equals(
                    parentDocumentId(idb));
        } catch (Throwable t) {
            return false;
        }
    }

    private String parentDocumentId(String docId) {
        if (docId == null) return null;
        int slash = docId.lastIndexOf('/');
        if (slash < 0) return null;
        // Keep "primary:" style roots intact: primary:site/index.html
        // -> primary:site ; primary:index.html -> primary:
        return docId.substring(0, slash);
    }

    private String joinDocumentId(String parentId, String rel) {
        String base = parentId;
        String path = rel;
        while (path.startsWith("../")) {
            path = path.substring(3);
            int slash = base.lastIndexOf('/');
            if (slash >= 0) base = base.substring(0, slash);
            else if (base.contains(":")) {
                base = base.substring(0, base.indexOf(':') + 1);
            }
        }
        if (base.endsWith(":")) return base + path;
        return base + "/" + path;
    }

    /** Walk folder children by name (opaque provider document ids). */
    private Uri findInTree(Uri treeUri, String parentId, String rel) {
        String[] parts = rel.split("/");
        String currentId = parentId;
        for (int depth = 0; depth < parts.length; depth++) {
            String wanted = parts[depth];
            if ("..".equals(wanted)) {
                String up = parentDocumentId(currentId);
                if (up == null) return null;
                currentId = up;
                continue;
            }
            Uri children = DocumentsContract
                    .buildChildDocumentsUriUsingTree(treeUri, currentId);
            String foundId = null;
            try (Cursor cursor = getContentResolver().query(children,
                    new String[]{
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                    null, null, null)) {
                if (cursor == null) return null;
                while (cursor.moveToNext()) {
                    String name = cursor.getString(1);
                    if (name != null && name.equalsIgnoreCase(wanted)) {
                        foundId = cursor.getString(0);
                        break;
                    }
                }
            } catch (Throwable t) {
                return null;
            }
            if (foundId == null) return null;
            currentId = foundId;
        }
        return DocumentsContract.buildDocumentUriUsingTree(
                treeUri, currentId);
    }

    private byte[] readUriBytes(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            return readCapped(in);
        } catch (Throwable t) {
            return null;
        }
    }

    private byte[] readFileBytes(File file) {
        try {
            if (!file.isFile()) return null;
            try (InputStream in = new FileInputStream(file)) {
                return readCapped(in);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private byte[] readCapped(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[65536];
        int read;
        long total = 0;
        while ((read = in.read(buffer)) > 0) {
            total += read;
            if (total > 64L * 1024 * 1024) return null;
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private String mimeForPreview(String rel) {
        String lower = rel.toLowerCase(Locale.US);
        int dot = lower.lastIndexOf('.');
        String ext = dot >= 0 ? lower.substring(dot + 1) : "";
        switch (ext) {
            case "html": case "htm": case "xhtml": return "text/html";
            case "css": return "text/css";
            case "js": case "mjs": return "text/javascript";
            case "json": case "map": return "application/json";
            case "svg": return "image/svg+xml";
            case "xml": return "application/xml";
            case "png": return "image/png";
            case "jpg": case "jpeg": return "image/jpeg";
            case "gif": return "image/gif";
            case "webp": return "image/webp";
            case "avif": return "image/avif";
            case "ico": return "image/x-icon";
            case "bmp": return "image/bmp";
            case "woff": return "font/woff";
            case "woff2": return "font/woff2";
            case "ttf": return "font/ttf";
            case "otf": return "font/otf";
            case "mp3": return "audio/mpeg";
            case "wav": return "audio/wav";
            case "ogg": return "audio/ogg";
            case "mp4": return "video/mp4";
            case "webm": return "video/webm";
            case "pdf": return "application/pdf";
            case "txt": case "md": return "text/plain";
            case "wasm": return "application/wasm";
            default:
                String mime = FileIO.mimeForName(rel);
                return mime == null ? "application/octet-stream" : mime;
        }
    }

    /** (Re)run the current editor content, saved or not. */
    private void loadHtmlPreview() {
        if (!isHtml(active) || previewWeb == null) return;
        String html;
        try {
            html = active.editor.getText().toString();
        } catch (Throwable t) {
            toast("Could not read the current file");
            return;
        }
        resetDevTools();
        previewDoc = active;
        addConsole("info", "Running " + active.name);
        // Local origin rooted at the HTML file's folder: relative
        // CSS/JS/images/fonts/pages resolve to justedit.local and
        // shouldInterceptRequest serves them from that same folder
        // (granted tree, document provider, file path, or an open
        // tab's unsaved text). Online CDN resources still load.
        previewWeb.loadDataWithBaseURL("https://justedit.local/",
                injectDevHook(html), "text/html", "UTF-8", null);
    }

    private void closeHtmlPreview() {
        if (devToolsSheet != null
                && devToolsSheet.getVisibility() == View.VISIBLE) {
            devToolsSheet.animate().cancel();
            devToolsSheet.setVisibility(View.GONE);
            devToolsSheet.setTranslationY(0f);
            devFab.setRotation(0f);
        }
        if (previewWeb != null) previewWeb.stopLoading();
        previewOverlay.animate().cancel();
        previewOverlay.animate().alpha(0f).translationY(dp(28))
                .setDuration(200)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    previewOverlay.setVisibility(View.GONE);
                    previewOverlay.setAlpha(1f);
                    previewOverlay.setTranslationY(0f);
                    if (previewWeb != null) {
                        previewWeb.loadUrl("about:blank");
                        previewWeb.clearHistory();
                    }
                }).start();
        if (active != null) active.editor.requestFocus();
    }

    // ------------------------------------------------------------------
    // Full-screen panels: Settings, About, Help, Storage Manager,
    // File Station, Properties. Own container, never floating dialogs.
    // ------------------------------------------------------------------

    private void buildPanelOverlay() {
        panelOverlay = new LinearLayout(this);
        panelOverlay.setOrientation(LinearLayout.VERTICAL);
        panelOverlay.setVisibility(View.GONE);
        panelOverlay.setBackgroundColor(theme.bg);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4), 0, dp(4), 0);
        header.setBackgroundColor(theme.surface);
        header.setTag("panelHeader");
        themedSurfaces.add(header);
        header.addView(iconButton(R.drawable.ic_back, "Back", "text",
                v -> onBackPressed()));
        panelTitle = label("", 18, "text");
        panelTitle.setTypeface(Typeface.create("sans-serif-medium",
                Typeface.NORMAL));
        panelTitle.setSingleLine(true);
        panelTitle.setEllipsize(TextUtils.TruncateAt.END);
        // Same vertical center as the back icon - never top-aligned.
        panelTitle.setGravity(Gravity.CENTER_VERTICAL);
        panelTitle.setPadding(dp(2), 0, dp(8), 0);
        header.addView(panelTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        panelActions = new LinearLayout(this);
        panelActions.setOrientation(LinearLayout.HORIZONTAL);
        panelActions.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(panelActions);
        panelOverlay.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        ScrollView scroll = new ScrollView(this);
        panelContent = new LinearLayout(this);
        panelContent.setOrientation(LinearLayout.VERTICAL);
        panelContent.setPadding(dp(16), dp(12), dp(16), dp(24));
        scroll.addView(panelContent);
        panelOverlay.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(panelOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /**
     * Open a full-screen panel. The builder fills panelContent and may add
     * header action icons; it is re-run on theme change.
     */
    private void openPanel(String id, String title, Runnable builder) {
        currentPanel = id;
        panelRebuilder = builder;
        panelTitle.setText(title);
        panelOverlay.setBackgroundColor(theme.bg);
        panelOverlay.setVisibility(View.VISIBLE);
        panelOverlay.bringToFront();
        builder.run();
        fadeSlideIn(panelOverlay, 28, 240);
    }

    private void closePanel() {
        currentPanel = null;
        panelRebuilder = null;
        panelBackOverride = null;
        panelOverlay.animate().cancel();
        panelOverlay.animate().alpha(0f).translationY(dp(20))
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    panelOverlay.setVisibility(View.GONE);
                    panelOverlay.setAlpha(1f);
                    panelOverlay.setTranslationY(0f);
                }).start();
        if (active != null) active.editor.requestFocus();
    }

    private void clearPanel() {
        panelContent.removeAllViews();
        panelActions.removeAllViews();
    }

    private TextView panelSection(String text) {
        TextView view = new TextView(this);
        view.setText(text.toUpperCase(Locale.US));
        view.setTextSize(11);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(theme.accentText);
        view.setPadding(dp(4), dp(18), dp(4), dp(6));
        panelContent.addView(view);
        return view;
    }

    /** Rounded card group inside a panel. */
    private LinearLayout panelCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBg(theme.surface, 14));
        card.setPadding(dp(6), dp(4), dp(6), dp(4));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(4));
        panelContent.addView(card, params);
        return card;
    }

    private LinearLayout panelRowBase(LinearLayout card, int iconRes,
                                      String label, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        if (iconRes != 0) row.addView(iconView(iconRes, "accent", 24, false));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(iconRes != 0 ? dp(14) : 0, 0, dp(8), 0);
        TextView title = new TextView(this);
        title.setText(label);
        title.setTextSize(14);
        title.setTextColor(theme.text);
        texts.addView(title);
        if (sub != null && !sub.isEmpty()) {
            TextView subtitle = new TextView(this);
            subtitle.setText(sub);
            subtitle.setTextSize(12);
            subtitle.setTextColor(theme.muted);
            texts.addView(subtitle);
        }
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);
        return row;
    }

    private void panelActionRow(LinearLayout card, int iconRes, String label,
                                String sub, String value,
                                View.OnClickListener listener) {
        LinearLayout row = panelRowBase(card, iconRes, label, sub);
        if (value != null && !value.isEmpty()) {
            TextView valueView = new TextView(this);
            valueView.setText(value);
            valueView.setTextSize(13);
            valueView.setTextColor(theme.muted);
            valueView.setSingleLine(true);
            valueView.setEllipsize(TextUtils.TruncateAt.END);
            valueView.setMaxWidth(dp(150));
            row.addView(valueView);
        }
        if (listener != null) {
            row.addView(iconView(R.drawable.ic_chevron_right, "muted", 20,
                    false));
            row.setOnClickListener(listener);
        }
    }

    private void panelSwitchRow(LinearLayout card, int iconRes, String label,
                                String sub, boolean initial,
                                java.util.function.Consumer<Boolean> onChange) {
        LinearLayout row = panelRowBase(card, iconRes, label, sub);
        Switch toggle = new Switch(this);
        toggle.setChecked(initial);
        toggle.setOnCheckedChangeListener((v, checked) ->
                onChange.accept(checked));
        row.addView(toggle);
        row.setOnClickListener(v -> toggle.setChecked(!toggle.isChecked()));
    }

    private void panelInfoRow(LinearLayout card, int iconRes, String label,
                              String sub) {
        panelRowBase(card, iconRes, label, sub);
    }

    private void showProperties(Document doc) {
        openPanel("properties", "Properties", () -> {
            clearPanel();
            String text = doc.editor.getText().toString();
            int lines = doc.editor.getText().getLineCount();
            int chars = text.length();
            int words = text.trim().isEmpty()
                    ? 0 : text.trim().split("\\s+").length;
            long bytes = doc.sizeBytes >= 0 ? doc.sizeBytes
                    : FileIO.encode(text, doc.encoding, doc.bom,
                            doc.lineEnding).length;

            panelSection("File");
            LinearLayout file = panelCard();
            panelActionRow(file, R.drawable.ic_file, doc.name,
                    doc.uri == null ? "Not saved yet" : doc.uri.toString(),
                    null, doc.uri == null ? null : v -> {
                        copyToClipboard("File location", doc.uri.toString());
                        toast("Location copied");
                    });
            panelActionRow(file, R.drawable.ic_storage, "Size", null,
                    formatBytes(bytes), null);
            panelActionRow(file, R.drawable.ic_code, "Language", null,
                    Languages.byId(doc.languageId).name, null);
            panelActionRow(file, R.drawable.ic_properties, "Encoding", null,
                    doc.encoding + (doc.bom ? " (BOM)" : ""), null);
            panelActionRow(file, R.drawable.ic_wrap, "Line ending", null,
                    doc.lineEnding, null);
            panelActionRow(file, R.drawable.ic_eye, "State", null,
                    doc.hexPreview ? "Hex preview (read-only)"
                            : doc.readOnly ? "Read only"
                            : doc.dirty ? "Unsaved changes" : "Saved", null);

            panelSection("Statistics");
            LinearLayout stats = panelCard();
            panelActionRow(stats, R.drawable.ic_hash, "Lines", null,
                    String.valueOf(lines), null);
            panelActionRow(stats, R.drawable.ic_font, "Characters", null,
                    String.valueOf(chars), null);
            panelActionRow(stats, R.drawable.ic_properties, "Words", null,
                    String.valueOf(words), null);
        });
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024 * 1024) {
            return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024));
        }
        return String.format(Locale.US, "%.2f GB",
                bytes / (1024.0 * 1024 * 1024));
    }

    private void showSettings() {
        openPanel("settings", "Settings", () -> {
            clearPanel();

            panelSection("Appearance");
            LinearLayout appearance = panelCard();
            panelRowBase(appearance, R.drawable.ic_palette, "Theme",
                    "Violet is the same in light and dark");
            LinearLayout segments = new LinearLayout(this);
            segments.setOrientation(LinearLayout.HORIZONTAL);
            String[][] modes = {
                    {Settings.THEME_SYSTEM, "System"},
                    {Settings.THEME_LIGHT, "Light"},
                    {Settings.THEME_DARK, "Dark"}};
            List<Button> themeButtons = new ArrayList<>();
            for (String[] mode : modes) {
                Button button = new Button(this);
                button.setText(mode[1]);
                button.setTextSize(13);
                button.setAllCaps(false);
                button.setMinWidth(0);
                button.setMinimumWidth(0);
                button.setPadding(dp(10), 0, dp(10), 0);
                themeButtons.add(button);
                button.setOnClickListener(v -> {
                    settings.setThemeMode(mode[0]);
                    theme = Theme.of(resolveDark());
                    for (Document doc : docs) applyLanguage(doc);
                    applyChromeTheme(); // rebuilds this panel too
                });
                LinearLayout.LayoutParams segmentParams =
                        new LinearLayout.LayoutParams(0, dp(38), 1f);
                segmentParams.setMargins(dp(3), 0, dp(3), 0);
                segments.addView(button, segmentParams);
            }
            for (int i = 0; i < modes.length; i++) {
                styleSegment(themeButtons.get(i),
                        modes[i][0].equals(settings.themeMode()));
            }
            segments.setPadding(dp(40), 0, dp(10), dp(10));
            appearance.addView(segments);

            panelSection("Editor");
            LinearLayout editor = panelCard();
            LinearLayout fontRow = panelRowBase(editor, R.drawable.ic_font,
                    "Font size", "Editor text size");
            TextView fontValue = new TextView(this);
            fontValue.setText((int) settings.fontSize() + "sp");
            fontValue.setTextSize(14);
            fontValue.setTextColor(theme.accentText);
            fontRow.addView(iconButton(R.drawable.ic_down, "Smaller font",
                    "text", v -> {
                        changeFontSize(-1f);
                        fontValue.setText((int) settings.fontSize() + "sp");
                    }, false));
            fontRow.addView(fontValue);
            fontRow.addView(iconButton(R.drawable.ic_up, "Larger font",
                    "text", v -> {
                        changeFontSize(1f);
                        fontValue.setText((int) settings.fontSize() + "sp");
                    }, false));
            panelSwitchRow(editor, R.drawable.ic_wrap, "Word wrap",
                    "Wrap long lines to fit the screen width",
                    settings.wordWrap(),
                    value -> {
                        settings.setWordWrap(value);
                        applySettingsToEditors();
                    });
            panelSwitchRow(editor, R.drawable.ic_hash, "Line numbers",
                    "Show the line number gutter", settings.lineNumbers(),
                    value -> {
                        settings.setLineNumbers(value);
                        applySettingsToEditors();
                    });
            panelSwitchRow(editor, R.drawable.ic_whitespace, "Show whitespace",
                    "Draw spaces and line separators",
                    settings.showWhitespace(), value -> {
                        settings.setShowWhitespace(value);
                        applySettingsToEditors();
                    });

            panelSection("Files");
            LinearLayout files = panelCard();
            panelSwitchRow(files, R.drawable.ic_save, "Autosave drafts",
                    "Save unsaved tabs while editing; leaving always keeps "
                            + "them and they restore silently",
                    settings.autosaveDraft(),
                    value -> settings.setAutosaveDraft(value));
            panelActionRow(files, R.drawable.ic_recent, "Draft interval",
                    "How often drafts save while editing",
                    settings.autosaveIntervalSec() + "s", v -> {
                        int current = settings.autosaveIntervalSec();
                        int next = current < 30 ? 30 : current < 60 ? 60
                                : current < 120 ? 120 : 15;
                        settings.setAutosaveIntervalSec(next);
                        showSettings();
                    });
            panelSwitchRow(files, R.drawable.ic_reload, "Resume session",
                    "Reopen clean files from last time",
                    settings.resumeSession(),
                    value -> settings.setResumeSession(value));
            panelActionRow(files, R.drawable.ic_properties,
                    "New file encoding", null, settings.defaultEncoding(),
                    v -> {
                        String current = settings.defaultEncoding();
                        String next = "UTF-8".equals(current) ? "UTF-16LE"
                                : "UTF-16LE".equals(current)
                                        ? "windows-1252" : "UTF-8";
                        settings.setDefaultEncoding(next);
                        showSettings();
                    });
            panelActionRow(files, R.drawable.ic_storage, "Storage Manager",
                    "Folder access, drafts, cache", null,
                    v -> showStorageManager());

            panelSection("Updates");
            LinearLayout updates = panelCard();
            panelSwitchRow(updates, R.drawable.ic_update,
                    "Check for updates",
                    "Ask GitHub for a newer release; the download "
                            + "button stays hidden and only appears "
                            + "at the bottom of the left menu when "
                            + "a new release exists. No file or "
                            + "personal data is sent",
                    settings.checkUpdates(),
                    value -> {
                        settings.setCheckUpdates(value);
                        if (value) maybeCheckForUpdates();
                    });
            panelActionRow(updates, R.drawable.ic_refresh,
                    "Check now",
                    updateAvailable()
                            ? "V" + settings.latestVersion()
                                    + " is available"
                            : "Current version V" + appVersion(),
                    null, v -> checkForUpdates(true));

            panelSection("Backup");
            LinearLayout backup = panelCard();
            panelActionRow(backup, R.drawable.ic_backup,
                    "Backup settings to file", null, null,
                    v -> backupSettings());
            panelActionRow(backup, R.drawable.ic_restore,
                    "Restore settings from file", null, null,
                    v -> restoreSettings());
        });
    }

    private void backupSettings() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "justedit-settings.json");
        try {
            startActivityForResult(intent, REQ_BACKUP_SETTINGS);
        } catch (Exception e) {
            toast("No file picker available: " + e.getMessage());
        }
    }

    private void restoreSettings() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_RESTORE_SETTINGS);
        } catch (Exception e) {
            toast("No file picker available: " + e.getMessage());
        }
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

    private void showHelp() {
        openPanel("help", "Help & shortcuts", () -> {
            clearPanel();
            panelSection("File Station");
            LinearLayout station = panelCard();
            panelInfoRow(station, R.drawable.ic_folder_open,
                    "Your own file browser",
                    "Open file opens the File Station. Grant a storage "
                            + "folder once and browse it inside JustEdit - "
                            + "folders first, search, pin, rename, delete, "
                            + "new file and new folder. The system picker "
                            + "stays available as a fallback.");
            panelInfoRow(station, R.drawable.ic_storage, "No broad access",
                    "JustEdit never asks for all-files access. It only "
                            + "sees folders and files you grant.");
            panelSection("Editing");
            LinearLayout editing = panelCard();
            panelInfoRow(editing, R.drawable.ic_code, "Keyboard shortcuts",
                    "Ctrl+S save, Ctrl+O open, Ctrl+N new tab, Ctrl+F find, "
                            + "Ctrl+Z undo, Ctrl+Y redo, Ctrl+R run HTML.");
            panelInfoRow(editing, R.drawable.ic_devtools, "HTML Run & DevTools",
                    "HTML files show a violet Run button in the bottom "
                            + "bar. CSS, JavaScript, images and other "
                            + "files in the same folder (including "
                            + "subfolders) load automatically, and an "
                            + "open tab's unsaved text wins. The preview "
                            + "has a floating wrench "
                            + "button (draggable, red badge counts JS "
                            + "errors) opening Console, Elements, Network, "
                            + "Resources and Info - with live console "
                            + "capture, filters, and a > prompt to run "
                            + "JavaScript in the page.");
            panelInfoRow(editing, R.drawable.ic_search, "Search & replace",
                    "Case-sensitive and regex options in the search bar. "
                            + "Checkmarks in the tools menu show the real "
                            + "Word wrap / Line numbers / Read only / "
                            + "Show whitespace state.");
            panelInfoRow(editing, R.drawable.ic_save, "Nothing gets lost",
                    "Leaving the app keeps every tab. Unsaved work "
                            + "restores silently next launch - no questions, "
                            + "exactly as you left it.");
            panelSection("Accuracy");
            LinearLayout accuracy = panelCard();
            panelInfoRow(accuracy, R.drawable.ic_properties,
                    "Encoding is preserved",
                    "UTF-8, UTF-16LE/BE and windows-1252, BOM and LF/CRLF "
                            + "line endings are detected on open and "
                            + "written back unchanged on save.");
            panelInfoRow(accuracy, R.drawable.ic_eye, "Binary stays binary",
                    "Binary files open as a read-only hex preview, never "
                            + "as editable text that could corrupt them.");
            panelInfoRow(accuracy, R.drawable.ic_chart, "Any size file",
                    "Full editing up to 50 MB (over 10 MB uses Large "
                            + "mode: word wrap and autocomplete off). "
                            + "Larger files - MB or GB, no size limit - "
                            + "open in Huge File Mode, a streaming "
                            + "read-only viewer with search, go to line, "
                            + "and copy. Only device storage limits size. "
                            + "Huge mode reads UTF-8 / UTF-16 (BOM) text; "
                            + "other encodings show replacement "
                            + "characters. Binary files open as a hex "
                            + "viewer with go to offset.");
        });
    }

    private void showAbout() {
        openPanel("about", "About", () -> {
            clearPanel();
            LinearLayout hero = new LinearLayout(this);
            hero.setOrientation(LinearLayout.VERTICAL);
            hero.setGravity(Gravity.CENTER_HORIZONTAL);
            hero.setPadding(0, dp(18), 0, dp(10));
            ImageView logo = new ImageView(this);
            logo.setImageResource(R.mipmap.ic_launcher);
            logo.setLayoutParams(new LinearLayout.LayoutParams(dp(76), dp(76)));
            hero.addView(logo);
            TextView name = new TextView(this);
            name.setText("JustEdit");
            name.setTextSize(20);
            name.setTypeface(Typeface.create("sans-serif-medium",
                    Typeface.NORMAL));
            name.setTextColor(theme.text);
            name.setPadding(0, dp(10), 0, 0);
            hero.addView(name);
            TextView version = new TextView(this);
            version.setText("V" + appVersion()
                    + "  \u00B7  Powered by J4K iTeach, Inc.");
            version.setTextSize(13);
            version.setTextColor(theme.muted);
            hero.addView(version);
            panelContent.addView(hero);

            panelSection("What it does");
            LinearLayout features = panelCard();
            panelInfoRow(features, R.drawable.ic_code, "26 languages",
                    "Syntax highlighting with original TextMate grammars, "
                            + "manual syntax picker and shebang detection.");
            panelInfoRow(features, R.drawable.ic_folder_open, "File Station",
                    "Built-in file browser for your granted storage "
                            + "folder, plus recent and pinned files.");
            panelInfoRow(features, R.drawable.ic_search, "Search & replace",
                    "Regex and case-sensitive, go to line, statistics.");
            panelInfoRow(features, R.drawable.ic_save, "Silent restore",
                    "Tabs and unsaved drafts return exactly as left.");
            panelInfoRow(features, R.drawable.ic_eye, "Private by design",
                    "No ads, no trackers. Editing works fully offline "
                            + "and your files never leave your device. "
                            + "The only network use is the optional "
                            + "GitHub update check.");
            panelActionRow(features, R.drawable.ic_update, "Updates",
                    updateAvailable()
                            ? "V" + settings.latestVersion()
                                    + " is available - open the left "
                                    + "menu, it is at the very bottom"
                            : "Check GitHub for a newer release",
                    null, v -> checkForUpdates(true));

            panelSection("Credits");
            LinearLayout credits = panelCard();
            panelInfoRow(credits, R.drawable.ic_info, "Sora Editor",
                    "Editor engine by Rosemoe, licensed under LGPL-2.1.");
            panelInfoRow(credits, R.drawable.ic_palette,
                    "Material Symbols",
                    "Premium rounded icons by Google, licensed under "
                            + "Apache License 2.0.");
            panelInfoRow(credits, R.drawable.ic_properties, "Package",
                    "com.j4k.justedit");
        });
    }



    // ------------------------------------------------------------------
    // File Station: JustEdit's own file browser (ZArchiver-style).
    // Browses a user-granted storage tree via DocumentsContract; the
    // system picker remains as a fallback. Queries run in background.
    // ------------------------------------------------------------------

    private static final class FsEntry {
        String docId;
        String name;
        String mime;
        long size = -1;
        long modified;
        int flags;
        boolean directory;
    }

    private Uri storageTreeUri() {
        String stored = settings.storageTreeUri();
        return stored.isEmpty() ? null : Uri.parse(stored);
    }

    private boolean hasTreePermission(Uri treeUri) {
        if (treeUri == null) return false;
        for (UriPermission permission
                : getContentResolver().getPersistedUriPermissions()) {
            if (permission.getUri().equals(treeUri)
                    && permission.isReadPermission()) {
                return true;
            }
        }
        return false;
    }

    private void showFileStation() {
        openPanel("station", "File Station", this::buildFileStation);
    }

    private void buildFileStation() {
        clearPanel();
        Uri treeUri = storageTreeUri();
        boolean granted = hasTreePermission(treeUri);
        if (!granted) {
            fsAtHome = true;
            fsStack.clear();
        }
        if (!fsAtHome && granted) {
            panelActions.addView(iconButton(R.drawable.ic_new_file,
                    "New file", "text", v -> fsCreate(false), false));
            panelActions.addView(iconButton(R.drawable.ic_new_folder,
                    "New folder", "text", v -> fsCreate(true), false));
            panelActions.addView(iconButton(R.drawable.ic_refresh,
                    "Refresh", "text", v -> fsLoadFolder(), false));
        }

        // Breadcrumb: Home > Internal Storage > folder...
        HorizontalScrollView crumbScroll = new HorizontalScrollView(this);
        crumbScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout crumbs = new LinearLayout(this);
        crumbs.setOrientation(LinearLayout.HORIZONTAL);
        crumbs.setGravity(Gravity.CENTER_VERTICAL);
        crumbs.addView(crumbView("Home", fsAtHome, v -> {
            fsAtHome = true;
            fsStack.clear();
            settings.setStorageLastFolder("");
            buildFileStation();
        }));
        for (int i = 0; i < fsStack.size(); i++) {
            final int index = i;
            TextView sep = new TextView(this);
            sep.setText("  \u203A  ");
            sep.setTextSize(13);
            sep.setTextColor(theme.muted);
            crumbs.addView(sep);
            crumbs.addView(crumbView(fsStack.get(i)[1],
                    i == fsStack.size() - 1, v -> {
                        while (fsStack.size() > index + 1) {
                            fsStack.remove(fsStack.size() - 1);
                        }
                        fsAtHome = false;
                        settings.setStorageLastFolder(fsStack.get(index)[0]);
                        buildFileStation();
                    }));
        }
        crumbScroll.addView(crumbs);
        panelContent.addView(crumbScroll);

        if (fsAtHome) {
            buildStationHome(granted, treeUri);
        } else {
            buildStationFolder();
        }
    }

    private TextView crumbView(String text, boolean current,
                               View.OnClickListener listener) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(13);
        view.setSingleLine(true);
        view.setPadding(dp(8), dp(6), dp(8), dp(6));
        view.setBackground(roundedBg(
                current ? theme.highlight : theme.surface, 8));
        view.setTextColor(current ? theme.accentText : theme.text);
        if (current) {
            view.setTypeface(Typeface.create("sans-serif-medium",
                    Typeface.NORMAL));
        }
        view.setOnClickListener(listener);
        return view;
    }

    private void buildStationHome(boolean granted, Uri treeUri) {
        panelSection("Storage");
        LinearLayout storage = panelCard();
        if (granted) {
            panelActionRow(storage, R.drawable.ic_folder, "Internal Storage",
                    "Browse your granted folder", null, v -> fsEnterRoot());
            panelActionRow(storage, R.drawable.ic_refresh,
                    "Change storage folder", null, null,
                    v -> launchTreePicker());
        } else {
            panelInfoRow(storage, R.drawable.ic_folder, "Internal Storage",
                    treeUri == null
                            ? "Grant a folder once, then browse it here "
                                    + "without leaving JustEdit."
                            : "Folder access was removed. Grant it again "
                                    + "to keep browsing here.");
            panelActionRow(storage, R.drawable.ic_folder_open,
                    "Choose storage folder", null, null,
                    v -> launchTreePicker());
        }
        panelActionRow(storage, R.drawable.ic_file, "Open via system picker",
                "Android file picker, multiple files", null, v -> {
                    closePanel();
                    openFilePicker();
                });

        List<String[]> pinned = parseFileList(settings.pinned());
        if (!pinned.isEmpty()) {
            panelSection("Pinned");
            LinearLayout card = panelCard();
            for (String[] entry : pinned) {
                panelActionRow(card, R.drawable.ic_pin, entry[1], null,
                        null, v -> {
                            closePanel();
                            openUri(Uri.parse(entry[0]), true);
                        });
            }
        }
        List<String[]> recent = parseFileList(settings.recent());
        panelSection("Recent files");
        LinearLayout recentCard = panelCard();
        if (recent.isEmpty()) {
            panelInfoRow(recentCard, R.drawable.ic_recent,
                    "No recent files yet", null);
        } else {
            int shown = 0;
            for (String[] entry : recent) {
                if (shown++ >= 15) break;
                panelActionRow(recentCard, fileIconFor(entry[1]), entry[1],
                        null, null, v -> {
                            closePanel();
                            openUri(Uri.parse(entry[0]), true);
                        });
            }
        }
    }

    private void launchTreePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQ_TREE);
        } catch (Exception e) {
            toast("No folder picker available: " + e.getMessage());
        }
    }

    private void fsEnterRoot() {
        Uri treeUri = storageTreeUri();
        if (!hasTreePermission(treeUri)) {
            buildFileStation();
            return;
        }
        String rootId = DocumentsContract.getTreeDocumentId(treeUri);
        String last = settings.storageLastFolder();
        fsStack.clear();
        fsStack.add(new String[]{rootId, "Internal Storage"});
        fsAtHome = false;
        if (!last.isEmpty() && !last.equals(rootId)) {
            // Reopen where the user left off; name resolves in background,
            // a stale folder falls back to the root with a clear message.
            fsStack.add(new String[]{last, "Folder"});
        }
        buildFileStation();
    }

    private void fsGoUp() {
        if (fsStack.size() > 1) {
            fsStack.remove(fsStack.size() - 1);
            settings.setStorageLastFolder(
                    fsStack.get(fsStack.size() - 1)[0]);
            buildFileStation();
        } else {
            fsAtHome = true;
            fsStack.clear();
            settings.setStorageLastFolder("");
            buildFileStation();
        }
    }

    private void buildStationFolder() {
        EditText filter = new EditText(this);
        filter.setHint("Search this folder");
        filter.setSingleLine(true);
        filter.setTextSize(14);
        filter.setText(fsFilter);
        filter.setSelection(fsFilter.length());
        filter.setPadding(dp(12), 0, dp(12), 0);
        filter.setBackground(roundedBg(theme.surface2, 10));
        filter.setTextColor(theme.text);
        filter.setHintTextColor(theme.muted);
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        filterParams.setMargins(0, dp(8), 0, dp(8));
        panelContent.addView(filter, filterParams);
        filter.addTextChangedListener(new SimpleTextWatcher(() -> {
            String value = filter.getText().toString();
            if (!value.equals(fsFilter)) {
                fsFilter = value;
                renderFsEntries();
            }
        }));

        if (!fsStack.isEmpty()) {
            LinearLayout upCard = panelCard();
            panelActionRow(upCard, R.drawable.ic_up, "Up",
                    fsStack.size() > 1
                            ? fsStack.get(fsStack.size() - 2)[1] : "Home",
                    null, v -> fsGoUp());
        }
        String currentId = fsStack.isEmpty() ? null
                : fsStack.get(fsStack.size() - 1)[0];
        if (currentId != null && !currentId.equals(fsLoadedDocId)) {
            fsEntries = new ArrayList<>();
        }
        // Entry list container is rebuilt by renderFsEntries().
        LinearLayout holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.VERTICAL);
        holder.setTag("fsEntries");
        panelContent.addView(holder);
        renderFsEntries();
        if (fsSkipNextLoad) {
            fsSkipNextLoad = false;
        } else {
            fsLoadFolder();
        }
    }

    private LinearLayout fsEntriesHolder() {
        for (int i = 0; i < panelContent.getChildCount(); i++) {
            View child = panelContent.getChildAt(i);
            if ("fsEntries".equals(child.getTag())) {
                return (LinearLayout) child;
            }
        }
        return null;
    }

    private void fsLoadFolder() {
        Uri treeUri = storageTreeUri();
        if (!hasTreePermission(treeUri) || fsStack.isEmpty()) {
            if (!hasTreePermission(treeUri)) {
                fsAtHome = true;
                fsStack.clear();
                if ("station".equals(currentPanel)) buildFileStation();
            }
            return;
        }
        if (fsLoading) {
            fsLoadPending = true;
            return;
        }
        String docId = fsStack.get(fsStack.size() - 1)[0];
        fsLoading = true;
        new Thread(() -> {
            List<FsEntry> entries = new ArrayList<>();
            String error = null;
            String folderName = null;
            try {
                Uri children = DocumentsContract
                        .buildChildDocumentsUriUsingTree(treeUri, docId);
                String[] projection = {
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE,
                        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                        DocumentsContract.Document.COLUMN_FLAGS};
                try (Cursor cursor = getContentResolver()
                        .query(children, projection, null, null, null)) {
                    if (cursor != null) {
                        while (cursor.moveToNext()) {
                            FsEntry entry = new FsEntry();
                            entry.docId = cursor.getString(0);
                            entry.name = cursor.getString(1) == null
                                    ? "(unnamed)" : cursor.getString(1);
                            entry.mime = cursor.getString(2);
                            entry.size = cursor.isNull(3)
                                    ? -1 : cursor.getLong(3);
                            entry.modified = cursor.isNull(4)
                                    ? 0 : cursor.getLong(4);
                            entry.flags = cursor.isNull(5)
                                    ? 0 : cursor.getInt(5);
                            entry.directory = DocumentsContract.Document
                                    .MIME_TYPE_DIR.equals(entry.mime);
                            entries.add(entry);
                        }
                    }
                }
                // Resolve the real folder name (last-folder restore).
                Uri docUri = DocumentsContract
                        .buildDocumentUriUsingTree(treeUri, docId);
                try (Cursor cursor = getContentResolver().query(docUri,
                        new String[]{DocumentsContract.Document
                                .COLUMN_DISPLAY_NAME}, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        folderName = cursor.getString(0);
                    }
                }
            } catch (Exception e) {
                error = e.getMessage();
            }
            entries.sort((a, b) -> {
                if (a.directory != b.directory) return a.directory ? -1 : 1;
                return String.CASE_INSENSITIVE_ORDER.compare(a.name, b.name);
            });
            final String finalError = error;
            final String finalName = folderName;
            runOnUiThread(() -> {
                fsLoading = false;
                if (fsLoadPending) {
                    fsLoadPending = false;
                    if ("station".equals(currentPanel) && !fsAtHome) {
                        fsLoadFolder();
                        return;
                    }
                }
                if (!"station".equals(currentPanel) || fsAtHome
                        || fsStack.isEmpty()
                        || !docId.equals(fsStack.get(fsStack.size() - 1)[0])) {
                    return;
                }
                if (finalError != null) {
                    toast("Cannot read folder: " + finalError);
                    if (fsStack.size() > 1) {
                        // Stale last-folder: fall back to root, say so.
                        fsStack.remove(fsStack.size() - 1);
                        settings.setStorageLastFolder(
                                fsStack.get(fsStack.size() - 1)[0]);
                        buildFileStation();
                    }
                    return;
                }
                fsEntries = entries;
                fsLoadedDocId = docId;
                if (finalName != null && fsStack.size() > 1
                        && !finalName.equals(
                                fsStack.get(fsStack.size() - 1)[1])) {
                    fsStack.get(fsStack.size() - 1)[1] = finalName;
                    fsSkipNextLoad = true;
                    buildFileStation();
                    return;
                }
                renderFsEntries();
            });
        }, "justedit-station").start();
    }

    private void renderFsEntries() {
        LinearLayout holder = fsEntriesHolder();
        if (holder == null) return;
        holder.removeAllViews();
        String needle = fsFilter.trim().toLowerCase(Locale.US);
        List<FsEntry> shown = new ArrayList<>();
        for (FsEntry entry : fsEntries) {
            if (needle.isEmpty()
                    || entry.name.toLowerCase(Locale.US).contains(needle)) {
                shown.add(entry);
            }
        }
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBg(theme.surface, 14));
        card.setPadding(dp(6), dp(4), dp(6), dp(4));
        holder.addView(card);
        if (shown.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(fsLoading ? "Loading..."
                    : needle.isEmpty() ? "This folder is empty."
                    : "No matches for \"" + fsFilter + "\".");
            empty.setTextSize(13);
            empty.setTextColor(theme.muted);
            empty.setPadding(dp(12), dp(12), dp(12), dp(12));
            card.addView(empty);
            return;
        }
        int limit = Math.min(shown.size(), 500);
        for (int i = 0; i < limit; i++) {
            card.addView(fsEntryRow(shown.get(i)));
        }
        if (shown.size() > limit) {
            TextView more = new TextView(this);
            more.setText("Showing first " + limit + " of " + shown.size()
                    + ". Use search to narrow down.");
            more.setTextSize(12);
            more.setTextColor(theme.muted);
            more.setPadding(dp(12), dp(8), dp(12), dp(8));
            card.addView(more);
        }
    }

    private View fsEntryRow(FsEntry entry) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(4), dp(9));
        row.addView(iconView(entry.directory
                        ? R.drawable.ic_folder : fileIconFor(entry.name),
                entry.directory ? "accent" : "muted", 24, false));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(8), 0);
        TextView name = new TextView(this);
        name.setText(entry.name);
        name.setTextSize(14);
        name.setTextColor(theme.text);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        texts.addView(name);
        TextView sub = new TextView(this);
        String date = entry.modified > 0
                ? new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                        .format(new Date(entry.modified)) : "";
        sub.setText(entry.directory
                ? ("Folder" + (date.isEmpty() ? "" : "  \u00B7  " + date))
                : (formatBytes(Math.max(0, entry.size))
                        + (date.isEmpty() ? "" : "  \u00B7  " + date)));
        sub.setTextSize(12);
        sub.setTextColor(theme.muted);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Uri docUri = DocumentsContract.buildDocumentUriUsingTree(
                storageTreeUri(), entry.docId);
        if (!entry.directory && isPinned(docUri.toString())) {
            row.addView(iconView(R.drawable.ic_pin, "accent", 18, false));
        }
        ImageButton more = iconButton(R.drawable.ic_more, "More actions",
                "muted", v -> showFsEntryActions(entry, v), false);
        row.addView(more);
        row.setOnClickListener(v -> {
            if (entry.directory) {
                fsStack.add(new String[]{entry.docId, entry.name});
                fsFilter = "";
                settings.setStorageLastFolder(entry.docId);
                buildFileStation();
            } else {
                closePanel();
                openUri(docUri, true);
            }
        });
        row.setOnLongClickListener(v -> {
            showFsEntryActions(entry, row);
            return true;
        });
        return row;
    }

    private void showFsEntryActions(FsEntry entry, View anchor) {
        Uri treeUri = storageTreeUri();
        Uri docUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri, entry.docId);
        boolean pinned = isPinned(docUri.toString());
        List<MenuEntry> items = new ArrayList<>();
        items.add(MenuEntry.item(
                entry.directory ? R.drawable.ic_folder_open
                        : R.drawable.ic_file,
                "Open", () -> {
                    if (entry.directory) {
                        fsStack.add(new String[]{entry.docId, entry.name});
                        fsFilter = "";
                        settings.setStorageLastFolder(entry.docId);
                        buildFileStation();
                    } else {
                        closePanel();
                        openUri(docUri, true);
                    }
                }));
        if (!entry.directory) {
            items.add(MenuEntry.item(R.drawable.ic_pin,
                    pinned ? "Unpin" : "Pin", () -> {
                        togglePin(docUri.toString(), entry.name);
                        renderFsEntries();
                    }));
        }
        items.add(MenuEntry.item(R.drawable.ic_edit, "Rename",
                () -> fsRename(entry, docUri)));
        items.add(MenuEntry.item(R.drawable.ic_trash, "Delete",
                () -> fsDelete(entry, docUri)));
        items.add(MenuEntry.item(R.drawable.ic_properties, "Properties",
                () -> showFsProperties(entry, docUri)));
        showAnchoredMenu(anchor, items);
    }

    private void fsCreate(boolean folder) {
        if (fsStack.isEmpty()) return;
        showInput(folder ? "New folder name" : "New file name",
                folder ? "New folder" : "untitled.txt", value -> {
                    String name = value.trim();
                    if (name.isEmpty()) return;
                    Uri treeUri = storageTreeUri();
                    String parentId = fsStack.get(fsStack.size() - 1)[0];
                    Uri parentUri = DocumentsContract
                            .buildDocumentUriUsingTree(treeUri, parentId);
                    new Thread(() -> {
                        try {
                            Uri created = DocumentsContract.createDocument(
                                    getContentResolver(), parentUri,
                                    folder ? DocumentsContract.Document
                                            .MIME_TYPE_DIR
                                            : FileIO.mimeForName(name),
                                    name);
                            if (!folder && created != null) {
                                String made = FileIO.displayName(
                                        getContentResolver(), created);
                                if (made.startsWith(name + ".")) {
                                    // Provider appended an extension
                                    // (game.html.txt): rename back to
                                    // the exact typed name.
                                    try {
                                        Uri renamed = DocumentsContract
                                                .renameDocument(
                                                        getContentResolver(),
                                                        created, name);
                                        if (renamed != null) created = renamed;
                                    } catch (Throwable ignored) {
                                    }
                                }
                            }
                            Uri target = created;
                            runOnUiThread(() -> {
                                toast(folder ? "Folder created"
                                        : "File created");
                                fsLoadFolder();
                                if (!folder && target != null) {
                                    closePanel();
                                    openUri(target, true);
                                }
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> showMessage(
                                    folder ? "Cannot create folder"
                                            : "Cannot create file",
                                    e.getMessage()));
                        }
                    }, "justedit-station-create").start();
                });
    }

    private void fsRename(FsEntry entry, Uri docUri) {
        showInput("Rename", entry.name, value -> {
            String name = value.trim();
            if (name.isEmpty() || name.equals(entry.name)) return;
            new Thread(() -> {
                try {
                    DocumentsContract.renameDocument(
                            getContentResolver(), docUri, name);
                    runOnUiThread(() -> {
                        toast("Renamed to " + name);
                        fsLoadFolder();
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> showMessage("Rename failed",
                            e.getMessage() + "\n\nThis storage provider "
                                    + "may not allow renaming here."));
                }
            }, "justedit-station-rename").start();
        });
    }

    private void fsDelete(FsEntry entry, Uri docUri) {
        boolean supported = (entry.flags
                & DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0;
        new AlertDialog.Builder(this)
                .setTitle("Delete " + entry.name + "?")
                .setMessage(entry.directory
                        ? "The folder and everything inside it will be "
                                + "deleted. This cannot be undone."
                        : "This file will be deleted. This cannot be undone.")
                .setPositiveButton("Delete", (d, w) -> new Thread(() -> {
                    try {
                        boolean deleted = DocumentsContract.deleteDocument(
                                getContentResolver(), docUri);
                        runOnUiThread(() -> {
                            toast(deleted ? "Deleted " + entry.name
                                    : "Delete was refused by the provider");
                            fsLoadFolder();
                        });
                    } catch (Exception e) {
                        runOnUiThread(() -> showMessage("Delete failed",
                                e.getMessage() + (supported ? ""
                                        : "\n\nThis provider does not "
                                                + "support delete here.")));
                    }
                }, "justedit-station-delete").start())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showFsProperties(FsEntry entry, Uri docUri) {
        panelBackOverride = this::showFileStation;
        openPanel("fsproperties", "Properties", () -> {
            clearPanel();
            panelSection(entry.directory ? "Folder" : "File");
            LinearLayout card = panelCard();
            panelActionRow(card,
                    entry.directory ? R.drawable.ic_folder
                            : fileIconFor(entry.name),
                    entry.name, docUri.toString(), null, v -> {
                        copyToClipboard("File location", docUri.toString());
                        toast("Location copied");
                    });
            if (!entry.directory) {
                panelActionRow(card, R.drawable.ic_storage, "Size", null,
                        formatBytes(Math.max(0, entry.size)), null);
            }
            panelActionRow(card, R.drawable.ic_properties, "Type", null,
                    entry.mime == null ? "Unknown" : entry.mime, null);
            if (entry.modified > 0) {
                panelActionRow(card, R.drawable.ic_calendar, "Modified",
                        null, new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                                Locale.US).format(new Date(entry.modified)),
                        null);
            }
        });
    }

    // ------------------------------------------------------------------
    // Storage Manager (full-screen panel)
    // ------------------------------------------------------------------

    private long directorySize(File dir) {
        long total = 0;
        File[] files = dir == null ? null : dir.listFiles();
        if (files != null) {
            for (File file : files) {
                total += file.isDirectory()
                        ? directorySize(file) : file.length();
            }
        }
        return total;
    }

    private void deleteRecursively(File file) {
        if (file == null) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursively(child);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    private void showStorageManager() {
        openPanel("storage", "Storage Manager", () -> {
            clearPanel();
            Uri treeUri = storageTreeUri();
            boolean granted = hasTreePermission(treeUri);

            panelSection("File Station access");
            LinearLayout access = panelCard();
            panelInfoRow(access, R.drawable.ic_folder, "Storage folder",
                    granted ? "Granted: " + treeUri
                            : treeUri == null
                                    ? "Not granted yet. Grant a folder to "
                                            + "browse it in File Station."
                                    : "Access was removed by Android. "
                                            + "Grant the folder again.");
            panelActionRow(access, R.drawable.ic_folder_open,
                    granted ? "Change storage folder"
                            : "Choose storage folder",
                    null, null, v -> launchTreePicker());
            if (treeUri != null) {
                panelActionRow(access, R.drawable.ic_close,
                        "Revoke folder access",
                        "File Station will ask again next time", null,
                        v -> {
                            try {
                                getContentResolver()
                                        .releasePersistableUriPermission(
                                                treeUri,
                                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                                                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                            } catch (Exception ignored) {
                                try {
                                    getContentResolver()
                                            .releasePersistableUriPermission(
                                                    treeUri,
                                                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                } catch (Exception ignoredAgain) {
                                }
                            }
                            settings.setStorageTreeUri("");
                            settings.setStorageLastFolder("");
                            fsAtHome = true;
                            fsStack.clear();
                            toast("Folder access revoked");
                            showStorageManager();
                        });
            }

            File[] draftFiles = draftsDir().listFiles();
            int draftCount = 0;
            if (draftFiles != null) {
                for (File file : draftFiles) {
                    if (file.getName().endsWith(".meta")) draftCount++;
                }
            }
            long draftBytes = directorySize(draftsDir());
            long cacheBytes = directorySize(getCacheDir());
            int recentCount = parseFileList(settings.recent()).size();
            int pinnedCount = parseFileList(settings.pinned()).size();

            panelSection("App data");
            LinearLayout data = panelCard();
            panelActionRow(data, R.drawable.ic_save, "Unsaved drafts",
                    draftCount + " draft(s), " + formatBytes(draftBytes)
                            + ". Kept privately, restored silently.",
                    "Clear", v -> confirmClear(
                            "Clear unsaved drafts?",
                            "Draft copies are deleted. Tabs open right "
                                    + "now keep their text and will save "
                                    + "fresh drafts when you leave.",
                            () -> {
                                deleteRecursively(draftsDir());
                                //noinspection ResultOfMethodCallIgnored
                                draftsDir().mkdirs();
                                toast("Drafts cleared");
                                showStorageManager();
                            }));
            panelActionRow(data, R.drawable.ic_recent, "Recent files",
                    recentCount + " file(s)", "Clear", v -> confirmClear(
                            "Clear recent files?",
                            "Only the recent list is cleared. Your files "
                                    + "are not touched.",
                            () -> {
                                settings.setRecent("");
                                toast("Recent files cleared");
                                showStorageManager();
                            }));
            panelActionRow(data, R.drawable.ic_pin, "Pinned files",
                    pinnedCount + " file(s)", "Clear", v -> confirmClear(
                            "Clear pinned files?",
                            "Only the pinned list is cleared. Your files "
                                    + "are not touched.",
                            () -> {
                                settings.setPinned("");
                                toast("Pinned files cleared");
                                showStorageManager();
                            }));
            panelActionRow(data, R.drawable.ic_cache, "Cache",
                    formatBytes(cacheBytes), "Clear", v -> {
                        File[] children = getCacheDir().listFiles();
                        if (children != null) {
                            for (File child : children) {
                                deleteRecursively(child);
                            }
                        }
                        toast("Cache cleared");
                        showStorageManager();
                    });

            panelSection("Settings backup");
            LinearLayout backup = panelCard();
            panelActionRow(backup, R.drawable.ic_backup,
                    "Backup settings to file", null, null,
                    v -> backupSettings());
            panelActionRow(backup, R.drawable.ic_restore,
                    "Restore settings from file", null, null,
                    v -> restoreSettings());

            panelSection("App");
            LinearLayout app = panelCard();
            panelActionRow(app, R.drawable.ic_info,
                    "JustEdit V" + appVersion(),
                    "Package com.j4k.justedit", null, null);
            panelActionRow(app, R.drawable.ic_storage, "Open File Station",
                    null, null, v -> showFileStation());
        });
    }

    private void confirmClear(String title, String message, Runnable action) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Clear", (d, w) -> action.run())
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------------
    // Drafts / autosave (silent: keep everything, never ask)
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

    /**
     * Restore every unsaved draft silently as an unsaved tab. Draft files
     * stay in place under the same document id, so killing the app again
     * before the next autosave loses nothing. Never asks.
     */
    private void restoreDraftsSilently() {
        File[] metas = draftsDir().listFiles(
                (dir, name) -> name.endsWith(".meta"));
        if (metas == null || metas.length == 0) return;
        Arrays.sort(metas, (a, b) -> a.getName().compareTo(b.getName()));
        Set<String> seenDrafts = new LinkedHashSet<>();
        for (File metaFile : metas) {
            try {
                Properties meta = new Properties();
                try (InputStream in = new FileInputStream(metaFile)) {
                    meta.load(in);
                }
                String base = metaFile.getName().replace(".meta", "");
                File textFile = new File(draftsDir(), base + ".txt");
                if (!textFile.exists()) continue;
                String text;
                try (InputStream in = new FileInputStream(textFile)) {
                    text = new String(FileIO.readAll(in, FileIO.MAX_BYTES),
                            StandardCharsets.UTF_8);
                }
                FileIO.Decoded decoded = new FileIO.Decoded();
                decoded.encoding = meta.getProperty("encoding", "UTF-8");
                decoded.bom = Boolean.parseBoolean(
                        meta.getProperty("bom", "false"));
                decoded.lineEnding = meta.getProperty("lineEnding", "LF");
                String uriText = meta.getProperty("uri", "");
                String name = meta.getProperty("name", "untitled.txt");
                String draftKey = name + "\n" + uriText + "\n"
                        + text.hashCode() + ":" + text.length();
                if (!seenDrafts.add(draftKey)) {
                    // Exact duplicate draft (same name, file and text):
                    // keep one tab, delete the extra draft files.
                    //noinspection ResultOfMethodCallIgnored
                    metaFile.delete();
                    //noinspection ResultOfMethodCallIgnored
                    textFile.delete();
                    continue;
                }
                int draftId = -1;
                try {
                    draftId = Integer.parseInt(
                            base.replace("draft_", ""));
                } catch (NumberFormatException ignored) {
                }
                pendingDraftId = draftId;
                Document doc = createDocument(name, text,
                        uriText.isEmpty() ? null : Uri.parse(uriText),
                        decoded, meta.getProperty("languageId", "plain"),
                        true, text.length() > FileIO.LARGE_BYTES);
                pendingDraftId = -1;
                if (doc == null) break; // tab limit; drafts stay on disk
                // Keep untitled numbering ahead of restored names.
                if (name.startsWith("untitled-")) {
                    try {
                        int n = Integer.parseInt(name.substring(
                                "untitled-".length()).replace(".txt", ""));
                        if (untitledCounter <= n) untitledCounter = n + 1;
                    } catch (NumberFormatException ignored) {
                    }
                }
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
