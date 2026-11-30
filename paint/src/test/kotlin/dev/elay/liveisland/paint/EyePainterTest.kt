package dev.elay.liveisland.paint

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.mood.MoodTargets
import dev.elay.liveisland.core.mood.MoodVector
import dev.elay.liveisland.core.seed.EyeStyle
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.Palettes
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EyePainterTest {

    /** Counts draw calls and remembers the colours used; clips and transforms are no-ops. */
    private class CountingGfx : Gfx {
        var draws = 0
        val colors = HashSet<Int>()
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
        private fun hit(c: Int) {
            draws++
            if (track) colors += c
        }
        var track = true
        override fun drawLines(points: FloatArray, count: Int, width: Float, argb: Int) = hit(argb)
        override fun drawTriangles(positions: FloatArray, colors: IntArray, firstVertex: Int, vertexCount: Int, indices: ShortArray, indexCount: Int) {}
        override fun fillOval(left: Float, top: Float, right: Float, bottom: Float, argb: Int) = hit(argb)
        override fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int) = hit(argb)
        override fun fillRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, argb: Int) = hit(argb)
        override fun strokeArc(left: Float, top: Float, right: Float, bottom: Float, startDeg: Float, sweepDeg: Float, width: Float, argb: Int) = hit(argb)
        override fun newPath(): GfxPath = object : GfxPath {
            override fun rewind() {}
            override fun moveTo(x: Float, y: Float) {}
            override fun lineTo(x: Float, y: Float) {}
            override fun close() {}
            override fun addOval(left: Float, top: Float, right: Float, bottom: Float) {}
            override fun addRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float) {}
        }
        override fun clipPath(path: GfxPath, outside: Boolean) {}
    }

    /** Every face the styles must handle: each mood's target, plus shut and half-blinked. */
    private val faces: List<(MoodVector) -> Unit> = Mood.entries.map { m -> { f: MoodVector -> f.copyFrom(MoodTargets.of(m)); Unit } } +
        listOf({ f -> f.leftOpen = 0f; f.rightOpen = 0f }, { f -> f.leftOpen = 0.4f; f.rightOpen = 0.4f }, { f -> f.leftOpen = 0f })

    @Test
    fun everyStyleDrawsEveryFaceOnEveryPalette() {
        for (style in EyeStyle.entries) for (p in Palettes.ALL) {
            val c = Creature(Genome.DEFAULT.copy(eyeStyle = style, palette = Palettes.applyLightTipRule(p)))
            c.step(0.05f)
            val gfx = CountingGfx()
            val eyes = EyePainter(gfx)
            eyes.bind(c.genome, darkCoat = Palettes.isDark(c.genome.palette))
            for (set in faces) {
                c.face.copyFrom(MoodVector.neutral())
                set(c.face)
                val before = gfx.draws
                eyes.draw(c)
                assertTrue(gfx.draws - before >= 2, "$style on ${p.name} drew nothing for a face")
            }
        }
    }

    @Test
    fun theDefaultStyleIsTheOriginalLook() {
        assertEquals(EyeStyle.CLASSIC, EyeStyle.DEFAULT)
        assertEquals(EyeStyle.DEFAULT, Genome.from(7).eyeStyle)
    }

    @Test
    fun drawingEyesDoesNotAllocate() {
        val bean = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean ?: return
        if (!bean.isThreadAllocatedMemorySupported) return
        bean.isThreadAllocatedMemoryEnabled = true
        val gfx = CountingGfx().apply { track = false }
        val eyes = EyePainter(gfx)
        val creatures = EyeStyle.entries.map { s -> Creature(Genome.DEFAULT.copy(eyeStyle = s)).also { it.step(0.05f) } }
        // Index loops: list iterators would be the only allocation here.
        fun frames() {
            for (i in creatures.indices) {
                val c = creatures[i]
                eyes.bind(c.genome, darkCoat = true)
                for (k in faces.indices) {
                    faces[k](c.face)
                    eyes.draw(c)
                }
            }
        }
        repeat(50) { frames() } // warm up (class loading, JIT)
        val tid = Thread.currentThread().id
        val before = bean.getThreadAllocatedBytes(tid)
        repeat(20) { frames() }
        val bytes = bean.getThreadAllocatedBytes(tid) - before
        // bind() is outside the per-frame path but allocates nothing either; allow a little measurement noise.
        assertTrue(bytes < 1_024, "eye drawing allocated $bytes bytes over ${20 * creatures.size * faces.size} draws")
    }
}
