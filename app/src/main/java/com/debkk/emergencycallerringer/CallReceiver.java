package com.debkk.emergencycallerringer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;
import android.util.Log;

/**
 * BroadcastReceiver that listens for incoming phone call state changes.
 * Now checks incoming number against the dynamic NumberRepository list.
 *
 * Android 9+ note: EXTRA_INCOMING_NUMBER returns null for third-party apps.
 */
public class CallReceiver extends BroadcastReceiver {

    private static final String TAG = "CallReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) return;

        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (!TelephonyManager.EXTRA_STATE_RINGING.equals(state)) return;

        PrefsHelper prefs = new PrefsHelper(context);
        if (!prefs.isEnabled()) {
            Log.d(TAG, "Monitoring disabled — skipping.");
            return;
        }

        String incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
        Log.d(TAG, "Incoming number (raw): " + incomingNumber);

        if (incomingNumber == null) {
            Log.w(TAG, "Incoming number unavailable (Android 9+ restriction).");
            String msg = "Call detected — number restricted by OS (Android 9+)";
            prefs.setLastStatus(msg);
            broadcastStatusUpdate(context, msg);
            return;
        }

        NumberRepository repo = new NumberRepository(context);

        if (repo.isMonitored(incomingNumber)) {
            String matchedStored = repo.findMatch(incomingNumber);
            Log.i(TAG, "MONITORED NUMBER DETECTED: " + incomingNumber
                    + " (stored as: " + matchedStored + ") → activating emergency volume");

            AudioHelper audioHelper = new AudioHelper(context);
            boolean success = audioHelper.activateEmergencyVolume();

            String statusMsg = success
                    ? "✅ Emergency call from " + (matchedStored != null ? matchedStored : incomingNumber)
                      + " — Volume maximized!"
                    : "⚠️ Call from " + (matchedStored != null ? matchedStored : incomingNumber)
                      + " detected but DND may have blocked volume change.";

            prefs.setLastStatus(statusMsg);
            broadcastStatusUpdate(context, statusMsg);

        } else {
            Log.d(TAG, "Not a monitored number (" + incomingNumber + "). No action.");
        }
    }

    private void broadcastStatusUpdate(Context context, String status) {
        Intent updateIntent = new Intent(MainActivity.ACTION_STATUS_UPDATE);
        updateIntent.putExtra(MainActivity.EXTRA_STATUS_MESSAGE, status);
        context.sendBroadcast(updateIntent);
    }
}
