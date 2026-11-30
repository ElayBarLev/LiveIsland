package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.mood.MoodTargets
import dev.elay.liveisland.core.mood.MoodVector
import dev.elay.liveisland.core.seed.EyeStyle
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.Palette
import dev.elay.liveisland.core.seed.Palettes
import org.jetbrains.skia.Font
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File

/**
 * The eye-style shoot-out (docs/research/eyes.md), headless:
 *
 * `--eyes-sheet out.png [--seed 7] [--palette soot] [--styles classic,pip] [--coats soot,cocoa,fog] [--coat-styles ...]`
 *
 * writes four sheets next to each other, one row per style and one column per face:
 * - `out.png`: the eyes magnified (a crop around the face, on the creature's own hair);
 * - `out-dark.png` / `out-light.png`: the same faces at 1:1 phone pixels in the phone-context strip;
 * - `out-coats.png`: [--coat-styles] × [--coats], a few faces magnified plus real size on both wallpapers.
 *
 * Faces are fixed [MoodVector]s written straight into `creature.face` after a short settle, so every cell shows the
 * eyes in exactly that state (no blink lottery). The body stays in its neutral pose.
 */
object EyeSheets {

    /** One column: a label and the face to draw. */
    class Face(val label: String, val set: (MoodVector) -> Unit)

    val FACES: List<Face> = listOf(
        Face("content") { it.gazeX = 0.12f; it.gazeY = 0.05f },
        Face("blink ½") { it.leftOpen = 0.4f; it.rightOpen = 0.4f },
        Face("shut") { it.leftOpen = 0f; it.rightOpen = 0f },
        Face("look left") { it.gazeX = -0.85f; it.gazeY = 0.1f },
        mood("happy", Mood.HAPPY),
        mood("sleepy", Mood.SLEEPY),
        mood("curious", Mood.CURIOUS),
        mood("worried", Mood.WORRIED),
        mood("annoyed", Mood.ANNOYED),
        mood("surprised", Mood.SURPRISED),
        mood("hungry", Mood.HUNGRY),
        mood("petted", Mood.PETTED),
    )

    private val COAT_FACES = listOf("content", "shut", "happy", "worried", "annoyed", "surprised").map { l -> FACES.first { it.label == l } }

    private fun mood(label: String, m: Mood) = Face(label) { it.copyFrom(MoodTargets.of(m)) }

    fun run(args: Map<String, String>) {
        val out = File(args.getValue("eyes-sheet")).absoluteFile
        val seed = args["seed"]?.toLong() ?: 7L
        val palette = args["palette"]?.let { pal(it) }
        val styles = args["styles"]?.let(::parseStyles) ?: EyeStyle.entries
        val coatStyles = args["coat-styles"]?.let(::parseStyles) ?: styles
        val coats = (args["coats"] ?: "soot,cocoa,fog").split(',').map { pal(it.trim()) }
        val off = Offscreen()
        val ctx = PhoneContext(density = args["density"]?.toFloat() ?: 3f)
        val base = Genome.from(seed).let { g -> palette?.let { g.copy(palette = it) } ?: g }

        val stem = out.name.removeSuffix(".png")
        fun sibling(suffix: String) = File(out.parentFile, "$stem-$suffix.png")

        val labels = FACES.map { it.label }
        write(out, table(styles.map { s -> s.name.lowercase() to FACES.map { f -> magnified(off, base.copy(eyeStyle = s), f) } }, labels, 2f, "seed $seed · ${base.palette.name} · magnified"))
        for (wp in listOf(Wallpaper.DARK, Wallpaper.LIGHT)) {
            val rows = styles.map { s -> s.name.lowercase() to FACES.map { f -> real(off, ctx, base.copy(eyeStyle = s), f, wp) } }
            write(sibling(wp.name.lowercase()), table(rows, labels, ctx.density, "seed $seed · ${base.palette.name} · 1:1 phone px (density ${ctx.density}, hole r ${ctx.holeRadiusDp} dp) · ${wp.label} wallpaper"))
        }
        val coatLabels = COAT_FACES.map { it.label } + listOf("dark 1:1", "light 1:1")
        val coatRows = coatStyles.flatMap { s ->
            coats.map { p ->
                val g = base.copy(eyeStyle = s, palette = p)
                "${s.name.lowercase()} · ${p.name}" to (COAT_FACES.map { f -> magnified(off, g, f) } +
                    listOf(real(off, ctx, g, FACES[0], Wallpaper.DARK), real(off, ctx, g, FACES[0], Wallpaper.LIGHT)))
            }
        }
        write(sibling("coats"), table(coatRows, coatLabels, 2f, "seed $seed · coats ${coats.joinToString { it.name }}"))
    }

