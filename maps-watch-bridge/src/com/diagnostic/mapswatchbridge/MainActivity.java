package com.diagnostic.mapswatchbridge;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Minimal control panel for Maps Watch Bridge PoC.
 */
public class MainActivity extends Activity {
    private static final int REQ_POST_NOTIF = 100;
    private static final int[] COOLDOWN_CYCLE = {10, 20, -1, 5};

    private TextView statusView;
    private Button toggleBtn;
    private Button cooldownBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapsBridgeListenerService.ensureChannel(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, pad, pad, pad);

        TextView header = new TextView(this);
        header.setText("Maps Watch Bridge (PoC)");
        header.setTextSize(20f);
        header.setPadding(0, 0, 0, dp(10));
        root.addView(header);

        statusView = new TextView(this);
        statusView.setTextSize(14f);
        statusView.setPadding(0, 0, 0, dp(14));
        root.addView(statusView);

        toggleBtn = addButton(root, "", v -> {
            boolean next = !BridgePrefs.isEnabled(this);
            BridgePrefs.setEnabled(this, next);
            if (!next) {
                MapsBridgeListenerService.cancelActiveNotification(this);
            }
            refreshStatus();
        });

        cooldownBtn = addButton(root, "", v -> {
            int cur = BridgePrefs.getCooldownSeconds(this);
            int next = COOLDOWN_CYCLE[0];
            for (int i = 0; i < COOLDOWN_CYCLE.length; i++) {
                if (COOLDOWN_CYCLE[i] == cur) {
                    next = COOLDOWN_CYCLE[(i + 1) % COOLDOWN_CYCLE.length];
                    break;
                }
            }
            BridgePrefs.setCooldownSeconds(this, next);
            refreshStatus();
        });

        addButton(root, "Request Notification Permission", v -> {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_POST_NOTIF);
            }
        });

        addButton(root, "Open Notification Access", v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        addButton(root, "Open App Info (Restricted Settings / Battery)", v -> {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        });

        addButton(root, "Send Test Notification to Watch", v -> {
            MapsBridgeListenerService.emitWatchNotification(
                    this,
                    "Nav Test: 200 m",
                    "Turn right -> Main St");
            refreshStatus();
        });

        addButton(root, "Reset Counters", v -> {
            BridgePrefs.resetCounters(this);
            refreshStatus();
        });

        scroll.addView(root);
        setContentView(scroll);
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshStatus();
    }

    private Button addButton(LinearLayout parent, String label, android.view.View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        parent.addView(b, lp);
        return b;
    }

    private void refreshStatus() {
        boolean enabled = BridgePrefs.isEnabled(this);
        boolean listenerOn = isNotificationListenerEnabled();
        boolean postNotifOn = Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        int cd = BridgePrefs.getCooldownSeconds(this);
        String cdLabel = cd < 0 ? "Turn-only (suppress distance ticks)" : (cd + " s");

        statusView.setText(
                "Bridge: " + (enabled ? "ACTIVE" : "PAUSED")
                + "\nNotification Access: " + (listenerOn ? "GRANTED" : "MISSING")
                + "\nPost Notifications: " + (postNotifOn ? "GRANTED" : "MISSING")
                + "\nSame-maneuver Cooldown: " + cdLabel
                + "\nForwarded: " + BridgePrefs.getForwardedCount(this)
                + " | Suppressed: " + BridgePrefs.getSuppressedCount(this));

        toggleBtn.setText(enabled ? "Pause Bridge" : "Resume Bridge");
        cooldownBtn.setText("Cooldown: " + cdLabel + " (tap to cycle)");
    }

    private boolean isNotificationListenerEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (TextUtils.isEmpty(flat)) {
            return false;
        }
        String target = new ComponentName(this, MapsBridgeListenerService.class).flattenToString();
        return flat.contains(target);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
