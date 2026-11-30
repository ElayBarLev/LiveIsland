package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.body.HoleShape
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.paint.CreaturePainter
import org.jetbrains.skia.Font
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File

/**
 * Contact sheets for judging the look (headless, like `--snapshot`). All take `--children N`, and `--island` /
 * `--pill L [--pill-r R] [--pill-x X]` to wrap a pill instead of the round hole.
 *
 * - `--montage out.png [--from 1] [--count 16] [--density 3]`: seeds in phone context at 1:1 phone pixels, cycling
 *   dark, light and busy wallpapers.
 * - `--moods out.png [--seed 7] [--context]`: every mood of one seed: the top row mid-gesture, the bottom row a few
 *   seconds later, after the beat (arms back in the hair). Magnified, or at 1:1 phone pixels with `--context`.
 * - `--closeup out.png [--seed 7] [--size 1000] [--bg grey] [--guides]`: one creature magnified.
 * - `--morph out.png [--seed 7] [--size 300]`: the hole stretching from a circle into a pill and back, over time.
 */
object Sheets {
    private val WALLS = arrayOf(Wallpaper.DARK, Wallpaper.LIGHT, Wallpaper.BUSY)

    /** Seconds after the mood change at which each mood's gesture reads best. */
    fun moodMoment(m: Mood): Float = when (m) {
        Mood.HAPPY -> 0.75f
        Mood.SURPRISED -> 0.3f
        Mood.DIZZY -> 0.9f
        Mood.SLEEPY -> 1.3f
        Mood.ANNOYED -> 0.45f
        else -> 1.6f
    }

    fun montage(args: Map<String, String>) {
        val out = File(args.getValue("montage"))
        val from = args["from"]?.toLong() ?: 1L
        val count = args["count"]?.toInt() ?: 16
        val cols = args["cols"]?.toInt() ?: 4
        val ctx = PhoneContext(density = args["density"]?.toFloat() ?: 3f)
        val off = Offscreen(shaderFrom(args))
        val cellWdp = 150f
        val cellHdp = 100f
        val images = (0 until count).map { i ->
            val c = Creature(Genome.from(from + i))
            Offscreen.applyIsland(c, args)
            Offscreen.simulate(c, 2.5f)
            off.painter.timeSec = 2.5f
            off.renderContext(c, ctx, WALLS[i % WALLS.size], cellWdp, cellHdp, Offscreen.children(args)) to "seed ${from + i} · ${c.genome.palette.name}"
        }
        write(out, grid(images, cols, ctx.density))
    }

    fun moods(args: Map<String, String>) {
        val out = File(args.getValue("moods"))
        val seed = args["seed"]?.toLong() ?: 7L
        val inContext = "context" in args
        val ctx = PhoneContext(density = args["density"]?.toFloat() ?: 3f)
        val off = Offscreen(shaderFrom(args))
        val bg = Background.parse(args["bg"] ?: "grey")
        val cell = args["size"]?.toInt() ?: 300
        val children = Offscreen.children(args)
        val later = args["later"]?.toFloat() ?: 5f
        // Two rows per mood: mid-gesture, then `later` seconds on (the beat is over; arms tucked unless it lasts).
        val rows = ArrayList<Pair<Image, String>>()
        for (pass in 0..1) for (m in Mood.entries) {
            val c = Creature(Genome.from(seed))
            val extra = Offscreen.applyIsland(c, args)
            Offscreen.simulate(c, 1.5f)
            c.setMood(m)
            val t = moodMoment(m) + if (pass == 1) later else 0f
            Offscreen.simulate(c, t)
            off.painter.timeSec = 1.5f + t
            val img = if (inContext) {
                off.renderContext(c, ctx, Wallpaper.DARK, 150f + 2f * extra * ctx.holeRadiusDp, 100f, children)
            } else {
                off.draw(c, cell, (cell * CreaturePainter.FRAME_H / CreaturePainter.FRAME_W).toInt(), bg, children, extra, 1.5f + t)
            }
            val arms = if (c.arms.extension[0] > 0.04f || c.arms.extension[1] > 0.04f) "arms out" else "arms in"
            rows += img to "${m.name.lowercase()} %.1fs · $arms".format(java.util.Locale.ROOT, t)
        }
        write(out, grid(rows, Mood.entries.size, if (inContext) ctx.density else 1.6f))
    }

