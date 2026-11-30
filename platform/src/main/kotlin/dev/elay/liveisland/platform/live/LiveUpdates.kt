package dev.elay.liveisland.platform.live

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import dev.elay.liveisland.platform.R

/**
 * Posts Android Live Updates (promoted ongoing notifications). On skins that map Live Updates into
 * their island (ColorOS Fluid Cloud, Samsung Now Bar, Pixel status chip) these show up there.
 *
 * Promotion rules: ongoing, has a title, `setRequestPromotedOngoing(true)`, a standard/Progress style,
 * no custom views, not colorized, not a group summary, channel above IMPORTANCE_MIN.
 */
object LiveUpdates {

    const val CHANNEL_ID = "live_island"
    private const val NOTIF_ID = 42

    /** Backstops so a notification can't outlive a killed process forever (review #4). */
    private const val TEXT_TIMEOUT_MS = 60 * 60_000L
    private const val PROGRESS_STEP_MS = 3_000L
    private const val PROGRESS_TIMEOUT_MS = 5 * 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private var progressTask: Runnable? = null

    /** Result of the last post, for the tester's status line. */
    var lastResult: String = "nothing posted yet"
        private set

    /** Where the app should send the user when it wants Live Updates turned on. */
    var contentIntentFactory: (Context) -> PendingIntent? = { null }

    fun ensureChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL_ID, "Live island", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Live Updates posted by the test buttons"
            setSound(null, null)
            enableVibration(false)
        }
        nm(ctx).createNotificationChannel(ch)
    }

    /** Text-only island: the chip shows [chip]. */
    fun showText(ctx: Context, chip: String) {
        stopProgress()
        post(
            ctx,
            base(ctx)
                .setContentTitle("Live Island")
                .setContentText("Custom chip text: $chip")
                .setShortCriticalText(chip)
                .setTimeoutAfter(TEXT_TIMEOUT_MS),
        )
    }

    /** Countdown timer: the chip shows a system-ticking countdown. */
    fun showTimer(ctx: Context, minutes: Int, chip: String) {
        stopProgress()
        val durationMs = minutes * 60_000L
        post(
            ctx,
            base(ctx)
                .setContentTitle("$minutes minute timer")
                .setContentText("Counting down — $chip")
                .setWhen(System.currentTimeMillis() + durationMs)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setTimeoutAfter(durationMs + 60_000L),
        )
    }

    /** Fake delivery: a ProgressStyle bar that advances every few seconds. */
    fun startProgress(ctx: Context) {
        stopProgress()
        val app = ctx.applicationContext
        var progress = 0
        val segColor = Color.rgb(134, 247, 250)
        val pointColor = Color.rgb(236, 183, 255)
        val task = object : Runnable {
            override fun run() {
                val p = progress
                if (p >= 100) {
                    postArrived(app)
                    progressTask = null
                    return
                }
                val stage = when {
                    p < 25 -> "Placing"
                    p < 50 -> "Cooking"
                    p < 75 -> "On way"
                    else -> "Close!"
                }
                val style = NotificationCompat.ProgressStyle()
                    .setProgressSegments(List(4) { NotificationCompat.ProgressStyle.Segment(25).setColor(segColor) })
                    .setProgressPoints(listOf(25, 50, 75).map { NotificationCompat.ProgressStyle.Point(it).setColor(pointColor) })
                    .setProgress(p)
                post(
                    app,
                    base(app)
                        .setContentTitle("Pizza on the way")
                        .setContentText("$stage · $p%")
                        .setShortCriticalText(stage)
                        .setStyle(style)
                        // If the process dies mid-run, the system removes it instead of leaving it stuck.
                        .setTimeoutAfter(PROGRESS_TIMEOUT_MS),
                )
                progress = p + 5
                handler.postDelayed(this, PROGRESS_STEP_MS)
            }
        }
        progressTask = task
        handler.post(task)
    }

    /** Final state: not ongoing and auto-cancel, so it never sticks (review #4). */
    private fun postArrived(ctx: Context) {
        val b = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_island)
            .setContentTitle("Your pizza has arrived 🍕")
            .setContentText("Arrived · 100%")
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setTimeoutAfter(TEXT_TIMEOUT_MS)
            .setContentIntent(contentIntentFactory(ctx))
        post(ctx, b)
    }

    fun stop(ctx: Context) {
        stopProgress()
        nm(ctx).cancel(NOTIF_ID)
        lastResult = "stopped"
    }

    /**
     * Whether the system actually promoted our notification (review #5). `FLAG_PROMOTED_ONGOING` is set only
     * by the system, so unlike `hasPromotableCharacteristics()` it reflects the user's per-app switch.
     */
    fun promotionState(ctx: Context): PromotionState {
        if (Build.VERSION.SDK_INT < 36) return PromotionState.UNSUPPORTED
        val n = nm(ctx).activeNotifications.firstOrNull { it.id == NOTIF_ID }?.notification
            ?: return PromotionState.NOT_POSTED
        return if (n.flags and Notification.FLAG_PROMOTED_ONGOING != 0) PromotionState.PROMOTED
        else PromotionState.NOT_PROMOTED
    }

    fun canPostPromoted(ctx: Context): Boolean? =
        if (Build.VERSION.SDK_INT >= 36) nm(ctx).canPostPromotedNotifications() else null

    private fun stopProgress() {
        progressTask?.let(handler::removeCallbacks)
        progressTask = null
    }

    private fun base(ctx: Context): NotificationCompat.Builder =
        NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_island)
            .setOngoing(true)
            .setRequestPromotedOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(contentIntentFactory(ctx))

    private fun post(ctx: Context, b: NotificationCompat.Builder) {
        val n = b.build()
        lastResult = try {
            nm(ctx).notify(NOTIF_ID, n)
            if (Build.VERSION.SDK_INT >= 36) "posted · promotable=${n.hasPromotableCharacteristics()}" else "posted"
        } catch (e: SecurityException) {
            "blocked: notification permission missing"
        }
    }

    private fun nm(ctx: Context): NotificationManager = ctx.getSystemService(NotificationManager::class.java)

    enum class PromotionState(val label: String) {
        PROMOTED("yes"),
        NOT_PROMOTED("no (check the per-app Live Updates switch)"),
        NOT_POSTED("nothing posted"),
        UNSUPPORTED("needs Android 16+"),
    }
}
