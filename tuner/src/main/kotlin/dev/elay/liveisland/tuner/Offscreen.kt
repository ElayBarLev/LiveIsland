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
        simulate(creature, seconds)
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

    /**
     * Draws [creature] (already simulated, not stepped here) with the hole centre at ([holeX], [holeY]) px and
     * [scale] px per hole radius, e.g. a magnified crop around the eyes.
     */
    fun renderAt(creature: Creature, width: Int, height: Int, background: Background, holeX: Float, holeY: Float, scale: Float, timeSec: Float, drawStrands: Boolean = true): Image {
        painter.timeSec = timeSec
        painter.drawStrands = drawStrands
        painter.bind(creature)
        val surface = Surface.makeRasterN32Premul(width, height)
        val canvas = surface.canvas
        background.draw(canvas, 0f, 0f, width.toFloat(), height.toFloat())
        gfx.canvas = canvas
        painter.layoutHole(holeX, holeY, scale)
        painter.drawLaidOut(width, height)
        val image = surface.makeImageSnapshot()
        surface.close()
        return image
    }

    /**
     * Draws [creature] (already simulated) into a phone-context crop at 1:1 phone pixels: the crop's top is the top of
     * the screen and the hole sits at the crop's horizontal centre. [widthDp] = the full screen width shows the
     * whole status bar.
     */
    fun renderContext(creature: Creature, ctx: PhoneContext, wallpaper: Wallpaper, widthDp: Float, heightDp: Float, drawStrands: Boolean = true): Image {
        val w = (widthDp * ctx.density).toInt()
        val h = (heightDp * ctx.density).toInt()
        val surface = Surface.makeRasterN32Premul(w, h)
        val canvas = surface.canvas
        // The wallpaper and status bar are laid out for the full screen width, centred on the hole.
        val shift = (ctx.widthPx - w) / 2f
        canvas.save()
        canvas.translate(-shift, 0f)
        ctx.drawBackground(canvas, ctx.widthPx, h.toFloat(), wallpaper)
        canvas.restore()
        ctx.drawHole(canvas, w / 2f)
        painter.drawStrands = drawStrands
        painter.bind(creature)
        gfx.canvas = canvas
        painter.layoutHole(w / 2f, ctx.holeCenterYPx, ctx.holeRadiusPx)
        painter.drawLaidOut(w, h)
        val image = surface.makeImageSnapshot()
        surface.close()
        return image
    }

    companion object {
        const val FRAME = 1f / 60f

        /** Steps [creature] for [seconds] in 60 Hz frames, like a phone at 60 fps. */
        fun simulate(creature: Creature, seconds: Float) {
            var t = 0f
            if (seconds <= 0f) creature.step(0f)
            while (t < seconds - 1e-6f) {
                val dt = minOf(FRAME, seconds - t)
                creature.step(dt)
                t += dt
            }
        }

        fun png(image: Image): ByteArray =
            image.encodeToData(EncodedImageFormat.PNG, 100)?.bytes ?: error("PNG encoding failed")
    }
}

/**
 * `--snapshot out.png [--seed 7] [--time 2.5] [--size 800 | 1080x940] [--mood happy] [--strands 240] [--bg black]
 * [--gravity 30] [--context light|dark|busy [--density 3] [--height 120]]`.
 */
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
    args["gravity"]?.toDouble()?.let { deg ->
        val a = Math.toRadians(deg)
        creature.setGravity((9.81 * kotlin.math.sin(a)).toFloat(), (9.81 * kotlin.math.cos(a)).toFloat())
    }
    val started = System.nanoTime()
    val off = Offscreen(shader)
    val image = args["context"]?.let { wp ->
        val ctx = PhoneContext(density = args["density"]?.toFloat() ?: 3f)
        Offscreen.simulate(creature, time)
        off.painter.timeSec = time
        off.renderContext(creature, ctx, Wallpaper.parse(wp), ctx.screenWidthDp, args["height"]?.toFloat() ?: 120f, drawStrands = strands != 0)
    } ?: off.render(creature, time, w, h, bg, drawStrands = strands != 0)
    out.absoluteFile.parentFile?.mkdirs()
    out.writeBytes(Offscreen.png(image))
    val ms = (System.nanoTime() - started) / 1_000_000
    println("Wrote ${out.absolutePath} (${image.width}x${image.height}, seed $seed, ${time}s, mood ${creature.mood}, state ${creature.frameState}, $ms ms)")
}

private fun parseSize(s: String): Pair<Int, Int> {
    val parts = s.lowercase().split('x')
    val w = parts[0].toInt()
    val h = parts.getOrNull(1)?.toInt() ?: w
    return w to h
}
