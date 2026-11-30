package dev.elay.liveisland.tuner

import javax.swing.SwingUtilities
import kotlin.system.exitProcess

/**
 * The LiveIsland desktop tuner. `./gradlew :tuner:run` opens the window; `--snapshot out.png` renders one frame
 * headlessly and exits. See docs/tuner.md.
 */
fun main(argv: Array<String>) {
    val args = parseArgs(argv) ?: exitProcess(2)
    if ("help" in args) {
        println(USAGE)
        return
    }
    val headless = listOf("snapshot", "montage", "moods", "closeup", "morph", "bench", "eyes-sheet").firstOrNull { it in args }
    if (headless != null) {
        System.setProperty("java.awt.headless", "true")
        when (headless) {
            "snapshot" -> snapshot(args)
            "montage" -> Sheets.montage(args)
            "moods" -> Sheets.moods(args)
            "eyes-sheet" -> EyeSheets.run(args)
            "morph" -> Sheets.morph(args)
            "bench" -> Bench.run(args)
            else -> Sheets.closeup(args)
        }
        return
    }
    SwingUtilities.invokeLater {
        val size = args["window-size"]?.lowercase()?.split('x')?.let { java.awt.Dimension(it[0].toInt(), it[1].toInt()) }
        val window = TunerWindow(
            initialSeed = args["seed"]?.toLong() ?: 1L,
            startContext = args["context"]?.let(Wallpaper::parse),
            windowSize = size ?: java.awt.Dimension(1400, 950),
        )
        window.show()
        args["window-shot"]?.let { window.screenshotAndExit(java.io.File(it), args["after"]?.toFloat() ?: 5f) }
    }
}

private fun parseArgs(argv: Array<String>): Map<String, String>? {
    val out = LinkedHashMap<String, String>()
    var i = 0
    while (i < argv.size) {
        val a = argv[i]
        if (!a.startsWith("--")) {
            System.err.println("Unexpected argument '$a'.\n$USAGE")
            return null
        }
        val key = a.removePrefix("--")
        val value = argv.getOrNull(i + 1)?.takeIf { !it.startsWith("--") }
        out[key] = value ?: ""
        i += if (value == null) 1 else 2
    }
    return out
}

private val USAGE = """
    Usage: ./gradlew :tuner:run [--args="..."]
      (no args)                 open the tuner window
      --seed N                  start at seed N
      --context dark            start in phone-context mode (light, dark, busy)
      --window-size 1400x950    initial window size
      --window-shot out.png     open the window, save what it drew after --after 5 s (plus the side panel at the
                                top, at the bottom and in full: out-panel-*.png), and exit (self-check)
      --snapshot out.png        render headlessly and exit; relative paths resolve against the repo root
        --time 2.5              seconds to simulate first (default 2.5)
        --size 800 | 1080x940   image size in px (default 800)
        --mood happy            any Mood (default content)
        --children 1800         child hair strands around a round hole (a pill adds more along its sides)
        --island                wrap a typical island capsule instead of the round hole
        --pill 3 --pill-r 1.3 --pill-x 0   …or this pill: half-length, radius, centre offset (hole radii)
        --guides                draw the DFTL guide strands on top (red)
        --bg black              black, grey, white, wallpaper
        --gravity 30            tilt gravity by this many degrees
        --context dark          phone context instead: light, dark or busy wallpaper, 1:1 phone px
          --density 3           phone px per dp
          --height 120          strip height in dp
        --shader path.agsl      use this shader file instead of the bundled one
      --montage out.png         16 seeds in phone context (--from 1 --count 16 --cols 4 --density 3)
      --moods out.png           every mood of --seed N: mid-gesture, then after the beat (--context for 1:1 phone px)
      --closeup out.png         one creature magnified (--seed N --size 1000 --bg grey --mood content)
      --morph out.png           the hole morphing circle → pill → circle over time (--seed N --size 300)
      --bench                   CPU ms per frame (sim + painter) at several child counts
      --eyes-sheet out.png      every eye style × face: out.png magnified, out-dark/-light.png at 1:1 phone px,
                                out-coats.png per coat (--seed 7 --palette soot --styles a,b --coats soot,cocoa,fog
                                --coat-styles a,b)
""".trimIndent()
