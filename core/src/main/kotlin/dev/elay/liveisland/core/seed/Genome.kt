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
    /** Every value pulled back into [GenomeRanges] (a hand-built or decoded genome can't come out uncanny). */
    fun clamped(): Genome = copy(
        bodyAspect = bodyAspect.coerceIn(GenomeRanges.BODY_ASPECT),
        eyeSize = eyeSize.coerceIn(GenomeRanges.EYE_SIZE),
        eyeSpacing = eyeSpacing.coerceIn(GenomeRanges.EYE_SPACING),
        eyeLine = eyeLine.coerceIn(GenomeRanges.EYE_LINE),
        furLength = furLength.coerceIn(GenomeRanges.FUR_LENGTH),
        tuftCount = tuftCount.coerceIn(GenomeRanges.TUFT_COUNT),
        feet = if (feet >= 1) 2 else 0,
        palette = Palettes.applyLightTipRule(palette),
        temperament = temperament.clamped(),
    )

    companion object {
        /**
         * The creature for [seed]. Deterministic across JVMs and releases (own [SplitMix64], fixed draw order).
         * Draw order is part of the format: append new parameters at the end, never reorder, or every
         * existing user's creature changes.
         */
        fun from(seed: Long): Genome {
            val r = SplitMix64(seed)
            return Genome(
                seed = seed,
                bodyAspect = r.centred(GenomeRanges.BODY_ASPECT.start, GenomeRanges.BODY_ASPECT.endInclusive),
                eyeSize = r.centred(GenomeRanges.EYE_SIZE.start, GenomeRanges.EYE_SIZE.endInclusive),
                eyeSpacing = r.centred(GenomeRanges.EYE_SPACING.start, GenomeRanges.EYE_SPACING.endInclusive),
                eyeLine = r.range(GenomeRanges.EYE_LINE.start, GenomeRanges.EYE_LINE.endInclusive),
                furLength = r.centred(GenomeRanges.FUR_LENGTH.start, GenomeRanges.FUR_LENGTH.endInclusive),
                tuftCount = GenomeRanges.TUFT_COUNT.first + r.nextInt(GenomeRanges.TUFT_COUNT.last - GenomeRanges.TUFT_COUNT.first + 1),
                appendage = pickAppendage(r),
                feet = if (r.chance(0.65f)) 2 else 0,
                palette = Palettes.pick(r),
                temperament = Temperament(
                    stiffness = r.centred(GenomeRanges.STIFFNESS.start, GenomeRanges.STIFFNESS.endInclusive),
                    damping = r.centred(GenomeRanges.DAMPING.start, GenomeRanges.DAMPING.endInclusive),
                    blinkMeanSec = r.range(GenomeRanges.BLINK_MEAN_SEC.start, GenomeRanges.BLINK_MEAN_SEC.endInclusive),
                    saccadeRate = r.centred(GenomeRanges.SACCADE_RATE.start, GenomeRanges.SACCADE_RATE.endInclusive),
                    curiosity = r.range(GenomeRanges.CURIOSITY.start, GenomeRanges.CURIOSITY.endInclusive),
                ),
            ).clamped()
        }

        private fun pickAppendage(r: SplitMix64): Appendage {
            // Ears are the friendliest silhouettes, horns the least, so they're weighted that way.
            val x = r.nextInt(20)
            return when {
                x < 3 -> Appendage.NONE
                x < 10 -> Appendage.ROUND_EARS
                x < 15 -> Appendage.SOFT_POINTY_EARS
                x < 18 -> Appendage.ANTENNA
                else -> Appendage.TINY_HORNS
            }
        }

        /** A fixed, mid-range creature for tests and the lab. */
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
) {
    fun clamped() = Temperament(
        stiffness = stiffness.coerceIn(GenomeRanges.STIFFNESS),
        damping = damping.coerceIn(GenomeRanges.DAMPING),
        blinkMeanSec = blinkMeanSec.coerceIn(GenomeRanges.BLINK_MEAN_SEC),
        saccadeRate = saccadeRate.coerceIn(GenomeRanges.SACCADE_RATE),
        curiosity = curiosity.coerceIn(GenomeRanges.CURIOSITY),
    )
}

/** The clamped parameter space from docs/research/02. Temperament ranges are judgement calls (see the table there). */
object GenomeRanges {
    val BODY_ASPECT = 0.85f..1.1f
    val EYE_SIZE = 0.18f..0.28f
    val EYE_SPACING = 0.45f..0.65f
    val EYE_LINE = 0.50f..0.60f
    val FUR_LENGTH = 0.04f..0.10f
    val TUFT_COUNT = 12..24
    /** Body jiggle spring, 1/s². √180 ≈ 13 rad/s ≈ 2 Hz wobble. */
    val STIFFNESS = 120f..260f
    /** Body jiggle damping ratio; < 1 bounces. */
    val DAMPING = 0.3f..0.6f
    val BLINK_MEAN_SEC = 3f..5f
    val SACCADE_RATE = 0.25f..0.7f
    val CURIOSITY = 0f..1f
}
