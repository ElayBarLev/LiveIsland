package dev.elay.liveisland.paint

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.seed.Genome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CreaturePainterTest {

    /** Records uniform names and counts draw calls; everything else is a no-op. */
    private class RecordingGfx : Gfx {
        val uniforms = HashSet<String>()
        var shaderRects = 0
        var lineFloats = 0
        override fun save() = 1
        override fun restoreToCount(saveCount: Int) {}
        override fun translate(dx: Float, dy: Float) {}
        override fun rotate(degrees: Float) {}
        override fun scale(sx: Float, sy: Float) {}
        override fun setFloatUniform(name: String, value: Float) { uniforms += name }
        override fun setFloatUniform(name: String, x: Float, y: Float) { uniforms += name }
        override fun setFloatUniform(name: String, x: Float, y: Float, z: Float, w: Float) { uniforms += name }
        override fun setFloatUniform(name: String, values: FloatArray) { uniforms += name }
        override fun setColorUniform(name: String, argb: Int) { uniforms += name }
        override fun drawShaderRect(left: Float, top: Float, right: Float, bottom: Float) { shaderRects++ }
        override fun drawLines(points: FloatArray, count: Int, width: Float, argb: Int) { lineFloats += count }
        override fun fillOval(left: Float, top: Float, right: Float, bottom: Float, argb: Int) {}
        override fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int) {}
        override fun fillRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, argb: Int) {}
        override fun strokeArc(left: Float, top: Float, right: Float, bottom: Float, startDeg: Float, sweepDeg: Float, width: Float, argb: Int) {}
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

    @Test
    fun everyUniformThePainterSetsIsDeclaredInTheShader() {
        // Android's RuntimeShader throws on an unknown uniform name, so a rename on one side must fail here.
        val gfx = RecordingGfx()
        val painter = CreaturePainter(gfx)
        val c = Creature(Genome.from(7))
        c.step(0.1f)
        painter.bind(c)
        painter.draw(400, 400)
        val declared = Regex("""(?m)^\s*(?:layout\(\w+\)\s+)?uniform\s+\w+\s+(\w+)""").findAll(CreaturePainter.shaderSource()).map { it.groupValues[1] }.toSet()
        assertEquals(declared, gfx.uniforms, "painter uniforms vs creature.agsl")
        assertEquals(1, gfx.shaderRects)
        assertTrue(gfx.lineFloats > 0)
    }

    @Test
    fun rimBucketsMatchTheShaderArray() {
        assertTrue("uRim[${CreaturePainter.RIM_BUCKETS}]" in CreaturePainter.shaderSource())
    }
}
