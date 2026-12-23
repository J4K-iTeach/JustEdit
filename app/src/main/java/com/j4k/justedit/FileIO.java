package com.j4k.justedit;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Byte-accurate file decoding/encoding.
 *
 * Accuracy rules: BOM and charset are detected on open and written back
 * unchanged on save; CRLF vs LF is detected and preserved; the editor
 * always works with LF internally. Binary content is never decoded as
 * text for editing.
 */
final class FileIO {
    static final long LARGE_BYTES = 10L * 1024 * 1024;
    static final long MAX_BYTES = 50L * 1024 * 1024;
    static final int HEX_CAP = 256 * 1024;

    static final class Decoded {
        String text = "";
        String encoding = "UTF-8";
        boolean bom;
        String lineEnding = "LF";
        boolean binary;
    }

    /** Thrown when a file exceeds the full-editing cap; route to Huge mode. */
    static final class TooLargeException extends IOException {
        TooLargeException() {
            super("File exceeds the 50 MB full-editing limit");
        }
    }

    private FileIO() {}

    static byte[] readAll(InputStream in, long maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[64 * 1024];
        long total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) {
                throw new TooLargeException();
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    static boolean looksBinary(byte[] bytes) {
        int limit = Math.min(bytes.length, 8192);
        // UTF-16 text legitimately contains NUL bytes; BOM decides first.
        if (hasUtf16Bom(bytes)) return false;
        for (int i = 0; i < limit; i++) {
            if (bytes[i] == 0) return true;
        }
        return false;
    }

    private static boolean hasUtf16Bom(byte[] b) {
        return b.length >= 2
                && ((b[0] == (byte) 0xFF && b[1] == (byte) 0xFE)
                || (b[0] == (byte) 0xFE && b[1] == (byte) 0xFF));
    }

    static Decoded decode(byte[] bytes) {
        Decoded d = new Decoded();
        if (looksBinary(bytes)) {
            d.binary = true;
            return d;
        }
        int offset = 0;
        Charset charset;
        if (bytes.length >= 3
                && bytes[0] == (byte) 0xEF && bytes[1] == (byte) 0xBB && bytes[2] == (byte) 0xBF) {
            charset = StandardCharsets.UTF_8;
            d.encoding = "UTF-8";
            d.bom = true;
            offset = 3;
        } else if (bytes.length >= 2 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE) {
            charset = StandardCharsets.UTF_16LE;
            d.encoding = "UTF-16LE";
            d.bom = true;
            offset = 2;
        } else if (bytes.length >= 2 && bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF) {
            charset = StandardCharsets.UTF_16BE;
            d.encoding = "UTF-16BE";
            d.bom = true;
            offset = 2;
        } else {
            // Strict UTF-8 first; legacy single-byte files fall back to
            // windows-1252 so no byte is silently replaced on open.
            try {
                CharBuffer cb = StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes));
                d.text = finish(cb.toString(), d);
                d.encoding = "UTF-8";
                return d;
            } catch (CharacterCodingException e) {
                charset = Charset.forName("windows-1252");
                d.encoding = "windows-1252";
            }
        }
        String raw = new String(bytes, offset, bytes.length - offset, charset);
        d.text = finish(raw, d);
        return d;
    }

    /** Detect line ending, then normalize to LF for the editor. */
    private static String finish(String raw, Decoded d) {
        int crlf = 0;
        int lf = 0;
        for (int i = 0; i < raw.length(); i++) {
            if (raw.charAt(i) == '\n') {
                if (i > 0 && raw.charAt(i - 1) == '\r') crlf++;
                else lf++;
            }
        }
        d.lineEnding = crlf > lf ? "CRLF" : "LF";
        return raw.replace("\r\n", "\n").replace('\r', '\n');
    }

    static byte[] encode(String lfText, String encoding, boolean bom, String lineEnding) {
        String text = "CRLF".equals(lineEnding)
                ? lfText.replace("\n", "\r\n") : lfText;
        Charset charset;
        try {
            charset = Charset.forName(encoding);
        } catch (Exception e) {
            charset = StandardCharsets.UTF_8;
        }
        byte[] body = text.getBytes(charset);
        if (!bom) return body;
        byte[] mark;
        if ("UTF-16LE".equals(encoding)) mark = new byte[]{(byte) 0xFF, (byte) 0xFE};
        else if ("UTF-16BE".equals(encoding)) mark = new byte[]{(byte) 0xFE, (byte) 0xFF};
        else mark = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] out = new byte[mark.length + body.length];
        System.arraycopy(mark, 0, out, 0, mark.length);
        System.arraycopy(body, 0, out, mark.length, body.length);
        return out;
    }

    static String hexDump(byte[] bytes, String name) {
        int shown = Math.min(bytes.length, HEX_CAP);
        StringBuilder sb = new StringBuilder(shown * 4);
        sb.append("Hex preview (read-only) - ").append(name).append('\n');
        sb.append("Showing ").append(shown).append(" of ")
                .append(bytes.length).append(" bytes. Binary files are never edited as text.\n\n");
        for (int off = 0; off < shown; off += 16) {
            sb.append(String.format(Locale.US, "%08x  ", off));
            StringBuilder ascii = new StringBuilder(16);
            for (int i = 0; i < 16; i++) {
                if (off + i < shown) {
                    int v = bytes[off + i] & 0xFF;
                    sb.append(String.format(Locale.US, "%02x ", v));
                    ascii.append(v >= 32 && v < 127 ? (char) v : '.');
                } else {
                    sb.append("   ");
                    ascii.append(' ');
                }
                if (i == 7) sb.append(' ');
            }
            sb.append(" |").append(ascii).append("|\n");
        }
        if (bytes.length > shown) sb.append("\n... truncated at 256 KB ...\n");
        return sb.toString();
    }

    static String displayName(ContentResolver resolver, Uri uri) {
        try (Cursor c = resolver.query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = c.getString(idx);
                    if (name != null && !name.isEmpty()) return name;
                }
            }
        } catch (Exception ignored) {
            // Fall through to path based name.
        }
        String segment = uri.getLastPathSegment();
        if (segment != null && !segment.isEmpty()) {
            int slash = segment.lastIndexOf('/');
            return slash >= 0 ? segment.substring(slash + 1) : segment;
        }
        return "untitled.txt";
    }

    static long displaySize(ContentResolver resolver, Uri uri) {
        try (Cursor c = resolver.query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !c.isNull(idx)) return c.getLong(idx);
            }
        } catch (Exception ignored) {
            // Unknown size; the read itself enforces the cap.
        }
        return -1;
    }

    static String mimeForName(String name) {
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            String ext = name.substring(dot + 1).toLowerCase(Locale.US);
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            if (mime != null) return mime;
            if ("json".equals(ext)) return "application/json";
            if ("md".equals(ext)) return "text/markdown";
        }
        return "text/plain";
    }

    static void writeAll(OutputStream out, byte[] bytes) throws IOException {
        out.write(bytes);
        out.flush();
    }
}
