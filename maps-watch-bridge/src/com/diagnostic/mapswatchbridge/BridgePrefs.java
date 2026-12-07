package com.diagnostic.mapswatchbridge;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Stores non-sensitive bridge configuration and numeric telemetry counters.
 * Never persists navigation destinations, routes, or notification text.
 */
final class BridgePrefs {
    private static final String PREFS_NAME = "maps_watch_bridge_prefs";
    private static final String KEY_ENABLED = "bridge_enabled";
    private static final String KEY_COOLDOWN_SEC = "cooldown_seconds";
    private static final String KEY_FORWARDED = "forwarded_count";
    private static final String KEY_SUPPRESSED = "suppressed_count";

    private BridgePrefs() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_ENABLED, true);
    }

    static void setEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    static int getCooldownSeconds(Context ctx) {
        return prefs(ctx).getInt(KEY_COOLDOWN_SEC, 10);
    }

    static void setCooldownSeconds(Context ctx, int seconds) {
        prefs(ctx).edit().putInt(KEY_COOLDOWN_SEC, seconds).apply();
    }

    static int getForwardedCount(Context ctx) {
        return prefs(ctx).getInt(KEY_FORWARDED, 0);
    }

    static int getSuppressedCount(Context ctx) {
        return prefs(ctx).getInt(KEY_SUPPRESSED, 0);
    }

    static void incrementForwarded(Context ctx) {
        SharedPreferences p = prefs(ctx);
        p.edit().putInt(KEY_FORWARDED, p.getInt(KEY_FORWARDED, 0) + 1).apply();
    }

    static void incrementSuppressed(Context ctx) {
        SharedPreferences p = prefs(ctx);
        p.edit().putInt(KEY_SUPPRESSED, p.getInt(KEY_SUPPRESSED, 0) + 1).apply();
    }

    static void resetCounters(Context ctx) {
        prefs(ctx).edit().putInt(KEY_FORWARDED, 0).putInt(KEY_SUPPRESSED, 0).apply();
    }
}
