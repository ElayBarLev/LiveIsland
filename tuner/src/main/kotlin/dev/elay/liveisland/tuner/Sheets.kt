package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.Creature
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
 * Contact sheets for judging the look (headless, like `--snapshot`):
 *
 * - `--montage out.png [--from 1] [--count 16] [--density 3]`: seeds in phone context at 1:1 phone pixels, cycling
 *   dark, light and busy wallpapers.
 * - `--moods out.png [--seed 7] [--context]`: every mood of one seed, caught mid-gesture, magnified (or, with
 *   `--context`, at 1:1 phone pixels).
 * - `--closeup out.png [--seed 7] [--size 1000] [--bg grey]`: one creature magnified, content mood.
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
            val c = Creature(Genome.from(from + i), strandCount = strands(args))
            Offscreen.simulate(c, 2.5f)
            off.painter.timeSec = 2.5f
            off.renderContext(c, ctx, WALLS[i % WALLS.size], cellWdp, cellHdp) to "seed ${from + i} · ${c.genome.palette.name}"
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
        val cell = args["size"]?.toInt() ?: 360
        val images = Mood.entries.map { m ->
            val c = Creature(Genome.from(seed), strandCount = strands(args))
            Offscreen.simulate(c, 1.5f)
            c.setMood(m)
            val t = moodMoment(m)
            val img = if (inContext) {
                Offscreen.simulate(c, t)
                off.painter.timeSec = 1.5f + t
                off.renderContext(c, ctx, Wallpaper.DARK, 150f, 100f)
            } else {
                off.render(c, t, cell, (cell * CreaturePainter.FRAME_H / CreaturePainter.FRAME_W).toInt(), bg)
            }
            img to m.name.lowercase()
        }
        write(out, grid(images, 5, if (inContext) ctx.density else 2f))
    }

    fun closeup(args: Map<String, String>) {
        val out = File(args.getValue("closeup"))
        val seed = args["seed"]?.toLong() ?: 7L
        val size = args["size"]?.toInt() ?: 1000
        val c = Creature(Genome.from(seed), strandCount = strands(args))
        args["mood"]?.let { name -> c.setMood(Mood.entries.first { it.name.equals(name, ignoreCase = true) }) }
        val img = Offscreen(shaderFrom(args)).render(c, args["time"]?.toFloat() ?: 2.5f, size, (size * CreaturePainter.FRAME_H / CreaturePainter.FRAME_W).toInt(), Background.parse(args["bg"] ?: "grey"))
        write(out, img)
    }

    private fun strands(args: Map<String, String>) = args["strands"]?.toInt()?.takeIf { it > 0 } ?: Creature.DEFAULT_STRANDS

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
