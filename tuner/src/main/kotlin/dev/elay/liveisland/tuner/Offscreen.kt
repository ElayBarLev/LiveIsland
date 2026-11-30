package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.paint.CreaturePainter
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface

/** Renders creatures into CPU raster surfaces: snapshot mode and the gallery. One per thread. */
class Offscreen(shaderSource: String = CreaturePainter.shaderSource()) {
    val gfx = SkiaGfx(shaderSource)
    val painter = CreaturePainter(gfx)

    /**
     * Simulates [creature] for [seconds] in fixed 60 Hz frames (like a phone at 60 fps), then draws it.
     * The shader's noise clock advances with the simulation.
     */
    fun render(creature: Creature, seconds: Float, width: Int, height: Int, background: Background, drawStrands: Boolean = true): Image {
        var t = 0f
        if (seconds <= 0f) creature.step(0f)
        while (t < seconds - 1e-6f) {
            val dt = minOf(FRAME, seconds - t)
            creature.step(dt)
            t += dt
        }
        painter.timeSec = seconds
        painter.drawStrands = drawStrands
        painter.bind(creature)
        val surface = Surface.makeRasterN32Premul(width, height)
        val canvas = surface.canvas
        background.draw(canvas, 0f, 0f, width.toFloat(), height.toFloat())
        gfx.canvas = canvas
        painter.draw(width, height)
        val image = surface.makeImageSnapshot()
        surface.close()
        return image
    }

    companion object {
        const val FRAME = 1f / 60f

        fun png(image: Image): ByteArray =
            image.encodeToData(EncodedImageFormat.PNG, 100)?.bytes ?: error("PNG encoding failed")
    }
}

/** `--snapshot out.png [--seed 7] [--time 2.5] [--size 800 | 1080x940] [--mood happy] [--strands 96] [--bg black]`. */
fun snapshot(args: Map<String, String>) {
    val out = java.io.File(args.getValue("snapshot"))
    val seed = args["seed"]?.toLong() ?: 1L
    val time = args["time"]?.toFloat() ?: 2.5f
    val (w, h) = parseSize(args["size"] ?: "800")
    val mood = args["mood"]?.let { m -> Mood.entries.first { it.name.equals(m, ignoreCase = true) } } ?: Mood.CONTENT
    val strands = args["strands"]?.toInt() ?: Creature.DEFAULT_STRANDS
    val bg = Background.parse(args["bg"] ?: "black")
    val shader = args["shader"]?.let { java.io.File(it).readText() } ?: CreaturePainter.shaderSource()

    val creature = Creature(Genome.from(seed), strandCount = if (strands == 0) Creature.DEFAULT_STRANDS else strands)
    creature.setMood(mood)
    val started = System.nanoTime()
    val image = Offscreen(shader).render(creature, time, w, h, bg, drawStrands = strands != 0)
    out.absoluteFile.parentFile?.mkdirs()
    out.writeBytes(Offscreen.png(image))
    val ms = (System.nanoTime() - started) / 1_000_000
    println("Wrote ${out.absolutePath} (${w}x$h, seed $seed, ${time}s, mood ${creature.mood}, state ${creature.frameState}, $ms ms)")
}

private fun parseSize(s: String): Pair<Int, Int> {
    val parts = s.lowercase().split('x')
    val w = parts[0].toInt()
    val h = parts.getOrNull(1)?.toInt() ?: w
    return w to h
}
