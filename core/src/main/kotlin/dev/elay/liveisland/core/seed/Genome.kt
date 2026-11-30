package dev.elay.liveisland.core.seed

/**
 * Everything that makes one creature look and move like itself, derived from a single seed.
 *
 * The creature has no visible body: the camera hole *is* its body, wrapped in a ball of hair, with two eyes in the
 * hair below the hole and two tiny arms poking out of the sides. Lengths are in **hole radii** (the unit of body
 * space, see `Creature`), so the creature scales with the calibrated cutout. Angles are in degrees.
 *
 * Ranges are clamped so every seed comes out cute (docs/research/02 § "A seed maps into a clamped, curated parameter
 * space": push toward the baby schema, cap it before it gets uncanny), and they are chosen so that every combination
 * fits: the eyes clear the hole and each other, and the ball is sized from the eyes (`Anatomy`), so no seed needs a
 * cross-field fix-up here.
 */
data class Genome(
    val seed: Long,
    /** Hole centre to the top of the hair ball, 1.9–2.5. */
    val crownHeight: Float,
    /** Hair below the bottom of the eyes, 0.55–0.95. */
    val chinDepth: Float,
    /** Ball width : height, 0.95–1.1 (the ball widens further if the eyes need room, see `Anatomy`). */
    val ballWidth: Float,
    /** Free length of the outer guide strands, 0.45–0.85. */
    val hairLength: Float,
    /** How solid the hair fringe is, 0.55–1 (low = wispy, see-through tips). */
    val hairDensity: Float,
    /** 0 = straight, 1 = wavy locks. 0–0.85. */
    val hairCurl: Float,
    /** Length and direction scatter of the hair, 0.1–0.9. */
    val hairFrizz: Float,
    /** Eye radius, 0.46–0.62. */
    val eyeSize: Float,
    /** Hole centre to each eye centre, 1.8–2.25. */
    val eyeDistance: Float,
    /** Eye centres sit this far off straight-down, either side of the hole, 26–44°. */
    val eyeAngle: Float,
    /** Pupil radius as a fraction of the eye radius, 0.5–0.68. */
    val pupilSize: Float,
    val highlight: HighlightStyle,
    /** Shoulder to hand at full stretch, 1.35–1.8 (about half of it is buried in the hair). */
    val armLength: Float,
    /** Arm stroke width, 0.12–0.16. */
    val armThickness: Float,
    /** Hand radius, 0.18–0.23. */
    val handSize: Float,
    /** Shoulders sit this far off straight-down, measured from the ball centre, 54–72°. */
    val armAngle: Float,
    val palette: Palette,
    val temperament: Temperament,
    /**
     * How the eyes are drawn. Not drawn from the seed yet: every seed gets [EyeStyle.DEFAULT] until a style is
     * picked from the comparison sheets (docs/research/eyes.md). When seeds start choosing, append the draw at the
     * end of [from] so existing creatures keep their other traits.
     */
    val eyeStyle: EyeStyle = EyeStyle.DEFAULT,
) {
    /** Every value pulled back into [GenomeRanges] (a hand-built or decoded genome can't come out uncanny). */
    fun clamped(): Genome = copy(
        crownHeight = crownHeight.coerceIn(GenomeRanges.CROWN_HEIGHT),
        chinDepth = chinDepth.coerceIn(GenomeRanges.CHIN_DEPTH),
        ballWidth = ballWidth.coerceIn(GenomeRanges.BALL_WIDTH),
        hairLength = hairLength.coerceIn(GenomeRanges.HAIR_LENGTH),
        hairDensity = hairDensity.coerceIn(GenomeRanges.HAIR_DENSITY),
        hairCurl = hairCurl.coerceIn(GenomeRanges.HAIR_CURL),
        hairFrizz = hairFrizz.coerceIn(GenomeRanges.HAIR_FRIZZ),
        eyeSize = eyeSize.coerceIn(GenomeRanges.EYE_SIZE),
        eyeDistance = eyeDistance.coerceIn(GenomeRanges.EYE_DISTANCE),
        eyeAngle = eyeAngle.coerceIn(GenomeRanges.EYE_ANGLE),
        pupilSize = pupilSize.coerceIn(GenomeRanges.PUPIL_SIZE),
        armLength = armLength.coerceIn(GenomeRanges.ARM_LENGTH),
        armThickness = armThickness.coerceIn(GenomeRanges.ARM_THICKNESS),
        handSize = handSize.coerceIn(GenomeRanges.HAND_SIZE),
        armAngle = armAngle.coerceIn(GenomeRanges.ARM_ANGLE),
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
            fun c(range: ClosedFloatingPointRange<Float>) = r.centred(range.start, range.endInclusive)
            fun u(range: ClosedFloatingPointRange<Float>) = r.range(range.start, range.endInclusive)
            return Genome(
                seed = seed,
                crownHeight = c(GenomeRanges.CROWN_HEIGHT),
                chinDepth = c(GenomeRanges.CHIN_DEPTH),
                ballWidth = c(GenomeRanges.BALL_WIDTH),
                hairLength = c(GenomeRanges.HAIR_LENGTH),
                hairDensity = u(GenomeRanges.HAIR_DENSITY),
                hairCurl = u(GenomeRanges.HAIR_CURL),
                hairFrizz = c(GenomeRanges.HAIR_FRIZZ),
                eyeSize = c(GenomeRanges.EYE_SIZE),
                eyeDistance = c(GenomeRanges.EYE_DISTANCE),
                eyeAngle = c(GenomeRanges.EYE_ANGLE),
                pupilSize = c(GenomeRanges.PUPIL_SIZE),
                highlight = pickHighlight(r),
                armLength = c(GenomeRanges.ARM_LENGTH),
                armThickness = c(GenomeRanges.ARM_THICKNESS),
                handSize = c(GenomeRanges.HAND_SIZE),
                armAngle = c(GenomeRanges.ARM_ANGLE),
                palette = Palettes.pick(r),
                temperament = Temperament(
                    stiffness = c(GenomeRanges.STIFFNESS),
                    damping = c(GenomeRanges.DAMPING),
                    blinkMeanSec = u(GenomeRanges.BLINK_MEAN_SEC),
                    saccadeRate = c(GenomeRanges.SACCADE_RATE),
                    curiosity = u(GenomeRanges.CURIOSITY),
                ),
                eyeStyle = EyeStyle.DEFAULT,
            ).clamped()
        }

        private fun pickHighlight(r: SplitMix64): HighlightStyle {
            val x = r.nextInt(10)
            return when {
                x < 5 -> HighlightStyle.CLASSIC
                x < 8 -> HighlightStyle.SPARKLE
                else -> HighlightStyle.TWIN
            }
        }

        /** A fixed, mid-range soot creature for tests and the lab. */
        val DEFAULT = Genome(
            seed = 0L,
            crownHeight = 2.2f,
            chinDepth = 0.75f,
            ballWidth = 1.02f,
            hairLength = 0.65f,
            hairDensity = 0.8f,
            hairCurl = 0.35f,
            hairFrizz = 0.5f,
            eyeSize = 0.54f,
            eyeDistance = 2.0f,
            eyeAngle = 34f,
            pupilSize = 0.6f,
            highlight = HighlightStyle.CLASSIC,
            armLength = 1.55f,
            armThickness = 0.14f,
            handSize = 0.2f,
            armAngle = 63f,
            palette = Palettes.SOOT,
            temperament = Temperament(stiffness = 180f, damping = 0.45f, blinkMeanSec = 4f, saccadeRate = 0.4f, curiosity = 0.5f),
        )
    }
}

