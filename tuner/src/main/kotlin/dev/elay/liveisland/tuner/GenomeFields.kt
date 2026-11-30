package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.seed.EyeStyle
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.GenomeRanges
import dev.elay.liveisland.core.seed.HighlightStyle
import dev.elay.liveisland.core.seed.Palette
import dev.elay.liveisland.core.seed.Palettes
import dev.elay.liveisland.core.seed.Temperament

/** One numeric [Genome] field the tuner can override. [range] is the seeded (clamped) range from [GenomeRanges]. */
class NumberField(
    val label: String,
    val range: ClosedFloatingPointRange<Float>,
    val isInt: Boolean,
    val get: (Genome) -> Float,
    val set: (Genome, Float) -> Genome,
    /** Values outside this make no sense at all (e.g. curiosity is 0..1), so the slider stops there. */
    hard: ClosedFloatingPointRange<Float> = Float.NEGATIVE_INFINITY..Float.POSITIVE_INFINITY,
) {
    private val halfSpan = (range.endInclusive - range.start) * 0.5f

    /** Sliders go half a range past each end, so you can explore outside what seeds produce (shown in orange). */
    val min: Float = (range.start - halfSpan).coerceIn(hard)
    val max: Float = (range.endInclusive + halfSpan).coerceIn(hard)

    fun inSeedRange(v: Float) = v in range
}

object GenomeFields {
    private fun temp(g: Genome, f: (Temperament) -> Temperament) = g.copy(temperament = f(g.temperament))

    val NUMBERS: List<NumberField> = listOf(
        NumberField("crownHeight", GenomeRanges.CROWN_HEIGHT, false, { it.crownHeight }, { g, v -> g.copy(crownHeight = v) }, hard = 1.2f..4f),
        NumberField("chinDepth", GenomeRanges.CHIN_DEPTH, false, { it.chinDepth }, { g, v -> g.copy(chinDepth = v) }, hard = 0.1f..3f),
        NumberField("ballWidth", GenomeRanges.BALL_WIDTH, false, { it.ballWidth }, { g, v -> g.copy(ballWidth = v) }, hard = 0.5f..2f),
        NumberField("hairLength", GenomeRanges.HAIR_LENGTH, false, { it.hairLength }, { g, v -> g.copy(hairLength = v) }, hard = 0.05f..2f),
        NumberField("hairDensity", GenomeRanges.HAIR_DENSITY, false, { it.hairDensity }, { g, v -> g.copy(hairDensity = v) }, hard = 0f..1.5f),
        NumberField("hairCurl", GenomeRanges.HAIR_CURL, false, { it.hairCurl }, { g, v -> g.copy(hairCurl = v) }, hard = 0f..1.5f),
        NumberField("hairFrizz", GenomeRanges.HAIR_FRIZZ, false, { it.hairFrizz }, { g, v -> g.copy(hairFrizz = v) }, hard = 0f..1.5f),
        NumberField("eyeSize", GenomeRanges.EYE_SIZE, false, { it.eyeSize }, { g, v -> g.copy(eyeSize = v) }, hard = 0.1f..1.5f),
        NumberField("eyeDistance", GenomeRanges.EYE_DISTANCE, false, { it.eyeDistance }, { g, v -> g.copy(eyeDistance = v) }, hard = 1f..4f),
        NumberField("eyeAngle", GenomeRanges.EYE_ANGLE, false, { it.eyeAngle }, { g, v -> g.copy(eyeAngle = v) }, hard = 0f..90f),
        NumberField("pupilSize", GenomeRanges.PUPIL_SIZE, false, { it.pupilSize }, { g, v -> g.copy(pupilSize = v) }, hard = 0.1f..0.95f),
        NumberField("armLength", GenomeRanges.ARM_LENGTH, false, { it.armLength }, { g, v -> g.copy(armLength = v) }, hard = 0.2f..3f),
        NumberField("armThickness", GenomeRanges.ARM_THICKNESS, false, { it.armThickness }, { g, v -> g.copy(armThickness = v) }, hard = 0.01f..0.5f),
        NumberField("handSize", GenomeRanges.HAND_SIZE, false, { it.handSize }, { g, v -> g.copy(handSize = v) }, hard = 0.02f..0.6f),
        NumberField("armAngle", GenomeRanges.ARM_ANGLE, false, { it.armAngle }, { g, v -> g.copy(armAngle = v) }, hard = 0f..170f),
        NumberField("stiffness", GenomeRanges.STIFFNESS, false, { it.temperament.stiffness }, { g, v -> temp(g) { it.copy(stiffness = v) } }),
        NumberField("damping", GenomeRanges.DAMPING, false, { it.temperament.damping }, { g, v -> temp(g) { it.copy(damping = v.coerceAtLeast(0.02f)) } }),
        NumberField("blinkMeanSec", GenomeRanges.BLINK_MEAN_SEC, false, { it.temperament.blinkMeanSec }, { g, v -> temp(g) { it.copy(blinkMeanSec = v.coerceAtLeast(0.3f)) } }),
        NumberField("saccadeRate", GenomeRanges.SACCADE_RATE, false, { it.temperament.saccadeRate }, { g, v -> temp(g) { it.copy(saccadeRate = v.coerceAtLeast(0f)) } }),
        NumberField("curiosity", GenomeRanges.CURIOSITY, false, { it.temperament.curiosity }, { g, v -> temp(g) { it.copy(curiosity = v) } }, hard = 0f..1f),
    )

