package com.debkk.emergencycallerringer;

import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioManager;
import android.os.Build;
import android.util.Log;

/**
 * Handles all audio operations: switching ringer mode and maximizing volumes.
 *
 * Notes:
 * - On Android 6+, if Do Not Disturb (DND) is active and the app does NOT have
 *   Notification Policy Access, setRingerMode(NORMAL) will throw a SecurityException.
 *   We catch this and log a warning.
 * - The user can grant DND access via:
 *   Settings → Apps → Special app access → Do Not Disturb access
 */
public class AudioHelper {

    private static final String TAG = "AudioHelper";

    private final AudioManager audioManager;
    private final NotificationManager notificationManager;

    public AudioHelper(Context context) {
        this.audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        this.notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    /**
     * Switch ringer to Normal mode and maximize all relevant volumes.
     * Called when the target emergency number is detected ringing.
     *
     * @return true if all operations succeeded; false if DND blocked changes
     */
    public boolean activateEmergencyVolume() {
        boolean success = true;

        // Step 1: Switch to Normal ringer mode
        try {
            if (audioManager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
                Log.d(TAG, "Switching ringer from mode "
                        + audioManager.getRingerMode() + " to NORMAL");
                audioManager.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
            }
        } catch (SecurityException e) {
            // DND is active and we don't have policy access
            Log.w(TAG, "Cannot set ringer mode — Do Not Disturb is active. "
                    + "Grant DND policy access to override DND.", e);
            success = false;
        }

        // Step 2: Maximize ring volume
        setMaxVolume(AudioManager.STREAM_RING, "STREAM_RING");

        // Step 3: Maximize notification volume
        setMaxVolume(AudioManager.STREAM_NOTIFICATION, "STREAM_NOTIFICATION");

        // Step 4: Maximize media volume
        setMaxVolume(AudioManager.STREAM_MUSIC, "STREAM_MUSIC");

        // Step 5: Maximize alarm volume
        setMaxVolume(AudioManager.STREAM_ALARM, "STREAM_ALARM");

        return success;
    }

    /**
     * Internal helper: set a stream to its maximum volume.
     * Uses FLAG_SHOW_UI to show volume UI feedback (optional, can remove FLAG_SHOW_UI).
     */
    private void setMaxVolume(int streamType, String label) {
        try {
            int maxVol = audioManager.getStreamMaxVolume(streamType);
            int curVol = audioManager.getStreamVolume(streamType);
            if (curVol < maxVol) {
                Log.d(TAG, label + ": " + curVol + " → " + maxVol);
                audioManager.setStreamVolume(
                        streamType,
                        maxVol,
                        AudioManager.FLAG_SHOW_UI
                );
            } else {
                Log.d(TAG, label + " already at max (" + maxVol + ")");
            }
        } catch (SecurityException e) {
            Log.w(TAG, "Cannot set volume for " + label + ": " + e.getMessage());
        }
    }

    /**
     * Check if the app has Notification Policy Access (needed to override DND on Android 6+).
     */
    public boolean hasNotificationPolicyAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return notificationManager.isNotificationPolicyAccessGranted();
        }
        return true; // Android < 6 doesn't need it
    }

    /**
     * Returns human-readable current ringer mode.
     */
    public String getRingerModeLabel() {
        switch (audioManager.getRingerMode()) {
            case AudioManager.RINGER_MODE_NORMAL:
                return "Normal";
            case AudioManager.RINGER_MODE_VIBRATE:
                return "Vibrate";
            case AudioManager.RINGER_MODE_SILENT:
                return "Silent";
            default:
                return "Unknown";
        }
    }
}
