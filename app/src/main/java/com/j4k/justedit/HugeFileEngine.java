package com.j4k.justedit;

import android.content.ContentResolver;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Streaming random-access engine for Huge File Mode.
 *
 * The whole file is never loaded into RAM: positional FileChannel reads
 * go through a bounded chunk cache (8 x 256 KB), the line index keeps
 * one checkpoint offset every 512 lines, and search streams chunk by
 * chunk. A multi-GB file therefore costs a few MB of heap; device
 * storage is the only size limit.
 */
final class HugeFileEngine {
    static final int CHUNK = 256 * 1024;
    private static final int CACHE_CHUNKS = 8;
    private static final int CHECKPOINT_EVERY = 512;
    private static final int MAX_LINE_CHARS = 20000;

    interface Progress {
        void onProgress(long scannedBytes, long totalBytes);
    }

    static final class Match {
        final long offset;
        final long line; // 0-based; hex mode: offset / 16

        Match(long offset, long line) {
            this.offset = offset;
            this.line = line;
        }
    }

    private final ParcelFileDescriptor pfd;
    private final FileInputStream stream;
    private final FileChannel channel;
    final long size;

    final boolean hexMode;
    final String encoding;
    private final Charset charset;
    private final int unit;      // 1 for UTF-8, 2 for UTF-16
    private final int bomLength;
    private final boolean littleEndian;

