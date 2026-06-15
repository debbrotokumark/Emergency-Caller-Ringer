package com.debkk.emergencycallerringer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Receives BOOT_COMPLETED to ensure the app starts monitoring after device reboot.
 * On Android 8+, we optionally start a foreground service here.
 */
public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action)) {

            Log.d(TAG, "Boot completed — re-initializing Emergency Caller Ringer");

            PrefsHelper prefs = new PrefsHelper(context);
            if (prefs.isEnabled()) {
                // On Android 8+ start foreground service to keep monitoring alive
                Intent serviceIntent = new Intent(context, CallMonitorService.class);
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent);
                } else {
                    context.startService(serviceIntent);
                }
                Log.d(TAG, "CallMonitorService started after boot");
            } else {
                Log.d(TAG, "App is disabled — not starting service");
            }
        }
    }
}
