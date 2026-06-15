package com.debkk.emergencycallerringer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

/**
 * Foreground service that keeps the app alive in the background on Android 8+.
 *
 * On Android 8 (Oreo)+, background processes are aggressively killed.
 * A foreground service with a persistent notification keeps the process alive
 * so the CallReceiver BroadcastReceiver is not killed between calls.
 *
 * This service shows a small persistent notification (required by Android OS).
 * The notification can be dismissed by the user from the notification shade,
 * which will stop the service. They can re-enable from the app's main screen.
 */
public class CallMonitorService extends Service {

    private static final String TAG = "CallMonitorService";
    private static final String CHANNEL_ID = "emergency_caller_channel";
    private static final int NOTIFICATION_ID = 1001;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Service created");
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "Service started");
        startForeground(NOTIFICATION_ID, buildNotification());
        // START_STICKY: if killed, restart with null intent
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "Service destroyed");
    }

    // ──────────────────────────────────────────────
    // Notification helpers
    // ──────────────────────────────────────────────

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Emergency Call Monitor",
                    NotificationManager.IMPORTANCE_LOW  // LOW = no sound, minimal UI
            );
            channel.setDescription("Monitors incoming calls for the emergency number");
            channel.setShowBadge(false);

            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        // Tap notification → open MainActivity
        Intent openApp = new Intent(this, MainActivity.class);
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, openApp, flags);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Emergency Caller Ringer")
                .setContentText("Monitoring for emergency number...")
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }
}
