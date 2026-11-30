package dev.elay.liveisland.oem

import android.content.Context
import android.content.Intent

/**
 * ColorOS / OxygenOS (OPPO, OnePlus, realme) settings screens.
 *
 * Chosen by capability, not brand: [OemAdapters.detect] picks this adapter only when one of [allSpecs]
 * resolves on the device. Each method returns just the intents that resolve, so callers never trip over
 * a screen that this firmware lacks. Activities guarded by `oppo.permission.OPPO_COMPONENT_SAFE` may
 * resolve yet throw `SecurityException` on start; callers must treat that like "not found".
 *
 * Source key used in the tables below:
 *  - [R] this repo: docs/research/01-island-capabilities.md, notes/island/coloros_fluid_cloud_and_oem_islands.md §4
 *  - [GIST] https://gist.github.com/GransonO/8fd3bfa0521c914597e46ebaf3ae39d3 (OEM intent list)
 *  - [B4X] https://www.b4x.com/android/forum/threads/autostart-battery-optimization-and-more-intends-from-brands.162957
 *  - [CSDN] https://blog.csdn.net/chen_md/article/details/123370779
 *  - [DKMA] https://dontkillmyapp.com/oppo and https://dontkillmyapp.com/oneplus (describe the screens and
 *    workarounds in words, no component names)
 *
 * None of these component names has been checked on ColorOS 17 hardware yet; every entry is "unverified on
 * device" until the phone run. Entries also marked UNVERIFIED have no source at all for that exact name.
 */
object ColorOsAdapter : OemAdapter {
    override val name = "coloros"

    /** Fluid Cloud hub. Source [R] (Trackr PR #4); the only entry here confirmed on a ColorOS 16+ device by a third party. */
    val promotionSpecs: List<IntentSpec> = listOf(
        IntentSpec(action = "oplus.fluid.seeding.settings.main"),
    )

    /**
     * Auto-launch / startup manager, newest layout first.
     * Settings path on current builds: Settings > Apps > Auto launch ([DKMA]).
     */
    val autoStartSpecs: List<IntentSpec> = listOf(
        // UNVERIFIED: no source for the com.oplus rename of the safe centre; included because ColorOS 13+ moved
        // many com.coloros.* packages to com.oplus.*. Mirrors the sourced com.coloros class names.
        IntentSpec(pkg = "com.oplus.safecenter", cls = "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
        IntentSpec(pkg = "com.oplus.safecenter", cls = "com.oplus.safecenter.startupapp.StartupAppListActivity"),
        // [GIST] [B4X]
        IntentSpec(pkg = "com.coloros.safecenter", cls = "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        // [B4X]
        IntentSpec(pkg = "com.coloros.safecenter", cls = "com.coloros.safecenter.startupapp.StartupAppListActivity"),
        // [B4X] older OPPO builds
        IntentSpec(pkg = "com.oppo.safe", cls = "com.oppo.safe.permission.startup.StartupAppListActivity"),
        // [CSDN] OnePlus chain-launch list; not confirmed on current firmware.
        IntentSpec(pkg = "com.oneplus.security", cls = "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
    )

    /** Per-app battery / power screens. */
    val batterySpecs: List<IntentSpec> = listOf(
        // [GIST]
        IntentSpec(pkg = "com.coloros.oppoguardelf", cls = "com.coloros.powermanager.fuelgaue.PowerConsumptionActivity"),
        // [CSDN] older builds
        IntentSpec(pkg = "com.coloros.oppoguardelf", cls = "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"),
    )

    /** Everything detection probes. */
    val allSpecs: List<IntentSpec> get() = promotionSpecs + autoStartSpecs + batterySpecs

    /** True when this device resolves any ColorOS-specific screen. */
    fun isPresent(ctx: Context): Boolean = allSpecs.any { ctx.canResolve(it.toIntent()) }

    override fun promotionSettingsIntents(ctx: Context): List<Intent> = resolvable(ctx, promotionSpecs.map { it.toIntent() })

    override fun autoStartIntents(ctx: Context): List<Intent> = resolvable(ctx, autoStartSpecs.map { it.toIntent() })

    override fun batteryIntents(ctx: Context): List<Intent> = resolvable(ctx, batterySpecs.map { it.toIntent() })
}
