package dev.elay.liveisland

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.widget.EditText
import android.widget.TextView
import dev.elay.liveisland.oem.OemAdapters
import dev.elay.liveisland.platform.live.LiveUpdates
import dev.elay.liveisland.platform.settings.SettingsLauncher

/** The original Live Updates tester: posts text, timer and progress Live Updates and reports promotion. */
class LiveUpdateTesterActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var chipInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LiveUpdates.ensureChannel(this)
        LiveUpdates.contentIntentFactory = { ctx ->
            val open = Intent(ctx, LiveUpdateTesterActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        setScrollingColumn {
            addView(text("Live Update tester", 24f))
            addView(
                text(
                    "Each button posts an Android Live Update. If ColorOS maps it into the island (Fluid Cloud / " +
                        "Live Alerts), you'll see it there; otherwise it shows as a pinned notification and on the " +
                        "lock screen.",
                ).apply { setPadding(0, dp(8), 0, dp(12)) },
            )
            status = text("").apply {
                setTextIsSelectable(true)
                setPadding(0, 0, 0, dp(12))
            }
            addView(status)

            addView(button("1. Allow notifications") { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1) })
            addView(button("2. Open Live Updates settings") { openPromotionSettings() })

            chipInput = EditText(this@LiveUpdateTesterActivity).apply {
                hint = "Chip text (short, ~7 chars)"
                setText("Hi!")
                isSingleLine = true
                filters = arrayOf(InputFilter.LengthFilter(20))
            }
            addView(chipInput)

            addView(button("Show text island") { LiveUpdates.showText(this@LiveUpdateTesterActivity, chip()); refreshSoon() })
            addView(button("Start 5-minute timer") { LiveUpdates.showTimer(this@LiveUpdateTesterActivity, 5, chip()); refreshSoon() })
            addView(button("Start delivery progress demo") { LiveUpdates.startProgress(this@LiveUpdateTesterActivity); refreshSoon() })
            addView(button("Stop / clear") { LiveUpdates.stop(this@LiveUpdateTesterActivity); refresh() })
            addView(button("Refresh status") { refresh() })
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun openPromotionSettings() {
        val chain = SettingsLauncher.promotionSettings(this, OemAdapters.detect(this))
        SettingsLauncher.launchFirst(this, chain)
    }

    private fun chip(): String = chipInput.text.toString().trim().ifEmpty { "Hi!" }

    /** The system sets FLAG_PROMOTED_ONGOING asynchronously, so look again shortly after posting. */
    private fun refreshSoon() {
        refresh()
        status.postDelayed(::refresh, 500)
    }

    private fun refresh() {
        val notifOk = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        status.text = buildString {
            append("Android SDK ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER} ${Build.MODEL}\n")
            append("Notification permission: ${if (notifOk) "granted" else "NOT granted"}\n")
            val canPromote = LiveUpdates.canPostPromoted(this@LiveUpdateTesterActivity)
            append("canPostPromotedNotifications: ${canPromote ?: "needs Android 16+"}\n")
            append("In the island: ${LiveUpdates.promotionState(this@LiveUpdateTesterActivity).label}\n")
            append("Last: ${LiveUpdates.lastResult}")
        }
    }
}
