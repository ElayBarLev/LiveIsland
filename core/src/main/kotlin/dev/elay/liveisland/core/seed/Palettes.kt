package dev.elay.liveisland.core.seed

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The curated palette list (docs/research/02: soot, charcoal, cream, pastel mint/peach/lilac and friends).
 * Random RGB makes ugly seeds, so seeds only ever pick from here.
 *
 * Every palette has an eye colour chosen for contrast against its body (WCAG ratio ≥ 4.5, checked in tests).
 * Dark bodies get light eyes and lighter fur tips, so a soot-black creature next to the black camera cutout still
 * reads on a dark wallpaper ([applyLightTipRule]).
 */
object Palettes {
    /** Body luminance below this counts as "dark" for the light-tip rule (≈ #3a3a3a). */
    const val DARK_BODY_LUMINANCE = 0.045

    /** A dark body's tips must be at least this bright (≈ #555555, the low end of research/02's #555–#777). */
    const val MIN_DARK_TIP_LUMINANCE = 0.09

    val SOOT = Palette("soot", body = 0xFF1E1E20.toInt(), tip = 0xFF6A6A70.toInt(), eye = 0xFFFFE6A0.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val CHARCOAL = Palette("charcoal", body = 0xFF2A2A2E.toInt(), tip = 0xFF77777D.toInt(), eye = 0xFFF2EFE6.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val COCOA = Palette("cocoa", body = 0xFF5C4335.toInt(), tip = 0xFFA58670.toInt(), eye = 0xFFFFF1DC.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val SLATE = Palette("slate", body = 0xFF465061.toInt(), tip = 0xFF8C96A6.toInt(), eye = 0xFFFFF6E0.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val CREAM = Palette("cream", body = 0xFFF2E6D0.toInt(), tip = 0xFFFFF8EC.toInt(), eye = 0xFF2A2230.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val MINT = Palette("mint", body = 0xFFBFE8D4.toInt(), tip = 0xFFE4F7EE.toInt(), eye = 0xFF1F2B2A.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val PEACH = Palette("peach", body = 0xFFF7C9B0.toInt(), tip = 0xFFFFE6D8.toInt(), eye = 0xFF2E2024.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val LILAC = Palette("lilac", body = 0xFFD4C6EE.toInt(), tip = 0xFFEEE6FB.toInt(), eye = 0xFF241F33.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val SKY = Palette("sky", body = 0xFFBFD9F2.toInt(), tip = 0xFFE3F0FB.toInt(), eye = 0xFF1E2633.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val BUTTER = Palette("butter", body = 0xFFF5E3A1.toInt(), tip = 0xFFFFF4CF.toInt(), eye = 0xFF2B2518.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val ROSE = Palette("rose", body = 0xFFF2BCC8.toInt(), tip = 0xFFFDE2E8.toInt(), eye = 0xFF2D1E24.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())
    val FOG = Palette("fog", body = 0xFFC9CCD3.toInt(), tip = 0xFFE6E8EC.toInt(), eye = 0xFF22242A.toInt(), eyeHighlight = 0xFFFFFFFF.toInt())

    /** Palette and relative pick weight. Soot is the "lives in the camera" look, so it's a little commoner. */
    val WEIGHTED: List<Pair<Palette, Int>> = listOf(
        SOOT to 3, CHARCOAL to 2, COCOA to 1, SLATE to 1,
        CREAM to 2, MINT to 2, PEACH to 2, LILAC to 2, SKY to 1, BUTTER to 1, ROSE to 1, FOG to 1,
    )

    val ALL: List<Palette> = WEIGHTED.map { it.first }

    private val totalWeight = WEIGHTED.sumOf { it.second }

    fun byName(name: String): Palette? = ALL.firstOrNull { it.name == name }

    fun pick(rng: SplitMix64): Palette {
        var r = rng.nextInt(totalWeight)
        for ((p, w) in WEIGHTED) {
            if (r < w) return applyLightTipRule(p)
            r -= w
        }
        return applyLightTipRule(WEIGHTED.last().first)
    }

    fun isDark(p: Palette) = luminance(p.body) < DARK_BODY_LUMINANCE

    /** Dark bodies get tips at least [MIN_DARK_TIP_LUMINANCE] bright; light palettes pass through unchanged. */
    fun applyLightTipRule(p: Palette): Palette {
        if (!isDark(p) || luminance(p.tip) >= MIN_DARK_TIP_LUMINANCE) return p
        var tip = p.tip
        while (luminance(tip) < MIN_DARK_TIP_LUMINANCE) tip = mix(tip, 0xFFFFFFFF.toInt(), 0.1f)
        return p.copy(tip = tip)
    }

    /** WCAG relative luminance of an 0xAARRGGBB colour, 0..1. */
    fun luminance(argb: Int): Double {
        fun ch(shift: Int): Double {
            val c = ((argb ushr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch(16) + 0.7152 * ch(8) + 0.0722 * ch(0)
    }

    /** WCAG contrast ratio, 1..21. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(c: Int, shift: Int) = (c ushr shift) and 0xFF
        fun lerp(shift: Int) = (ch(a, shift) + (ch(b, shift) - ch(a, shift)) * t + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (lerp(16) shl 16) or (lerp(8) shl 8) or lerp(0)
    }
}