    /** A Kotlin `Genome(...)` literal that rebuilds [g] exactly (paste into a test or Genome.DEFAULT). */
    fun kotlinLiteral(g: Genome): String = buildString {
        appendLine("Genome(")
        appendLine("    seed = ${g.seed}L,")
        appendLine("    crownHeight = ${f(g.crownHeight)},")
        appendLine("    chinDepth = ${f(g.chinDepth)},")
        appendLine("    ballWidth = ${f(g.ballWidth)},")
        appendLine("    hairLength = ${f(g.hairLength)},")
        appendLine("    hairDensity = ${f(g.hairDensity)},")
        appendLine("    hairCurl = ${f(g.hairCurl)},")
        appendLine("    hairFrizz = ${f(g.hairFrizz)},")
        appendLine("    eyeSize = ${f(g.eyeSize)},")
        appendLine("    eyeDistance = ${f(g.eyeDistance)},")
        appendLine("    eyeAngle = ${f(g.eyeAngle)},")
        appendLine("    pupilSize = ${f(g.pupilSize)},")
        appendLine("    highlight = HighlightStyle.${g.highlight.name},")
        appendLine("    armLength = ${f(g.armLength)},")
        appendLine("    armThickness = ${f(g.armThickness)},")
        appendLine("    handSize = ${f(g.handSize)},")
        appendLine("    armAngle = ${f(g.armAngle)},")
        appendLine("    palette = ${paletteLiteral(g.palette)},")
        val t = g.temperament
        appendLine(
            "    temperament = Temperament(stiffness = ${f(t.stiffness)}, damping = ${f(t.damping)}, " +
                "blinkMeanSec = ${f(t.blinkMeanSec)}, saccadeRate = ${f(t.saccadeRate)}, curiosity = ${f(t.curiosity)}),",
        )
        appendLine("    eyeStyle = EyeStyle.${g.eyeStyle.name},")
        append(")")
    }

    private fun paletteLiteral(p: Palette): String {
        val named = Palettes.ALL.firstOrNull { it == p }
        if (named != null) return "Palettes.${named.name.uppercase()}"
        fun c(v: Int) = "0x%08X.toInt()".format(v)
        return "Palette(\"${p.name}\", hair = ${c(p.hair)}, tip = ${c(p.tip)}, eyeWhite = ${c(p.eyeWhite)}, " +
            "pupil = ${c(p.pupil)}, highlight = ${c(p.highlight)})"
    }

    /** Float.toString round-trips exactly. */
    private fun f(v: Float) = "${v}f"

    val HIGHLIGHTS = HighlightStyle.entries
    val EYE_STYLES = EyeStyle.entries
}
