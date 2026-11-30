package dev.elay.liveisland

import dev.elay.liveisland.core.seed.Genome
import java.util.Locale

/** One line describing a genome, for the rejects file and the lab readout. */
fun Genome.describe(): String = "seed=$seed palette=${palette.name} appendage=$appendage feet=$feet " +
    "aspect=%.2f eye=%.2f spacing=%.2f line=%.2f fur=%.3f tufts=$tuftCount".format(
        Locale.ROOT, bodyAspect, eyeSize, eyeSpacing, eyeLine, furLength,
    )
