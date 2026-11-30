package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.seed.Appendage
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.GenomeRanges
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
        NumberField("bodyAspect", GenomeRanges.BODY_ASPECT, false, { it.bodyAspect }, { g, v -> g.copy(bodyAspect = v) }),
        NumberField("eyeSize", GenomeRanges.EYE_SIZE, false, { it.eyeSize }, { g, v -> g.copy(eyeSize = v) }),
        NumberField("eyeSpacing", GenomeRanges.EYE_SPACING, false, { it.eyeSpacing }, { g, v -> g.copy(eyeSpacing = v) }),
        NumberField("eyeLine", GenomeRanges.EYE_LINE, false, { it.eyeLine }, { g, v -> g.copy(eyeLine = v) }),
        NumberField("furLength", GenomeRanges.FUR_LENGTH, false, { it.furLength }, { g, v -> g.copy(furLength = v) }, hard = 0.005f..1f),
        NumberField(
            "tuftCount",
            GenomeRanges.TUFT_COUNT.first.toFloat()..GenomeRanges.TUFT_COUNT.last.toFloat(),
            true, { it.tuftCount.toFloat() }, { g, v -> g.copy(tuftCount = Math.round(v).coerceAtLeast(1)) },
        ),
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
        appendLine("    bodyAspect = ${f(g.bodyAspect)},")
        appendLine("    eyeSize = ${f(g.eyeSize)},")
        appendLine("    eyeSpacing = ${f(g.eyeSpacing)},")
        appendLine("    eyeLine = ${f(g.eyeLine)},")
        appendLine("    furLength = ${f(g.furLength)},")
        appendLine("    tuftCount = ${g.tuftCount},")
        appendLine("    appendage = Appendage.${g.appendage.name},")
        appendLine("    feet = ${g.feet},")
        appendLine("    palette = ${paletteLiteral(g.palette)},")
        val t = g.temperament
        appendLine(
            "    temperament = Temperament(stiffness = ${f(t.stiffness)}, damping = ${f(t.damping)}, " +
                "blinkMeanSec = ${f(t.blinkMeanSec)}, saccadeRate = ${f(t.saccadeRate)}, curiosity = ${f(t.curiosity)}),",
        )
        append(")")
    }

    private fun paletteLiteral(p: Palette): String {
        val named = Palettes.ALL.firstOrNull { it == p }
        if (named != null) return "Palettes.${named.name.uppercase()}"
        fun c(v: Int) = "0x%08X.toInt()".format(v)
        return "Palette(\"${p.name}\", body = ${c(p.body)}, tip = ${c(p.tip)}, eye = ${c(p.eye)}, eyeHighlight = ${c(p.eyeHighlight)})"
    }

    /** Float.toString round-trips exactly. */
    private fun f(v: Float) = "${v}f"

    val APPENDAGES = Appendage.entries
}
