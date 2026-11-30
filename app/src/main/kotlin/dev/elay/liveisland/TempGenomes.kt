package dev.elay.liveisland

import dev.elay.liveisland.core.seed.Appendage
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.Palette
import java.util.Random

/**
 * TEMPORARY stand-in for `Genome.from(seed)`, which M1 adds to :core. The integrator should delete this file and
 * replace every `TempGenomes.from(seed)` call with `Genome.from(seed)`.
 *
 * It varies [Genome.DEFAULT] inside the clamped ranges from docs/research/02 using java.util.Random, which is not
 * the stable PRNG M1 will ship, so seeds here won't match the final creatures.
 */
object TempGenomes {

    private val PALETTES = listOf(
        // Dark palettes get light fur tips and light eyes (the renderer adds pupils to light eyes).
        Palette("soot", body = 0xFF1E1D22.toInt(), tip = 0xFF6C6A72.toInt(), eye = 0xFFF3EFE6.toInt(), eyeHighlight = 0xFFFFFFFF.toInt()),
        Palette("charcoal", body = 0xFF3A3940.toInt(), tip = 0xFF85838C.toInt(), eye = 0xFFF3EFE6.toInt(), eyeHighlight = 0xFFFFFFFF.toInt()),
        Genome.DEFAULT.palette, // cream
        Palette("mint", body = 0xFFBDE6D2.toInt(), tip = 0xFFE8FAF1.toInt(), eye = 0xFF22313A.toInt(), eyeHighlight = 0xFFFFFFFF.toInt()),
        Palette("peach", body = 0xFFF6C4A6.toInt(), tip = 0xFFFFE7D8.toInt(), eye = 0xFF3A2420.toInt(), eyeHighlight = 0xFFFFFFFF.toInt()),
        Palette("lilac", body = 0xFFCDB9EC.toInt(), tip = 0xFFEFE6FC.toInt(), eye = 0xFF2A2140.toInt(), eyeHighlight = 0xFFFFFFFF.toInt()),
        Palette("sky", body = 0xFFB0D4F2.toInt(), tip = 0xFFE4F1FC.toInt(), eye = 0xFF1E2A3A.toInt(), eyeHighlight = 0xFFFFFFFF.toInt()),
        Palette("butter", body = 0xFFF4DE96.toInt(), tip = 0xFFFFF6D4.toInt(), eye = 0xFF3A3020.toInt(), eyeHighlight = 0xFFFFFFFF.toInt()),
    )

    fun from(seed: Long): Genome {
        val r = Random(seed * 0x9E3779B97F4A7C15uL.toLong() + 0x2545F491L)
        fun range(lo: Float, hi: Float) = lo + r.nextFloat() * (hi - lo)
        val d = Genome.DEFAULT
        return d.copy(
            seed = seed,
            bodyAspect = range(0.85f, 1.1f),
            eyeSize = range(0.18f, 0.28f),
            eyeSpacing = range(0.45f, 0.65f),
            eyeLine = range(0.50f, 0.60f),
            furLength = range(0.04f, 0.10f),
            tuftCount = 12 + r.nextInt(13),
            appendage = Appendage.entries[r.nextInt(Appendage.entries.size)],
            feet = if (r.nextBoolean()) 2 else 0,
            palette = PALETTES[r.nextInt(PALETTES.size)],
            temperament = d.temperament.copy(
                stiffness = range(120f, 260f),
                damping = range(0.3f, 0.7f),
                blinkMeanSec = range(3f, 5f),
                saccadeRate = range(0.2f, 0.7f),
                curiosity = r.nextFloat(),
            ),
        )
    }

    /** One line for the rejects file and the lab readout. */
    fun describe(g: Genome) = "seed=${g.seed} palette=${g.palette.name} appendage=${g.appendage} feet=${g.feet} " +
        "aspect=%.2f eye=%.2f spacing=%.2f line=%.2f fur=%.3f tufts=${g.tuftCount}".format(
            java.util.Locale.ROOT, g.bodyAspect, g.eyeSize, g.eyeSpacing, g.eyeLine, g.furLength,
        )
}
