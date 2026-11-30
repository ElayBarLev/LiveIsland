package dev.elay.liveisland.core.seed

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The curated palette list: mostly soot, charcoal, ash and warm browns (the hair ball should look like it came out of
 * the camera hole), plus a couple of rare light coats. Random RGB makes ugly seeds, so seeds only ever pick from here.
 *
 * Every palette's eyes contrast with its hair (WCAG ratio ≥ 4.5 for the eye disc, checked in tests). Dark coats get
 * light eye whites with a dark pupil and lighter hair tips, so a soot ball next to the black cutout still reads on a
 * dark wallpaper ([applyLightTipRule]). Light coats get dark bead eyes instead.
 */
object Palettes {
    /** Hair luminance below this counts as "dark" for the light-tip rule (≈ #3a3a3a). */
    const val DARK_HAIR_LUMINANCE = 0.045

    /** A dark coat's tips must be at least this bright (≈ #555555, the low end of research/02's #555–#777). */
    const val MIN_DARK_TIP_LUMINANCE = 0.09

    private const val WHITE = 0xFFFFFFFF.toInt()

    val SOOT = Palette("soot", hair = 0xFF141416.toInt(), tip = 0xFF60606A.toInt(), eyeWhite = 0xFFFFFFFF.toInt(), pupil = 0xFF121016.toInt(), highlight = WHITE)
    val CHARCOAL = Palette("charcoal", hair = 0xFF222227.toInt(), tip = 0xFF76767F.toInt(), eyeWhite = 0xFFFBF7EE.toInt(), pupil = 0xFF16141A.toInt(), highlight = WHITE)
    val ASH = Palette("ash", hair = 0xFF33323A.toInt(), tip = 0xFF8E8C98.toInt(), eyeWhite = 0xFFFFFFFF.toInt(), pupil = 0xFF1A1820.toInt(), highlight = WHITE)
    val EMBER = Palette("ember", hair = 0xFF2B1F1A.toInt(), tip = 0xFF8C6B58.toInt(), eyeWhite = 0xFFFFF6E6.toInt(), pupil = 0xFF24150F.toInt(), highlight = WHITE)
    val COCOA = Palette("cocoa", hair = 0xFF46322A.toInt(), tip = 0xFFA4846E.toInt(), eyeWhite = 0xFFFFF4E2.toInt(), pupil = 0xFF1E120C.toInt(), highlight = WHITE)
    val DUSK = Palette("dusk", hair = 0xFF1B1F2D.toInt(), tip = 0xFF67718C.toInt(), eyeWhite = 0xFFF4F6FF.toInt(), pupil = 0xFF10142A.toInt(), highlight = WHITE)
    val FOG = Palette("fog", hair = 0xFF9A9CA4.toInt(), tip = 0xFFDCDEE4.toInt(), eyeWhite = 0xFF23252B.toInt(), pupil = 0xFF0B0C0F.toInt(), highlight = WHITE)
    val OAT = Palette("oat", hair = 0xFFCDBEA3.toInt(), tip = 0xFFF5EEE0.toInt(), eyeWhite = 0xFF2A2230.toInt(), pupil = 0xFF0E0B12.toInt(), highlight = WHITE)

    /** Palette and relative pick weight. Soot is the "lives in the camera" look, so it's the commonest. */
    val WEIGHTED: List<Pair<Palette, Int>> = listOf(
        SOOT to 6, CHARCOAL to 4, ASH to 2, EMBER to 3, COCOA to 2, DUSK to 2, FOG to 1, OAT to 1,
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

    fun isDark(p: Palette) = luminance(p.hair) < DARK_HAIR_LUMINANCE

    /** Light eye whites with a dark pupil (dark coats), as opposed to dark bead eyes (light coats). */
    fun hasLightEyes(p: Palette) = luminance(p.eyeWhite) > 0.5

    /** Dark coats get tips at least [MIN_DARK_TIP_LUMINANCE] bright; light palettes pass through unchanged. */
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