/**
 * The eye designs being compared (docs/research/eyes.md). Each one draws the whole face vector (blink, gaze, squint,
 * lid angle, happy crescents, eye scale) in its own idiom; `EyePainter` in :paint draws them.
 */
enum class EyeStyle {
    /** White disc, big dark pupil with a lighter iris crescent, glints per [HighlightStyle]. The original look. */
    CLASSIC,
    /** Big round white eyes with a small dark pupil that roams far; one tiny glint. */
    PIP,
    /** Glowing rounded-rect "screen" eyes with no pupil; the whole eye moves, squashes and gets cut by the lids. */
    SCREEN,
    /** Tall glossy eyes: a big two-tone iris, a dark lash line and large highlights. */
    GLOSSY,
    /** Tall white jelly-bean eyes with a tall pupil. */
    TALL,
    /** Ink marks: short vertical bars, with floating brows for worried and annoyed and ^ ^ / − − strokes. */
    LINE,
    /** No white: a big gold/green iris in a dark rim; the pupil dilates (curious, happy) and contracts (surprised). */
    OWL,
    ;

    companion object {
        /** What every seed gets until Elay picks. */
        val DEFAULT = CLASSIC
    }
}

/** Where the glints sit on the pupil. */
enum class HighlightStyle {
    /** One big glint upper-left, one small lower-right. */
    CLASSIC,
    /** CLASSIC plus a tiny third dot: extra sparkly. */
    SPARKLE,
    /** Two medium glints side by side. */
    TWIN,
}

/**
 * Colours as 0xAARRGGBB. Curated list only; random RGB makes ugly seeds.
 * [eyeWhite] is the big eye disc and [pupil] the dot inside it. Dark-haired palettes have light eye whites; the rare
 * light-haired ones have dark "bead" eyes (eyeWhite dark too), so the eye always contrasts with the hair.
 */
data class Palette(
    val name: String,
    val hair: Int,
    /** Hair tips. Lighter than the hair for dark palettes so the ball reads on a dark wallpaper. */
    val tip: Int,
    val eyeWhite: Int,
    val pupil: Int,
    val highlight: Int,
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

/**
 * The clamped parameter space, in hole radii and degrees. Tightened with the tuner's gallery: every combination of
 * extremes still has the eyes clear of the hole (eyeDistance − eyeSize ≥ 1.18) and of each other
 * (2·eyeDistance·sin(eyeAngle) − 2·eyeSize ≥ 0.33).
 */
object GenomeRanges {
    val CROWN_HEIGHT = 1.9f..2.5f
    val CHIN_DEPTH = 0.55f..0.95f
    val BALL_WIDTH = 0.95f..1.1f
    val HAIR_LENGTH = 0.45f..0.85f
    val HAIR_DENSITY = 0.55f..1f
    val HAIR_CURL = 0f..0.85f
    val HAIR_FRIZZ = 0.1f..0.9f
    val EYE_SIZE = 0.46f..0.62f
    val EYE_DISTANCE = 1.8f..2.25f
    val EYE_ANGLE = 26f..44f
    val PUPIL_SIZE = 0.5f..0.68f
    val ARM_LENGTH = 1.35f..1.8f
    val ARM_THICKNESS = 0.12f..0.16f
    val HAND_SIZE = 0.18f..0.23f
    val ARM_ANGLE = 54f..72f
    /** Body jiggle spring, 1/s². √180 ≈ 13 rad/s ≈ 2 Hz wobble. */
    val STIFFNESS = 120f..260f
    /** Body jiggle damping ratio; < 1 bounces. */
    val DAMPING = 0.3f..0.6f
    val BLINK_MEAN_SEC = 3f..5f
    val SACCADE_RATE = 0.25f..0.7f
    val CURIOSITY = 0f..1f
}
