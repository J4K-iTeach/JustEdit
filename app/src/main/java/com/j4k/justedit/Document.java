package com.j4k.justedit;

import android.net.Uri;

import io.github.rosemoe.sora.widget.CodeEditor;

/** One open tab: its editor plus file identity and accuracy metadata. */
final class Document {
    static int nextId = 1;

    int id = nextId++;
    CodeEditor editor;
    String name;                 // display file name
    Uri uri;                     // null for untitled / shared text
    String encoding = "UTF-8";   // charset name used on save
    boolean bom;                 // write BOM back on save
    String lineEnding = "LF";    // LF or CRLF, preserved on save
    String languageId = "plain"; // Languages id
    boolean dirty;
    boolean readOnly;
    boolean largeMode;           // >10MB: wrap/autocomplete off
    boolean hexPreview;          // binary hex dump, never editable/savable
    boolean loading;             // suppress dirty marking while setText runs
    long sizeBytes = -1;

    Document(String name) {
        this.name = name;
    }

    /** Restore a draft under its original id so its draft files stay its own. */
    Document(String name, int restoredId) {
        this.name = name;
        this.id = restoredId;
        if (nextId <= restoredId) nextId = restoredId + 1;
    }
}
