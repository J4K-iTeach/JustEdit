package com.j4k.justedit;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

/** Persisted user settings (SharedPreferences) + JSON backup/restore. */
final class Settings {
    static final String THEME_SYSTEM = "system";
    static final String THEME_LIGHT = "light";
    static final String THEME_DARK = "dark";

    private final SharedPreferences prefs;

    Settings(Context context) {
        prefs = context.getSharedPreferences("justedit_settings", Context.MODE_PRIVATE);
    }

    String themeMode() { return prefs.getString("theme_mode", THEME_SYSTEM); }
    void setThemeMode(String v) { prefs.edit().putString("theme_mode", v).apply(); }

    float fontSize() { return prefs.getFloat("font_size", 14f); }
    void setFontSize(float v) { prefs.edit().putFloat("font_size", v).apply(); }

    boolean wordWrap() { return prefs.getBoolean("word_wrap", false); }
    void setWordWrap(boolean v) { prefs.edit().putBoolean("word_wrap", v).apply(); }

    boolean lineNumbers() { return prefs.getBoolean("line_numbers", true); }
    void setLineNumbers(boolean v) { prefs.edit().putBoolean("line_numbers", v).apply(); }

    boolean showWhitespace() { return prefs.getBoolean("show_whitespace", false); }
    void setShowWhitespace(boolean v) { prefs.edit().putBoolean("show_whitespace", v).apply(); }

    boolean autosaveDraft() { return prefs.getBoolean("autosave_draft", true); }
    void setAutosaveDraft(boolean v) { prefs.edit().putBoolean("autosave_draft", v).apply(); }

    int autosaveIntervalSec() { return prefs.getInt("autosave_interval", 30); }
    void setAutosaveIntervalSec(int v) { prefs.edit().putInt("autosave_interval", v).apply(); }

    boolean resumeSession() { return prefs.getBoolean("resume_session", true); }
    void setResumeSession(boolean v) { prefs.edit().putBoolean("resume_session", v).apply(); }

    String defaultEncoding() { return prefs.getString("default_encoding", "UTF-8"); }
    void setDefaultEncoding(String v) { prefs.edit().putString("default_encoding", v).apply(); }

    boolean checkUpdates() { return prefs.getBoolean("check_updates", true); }
    void setCheckUpdates(boolean v) { prefs.edit().putBoolean("check_updates", v).apply(); }

    long lastUpdateCheck() { return prefs.getLong("last_update_check", 0L); }
    String latestVersion() { return prefs.getString("latest_version", ""); }
    String latestUrl() { return prefs.getString("latest_url", ""); }
    void setUpdateInfo(long when, String version, String url) {
        prefs.edit().putLong("last_update_check", when)
                .putString("latest_version", version)
                .putString("latest_url", url).apply();
    }

    String storageTreeUri() { return prefs.getString("storage_tree_uri", ""); }
    void setStorageTreeUri(String v) { prefs.edit().putString("storage_tree_uri", v).apply(); }

    String storageLastFolder() { return prefs.getString("storage_last_folder", ""); }
    void setStorageLastFolder(String v) { prefs.edit().putString("storage_last_folder", v).apply(); }

    String sessionUris() { return prefs.getString("session_uris", ""); }
    void setSessionUris(String v) { prefs.edit().putString("session_uris", v).apply(); }

    String recent() { return prefs.getString("recent_files", ""); }
    void setRecent(String v) { prefs.edit().putString("recent_files", v).apply(); }

    String pinned() { return prefs.getString("pinned_files", ""); }
    void setPinned(String v) { prefs.edit().putString("pinned_files", v).apply(); }

    String toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("app", "JustEdit");
            o.put("settingsVersion", 1);
            o.put("theme_mode", themeMode());
            o.put("font_size", (double) fontSize());
            o.put("word_wrap", wordWrap());
            o.put("line_numbers", lineNumbers());
            o.put("show_whitespace", showWhitespace());
            o.put("autosave_draft", autosaveDraft());
            o.put("autosave_interval", autosaveIntervalSec());
            o.put("resume_session", resumeSession());
            o.put("default_encoding", defaultEncoding());
            o.put("check_updates", checkUpdates());
            return o.toString(2);
        } catch (JSONException e) {
            return "{}";
        }
    }

    /** Returns true when at least the known keys were applied. */
    boolean fromJson(String json) {
        try {
            JSONObject o = new JSONObject(json);
            if (o.has("theme_mode")) setThemeMode(o.optString("theme_mode", THEME_SYSTEM));
            if (o.has("font_size")) setFontSize((float) o.optDouble("font_size", 14));
            if (o.has("word_wrap")) setWordWrap(o.optBoolean("word_wrap"));
            if (o.has("line_numbers")) setLineNumbers(o.optBoolean("line_numbers", true));
            if (o.has("show_whitespace")) setShowWhitespace(o.optBoolean("show_whitespace"));
            if (o.has("autosave_draft")) setAutosaveDraft(o.optBoolean("autosave_draft", true));
            if (o.has("autosave_interval")) setAutosaveIntervalSec(o.optInt("autosave_interval", 30));
            if (o.has("resume_session")) setResumeSession(o.optBoolean("resume_session", true));
            if (o.has("default_encoding")) setDefaultEncoding(o.optString("default_encoding", "UTF-8"));
            if (o.has("check_updates")) setCheckUpdates(o.optBoolean("check_updates", true));
            return true;
        } catch (JSONException e) {
            return false;
        }
    }
}
