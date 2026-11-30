package dev.elay.liveisland.oem

import android.content.Context
import android.content.Intent

/**
 * OEM-specific settings screens and quirks, behind one interface. Each method returns an ordered chain of
 * intents to try. Callers always keep a plain-Android fallback after the chain, so an empty list is fine.
 */
interface OemAdapter {
    val name: String

    /** Screens where the user turns on Live Updates / the island for this app. */
    fun promotionSettingsIntents(ctx: Context): List<Intent> = emptyList()

    /** OEM auto-launch / auto-start screens (needed to survive aggressive background killing). */
    fun autoStartIntents(ctx: Context): List<Intent> = emptyList()

    /** OEM battery-optimisation screens beyond the plain Android one. */
    fun batteryIntents(ctx: Context): List<Intent> = emptyList()
}

/** Plain Android only. Always valid. */
object GenericAdapter : OemAdapter {
    override val name = "generic"
}

object OemAdapters {
    /**
     * Picks an adapter by what the device can actually resolve, never by brand string: ColorOS if any of its
     * screens exists here, plain Android otherwise.
     */
    fun detect(ctx: Context): OemAdapter = if (ColorOsAdapter.isPresent(ctx)) ColorOsAdapter else GenericAdapter
}
