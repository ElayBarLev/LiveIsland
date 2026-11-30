package dev.elay.liveisland.tuner

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.body.HoleShape
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.paint.CreaturePainter
import dev.elay.liveisland.paint.Gfx
import dev.elay.liveisland.paint.GfxPath
import org.jetbrains.skia.Surface
import java.util.Locale

/**
 * `--bench [--seed 7] [--frames 1200] [--counts 600,1200,1800,2400,3600]`: CPU time per 60 Hz frame of
 * `creature.step` and of the painter, with the creature kept busy (a shake every second, so the hair simulates the
 * whole time), round hole and typical island. The painter is timed twice: over a no-op [Gfx] (only our code: guide
 * interpolation, child strands, batching; what the phone's UI thread pays before the GPU) and over a Skia CPU raster
 * surface (adds software rasterization, which the phone does on the GPU, so treat it as an upper bound).
 * Desktop JIT numbers; a phone's big core is slower, so read them as relative costs.
 */
object Bench {
    fun run(args: Map<String, String>) {
        val seed = args["seed"]?.toLong() ?: 7L
        val frames = args["frames"]?.toInt() ?: 1200
        val counts = args["counts"]?.split(',')?.map { it.trim().toInt() } ?: listOf(600, 1200, 1800, 2400, 3600)
        println("seed $seed, $frames frames each, ${Creature.GUIDES} DFTL guides × ${Creature.DEFAULT_PARTICLES} particles")
        println("At phone size: a 9 dp hole at density 3 = $PHONE_HOLE_PX px per hole radius.")
        println("children  hole    step ms   paint ms (no-op Gfx)   paint+raster ms (Skia CPU raster)   strands drawn")
        for (count in counts) for (island in listOf(false, true)) {
            val r = measure(seed, count, island, frames)
            println(
                "%8d  %-6s  %7.3f   %7.3f                %7.3f                               %d".format(
                    Locale.ROOT, count, if (island) "pill" else "round", r[0], r[1], r[2], r[3].toInt(),
                ),
            )
        }
    }

    private fun measure(seed: Long, count: Int, island: Boolean, frames: Int): DoubleArray {
        val c = Creature(Genome.from(seed))
        if (island) c.setHoleShape(HoleShape.TYPICAL_ISLAND_HALF_LENGTH, 0f, HoleShape.TYPICAL_ISLAND_RADIUS, animate = false)
        val nullPainter = CreaturePainter(NullGfx).apply { childCount = count }
        nullPainter.bind(c)
        val skia = SkiaGfx(CreaturePainter.shaderSource())
        val skiaPainter = CreaturePainter(skia).apply { childCount = count }
        skiaPainter.bind(c)
        val surface = Surface.makeRasterN32Premul(400, 400)
        skia.canvas = surface.canvas
        var stepNs = 0L
        var paintNs = 0L
        var rasterNs = 0L
        var rasterFrames = 0
        val warm = frames / 2
        for (f in 0 until warm + frames) {
            if (f % 60 == 0) c.setLinearAcceleration(if (f % 120 == 0) 20f else -20f, -8f)
            if (f % 60 == 6) c.setLinearAcceleration(0f, 0f)
            val t0 = System.nanoTime()
            c.step(1f / 60f)
            val t1 = System.nanoTime()
            nullPainter.layoutHole(200f, 140f, PHONE_HOLE_PX)
            nullPainter.drawLaidOut(400, 400)
            val t2 = System.nanoTime()
            if (f >= warm) {
                stepNs += t1 - t0
                paintNs += t2 - t1
            }
            // Software raster is slow; sample it on every 10th frame only.
            if (f >= warm && f % 10 == 0) {
                val t3 = System.nanoTime()
                surface.canvas.clear(0)
                skiaPainter.layoutHole(200f, 140f, PHONE_HOLE_PX)
                skiaPainter.drawLaidOut(400, 400)
                surface.flushAndSubmit()
                rasterNs += System.nanoTime() - t3
                rasterFrames++
            }
        }
        surface.close()
        val drawn = nullPainter.strandsDrawn
        return doubleArrayOf(stepNs / 1e6 / frames, paintNs / 1e6 / frames, rasterNs / 1e6 / rasterFrames.coerceAtLeast(1), drawn.toDouble())
    }

    private const val PHONE_HOLE_PX = 27f

    /** Does nothing: times the painter's own CPU work. */
    private object NullGfx : Gfx {
        private val path = object : GfxPath {
            override fun rewind() {}
            override fun moveTo(x: Float, y: Float) {}
            override fun lineTo(x: Float, y: Float) {}
            override fun close() {}
            override fun addOval(left: Float, top: Float, right: Float, bottom: Float) {}
            override fun addRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float) {}
        }
        override fun save() = 1
        override fun restoreToCount(saveCount: Int) {}
        override fun translate(dx: Float, dy: Float) {}
        override fun rotate(degrees: Float) {}
        override fun scale(sx: Float, sy: Float) {}
        override fun setFloatUniform(name: String, value: Float) {}
        override fun setFloatUniform(name: String, x: Float, y: Float) {}
        override fun setFloatUniform(name: String, x: Float, y: Float, z: Float, w: Float) {}
        override fun setFloatUniform(name: String, values: FloatArray) {}
        override fun setColorUniform(name: String, argb: Int) {}
        override fun drawShaderRect(left: Float, top: Float, right: Float, bottom: Float) {}
        override fun drawLines(points: FloatArray, count: Int, width: Float, argb: Int) {}
        override fun drawTriangles(positions: FloatArray, colors: IntArray, firstVertex: Int, vertexCount: Int, indices: ShortArray, indexCount: Int) {}
        override fun fillOval(left: Float, top: Float, right: Float, bottom: Float, argb: Int) {}
        override fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int) {}
        override fun fillRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, argb: Int) {}
        override fun strokeArc(left: Float, top: Float, right: Float, bottom: Float, startDeg: Float, sweepDeg: Float, width: Float, argb: Int) {}
        override fun newPath(): GfxPath = path
        override fun clipPath(path: GfxPath, outside: Boolean) {}
    }
}