    private fun pal(name: String): Palette = Palettes.byName(name)?.let(Palettes::applyLightTipRule)
        ?: throw IllegalArgumentException("Unknown palette '$name' (${Palettes.ALL.joinToString { it.name }})")

    private fun parseStyles(s: String) = s.split(',').map { n ->
        EyeStyle.entries.firstOrNull { it.name.equals(n.trim(), ignoreCase = true) }
            ?: throw IllegalArgumentException("Unknown eye style '$n' (${EyeStyle.entries.joinToString { it.name.lowercase() }})")
    }

    /** A settled creature of [g] with [face] written over its face. */
    private fun posed(g: Genome, face: Face): Creature {
        val c = Creature(g)
        Offscreen.simulate(c, 1.2f)
        c.face.copyFrom(MoodVector.neutral())
        face.set(c.face)
        return c
    }

    /** A crop around the eyes, ~60 px per hole radius. */
    private fun magnified(off: Offscreen, g: Genome, face: Face): Image {
        val c = posed(g, face)
        val w = 300
        val h = 150
        val scale = 60f
        val a = c.anatomy
        return off.renderAt(c, w, h, Background.GREY, w / 2f, h / 2f - (a.eyeY - 0.15f) * scale, scale, timeSec = 1.2f)
    }

    private fun real(off: Offscreen, ctx: PhoneContext, g: Genome, face: Face, wp: Wallpaper): Image {
        val c = posed(g, face)
        off.painter.timeSec = 1.2f
        return off.renderContext(c, ctx, wp, 66f, 64f)
    }

    /** Rows of cells with a row label on the left and column labels on top. */
    private fun table(rows: List<Pair<String, List<Image>>>, cols: List<String>, density: Float, title: String): Image {
        val cw = rows.maxOf { r -> r.second.maxOf { it.width } }
        val ch = rows.maxOf { r -> r.second.maxOf { it.height } }
        val gap = (3 * density).toInt()
        val labelW = (78 * density).toInt()
        val head = (30 * density).toInt()
        val w = labelW + cols.size * (cw + gap) + gap
        val h = head + rows.size * (ch + gap) + gap
        val surface = Surface.makeRasterN32Premul(w, h)
        val canvas = surface.canvas
        canvas.clear(0xFF1B1D22.toInt())
        val font = Font(PhoneContext.typeface, 9f * density)
        val small = Font(PhoneContext.typeface, 8f * density)
        val ink = Paint().apply {
            color = 0xFFC8CCD4.toInt()
            isAntiAlias = true
        }
        canvas.drawString(title, gap.toFloat(), 11f * density, small, ink)
        cols.forEachIndexed { i, l -> canvas.drawString(l, (labelW + gap + i * (cw + gap)).toFloat(), head - 5f * density, font, ink) }
        rows.forEachIndexed { j, (label, cells) ->
            val y = head + j * (ch + gap)
            canvas.drawString(label, gap.toFloat(), y + ch / 2f + 3f * density, font, ink)
            cells.forEachIndexed { i, img ->
                val x = labelW + gap + i * (cw + gap)
                canvas.drawImageRect(img, Rect.makeXYWH(x.toFloat(), y.toFloat(), img.width.toFloat(), img.height.toFloat()))
            }
        }
        font.close()
        small.close()
        ink.close()
        val image = surface.makeImageSnapshot()
        surface.close()
        return image
    }

    private fun write(out: File, image: Image) {
        out.parentFile?.mkdirs()
        out.writeBytes(Offscreen.png(image))
        println("Wrote ${out.absolutePath} (${image.width}x${image.height})")
    }
}
