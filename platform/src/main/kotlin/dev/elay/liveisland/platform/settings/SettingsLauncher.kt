package dev.elay.liveisland.platform.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dev.elay.liveisland.oem.OemAdapter

/** Opens settings screens by trying an ordered chain of intents until one resolves. */
object SettingsLauncher {

    /**
     * Live Updates (promoted notifications) switch for this app (review #1). The plain Android screen comes
     * first, then whatever the OEM adapter offers (e.g. the ColorOS Fluid Cloud hub), then generic fallbacks.
     */
    fun promotionSettings(ctx: Context, oem: OemAdapter): List<Intent> = buildList {
        val pkg = ctx.packageName
        if (Build.VERSION.SDK_INT >= 36) {
            add(Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg))
        }
        addAll(oem.promotionSettingsIntents(ctx))
        add(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg))
        add(appDetails(ctx))
    }

    fun appDetails(ctx: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))

    /** Starts the first intent in [chain] that exists. Returns false if none did. */
    fun launchFirst(ctx: Context, chain: List<Intent>): Boolean {
        for (intent in chain) {
            try {
                ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: ActivityNotFoundException) {
                // Not on this device; try the next one.
            } catch (_: SecurityException) {
                // Exists but is permission-guarded (e.g. OPPO_COMPONENT_SAFE on ColorOS); try the next one.
            }
        }
        return false
    }
}
