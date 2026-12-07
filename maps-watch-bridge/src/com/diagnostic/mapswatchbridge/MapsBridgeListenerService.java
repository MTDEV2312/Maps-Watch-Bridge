package com.diagnostic.mapswatchbridge;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

/**
 * Listens exclusively to Google Maps navigation notifications and re-emits
 * deduplicated, rate-limited conventional alerts compatible with Xiaomi Mi Fitness.
 */
public class MapsBridgeListenerService extends NotificationListenerService {
    private static final String TAG = "MapsWatchBridge";
    private static final String MAPS_PKG = "com.google.android.apps.maps";
    private static final String CHANNEL_ID = "maps_watch_bridge_alerts";
    private static final int BASE_NOTIF_ID = 41000;
    private static final long MANEUVER_DEBOUNCE_MS = 1500L;

    private static int nextSeq = 0;
    private static int lastActiveId = -1;

    private String lastSentSignature = "";
    private String lastManeuverKey = "";
    private long lastSentElapsedMs = 0L;

    static void ensureChannel(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) {
            return;
        }
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "Navigation Bridge",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Conventional navigation alerts forwarded to watch");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    static synchronized void emitWatchNotification(Context ctx, String title, String text) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) {
            return;
        }
        ensureChannel(ctx);

        if (lastActiveId >= 0) {
            nm.cancel(lastActiveId);
        }
        nextSeq = (nextSeq + 1) % 10000;
        int id = BASE_NOTIF_ID + nextSeq;
        lastActiveId = id;

        String safeTitle = title.isEmpty() ? "Google Maps" : title;
        String safeText = text.isEmpty() ? safeTitle : text;

        Notification notif = new Notification.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_nav)
                .setContentTitle(safeTitle)
                .setContentText(safeText)
                .setAutoCancel(true)
                .setOngoing(false)
                .setLocalOnly(false)
                .setOnlyAlertOnce(false)
                .build();

        nm.notify(id, notif);
    }

    static synchronized void cancelActiveNotification(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm != null && lastActiveId >= 0) {
            nm.cancel(lastActiveId);
            lastActiveId = -1;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel(this);
        Log.i(TAG, "Listener service created");
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !MAPS_PKG.equals(sbn.getPackageName())) {
            return;
        }
        if (!BridgePrefs.isEnabled(this)) {
            return;
        }

        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) {
            return;
        }
        boolean isNavigation = Notification.CATEGORY_NAVIGATION.equals(n.category)
                || (n.flags & Notification.FLAG_ONGOING_EVENT) != 0;
        if (!isNavigation) {
            return;
        }

        Bundle extras = n.extras;
        String title = NavSanitizer.sanitizeForWatch(extras.getCharSequence(Notification.EXTRA_TITLE));
        CharSequence rawText = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (rawText == null || rawText.length() == 0) {
            rawText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        }
        if (rawText == null || rawText.length() == 0) {
            rawText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);
        }
        String text = NavSanitizer.sanitizeForWatch(rawText);

        if (title.isEmpty() && text.isEmpty()) {
            return;
        }

        String signature = title + "\n" + text;
        if (signature.equals(lastSentSignature)) {
            BridgePrefs.incrementSuppressed(this);
            return;
        }

        String maneuverKey = NavSanitizer.buildManeuverKey(title, text);
        long now = SystemClock.elapsedRealtime();
        long elapsed = now - lastSentElapsedMs;

        if (!maneuverKey.equals(lastManeuverKey)) {
            if (lastSentElapsedMs > 0L && elapsed < MANEUVER_DEBOUNCE_MS) {
                BridgePrefs.incrementSuppressed(this);
                return;
            }
        } else {
            int cooldownSec = BridgePrefs.getCooldownSeconds(this);
            if (cooldownSec < 0 || (lastSentElapsedMs > 0L && elapsed < cooldownSec * 1000L)) {
                BridgePrefs.incrementSuppressed(this);
                return;
            }
        }

        lastSentSignature = signature;
        lastManeuverKey = maneuverKey;
        lastSentElapsedMs = now;
        BridgePrefs.incrementForwarded(this);
        emitWatchNotification(this, title, text);
        Log.i(TAG, "Forwarded nav alert (titleLen=" + title.length() + ", textLen=" + text.length() + ")");
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null || !MAPS_PKG.equals(sbn.getPackageName())) {
            return;
        }
        Notification n = sbn.getNotification();
        if (n != null && (Notification.CATEGORY_NAVIGATION.equals(n.category)
                || (n.flags & Notification.FLAG_ONGOING_EVENT) != 0)) {
            lastSentSignature = "";
            lastManeuverKey = "";
            lastSentElapsedMs = 0L;
            cancelActiveNotification(this);
            Log.i(TAG, "Maps navigation ended; state reset");
        }
    }
}
