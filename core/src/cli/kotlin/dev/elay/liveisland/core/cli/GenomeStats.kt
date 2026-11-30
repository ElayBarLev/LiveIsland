package dev.elay.liveisland.core.cli

import dev.elay.liveisland.core.seed.Genome

/**
 * `./gradlew :core:genomeStats -Pfrom=0 -Pcount=10000`: min / max / mean of every genome parameter over a seed
 * range, plus palette and highlight-style frequencies. Use it to check a range change before rendering a gallery.
 */
fun main(args: Array<String>) {
    val from = args.getOrNull(0)?.toLongOrNull() ?: 0L
    val count = (args.getOrNull(1)?.toIntOrNull() ?: 10_000).coerceAtLeast(1)

    class Stat(val name: String) {
        var min = Double.POSITIVE_INFINITY
        var max = Double.NEGATIVE_INFINITY
        var sum = 0.0
        fun add(v: Number) {
            val d = v.toDouble()
            if (d < min) min = d
            if (d > max) max = d
            sum += d
        }
    }

    val getters: List<Pair<String, (Genome) -> Number>> = listOf(
        "crownHeight" to { g -> g.crownHeight },
        "chinDepth" to { g -> g.chinDepth },
        "ballWidth" to { g -> g.ballWidth },
        "hairLength" to { g -> g.hairLength },
        "hairDensity" to { g -> g.hairDensity },
        "hairCurl" to { g -> g.hairCurl },
        "hairFrizz" to { g -> g.hairFrizz },
        "eyeSize" to { g -> g.eyeSize },
        "eyeDistance" to { g -> g.eyeDistance },
        "eyeAngle" to { g -> g.eyeAngle },
        "pupilSize" to { g -> g.pupilSize },
        "armLength" to { g -> g.armLength },
        "armThickness" to { g -> g.armThickness },
        "handSize" to { g -> g.handSize },
        "armAngle" to { g -> g.armAngle },
        "stiffness" to { g -> g.temperament.stiffness },
        "damping" to { g -> g.temperament.damping },
        "blinkMeanSec" to { g -> g.temperament.blinkMeanSec },
        "saccadeRate" to { g -> g.temperament.saccadeRate },
        "curiosity" to { g -> g.temperament.curiosity },
    )
    val stats = getters.map { Stat(it.first) }
    val palettes = sortedMapOf<String, Int>()
    val highlights = sortedMapOf<String, Int>()

    for (i in 0 until count) {
        val g = Genome.from(from + i)
        getters.forEachIndexed { k, (_, get) -> stats[k].add(get(g)) }
        palettes.merge(g.palette.name, 1, Int::plus)
        highlights.merge(g.highlight.name, 1, Int::plus)
    }

    println("Genome stats for seeds $from..${from + count - 1} ($count creatures)")
    println()
    println("%-14s %10s %10s %10s".format("parameter", "min", "max", "mean"))
    for (s in stats) println("%-14s %10.4f %10.4f %10.4f".format(s.name, s.min, s.max, s.sum / count))
    fun freq(title: String, m: Map<String, Int>) {
        println()
        println(title)
        for ((k, v) in m.entries.sortedByDescending { it.value }) {
            println("  %-18s %6d  %5.1f%%".format(k, v, 100.0 * v / count))
        }
    }
    freq("palette", palettes)
    freq("highlight", highlights)
}
