package com.j4k.justedit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Huge File Mode: streaming read-only viewer for files over the 50 MB
 * full-editing limit. There is no size refusal here - MB or GB, the
 * file is read in bounded chunks and only visible lines are rendered.
 */
public class HugeFileActivity extends Activity {
    static final String EXTRA_URI = "uri";
    static final String EXTRA_NAME = "name";
    static final String EXTRA_SIZE = "size";

    private Settings settings;
    private Theme theme;
    private HugeFileEngine engine;
    private HugeFileView fileView;
    private TextView titleView;
    private TextView subtitleView;
    private TextView badgeView;
    private LinearLayout searchBar;
    private EditText searchInput;
    private Button caseButton;
    private boolean caseSensitive;
    private String name = "file";
    private long sizeHint = -1;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean searchCancel = new AtomicBoolean(false);
    private volatile boolean destroyed;
    private long lastMatchOffset = -1;
    private long lastMatchLine = -1;
    private String lastQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new Settings(this);
        theme = Theme.of(resolveDark());
        String uriText = getIntent().getStringExtra(EXTRA_URI);
        String extraName = getIntent().getStringExtra(EXTRA_NAME);
        if (extraName != null && !extraName.isEmpty()) name = extraName;
        sizeHint = getIntent().getLongExtra(EXTRA_SIZE, -1);
        buildUi();
        if (uriText == null) {
            toast("No file to open");
            finish();
            return;
        }
        Uri uri = Uri.parse(uriText);
        subtitleView.setText("Opening…");
        new Thread(() -> {
            try {
                HugeFileEngine opened = HugeFileEngine.open(
                        getContentResolver(), uri, sizeHint);
                runOnUiThread(() -> {
                    if (destroyed) {
                        opened.close();
                        return;
                    }
                    engine = opened;
                    fileView.setEngine(engine);
                    updateSubtitle();
                    engine.startIndex(this::onIndexProgress, handler);
                    toast(engine.hexMode
                            ? "Huge file: hex viewer, read-only"
                            : "Huge file mode: streaming viewer, read-only");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    new AlertDialog.Builder(this)
                            .setTitle("Cannot open file")
                            .setMessage(name + "\n\n" + e.getMessage())
                            .setPositiveButton("Back", (d, w) -> finish())
                            .setOnCancelListener(d -> finish())
                            .show();
                });
            }
        }, "justedit-huge-open").start();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        searchCancel.set(true);
        if (engine != null) engine.close();
        super.onDestroy();
    }

    private boolean resolveDark() {
        String mode = settings.themeMode();
        if (Settings.THEME_DARK.equals(mode)) return true;
        if (Settings.THEME_LIGHT.equals(mode)) return false;
        int night = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    private int dp(float value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                value, getResources().getDisplayMetrics());
    }

    private GradientDrawable roundedBg(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private ImageButton iconButton(int res, String label,
                                   View.OnClickListener listener) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(res);
        button.setColorFilter(theme.text);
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
        return button;
    }

    private Button textButton(String text, String label,
                              View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setTextColor(theme.text);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setMinWidth(dp(40));
        button.setMinimumWidth(dp(40));
        button.setPadding(dp(4), 0, dp(4), 0);
        button.setContentDescription(label);
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
        button.setOnClickListener(listener);
        button.setOnLongClickListener(v -> {
            toast(label);
            return true;
        });
        return button;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bg);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(theme.surface);
        toolbar.setPadding(dp(2), 0, dp(2), 0);
        toolbar.addView(iconButton(R.drawable.ic_back, "Back", v -> finish()));

        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        titleColumn.setGravity(Gravity.CENTER_VERTICAL);
        titleColumn.setPadding(dp(2), 0, dp(4), 0);
        titleView = new TextView(this);
        titleView.setText(name);
        titleView.setTextSize(15);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setTextColor(theme.text);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        subtitleView = new TextView(this);
        subtitleView.setTextSize(11.5f);
        subtitleView.setTextColor(theme.muted);
        subtitleView.setSingleLine(true);
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        titleColumn.addView(titleView);
        titleColumn.addView(subtitleView);
        toolbar.addView(titleColumn, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        badgeView = new TextView(this);
        badgeView.setText("READ-ONLY");
        badgeView.setTextSize(10);
        badgeView.setTypeface(Typeface.DEFAULT_BOLD);
        badgeView.setTextColor(theme.onAccent);
        badgeView.setBackground(roundedBg(theme.accent, 8));
        badgeView.setPadding(dp(7), dp(3), dp(7), dp(3));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeParams.setMargins(0, 0, dp(2), 0);
        toolbar.addView(badgeView, badgeParams);

        toolbar.addView(iconButton(R.drawable.ic_search, "Search",
                v -> toggleSearch(true)));
        toolbar.addView(iconButton(R.drawable.ic_hash, "Go to line",
                v -> showGoTo()));
        toolbar.addView(iconButton(R.drawable.ic_copy, "Copy page",
                v -> copyPage()));
        toolbar.addView(textButton("A-", "Smaller text",
                v -> changeFont(-1f)));
        toolbar.addView(textButton("A+", "Larger text",
                v -> changeFont(1f)));
        root.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));

        buildSearchBar(root);

        fileView = new HugeFileView(this, theme, settings.fontSize());
        fileView.setListener(new HugeFileView.Listener() {
            @Override
            public void onLongPressLine(long line, String text) {
                copyLine(line, text);
            }

            @Override
            public void onScrollChanged(long topLine) {
                updateSubtitle();
            }
        });
        root.addView(fileView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void buildSearchBar(LinearLayout root) {
        searchBar = new LinearLayout(this);
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        searchBar.setBackgroundColor(theme.surface);
        searchBar.setPadding(dp(8), dp(4), dp(4), dp(4));
        searchBar.setVisibility(View.GONE);

        searchInput = new EditText(this);
        searchInput.setHint("Search in file");
        searchInput.setTextSize(14);
        searchInput.setSingleLine(true);
        searchInput.setTextColor(theme.text);
        searchInput.setHintTextColor(theme.muted);
        searchInput.setBackground(roundedBg(theme.surface2, 10));
        searchInput.setPadding(dp(10), 0, dp(10), 0);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                runSearch(true);
                return true;
            }
            return false;
        });
        searchBar.addView(searchInput, new LinearLayout.LayoutParams(0, dp(42), 1f));

        caseButton = textButton("Aa", "Case sensitive", v -> {
            caseSensitive = !caseSensitive;
            styleCaseButton();
            toast(caseSensitive ? "Case sensitive on" : "Case sensitive off");
        });
        searchBar.addView(caseButton);
        styleCaseButton();
        searchBar.addView(iconButton(R.drawable.ic_up, "Previous match",
                v -> runSearch(false)));
        searchBar.addView(iconButton(R.drawable.ic_down, "Next match",
                v -> runSearch(true)));
        searchBar.addView(iconButton(R.drawable.ic_close, "Close search",
                v -> toggleSearch(false)));
        root.addView(searchBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void styleCaseButton() {
        caseButton.setBackground(caseSensitive
                ? roundedBg(theme.accent, 10) : null);
        caseButton.setTextColor(caseSensitive ? theme.onAccent : theme.text);
    }

    private void toggleSearch(boolean show) {
        searchBar.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            searchInput.requestFocus();
        } else {
            searchCancel.set(true);
        }
    }

    private void changeFont(float delta) {
        float next = fileView.textSizeSp() + delta;
        fileView.setTextSizeSp(next);
        settings.setFontSize(fileView.textSizeSp());
    }

    private void onIndexProgress() {
        if (destroyed || engine == null) return;
        fileView.onIndexProgress();
        updateSubtitle();
    }

    private void updateSubtitle() {
        if (engine == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append(formatBytes(engine.size));
        sb.append(" · ");
        if (engine.hexMode) {
            sb.append(String.format(Locale.US, "%,d", engine.totalLines()));
            sb.append(" hex rows · offset ");
            sb.append(String.format(Locale.US, "0x%X",
                    fileView.topLine() * 16L));
        } else if (engine.indexDone()) {
            sb.append(String.format(Locale.US, "%,d", engine.totalLines()));
            sb.append(" lines · Ln ");
            sb.append(String.format(Locale.US, "%,d", fileView.topLine() + 1));
            sb.append(" · ").append(engine.encoding);
        } else {
            sb.append("Indexing… ");
            sb.append(String.format(Locale.US, "%,d", engine.indexedLines()));
            sb.append(" lines · ").append(engine.encoding);
        }
        subtitleView.setText(sb.toString());
    }

    static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024L * 1024) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024 * 1024) {
            return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024));
        }
        return String.format(Locale.US, "%.2f GB",
                bytes / (1024.0 * 1024 * 1024));
    }

    // ------------------------------------------------------------------
    // Go to line / offset
    // ------------------------------------------------------------------

    private void showGoTo() {
        if (engine == null) return;
        boolean hex = engine.hexMode;
        EditText input = new EditText(this);
        input.setHint(hex ? "Offset (decimal or 0x…)" : "Line number");
        input.setInputType(hex
                ? InputType.TYPE_CLASS_TEXT
                : InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        String message;
        if (hex) {
            message = "File size " + formatBytes(engine.size)
                    + " (" + String.format(Locale.US, "%,d", engine.size)
                    + " bytes).";
        } else if (engine.indexDone()) {
            message = String.format(Locale.US, "%,d", engine.totalLines())
                    + " lines total.";
        } else {
            message = "Indexing… "
                    + String.format(Locale.US, "%,d", engine.indexedLines())
                    + " lines so far. You can still jump; it clamps to "
                    + "the indexed part.";
        }
        new AlertDialog.Builder(this)
                .setTitle(hex ? "Go to offset" : "Go to line")
                .setMessage(message)
                .setView(input)
                .setPositiveButton("Go", (d, w) -> {
                    String text = input.getText().toString().trim();
                    if (text.isEmpty()) return;
                    try {
                        if (hex) {
                            long offset = text.toLowerCase(Locale.US).startsWith("0x")
                                    ? Long.parseLong(text.substring(2), 16)
                                    : Long.parseLong(text);
                            long line = Math.max(0, Math.min(offset / 16,
                                    Math.max(0, engine.totalLines() - 1)));
                            fileView.setHighlightLine(line);
                            fileView.scrollToLine(line, true);
                        } else {
                            long line = Long.parseLong(text) - 1;
                            long known = engine.knownLines();
                            if (line >= known) {
                                line = Math.max(0, known - 1);
                                toast(engine.indexDone()
                                        ? "Clamped to last line"
                                        : "Still indexing; jumped to indexed part");
                            }
                            fileView.setHighlightLine(Math.max(0, line));
                            fileView.scrollToLine(Math.max(0, line), true);
                        }
                        updateSubtitle();
                    } catch (NumberFormatException e) {
                        toast("Enter a valid number");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------------
    // Copy
    // ------------------------------------------------------------------

    private void copyToClipboard(String label, String text) {
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text));
        }
    }

    private void copyLine(long line, String cached) {
        if (engine == null) return;
        if (cached != null) {
            copyToClipboard(name, cached);
            toast(engine.hexMode ? "Hex row copied" : "Line copied");
            return;
        }
        new Thread(() -> {
            try {
                String text = fileView.loadLineBlocking(line);
                runOnUiThread(() -> {
                    copyToClipboard(name, text);
                    toast(engine.hexMode ? "Hex row copied" : "Line copied");
                });
            } catch (Exception e) {
                runOnUiThread(() -> toast("Copy failed: " + e.getMessage()));
            }
        }, "justedit-huge-copy").start();
    }

    private void copyPage() {
        if (engine == null) return;
        long first = fileView.topLine();
        long last = Math.min(engine.knownLines(),
                first + fileView.visibleLineCount());
        new Thread(() -> {
            try {
                StringBuilder sb = new StringBuilder();
                for (long line = first; line < last; line++) {
                    if (line > first) sb.append('\n');
                    sb.append(fileView.loadLineBlocking(line));
                }
                String text = sb.toString();
                runOnUiThread(() -> {
                    copyToClipboard(name, text);
                    toast("Page copied (" + (last - first) + " lines)");
                });
            } catch (Exception e) {
                runOnUiThread(() -> toast("Copy failed: " + e.getMessage()));
            }
        }, "justedit-huge-copy-page").start();
    }

    // ------------------------------------------------------------------
    // Streaming search
    // ------------------------------------------------------------------

    private void runSearch(boolean forward) {
        if (engine == null) return;
        String query = searchInput.getText().toString();
        if (query.isEmpty()) {
            toast("Type text to search");
            return;
        }
        // One cancel flag shared by the dialog and the close button.
        searchCancel.set(false);
        final AtomicBoolean shared = searchCancel;

        LinearLayout progressLayout = new LinearLayout(this);
        progressLayout.setOrientation(LinearLayout.VERTICAL);
        progressLayout.setPadding(dp(24), dp(16), dp(24), dp(8));
        ProgressBar bar = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        progressLayout.addView(bar);
        TextView progressText = new TextView(this);
        progressText.setText("Searching…");
        progressText.setTextSize(13);
        progressText.setTextColor(theme.muted);
        progressText.setPadding(0, dp(8), 0, 0);
        progressLayout.addView(progressText);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Search")
                .setView(progressLayout)
                .setNegativeButton("Cancel", (d, w) -> shared.set(true))
                .setCancelable(false)
                .create();
        dialog.show();

        final boolean sameQuery = query.equals(lastQuery);
        new Thread(() -> {
            HugeFileEngine.Match match = null;
            String error = null;
            try {
                HugeFileEngine.Progress progress = (scanned, total) -> {
                    int permille = total <= 0 ? 0
                            : (int) Math.min(1000, scanned * 1000 / total);
                    runOnUiThread(() -> {
                        bar.setProgress(permille);
                        progressText.setText("Searching… "
                                + formatBytes(Math.min(scanned, engine.size))
                                + " of " + formatBytes(engine.size));
                    });
                };
                if (forward) {
                    long startOffset;
                    long startLine;
                    if (sameQuery && lastMatchOffset >= 0) {
                        startOffset = lastMatchOffset + 1;
                        startLine = Math.max(0, lastMatchLine);
                    } else {
                        startLine = fileView.topLine();
                        startOffset = engine.lineStartOffset(startLine);
                    }
                    match = engine.searchNext(query, caseSensitive,
                            startOffset, startLine, shared, progress);
                } else {
                    long before = sameQuery && lastMatchOffset > 0
                            ? lastMatchOffset
                            : engine.lineStartOffset(fileView.topLine());
                    if (before <= 0) before = engine.size;
                    match = engine.searchPrev(query, caseSensitive,
                            before, shared, progress);
                }
            } catch (Exception e) {
                error = e.getMessage();
            }
            final HugeFileEngine.Match result = match;
            final String failure = error;
            runOnUiThread(() -> {
                dialog.dismiss();
                if (destroyed) return;
                if (shared.get()) {
                    toast("Search cancelled");
                    return;
                }
                if (failure != null) {
                    toast("Search failed: " + failure);
                    return;
                }
                if (result == null) {
                    toast("Not found: " + query);
                    return;
                }
                lastQuery = query;
                lastMatchOffset = result.offset;
                lastMatchLine = result.line;
                fileView.setHighlightLine(result.line);
                fileView.scrollToLine(result.line, true);
                updateSubtitle();
                toast(engine.hexMode
                        ? "Found at offset 0x"
                                + Long.toHexString(result.offset).toUpperCase(Locale.US)
                        : "Found on line "
                                + String.format(Locale.US, "%,d", result.line + 1));
            });
        }, "justedit-huge-search").start();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (searchBar != null && searchBar.getVisibility() == View.VISIBLE) {
            toggleSearch(false);
            return;
        }
        super.onBackPressed();
    }
}
