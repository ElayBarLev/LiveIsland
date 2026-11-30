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
        var triangleCalls = 0
        var vertices = 0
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
        override fun drawTriangles(positions: FloatArray, colors: IntArray, firstVertex: Int, vertexCount: Int, indices: ShortArray, indexCount: Int) {
            // What Android's drawVertices requires, or it throws / reads out of bounds.
            assertTrue(vertexCount in 1..65536 && indexCount % 3 == 0 && indexCount <= indices.size)
            assertTrue((firstVertex + vertexCount) * 2 <= positions.size && firstVertex + vertexCount <= colors.size)
            for (i in 0 until indexCount) assertTrue(indices[i].toInt() and 0xFFFF < vertexCount, "index in range")
            for (i in 0 until vertexCount * 2) assertTrue(positions[firstVertex * 2 + i].isFinite())
            triangleCalls++
            vertices += vertexCount
        }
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
        assertEquals(1, gfx.shaderRects, "the shader draws only the hole")
        assertTrue(gfx.triangleCalls >= 3, "one hair call per layer at least")
    }

    @Test
    fun hairIsAllStrandsAndAPillAddsSideStrands() {
        for (magnified in listOf(false, true)) {
            val gfx = RecordingGfx()
            val painter = CreaturePainter(gfx).apply { childCount = 2000 }
            val c = Creature(Genome.from(3))
            c.step(0.1f)
            painter.bind(c)
            // 27 px per hole radius ≈ a 9 dp hole at density 3 (plain strips); 120 px magnified (smoothed strips).
            painter.layoutHole(300f, 100f, if (magnified) 120f else 27f)
            painter.drawLaidOut(600, 400)
            assertEquals(2000, painter.strandsDrawn)
            val round = gfx.vertices
            c.setHoleShape(4f, 0.5f, 1.3f, animate = false)
            gfx.vertices = 0
            painter.drawLaidOut(600, 400)
            assertTrue(painter.strandsDrawn > 3000, "the pill's sides get their own strands (${painter.strandsDrawn})")
            assertTrue(gfx.vertices > round)
            assertEquals(0, gfx.lineFloats, "arms are tucked in idle, and the hair is no lines")
        }
    }

    @Test
    fun armsAreDrawnOnlyWhenOut() {
        val gfx = RecordingGfx()
        val painter = CreaturePainter(gfx)
        val c = Creature(Genome.from(3))
        painter.bind(c)
        repeat(60) { c.step(1f / 60f) }
        painter.draw(400, 400)
        assertEquals(0, gfx.lineFloats)
        c.setMood(dev.elay.liveisland.core.mood.Mood.SURPRISED)
        repeat(20) { c.step(1f / 60f) }
        painter.draw(400, 400)
        assertTrue(gfx.lineFloats > 0, "surprised: the arms flail")
    }
}
