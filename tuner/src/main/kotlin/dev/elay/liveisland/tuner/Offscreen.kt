package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.body.HoleShape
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
    fun render(
        creature: Creature,
        seconds: Float,
        width: Int,
        height: Int,
        background: Background,
        children: Int = CreaturePainter.DEFAULT_CHILDREN,
        extraHalfWidth: Float = 0f,
    ): Image {
        simulate(creature, seconds)
        return draw(creature, width, height, background, children, extraHalfWidth, seconds)
    }

    /** Draws [creature] as it is now (no simulation), fitted like [render]. */
    fun draw(
        creature: Creature,
        width: Int,
        height: Int,
        background: Background,
        children: Int = CreaturePainter.DEFAULT_CHILDREN,
        extraHalfWidth: Float = 0f,
        timeSec: Float = 0f,
    ): Image {
        painter.timeSec = timeSec
        painter.childCount = children
        painter.bind(creature)
        val surface = Surface.makeRasterN32Premul(width, height)
        val canvas = surface.canvas
        background.draw(canvas, 0f, 0f, width.toFloat(), height.toFloat())
        gfx.canvas = canvas
        painter.draw(width, height, extraHalfWidth)
        val image = surface.makeImageSnapshot()
        surface.close()
        return image
    }

    /**
     * Draws [creature] (already simulated, not stepped here) with the hole centre at ([holeX], [holeY]) px and
     * [scale] px per hole radius, e.g. a magnified crop around the eyes.
     */
    fun renderAt(creature: Creature, width: Int, height: Int, background: Background, holeX: Float, holeY: Float, scale: Float, timeSec: Float, children: Int = CreaturePainter.DEFAULT_CHILDREN): Image {
        painter.timeSec = timeSec
        painter.childCount = children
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
    fun renderContext(
        creature: Creature,
        ctx: PhoneContext,
        wallpaper: Wallpaper,
        widthDp: Float,
        heightDp: Float,
        children: Int = CreaturePainter.DEFAULT_CHILDREN,
    ): Image {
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
        painter.childCount = children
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

        /**
         * `--island` (a typical capsule) or `--pill L [--pill-r R] [--pill-x X]`: jumps the creature's hole to that
         * pill without animation. Returns the extra half-width to fit, in hole radii.
         */
        fun applyIsland(creature: Creature, args: Map<String, String>): Float {
            val pill = islandShape(args) ?: return 0f
            creature.setHoleShape(pill[0], pill[2], pill[1], animate = false)
            return pill[0] + kotlin.math.abs(pill[2]) + (pill[1] - 1f)
        }

        /** (halfLength, radius, offsetX) from `--island` / `--pill`, or null for a round hole. */
        fun islandShape(args: Map<String, String>): FloatArray? {
            if ("island" !in args && "pill" !in args) return null
            val l = args["pill"]?.toFloatOrNull() ?: HoleShape.TYPICAL_ISLAND_HALF_LENGTH
            val r = args["pill-r"]?.toFloatOrNull() ?: HoleShape.TYPICAL_ISLAND_RADIUS
            val x = args["pill-x"]?.toFloatOrNull() ?: 0f
            return floatArrayOf(l, r, x)
        }

        fun children(args: Map<String, String>) = args["children"]?.toInt() ?: CreaturePainter.DEFAULT_CHILDREN

        fun png(image: Image): ByteArray =
            image.encodeToData(EncodedImageFormat.PNG, 100)?.bytes ?: error("PNG encoding failed")
    }
}

/**
 * `--snapshot out.png [--seed 7] [--time 2.5] [--size 800 | 1080x940] [--mood happy] [--children 1800] [--bg black]
 * [--gravity 30] [--island | --pill L [--pill-r R] [--pill-x X]] [--guides]
 * [--context light|dark|busy [--density 3] [--height 120]]`.
 */
fun snapshot(args: Map<String, String>) {
    val out = java.io.File(args.getValue("snapshot"))
    val seed = args["seed"]?.toLong() ?: 1L
    val time = args["time"]?.toFloat() ?: 2.5f
    val (w, h) = parseSize(args["size"] ?: "800")
    val mood = args["mood"]?.let { m -> Mood.entries.first { it.name.equals(m, ignoreCase = true) } } ?: Mood.CONTENT
    val children = Offscreen.children(args)
    val bg = Background.parse(args["bg"] ?: "black")
    val shader = args["shader"]?.let { java.io.File(it).readText() } ?: CreaturePainter.shaderSource()

    val creature = Creature(Genome.from(seed))
    val extra = Offscreen.applyIsland(creature, args)
    creature.setMood(mood)
    args["gravity"]?.toDouble()?.let { deg ->
        val a = Math.toRadians(deg)
        creature.setGravity((9.81 * kotlin.math.sin(a)).toFloat(), (9.81 * kotlin.math.cos(a)).toFloat())
    }
    val started = System.nanoTime()
    val off = Offscreen(shader)
    off.painter.showGuides = "guides" in args
    val image = args["context"]?.let { wp ->
        val ctx = PhoneContext(density = args["density"]?.toFloat() ?: 3f)
        Offscreen.simulate(creature, time)
        off.painter.timeSec = time
        off.renderContext(creature, ctx, Wallpaper.parse(wp), ctx.screenWidthDp, args["height"]?.toFloat() ?: 120f, children)
    } ?: off.render(creature, time, w, h, bg, children, extra)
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
