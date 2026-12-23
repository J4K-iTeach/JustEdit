package com.j4k.justedit;

import android.graphics.Color;

/**
 * JustEdit identity palette. Violet is the same brand color in light and
 * dark; only surfaces and text change. This is deliberately not the
 * J4K / LeafHost green theme.
 */
final class Theme {
    static final int INK = Color.rgb(0x14, 0x10, 0x2E);
    static final int VIOLET = Color.rgb(0x7C, 0x3A, 0xED);
    static final int CYAN = Color.rgb(0x22, 0xD3, 0xEE);

    final boolean dark;
    final int bg;        // editor / window background
    final int surface;   // bars, drawer, dialogs chrome
    final int surface2;  // tab strip, inputs
    final int text;
    final int muted;
    final int divider;
    final int highlight; // active tab / row
    final int accent;    // violet, identical in both themes
    final int accentText; // readable violet text on current surface
    final int onAccent;

    private Theme(boolean dark) {
        this.dark = dark;
        this.accent = VIOLET;
        this.onAccent = Color.WHITE;
        if (dark) {
            bg = Color.rgb(0x10, 0x0E, 0x1C);
            surface = Color.rgb(0x17, 0x14, 0x2A);
            surface2 = Color.rgb(0x1D, 0x18, 0x38);
            text = Color.rgb(0xEC, 0xE9, 0xFF);
            muted = Color.rgb(0xA5, 0x9E, 0xC4);
            divider = Color.rgb(0x2E, 0x26, 0x52);
            highlight = Color.rgb(0x24, 0x1D, 0x42);
            accentText = Color.rgb(0xA7, 0x8B, 0xFA);
        } else {
            bg = Color.WHITE;
            surface = Color.rgb(0xF3, 0xF0, 0xFF);
            surface2 = Color.rgb(0xED, 0xE9, 0xFE);
            text = Color.rgb(0x1B, 0x17, 0x30);
            muted = Color.rgb(0x69, 0x62, 0x80);
            divider = Color.rgb(0xD8, 0xD2, 0xF0);
            highlight = Color.rgb(0xED, 0xE9, 0xFE);
            accentText = VIOLET;
        }
    }

    static Theme of(boolean dark) {
        return new Theme(dark);
    }
}