    private final LinkedHashMap<Long, byte[]> cache =
            new LinkedHashMap<Long, byte[]>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, byte[]> eldest) {
                    return size() > CACHE_CHUNKS;
                }
            };

    // Line index: checkpoints[i] = byte offset of line i*512.
    private long[] checkpoints = new long[64];
    private volatile int checkpointCount;
    private volatile long indexedLines;   // completed lines counted so far
    private volatile long totalLines = -1; // -1 while indexing
    private final AtomicBoolean closed = new AtomicBoolean(false);
    // Last resolved line start; sequential prefetch then scans one line
    // at a time instead of up to 512 lines from a checkpoint per line.
    private long cachedLine = -1;
    private long cachedLineOffset;
    private Thread indexThread;

    private HugeFileEngine(ParcelFileDescriptor pfd, FileInputStream stream,
                           FileChannel channel, long size, byte[] head) {
        this.pfd = pfd;
        this.stream = stream;
        this.channel = channel;
        this.size = size;

        boolean utf16le = head.length >= 2
                && head[0] == (byte) 0xFF && head[1] == (byte) 0xFE;
        boolean utf16be = head.length >= 2
                && head[0] == (byte) 0xFE && head[1] == (byte) 0xFF;
        boolean utf8bom = head.length >= 3
                && head[0] == (byte) 0xEF && head[1] == (byte) 0xBB
                && head[2] == (byte) 0xBF;
        if (utf16le || utf16be) {
            charset = utf16le ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_16BE;
            encoding = utf16le ? "UTF-16LE" : "UTF-16BE";
            unit = 2;
            bomLength = 2;
            littleEndian = utf16le;
            hexMode = false;
        } else {
            charset = StandardCharsets.UTF_8;
            encoding = "UTF-8";
            unit = 1;
            bomLength = utf8bom ? 3 : 0;
            littleEndian = true;
            boolean nul = false;
            int limit = Math.min(head.length, 8192);
            for (int i = 0; i < limit; i++) {
                if (head[i] == 0) {
                    nul = true;
                    break;
                }
            }
            hexMode = nul;
        }
        checkpoints[0] = bomLength;
        checkpointCount = 1;
        if (hexMode) {
            totalLines = (size + 15) / 16;
            indexedLines = totalLines;
        }
    }

    static HugeFileEngine open(ContentResolver resolver, Uri uri, long sizeHint)
            throws IOException {
        ParcelFileDescriptor pfd = resolver.openFileDescriptor(uri, "r");
        if (pfd == null) throw new IOException("Cannot open file");
        FileInputStream stream = new FileInputStream(pfd.getFileDescriptor());
        FileChannel channel = stream.getChannel();
        long size;
        try {
            size = channel.size();
        } catch (IOException e) {
            size = -1;
        }
        if (size < 0) size = Math.max(sizeHint, 0);
        HugeFileEngine engine = new HugeFileEngine(pfd, stream, channel, size,
                new byte[0]);
        byte[] head = engine.readBytes(0, (int) Math.min(size, 8192));
        // Rebuild with real head bytes for encoding/binary detection.
        HugeFileEngine detected = new HugeFileEngine(pfd, stream, channel, size, head);
        detected.cache.putAll(engine.cache);
        return detected;
    }

    void close() {
        closed.set(true);
        if (indexThread != null) indexThread.interrupt();
        try {
            channel.close();
        } catch (IOException ignored) {
        }
        try {
            stream.close();
        } catch (IOException ignored) {
        }
        try {
            pfd.close();
        } catch (IOException ignored) {
        }
        synchronized (cache) {
            cache.clear();
        }
    }

    boolean isClosed() {
        return closed.get();
    }

    // ------------------------------------------------------------------
    // Bounded random access
    // ------------------------------------------------------------------

    private byte[] chunk(long index) throws IOException {
        synchronized (cache) {
            byte[] hit = cache.get(index);
            if (hit != null) return hit;
        }
        long start = index * (long) CHUNK;
        int length = (int) Math.min(CHUNK, Math.max(0, size - start));
        byte[] data = new byte[length];
        ByteBuffer buffer = ByteBuffer.wrap(data);
        long position = start;
        while (buffer.hasRemaining()) {
            int read = channel.read(buffer, position);
            if (read < 0) break;
            position += read;
        }
        if (position - start < length) {
            byte[] trimmed = new byte[(int) (position - start)];
            System.arraycopy(data, 0, trimmed, 0, trimmed.length);
            data = trimmed;
        }
        synchronized (cache) {
            cache.put(index, data);
        }
        return data;
    }

    /** Reads up to length bytes; callers keep length small and bounded. */
    byte[] readBytes(long offset, int length) throws IOException {
        if (offset < 0) offset = 0;
        if (offset >= size || length <= 0) return new byte[0];
        int wanted = (int) Math.min(length, size - offset);
        ByteArrayOutputStream out = new ByteArrayOutputStream(wanted);
        long position = offset;
        int remaining = wanted;
        while (remaining > 0) {
            long index = position / CHUNK;
            byte[] data = chunk(index);
            int within = (int) (position - index * (long) CHUNK);
            if (within >= data.length) break;
            int take = Math.min(remaining, data.length - within);
            out.write(data, within, take);
            position += take;
            remaining -= take;
        }
        return out.toByteArray();
    }

    private int byteAt(long offset) throws IOException {
        if (offset < 0 || offset >= size) return -1;
        long index = offset / CHUNK;
        byte[] data = chunk(index);
        int within = (int) (offset - index * (long) CHUNK);
        return within < data.length ? data[within] & 0xFF : -1;
    }

    /** True when a newline unit starts at absolute offset. */
    private boolean isNewlineAt(long offset, int first, int second) {
        if (unit == 1) return first == 0x0A;
        if (((offset - bomLength) & 1L) != 0) return false;
        return littleEndian
                ? first == 0x0A && second == 0x00
                : first == 0x00 && second == 0x0A;
    }

    /** Counts newline units in data[from..to); dataStart is absolute. */
    private long countNewlines(byte[] data, int from, int to, long dataStart) {
        long count = 0;
        if (unit == 1) {
            for (int i = from; i < to; i++) {
                if (data[i] == 0x0A) count++;
            }
        } else {
            for (int i = from; i + 1 < to; i++) {
                long absolute = dataStart + i;
                if (((absolute - bomLength) & 1L) != 0) continue;
                int a = data[i] & 0xFF;
                int b = data[i + 1] & 0xFF;
                if (littleEndian ? (a == 0x0A && b == 0x00)
                        : (a == 0x00 && b == 0x0A)) {
                    count++;
                    i++;
                }
            }
        }
        return count;
    }

    // ------------------------------------------------------------------
    // Line index (background)
    // ------------------------------------------------------------------

    void startIndex(Runnable onProgressUi, android.os.Handler uiHandler) {
        if (hexMode || indexThread != null) return;
        indexThread = new Thread(() -> {
            try {
                indexLoop(onProgressUi, uiHandler);
            } catch (IOException ignored) {
                // Leave totalLines unknown; viewer still scrolls indexed part.
            }
        }, "justedit-huge-index");
        indexThread.setDaemon(true);
        indexThread.start();
    }

    private void indexLoop(Runnable onProgressUi, android.os.Handler uiHandler)
            throws IOException {
        byte[] buffer = new byte[CHUNK];
        long position = bomLength;
        long line = 0; // line currently being scanned (0-based)
        long lastNotify = 0;
        int carry = -1; // first byte of a split UTF-16 unit, or -1
        long carryOffset = -1;
        while (position < size && !closed.get()) {
            int length = (int) Math.min(CHUNK, size - position);
            ByteBuffer byteBuffer = ByteBuffer.wrap(buffer, 0, length);
            long readAt = position;
            while (byteBuffer.hasRemaining()) {
                int read = channel.read(byteBuffer, readAt);
                if (read < 0) break;
                readAt += read;
            }
            int got = (int) (readAt - position);
            if (got <= 0) break;
            int i = 0;
            if (carry >= 0 && got > 0) {
                if (isNewlineAt(carryOffset, carry, buffer[0] & 0xFF)) {
                    line++;
                    recordCheckpoint(line, carryOffset + unit);
                }
                carry = -1;
                i = 1; // second byte consumed as part of the unit check
                // Note: if it was not a newline, byte 0 is the second half
                // of a UTF-16 unit and cannot start a newline (alignment).
            }
            while (i < got) {
                long absolute = position + i;
                if (unit == 1) {
                    if (buffer[i] == 0x0A) {
                        line++;
                        recordCheckpoint(line, absolute + 1);
                    }
                    i++;
                } else {
                    if (((absolute - bomLength) & 1L) != 0) {
                        i++;
                        continue;
                    }
                    if (i + 1 >= got) {
                        carry = buffer[i] & 0xFF;
                        carryOffset = absolute;
                        i++;
                        break;
                    }
                    if (isNewlineAt(absolute, buffer[i] & 0xFF,
                            buffer[i + 1] & 0xFF)) {
                        line++;
                        recordCheckpoint(line, absolute + 2);
                    }
                    i += 2;
                }
            }
            indexedLines = line;
            position += got;
            long now = System.currentTimeMillis();
            if (onProgressUi != null && now - lastNotify > 500) {
                lastNotify = now;
                uiHandler.post(onProgressUi);
            }
        }
        if (closed.get()) return;
        // A trailing newline does not create an extra empty line.
        long total;
        if (size <= bomLength) {
            total = 0;
        } else if (endsWithNewline()) {
            total = line;
        } else {
            total = line + 1;
        }
        indexedLines = total;
        totalLines = total;
        if (onProgressUi != null) uiHandler.post(onProgressUi);
    }

    private boolean endsWithNewline() {
        try {
            if (unit == 1) return byteAt(size - 1) == 0x0A;
            if (size - bomLength < 2) return false;
            int a = byteAt(size - 2);
            int b = byteAt(size - 1);
            return littleEndian ? (a == 0x0A && b == 0x00)
                    : (a == 0x00 && b == 0x0A);
        } catch (IOException e) {
            return false;
        }
    }

    private void recordCheckpoint(long line, long offset) {
        if (line % CHECKPOINT_EVERY != 0) return;
        int index = (int) (line / CHECKPOINT_EVERY);
        synchronized (this) {
            if (index >= checkpoints.length) {
                long[] bigger = new long[Math.max(index + 1, checkpoints.length * 2)];
                System.arraycopy(checkpoints, 0, bigger, 0, checkpoints.length);
                checkpoints = bigger;
            }
            checkpoints[index] = offset;
            if (index + 1 > checkpointCount) checkpointCount = index + 1;
        }
    }

    long totalLines() {
        return totalLines;
    }

    long indexedLines() {
        return indexedLines;
    }

    boolean indexDone() {
        return totalLines >= 0;
    }

    /** Lines the UI may scroll to right now. */
    long knownLines() {
        return totalLines >= 0 ? totalLines : Math.max(indexedLines, 1);
    }

    // ------------------------------------------------------------------
    // Line access
    // ------------------------------------------------------------------

    synchronized long lineStartOffset(long line) throws IOException {
        if (hexMode) return line * 16L;
        if (line <= 0) return bomLength;
        int checkpointIndex = (int) Math.min(line / CHECKPOINT_EVERY,
                Math.max(0, checkpointCount - 1));
        long offset = checkpoints[checkpointIndex];
        long current = checkpointIndex * (long) CHECKPOINT_EVERY;
        if (cachedLine >= current && cachedLine <= line) {
            current = cachedLine;
            offset = cachedLineOffset;
        }
        // Scan forward, counting newline units.
        while (current < line && offset < size) {
            long next = scanToNextLineStart(offset);
            if (next < 0) {
                offset = size;
                break;
            }
            offset = next;
            current++;
        }
        cachedLine = current;
        cachedLineOffset = offset;
        return offset;
    }

    /** Offset just after the next newline at/after from, or -1 at EOF. */
    private long scanToNextLineStart(long from) throws IOException {
        long position = from;
        while (position < size) {
            long index = position / CHUNK;
            byte[] data = chunk(index);
            int within = (int) (position - index * (long) CHUNK);
            if (within >= data.length) return -1;
            for (int i = within; i < data.length; i++) {
                long absolute = index * (long) CHUNK + i;
                if (unit == 1) {
                    if (data[i] == 0x0A) return absolute + 1;
                } else {
                    if (((absolute - bomLength) & 1L) != 0) continue;
                    int second = byteAt(absolute + 1);
                    if (second < 0) return -1;
                    if (isNewlineAt(absolute, data[i] & 0xFF, second)) {
                        return absolute + 2;
                    }
                    i++; // skip second half of the unit
                }
            }
            position = index * (long) CHUNK + data.length;
        }
        return -1;
    }

    String readLine(long line) throws IOException {
        if (hexMode) return hexLine(line);
        long start = lineStartOffset(line);
        if (start >= size) return "";
        int maxBytes = MAX_LINE_CHARS * unit;
        ByteArrayOutputStream out = new ByteArrayOutputStream(256);
        long position = start;
        boolean done = false;
        while (!done && position < size && out.size() < maxBytes) {
            long index = position / CHUNK;
            byte[] data = chunk(index);
            int within = (int) (position - index * (long) CHUNK);
            if (within >= data.length) break;
            int i = within;
            while (i < data.length && out.size() < maxBytes) {
                long absolute = index * (long) CHUNK + i;
                if (unit == 1) {
                    if (data[i] == 0x0A) {
                        done = true;
                        break;
                    }
                    out.write(data[i]);
                    i++;
                } else {
                    if (((absolute - bomLength) & 1L) != 0) {
                        // Should not happen at a line start; resync.
                        i++;
                        continue;
                    }
                    int second = i + 1 < data.length
                            ? data[i + 1] & 0xFF : byteAt(absolute + 1);
                    if (second < 0) {
                        done = true;
                        break;
                    }
                    if (isNewlineAt(absolute, data[i] & 0xFF, second)) {
                        done = true;
                        break;
                    }
                    out.write(data[i]);
                    out.write(second);
                    i += 2;
                }
            }
            position = index * (long) CHUNK + i;
            if (i >= data.length && !done) {
                position = index * (long) CHUNK + data.length;
            }
        }
        String text = new String(out.toByteArray(), charset);
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        if (text.endsWith("\r")) text = text.substring(0, text.length() - 1);
        return expandTabs(text);
    }

    private static String expandTabs(String text) {
        if (text.indexOf('\t') < 0) return text;
        StringBuilder sb = new StringBuilder(text.length() + 16);
        int column = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\t') {
                int spaces = 4 - (column % 4);
                for (int s = 0; s < spaces; s++) sb.append(' ');
                column += spaces;
            } else {
                sb.append(c);
                column++;
            }
            if (sb.length() >= MAX_LINE_CHARS + 64) break;
        }
        return sb.toString();
    }

    private String hexLine(long line) throws IOException {
        long offset = line * 16L;
        byte[] data = readBytes(offset, 16);
        StringBuilder sb = new StringBuilder(72);
        StringBuilder ascii = new StringBuilder(16);
        for (int i = 0; i < 16; i++) {
            if (i < data.length) {
                int v = data[i] & 0xFF;
                sb.append(String.format(Locale.US, "%02x ", v));
                ascii.append(v >= 32 && v < 127 ? (char) v : '.');
            } else {
                sb.append("   ");
                ascii.append(' ');
            }
            if (i == 7) sb.append(' ');
        }
        sb.append(" |").append(ascii).append('|');
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Streaming search
    // ------------------------------------------------------------------

    private byte[] encodeQuery(String query) {
        if (hexMode) return query.getBytes(StandardCharsets.UTF_8);
        return query.getBytes(charset);
    }

    private static int fold(int b, boolean caseSensitive) {
        if (!caseSensitive && b >= 'A' && b <= 'Z') return b + 32;
        return b;
    }

    private int indexOf(byte[] haystack, byte[] needle, boolean caseSensitive,
                        long haystackStart) {
        int limit = haystack.length - needle.length;
        for (int i = 0; i <= limit; i++) {
            long absolute = haystackStart + i;
            if (unit == 2 && ((absolute - bomLength) & 1L) != 0) continue;
            boolean match = true;
            for (int j = 0; j < needle.length; j++) {
                if (fold(haystack[i + j] & 0xFF, caseSensitive)
                        != fold(needle[j] & 0xFF, caseSensitive)) {
                    match = false;
                    break;
                }
            }
            if (match) return i;
        }
        return -1;
    }

    /**
     * Scans [from, to) for the first match. initialLine is the line
     * containing {@code from}. Returns null when not found/cancelled.
     */
    private Match scanRange(long from, long to, long initialLine, byte[] needle,
                            boolean caseSensitive, AtomicBoolean cancel,
                            Progress progress, long progressBase, long progressTotal)
            throws IOException {
        if (needle.length == 0 || to <= from) return null;
        byte[] carry = new byte[0];
        long lineAtBufferStart = initialLine;
        long position = from;
        while (position < to && !cancel.get() && !closed.get()) {
            int length = (int) Math.min(CHUNK, to - position);
            byte[] chunkData = readBytes(position, length);
            if (chunkData.length == 0) break;
            byte[] buffer = new byte[carry.length + chunkData.length];
            System.arraycopy(carry, 0, buffer, 0, carry.length);
            System.arraycopy(chunkData, 0, buffer, carry.length, chunkData.length);
            long bufferStart = position - carry.length;
            int found = indexOf(buffer, needle, caseSensitive, bufferStart);
            if (found >= 0) {
                long matchOffset = bufferStart + found;
                long line = hexMode
                        ? matchOffset / 16
                        : lineAtBufferStart + countNewlines(buffer, 0, found, bufferStart);
                return new Match(matchOffset, line);
            }
            int safe = buffer.length - (needle.length - 1);
            if (safe > 0) {
                if (!hexMode) {
                    lineAtBufferStart += countNewlines(buffer, 0, safe, bufferStart);
                }
                byte[] nextCarry = new byte[buffer.length - safe];
                System.arraycopy(buffer, safe, nextCarry, 0, nextCarry.length);
                carry = nextCarry;
            } else {
                carry = buffer;
            }
            position += chunkData.length;
            if (progress != null) {
                progress.onProgress(progressBase + (position - from), progressTotal);
            }
        }
        return null;
    }

    /**
     * Find next at/after startOffset (on startLine), wrapping to the top.
     * Returns null when the text does not occur at all.
     */
    Match searchNext(String query, boolean caseSensitive, long startOffset,
                     long startLine, AtomicBoolean cancel, Progress progress)
            throws IOException {
        byte[] needle = encodeQuery(query);
        long total = Math.max(size, 1);
        Match match = scanRange(startOffset, size, startLine, needle,
                caseSensitive, cancel, progress, 0, total);
        if (match != null || cancel.get()) return match;
        if (startOffset > bomLength) {
            long scanned = size - startOffset;
            return scanRange(bomLength, Math.min(size, startOffset + needle.length),
                    0, needle, caseSensitive, cancel, progress, scanned, total);
        }
        return null;
    }

    /** Last match strictly before beforeOffset, scanning from the top. */
    Match searchPrev(String query, boolean caseSensitive, long beforeOffset,
                     AtomicBoolean cancel, Progress progress) throws IOException {
        byte[] needle = encodeQuery(query);
        Match last = null;
        long cursor = bomLength;
        long cursorLine = 0;
        while (cursor < beforeOffset && !cancel.get() && !closed.get()) {
            Match match = scanRange(cursor, beforeOffset, cursorLine, needle,
                    caseSensitive, cancel, progress, cursor, Math.max(size, 1));
            if (match == null) break;
            last = match;
            cursor = match.offset + Math.max(unit, 1);
            cursorLine = match.line;
        }
        if (last == null && !cancel.get()) {
            // Wrap: last match in the whole file.
            cursor = Math.max(beforeOffset, bomLength);
            cursorLine = -1; // unknown; recomputed below from checkpoints
            while (cursor < size && !cancel.get() && !closed.get()) {
                long line = cursorLine >= 0 ? cursorLine : lineOfOffset(cursor);
                Match match = scanRange(cursor, size, line, needle,
                        caseSensitive, cancel, progress, cursor, Math.max(size, 1));
                if (match == null) break;
                last = match;
                cursor = match.offset + Math.max(unit, 1);
                cursorLine = match.line;
            }
        }
        return last;
    }

    /** Line containing an offset, via checkpoints when available. */
    long lineOfOffset(long offset) throws IOException {
        if (hexMode) return offset / 16;
        if (offset <= bomLength) return 0;
        int count = checkpointCount;
        long line = 0;
        long from = bomLength;
        synchronized (this) {
            for (int i = count - 1; i >= 0; i--) {
                if (checkpoints[i] <= offset) {
                    line = i * (long) CHECKPOINT_EVERY;
                    from = checkpoints[i];
                    break;
                }
            }
        }
        // Count newlines from the checkpoint to the offset, streaming.
        long position = from;
        while (position < offset) {
            int length = (int) Math.min(CHUNK, offset - position);
            byte[] data = readBytes(position, length);
            if (data.length == 0) break;
            // A newline ending exactly at offset belongs to previous line;
            // counting units fully inside [position, offset) is correct
            // because the unit starting at offset-? is handled by alignment:
            // countNewlines only counts complete pairs inside the slice,
            // plus a pair split at the slice end is counted next round.
            int usable = data.length;
            if (unit == 2 && position + usable < offset && (usable & 1) == 1) {
                usable--; // leave split unit for next slice
            }
            line += countNewlines(data, 0, usable, position);
            position += usable;
            if (usable == 0) break;
        }
        return line;
    }
}
