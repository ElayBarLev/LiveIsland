package dev.elay.liveisland;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.core.app.NotificationCompat;

import java.util.Arrays;

/**
 * Posts Android "Live Updates" (promoted ongoing notifications). On phones whose
 * skin maps Live Updates into its island (OnePlus Live Alerts / ColorOS Fluid Cloud,
 * Samsung Now Bar, Pixel status chip), these should show up there.
 */
final class Island {

    static final String CHANNEL_ID = "live_island";
    private static final int NOTIF_ID = 42;

    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static Runnable progressTask;

    /** Result of the last post, for the status line in the UI. */
    static String lastResult = "nothing posted yet";

    private Island() {}

    static void ensureChannel(Context ctx) {
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "Live island", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Live Updates posted by the test buttons");
        ch.setSound(null, null);
        ch.enableVibration(false);
        nm(ctx).createNotificationChannel(ch);
    }

    /** Text-only island: whatever you typed shows up in the chip. */
    static void showText(Context ctx, String chip) {
        stopProgress();
        NotificationCompat.Builder b = base(ctx)
                .setContentTitle("Live Island")
                .setContentText("Custom chip text: " + chip)
                .setShortCriticalText(chip);
        post(ctx, b);
    }

    /** Countdown timer: the chip shows a running countdown. */
    static void showTimer(Context ctx, int minutes, String chip) {
        stopProgress();
        long end = System.currentTimeMillis() + minutes * 60_000L;
        NotificationCompat.Builder b = base(ctx)
                .setContentTitle(minutes + " minute timer")
                .setContentText("Counting down — " + chip)
                .setWhen(end)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true);
        post(ctx, b);
    }

    /** Fake delivery: ProgressStyle bar that advances every few seconds. */
    static void startProgress(Context ctx) {
        stopProgress();
        final Context app = ctx.getApplicationContext();
        final int[] progress = {0};
        progressTask = new Runnable() {
            @Override public void run() {
                int p = progress[0];
                String stage = p < 25 ? "Placing" : p < 50 ? "Cooking" : p < 75 ? "On way" : p < 100 ? "Close!" : "Arrived";
                int seg = Color.rgb(134, 247, 250);
                int pt = Color.rgb(236, 183, 255);
                NotificationCompat.ProgressStyle style = new NotificationCompat.ProgressStyle()
                        .setProgressSegments(Arrays.asList(
                                new NotificationCompat.ProgressStyle.Segment(25).setColor(seg),
                                new NotificationCompat.ProgressStyle.Segment(25).setColor(seg),
                                new NotificationCompat.ProgressStyle.Segment(25).setColor(seg),
                                new NotificationCompat.ProgressStyle.Segment(25).setColor(seg)))
                        .setProgressPoints(Arrays.asList(
                                new NotificationCompat.ProgressStyle.Point(25).setColor(pt),
                                new NotificationCompat.ProgressStyle.Point(50).setColor(pt),
                                new NotificationCompat.ProgressStyle.Point(75).setColor(pt)))
                        .setProgress(p);
                NotificationCompat.Builder b = base(app)
                        .setContentTitle(p >= 100 ? "Your pizza has arrived 🍕" : "Pizza on the way")
                        .setContentText(stage + " · " + p + "%")
                        .setShortCriticalText(stage)
                        .setStyle(style);
                post(app, b);
                if (p < 100) {
                    progress[0] = p + 5;
                    handler.postDelayed(this, 3000);
                } else {
                    progressTask = null;
                }
            }
        };
        handler.post(progressTask);
    }

    static void stop(Context ctx) {
        stopProgress();
        nm(ctx).cancel(NOTIF_ID);
        lastResult = "stopped";
    }

    private static void stopProgress() {
        if (progressTask != null) {
            handler.removeCallbacks(progressTask);
            progressTask = null;
        }
    }

    private static NotificationCompat.Builder base(Context ctx) {
        Intent open = new Intent(ctx, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        // Live Update rules: ongoing, has a title, no custom views, not colorized,
        // not a group summary, channel importance above MIN.
        return new NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_island)
                .setOngoing(true)
                .setRequestPromotedOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setContentIntent(pi);
    }

    private static void post(Context ctx, NotificationCompat.Builder b) {
        NotificationManager nm = nm(ctx);
        Notification n = b.build();
        StringBuilder r = new StringBuilder("posted");
        if (Build.VERSION.SDK_INT >= 36) {
            r.append(" · promotable=").append(n.hasPromotableCharacteristics());
        }
        try {
            nm.notify(NOTIF_ID, n);
        } catch (SecurityException e) {
            r = new StringBuilder("blocked: notification permission missing");
        }
        lastResult = r.toString();
    }

    static NotificationManager nm(Context ctx) {
        return ctx.getSystemService(NotificationManager.class);
    }
}
