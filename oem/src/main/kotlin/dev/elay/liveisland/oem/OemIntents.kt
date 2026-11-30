package dev.elay.liveisland.oem

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

/**
 * A settings screen as plain data: either an [action], an explicit [pkg]/[cls] component, or both.
 * Kept as strings so the tables below stay readable and need no Android runtime to inspect.
 */
data class IntentSpec(
    val action: String? = null,
    val pkg: String? = null,
    val cls: String? = null,
) {
    init {
        require(action != null || (pkg != null && cls != null)) { "need an action or a component" }
    }

    fun toIntent(): Intent = Intent().apply {
        if (action != null) setAction(action)
        if (pkg != null && cls != null) component = ComponentName(pkg, cls)
    }
}

/**
 * Plain-Android chains callers append after an adapter's chain. `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
 * (the one-tap exemption dialog) is deliberately absent: Google Play policy restricts it, so we open the
 * settings list or the app details page instead.
 */
object PlainAndroid {
    /** Battery-optimisation list, then app details (which has a battery row on every AOSP-derived build). */
    fun batteryChain(ctx: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        appDetails(ctx),
    )

    /** "Display over other apps" for this package, then the generic overlay list, then app details. */
    fun overlayChain(ctx: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", ctx.packageName, null)),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
        appDetails(ctx),
    )

    /** Usage access list (it has no per-package form), then app details. */
    fun usageAccessChain(ctx: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
        appDetails(ctx),
    )

    /** Plain Android has no auto-start screen, so app details is the closest fallback. */
    fun autoStartChain(ctx: Context): List<Intent> = listOf(appDetails(ctx))

    fun appDetails(ctx: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
}

/** Whether [intent] resolves to an activity on this device (needs the `<queries>` in this module's manifest). */
fun Context.canResolve(intent: Intent): Boolean =
    packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0)) != null

/** Keeps only the intents of [chain] that resolve on this device, preserving order. */
fun resolvable(ctx: Context, chain: List<Intent>): List<Intent> = chain.filter(ctx::canResolve)
