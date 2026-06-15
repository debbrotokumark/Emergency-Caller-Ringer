package com.debkk.emergencycallerringer;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * SharedPreferences helper for Emergency Caller Ringer settings.
 */
public class PrefsHelper {

    private static final String PREFS_NAME = "emergency_caller_prefs";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_LAST_STATUS = "last_status";

    private final SharedPreferences prefs;

    public PrefsHelper(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Check whether the emergency call detection is enabled.
     * Default: true (enabled on first launch).
     */
    public boolean isEnabled() {
        return prefs.getBoolean(KEY_ENABLED, true);
    }

    /**
     * Enable or disable the emergency call detection.
     */
    public void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    /**
     * Store a human-readable status string for display in UI.
     */
    public void setLastStatus(String status) {
        prefs.edit().putString(KEY_LAST_STATUS, status).apply();
    }

    /**
     * Retrieve last status string.
     */
    public String getLastStatus() {
        return prefs.getString(KEY_LAST_STATUS, "Waiting for calls...");
    }
}
