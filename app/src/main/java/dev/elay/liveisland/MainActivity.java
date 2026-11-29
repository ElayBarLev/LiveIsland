package dev.elay.liveisland;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView status;
    private EditText chipInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Island.ensureChannel(this);

        int pad = dp(20);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Live Island tester");
        title.setTextSize(24);
        col.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Each button posts an Android Live Update. If ColorOS maps it into the "
                + "island (Fluid Cloud / Live Alerts), you'll see it there; otherwise it shows "
                + "as a pinned notification and on the lock screen.");
        hint.setPadding(0, dp(8), 0, dp(12));
        col.addView(hint);

        status = new TextView(this);
        status.setTextIsSelectable(true);
        status.setPadding(0, 0, 0, dp(12));
        col.addView(status);

        col.addView(button("1. Allow notifications", v -> requestNotifPermission()));
        col.addView(button("2. Open Live Updates settings", v -> openPromotionSettings()));

        chipInput = new EditText(this);
        chipInput.setHint("Chip text (short, ~7 chars)");
        chipInput.setText("Hi!");
        chipInput.setSingleLine(true);
        chipInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});
        col.addView(chipInput);

        col.addView(button("Show text island", v -> {
            Island.showText(this, chip());
            refresh();
        }));
        col.addView(button("Start 5-minute timer", v -> {
            Island.showTimer(this, 5, chip());
            refresh();
        }));
        col.addView(button("Start delivery progress demo", v -> {
            Island.startProgress(this);
            col.postDelayed(this::refresh, 300);
        }));
        col.addView(button("Stop / clear", v -> {
            Island.stop(this);
            refresh();
        }));
        col.addView(button("Refresh status", v -> refresh()));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(col);
        // targetSdk 35+ is edge-to-edge: pad content away from the system bars.
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private String chip() {
        String s = chipInput.getText().toString().trim();
        return s.isEmpty() ? "Hi!" : s;
    }

    private void refresh() {
        StringBuilder sb = new StringBuilder();
        sb.append("Android SDK: ").append(Build.VERSION.SDK_INT)
          .append(" · ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        boolean notifOk = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        sb.append("Notification permission: ").append(notifOk ? "granted" : "NOT granted").append('\n');
        if (Build.VERSION.SDK_INT >= 36) {
            sb.append("canPostPromotedNotifications: ")
              .append(Island.nm(this).canPostPromotedNotifications()).append('\n');
        } else {
            sb.append("Live Updates need Android 16+ (this device is older)\n");
        }
        sb.append("Last: ").append(Island.lastResult);
        status.setText(sb);
    }

    private void requestNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refresh();
    }

    private void openPromotionSettings() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 36) {
            // Settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS
            i = new Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS");
        } else {
            i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        }
        i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        try {
            startActivity(i);
        } catch (Exception e) {
            // OEM may not implement the new screen; fall back to the app's notification page.
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
