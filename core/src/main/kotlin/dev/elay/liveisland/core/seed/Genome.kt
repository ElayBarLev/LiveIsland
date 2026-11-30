package dev.elay.liveisland.core.seed

/**
 * Everything that makes one creature look and move like itself, derived from a single seed.
 * Ranges follow docs/research/02 § "A seed maps into a clamped, curated parameter space":
 * every value is pushed toward cute but clamped so no seed comes out uncanny.
 * Lengths are fractions of the body width unless noted.
 */
data class Genome(
    val seed: Long,
    /** Body width : height, 0.85–1.1. */
    val bodyAspect: Float,
    /** Eye size, 0.18–0.28 × body width. */
    val eyeSize: Float,
    /** Distance between eye centres, 0.45–0.65 × body width. */
    val eyeSpacing: Float,
    /** Eye line from the top, 0.50–0.60 of body height. */
    val eyeLine: Float,
    /** Fur length, 0.04–0.10 × body radius. */
    val furLength: Float,
    /** Tufts around the rim, 12–24. */
    val tuftCount: Int,
    val appendage: Appendage,
    /** 0 or 2 foot nubs. */
    val feet: Int,
    val palette: Palette,
    val temperament: Temperament,
) {
    companion object {
        /** A fixed, mid-range creature for tests and the lab. M1 adds `from(seed)`. */
        val DEFAULT = Genome(
            seed = 0L,
            bodyAspect = 1.0f,
            eyeSize = 0.22f,
            eyeSpacing = 0.55f,
            eyeLine = 0.55f,
            furLength = 0.07f,
            tuftCount = 18,
            appendage = Appendage.ROUND_EARS,
            feet = 2,
            palette = Palette("cream", body = 0xFFF2E6D0.toInt(), tip = 0xFFFFF8EC.toInt(), eye = 0xFF2A2230.toInt(), eyeHighlight = 0xFFFFFFFF.toInt()),
            temperament = Temperament(stiffness = 180f, damping = 0.45f, blinkMeanSec = 4f, saccadeRate = 0.4f, curiosity = 0.5f),
        )
    }
}

enum class Appendage { NONE, ROUND_EARS, SOFT_POINTY_EARS, ANTENNA, TINY_HORNS }

/** Colours as 0xAARRGGBB. Curated list only; random RGB makes ugly seeds. */
data class Palette(
    val name: String,
    val body: Int,
    /** Fur tips. Lighter than the body for dark palettes so they stay visible next to the black cutout. */
    val tip: Int,
    val eye: Int,
    val eyeHighlight: Int,
)

/** Personality through timing. */
data class Temperament(
    /** Body spring stiffness (jiggle). */
    val stiffness: Float,
    /** Body spring damping ratio, < 1 = bouncy. */
    val damping: Float,
    /** Mean seconds between blinks, 3–5. */
    val blinkMeanSec: Float,
    /** Gaze shifts per second while idle. */
    val saccadeRate: Float,
    /** 0–1, how readily it turns Curious. */
    val curiosity: Float,
)
