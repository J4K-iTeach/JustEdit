package com.j4k.justedit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;

import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Read-only streaming text view for Huge File Mode. Draws only visible
 * lines from a bounded line cache; missing lines are prefetched on a
 * background thread and the view invalidates when they arrive, so draw
 * never blocks on disk and RAM stays flat at any file size.
 */
final class HugeFileView extends View {
    interface Listener {
        void onLongPressLine(long line, String text);
        void onScrollChanged(long topLine);
    }

    private static final int LINE_CACHE_MAX = 400;
    private static final int PREFETCH_MARGIN = 24;

    private final Theme theme;
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gutterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint();
    private final Paint gutterBgPaint = new Paint();
    private final Paint highlightPaint = new Paint();
    private final Paint dividerPaint = new Paint();
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private HugeFileEngine engine;
    private Listener listener;
    private float textSizeSp;
    private float lineHeight;
    private float charWidth;
    private float baselineOffset;

    private long scrollPx;       // vertical scroll in pixels (long: GB files)
    private int charOffset;      // horizontal scroll in characters
    private long highlightLine = -1;

    private final LinkedHashMap<Long, String> lineCache =
            new LinkedHashMap<Long, String>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, String> eldest) {
                    return size() > LINE_CACHE_MAX;
                }
            };
    private final Set<Long> pending = new HashSet<>();
    private ExecutorService loader = newLoader();

    private static ExecutorService newLoader() {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "justedit-huge-lines");
            t.setDaemon(true);
            return t;
        });
    }
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean detached;

    private VelocityTracker velocityTracker;
    private float lastTouchX;
    private float lastTouchY;
    private float downX;
    private float downY;
    private int dragAxis; // 0 undecided, 1 vertical, 2 horizontal
    private float flingVelocity; // px per second, vertical
    private long lastFrameMs;
    private final GestureDetector gestures;

    HugeFileView(Context context, Theme theme, float textSizeSp) {
        super(context);
        this.theme = theme;
        this.textSizeSp = textSizeSp;
        textPaint.setTypeface(Typeface.MONOSPACE);
        textPaint.setColor(theme.text);
        gutterPaint.setTypeface(Typeface.MONOSPACE);
        gutterPaint.setColor(theme.muted);
        gutterPaint.setTextAlign(Paint.Align.RIGHT);
        bgPaint.setColor(theme.bg);
        gutterBgPaint.setColor(theme.surface);
        highlightPaint.setColor(theme.highlight);
        dividerPaint.setColor(theme.divider);
        thumbPaint.setColor(theme.accent);
        thumbPaint.setAlpha(140);
        applyTextSize();
        setFocusable(true);
        gestures = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public void onLongPress(MotionEvent e) {
                        long line = lineAtY(e.getY());
                        if (line < 0 || listener == null) return;
                        String text;
                        synchronized (lineCache) {
                            text = lineCache.get(line);
                        }
                        listener.onLongPressLine(line, text);
                    }
                });
    }

    void setEngine(HugeFileEngine engine) {
        this.engine = engine;
        synchronized (lineCache) {
            lineCache.clear();
        }
        scrollPx = 0;
        charOffset = 0;
        highlightLine = -1;
        requestVisibleLines();
        invalidate();
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    void setHighlightLine(long line) {
        highlightLine = line;
        invalidate();
    }

    long highlightLine() {
        return highlightLine;
    }

    float textSizeSp() {
        return textSizeSp;
    }

    void setTextSizeSp(float sp) {
        textSizeSp = Math.max(9f, Math.min(28f, sp));
        long top = topLine();
        applyTextSize();
        scrollPx = top * (long) lineHeight;
        clampScroll();
        requestVisibleLines();
        invalidate();
    }

    private void applyTextSize() {
        float px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                textSizeSp, getResources().getDisplayMetrics());
        textPaint.setTextSize(px);
        gutterPaint.setTextSize(px * 0.92f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        lineHeight = (fm.descent - fm.ascent) * 1.18f;
        baselineOffset = -fm.ascent * 1.09f;
        charWidth = textPaint.measureText("M");
        if (charWidth <= 0) charWidth = px * 0.6f;
    }

    private float gutterWidth() {
        int digits;
        if (engine != null && engine.hexMode) {
            digits = Math.max(8, Long.toHexString(Math.max(0, engine.size - 1)).length());
        } else {
            long lines = engine == null ? 1 : Math.max(1, engine.knownLines());
            digits = Math.max(4, String.valueOf(lines).length());
        }
        return digits * charWidth + dp(18);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                value, getResources().getDisplayMetrics());
    }

    int visibleLineCount() {
        if (lineHeight <= 0) return 1;
        return Math.max(1, (int) (getHeight() / lineHeight) + 1);
    }

    long topLine() {
        if (lineHeight <= 0) return 0;
        return Math.max(0, (long) (scrollPx / lineHeight));
    }

    void scrollToLine(long line, boolean center) {
        long target = Math.max(0, line);
        long px = (long) (target * lineHeight);
        if (center) px -= Math.max(0, getHeight() / 2 - (long) lineHeight);
        scrollPx = px;
        clampScroll();
        requestVisibleLines();
        invalidate();
        notifyScroll();
    }

    private long maxScrollPx() {
        if (engine == null) return 0;
        long lines = engine.knownLines();
        long content = (long) (lines * lineHeight);
        return Math.max(0, content - getHeight() + (long) lineHeight);
    }

    private void clampScroll() {
        long max = maxScrollPx();
        if (scrollPx > max) scrollPx = max;
        if (scrollPx < 0) scrollPx = 0;
    }

    /** Called when the index grows so scroll range/thumb stay accurate. */
    void onIndexProgress() {
        clampScroll();
        requestVisibleLines();
        invalidate();
    }

    private long lineAtY(float y) {
        if (engine == null || lineHeight <= 0) return -1;
        long line = (long) ((scrollPx + y) / lineHeight);
        if (line < 0) return -1;
        if (line >= engine.knownLines()) return -1;
        return line;
    }

    String cachedLine(long line) {
        synchronized (lineCache) {
            return lineCache.get(line);
        }
    }

    /** Loads a line synchronously; call only off the UI thread. */
    String loadLineBlocking(long line) throws IOException {
        String cached = cachedLine(line);
        if (cached != null) return cached;
        String text = engine.readLine(line);
        synchronized (lineCache) {
            lineCache.put(line, text);
        }
        return text;
    }

    private void requestVisibleLines() {
        if (engine == null || detached) return;
        long first = Math.max(0, topLine() - PREFETCH_MARGIN);
        long last = topLine() + visibleLineCount() + PREFETCH_MARGIN;
        long known = engine.knownLines();
        if (last > known) last = known;
        for (long line = first; line < last; line++) {
            final long target = line;
            synchronized (lineCache) {
                if (lineCache.containsKey(target) || pending.contains(target)) {
                    continue;
                }
                pending.add(target);
            }
            loader.execute(() -> {
                String text = null;
                try {
                    if (!detached && engine != null && !engine.isClosed()) {
                        text = engine.readLine(target);
                    }
                } catch (IOException ignored) {
                    text = "";
                }
                synchronized (lineCache) {
                    pending.remove(target);
                    if (text != null) lineCache.put(target, text);
                }
                if (!detached) ui.post(this::invalidate);
            });
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRect(0, 0, getWidth(), getHeight(), bgPaint);
        if (engine == null) return;
        float gutter = gutterWidth();
        canvas.drawRect(0, 0, gutter, getHeight(), gutterBgPaint);
        canvas.drawRect(gutter, 0, gutter + 1, getHeight(), dividerPaint);

        long first = topLine();
        float yOffset = -(scrollPx - (long) (first * lineHeight));
        int visible = visibleLineCount() + 1;
        long known = engine.knownLines();
        int maxChars = (int) ((getWidth() - gutter) / charWidth) + 2;
        boolean missing = false;
        for (int i = 0; i < visible; i++) {
            long line = first + i;
            if (line >= known) break;
            float top = yOffset + i * lineHeight;
            float baseline = top + baselineOffset;
            if (line == highlightLine) {
                canvas.drawRect(gutter + 1, top, getWidth(), top + lineHeight,
                        highlightPaint);
            }
            String gutterText = engine.hexMode
                    ? String.format(Locale.US, "%08X", line * 16L)
                    : String.valueOf(line + 1);
            canvas.drawText(gutterText, gutter - dp(8), baseline, gutterPaint);
            String text;
            synchronized (lineCache) {
                text = lineCache.get(line);
            }
            if (text == null) {
                missing = true;
                continue;
            }
            if (charOffset < text.length()) {
                int end = Math.min(text.length(), charOffset + maxChars);
                canvas.drawText(text, charOffset, end,
                        gutter + dp(8), baseline, textPaint);
            }
        }
        if (missing) requestVisibleLines();
        drawScrollbar(canvas);
    }

    private void drawScrollbar(Canvas canvas) {
        if (engine == null) return;
        long lines = engine.knownLines();
        if (lines <= visibleLineCount()) return;
        float trackHeight = getHeight();
        float thumbHeight = Math.max(dp(36),
                trackHeight * visibleLineCount() / (float) lines);
        long max = maxScrollPx();
        float fraction = max <= 0 ? 0f : (float) scrollPx / (float) max;
        float top = fraction * (trackHeight - thumbHeight);
        float width = dp(4);
        canvas.drawRoundRect(getWidth() - width - dp(2), top,
                getWidth() - dp(2), top + thumbHeight, width / 2, width / 2,
                thumbPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        gestures.onTouchEvent(event);
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                flingVelocity = 0;
                lastTouchX = downX = event.getX();
                lastTouchY = downY = event.getY();
                dragAxis = 0;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = event.getX() - lastTouchX;
                float dy = event.getY() - lastTouchY;
                if (dragAxis == 0) {
                    float totalX = Math.abs(event.getX() - downX);
                    float totalY = Math.abs(event.getY() - downY);
                    if (totalY > dp(8) && totalY >= totalX) dragAxis = 1;
                    else if (totalX > dp(8)) dragAxis = 2;
                }
                if (dragAxis == 1) {
                    scrollPx -= (long) dy;
                    clampScroll();
                    requestVisibleLines();
                    invalidate();
                    notifyScroll();
                } else if (dragAxis == 2) {
                    int chars = Math.round(-dx / charWidth);
                    if (chars != 0) {
                        charOffset = Math.max(0, Math.min(20000, charOffset + chars));
                        invalidate();
                    }
                }
                lastTouchX = event.getX();
                lastTouchY = event.getY();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                velocityTracker.computeCurrentVelocity(1000);
                if (dragAxis == 1) {
                    flingVelocity = -velocityTracker.getYVelocity();
                    if (Math.abs(flingVelocity) > dp(120)) {
                        lastFrameMs = System.currentTimeMillis();
                        postOnAnimation(flingRunnable);
                    }
                }
                velocityTracker.recycle();
                velocityTracker = null;
                dragAxis = 0;
                return true;
            }
            default:
                return true;
        }
    }

    private final Runnable flingRunnable = new Runnable() {
        @Override
        public void run() {
            if (detached || Math.abs(flingVelocity) < dp(24)) {
                flingVelocity = 0;
                return;
            }
            long now = System.currentTimeMillis();
            float dt = Math.min(0.05f, (now - lastFrameMs) / 1000f);
            lastFrameMs = now;
            scrollPx += (long) (flingVelocity * dt);
            long before = scrollPx;
            clampScroll();
            if (scrollPx != before) flingVelocity = 0;
            flingVelocity *= 0.92f;
            requestVisibleLines();
            invalidate();
            notifyScroll();
            if (flingVelocity != 0) postOnAnimation(this);
        }
    };

    private void notifyScroll() {
        if (listener != null) listener.onScrollChanged(topLine());
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        clampScroll();
        requestVisibleLines();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        detached = false;
        if (loader.isShutdown()) loader = newLoader();
        requestVisibleLines();
    }

    @Override
    protected void onDetachedFromWindow() {
        detached = true;
        loader.shutdownNow();
        super.onDetachedFromWindow();
    }
}