    fun closeup(args: Map<String, String>) {
        val out = File(args.getValue("closeup"))
        val seed = args["seed"]?.toLong() ?: 7L
        val size = args["size"]?.toInt() ?: 1000
        val c = Creature(Genome.from(seed))
        val extra = Offscreen.applyIsland(c, args)
        args["mood"]?.let { name -> c.setMood(Mood.entries.first { it.name.equals(name, ignoreCase = true) }) }
        val off = Offscreen(shaderFrom(args))
        off.painter.showGuides = "guides" in args
        val h = (size * CreaturePainter.FRAME_H / (CreaturePainter.FRAME_W + 2f * extra)).toInt()
        val img = off.render(c, args["time"]?.toFloat() ?: 2.5f, size, h, Background.parse(args["bg"] ?: "grey"), Offscreen.children(args), extra)
        write(out, img)
    }

    /**
     * The hole morphing: the island turns on at t = 0 (circle → pill) and off again at [OFF_AT] s. Frames every
     * [STEP] s show the squeeze before the stretch, the overshoot, and the hair lagging and settling.
     */
    fun morph(args: Map<String, String>) {
        val out = File(args.getValue("morph"))
        val seed = args["seed"]?.toLong() ?: 7L
        val size = args["size"]?.toInt() ?: 300
        val pill = Offscreen.islandShape(args) ?: floatArrayOf(HoleShape.TYPICAL_ISLAND_HALF_LENGTH, HoleShape.TYPICAL_ISLAND_RADIUS, 0f)
        val extra = pill[0] + kotlin.math.abs(pill[2]) + (pill[1] - 1f)
        val c = Creature(Genome.from(seed))
        val off = Offscreen(shaderFrom(args))
        off.painter.showGuides = "guides" in args
        val children = Offscreen.children(args)
        val h = (size * CreaturePainter.FRAME_H / (CreaturePainter.FRAME_W + 2f * extra) * 0.8f).toInt()
        Offscreen.simulate(c, 1.5f)
        val times = floatArrayOf(0f, 0.05f, 0.1f, 0.15f, 0.2f, 0.27f, 0.35f, 0.45f, 0.6f, 0.8f, 1.1f, 1.6f)
        val cells = ArrayList<Pair<Image, String>>()
        for (phase in 0..1) {
            if (phase == 0) c.setHoleShape(pill[0], pill[2], pill[1]) else c.setHoleShape(0f)
            var t = 0f
            for (at in times) {
                Offscreen.simulate(c, at - t)
                t = at
                val label = "${if (phase == 0) "on" else "off"} +%.2fs  L %.2f r %.2f".format(java.util.Locale.ROOT, at, c.hole.halfLength, c.hole.radius)
                cells += off.draw(c, size, h, Background.parse(args["bg"] ?: "grey"), children, extra, 1.5f + at) to label
            }
            Offscreen.simulate(c, OFF_AT - t)
        }
        write(out, grid(cells, times.size / 2, 1.3f))
    }

    private const val OFF_AT = 2.5f

    private fun shaderFrom(args: Map<String, String>) = args["shader"]?.let { File(it).readText() } ?: CreaturePainter.shaderSource()

    /** Lays [cells] out in a grid with a caption under each. */
    private fun grid(cells: List<Pair<Image, String>>, cols: Int, density: Float): Image {
        val cw = cells.maxOf { it.first.width }
        val ch = cells.maxOf { it.first.height }
        val gap = (6 * density).toInt()
        val caption = (16 * density).toInt()
        val rows = (cells.size + cols - 1) / cols
        val w = cols * cw + (cols + 1) * gap
        val h = rows * (ch + caption) + (rows + 1) * gap
        val surface = Surface.makeRasterN32Premul(w, h)
        val canvas = surface.canvas
        canvas.clear(0xFF1B1D22.toInt())
        val font = Font(PhoneContext.typeface, 10f * density)
        val ink = Paint().apply {
            color = 0xFFC8CCD4.toInt()
            isAntiAlias = true
        }
        cells.forEachIndexed { i, (img, label) ->
            val x = gap + (i % cols) * (cw + gap)
            val y = gap + (i / cols) * (ch + caption + gap)
            canvas.drawImageRect(img, Rect.makeXYWH(x.toFloat(), y.toFloat(), img.width.toFloat(), img.height.toFloat()))
            canvas.drawString(label, x.toFloat(), y + ch + caption * 0.75f, font, ink)
        }
        font.close()
        ink.close()
        val image = surface.makeImageSnapshot()
        surface.close()
        return image
    }

    private fun write(out: File, image: Image) {
        out.absoluteFile.parentFile?.mkdirs()
        out.writeBytes(Offscreen.png(image))
        println("Wrote ${out.absolutePath} (${image.width}x${image.height})")
    }
}
