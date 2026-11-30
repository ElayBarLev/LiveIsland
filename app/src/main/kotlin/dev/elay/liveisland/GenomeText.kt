package dev.elay.liveisland

import dev.elay.liveisland.core.seed.Genome
import java.util.Locale

/** One line describing a genome, for the rejects file and the lab readout. */
fun Genome.describe(): String = "seed=$seed palette=${palette.name} highlight=$highlight eyes=$eyeStyle " +
    ("crown=%.2f chin=%.2f width=%.2f hair=%.2f dens=%.2f curl=%.2f frizz=%.2f eye=%.2f dist=%.2f angle=%.0f " +
        "pupil=%.2f arm=%.2f thick=%.3f hand=%.2f armAngle=%.0f").format(
        Locale.ROOT, crownHeight, chinDepth, ballWidth, hairLength, hairDensity, hairCurl, hairFrizz,
        eyeSize, eyeDistance, eyeAngle, pupilSize, armLength, armThickness, handSize, armAngle,
    )
