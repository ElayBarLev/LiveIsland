package dev.elay.liveisland.tuner

import dev.elay.liveisland.paint.Gfx
import dev.elay.liveisland.paint.GfxPath
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ClipMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.PathDirection
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.VertexMode

/**
 * [Gfx] over a Skiko [Canvas]: the same creature.agsl source compiled with [RuntimeEffect.makeForShader]
 * (AGSL is Android's name for SkSL, so the source compiles unchanged).
 *
 * Uniform values are remembered, so [setSource] (shader hot reload) can replay them onto the new effect.
 * Desktop only, so small per-frame allocations (a Shader per body draw, a Path snapshot per clip) are fine here.
 */
class SkiaGfx(source: String) : Gfx {

    lateinit var canvas: Canvas

    /** The source the current effect was built from. */
    var source: String = source
        private set

    private var effect: RuntimeEffect = RuntimeEffect.makeForShader(source)
    private var builder = RuntimeShaderBuilder(effect)
    private val uniforms = LinkedHashMap<String, FloatArray>()
    private val colorUniforms = HashSet<String>()

    private val bodyPaint = Paint()
    private val vertexPaint = Paint().apply { color = 0xFFFFFFFF.toInt() }
    private val fill = Paint().apply { isAntiAlias = true }
    private val stroke = Paint().apply {
        isAntiAlias = true
        mode = PaintMode.STROKE
        strokeCap = PaintStrokeCap.ROUND
    }

    /**
     * Compiles [newSource] and swaps it in, replaying every uniform set so far. Returns the compile error
     * (and keeps the old shader) instead of throwing.
     */
    fun setSource(newSource: String): String? {
        val next = try {
            RuntimeEffect.makeForShader(newSource)
        } catch (e: RuntimeException) {
            return e.message ?: e.toString()
        }
        val nextBuilder = RuntimeShaderBuilder(next)
        builder.close()
        effect.close()
        effect = next
        builder = nextBuilder
        source = newSource
        for ((name, v) in uniforms) push(name, v)
        return null
    }

    override fun save() = canvas.save()
    override fun restoreToCount(saveCount: Int) {
        canvas.restoreToCount(saveCount)
    }
    override fun translate(dx: Float, dy: Float) {
        canvas.translate(dx, dy)
    }
    override fun rotate(degrees: Float) {
        canvas.rotate(degrees)
    }
    override fun scale(sx: Float, sy: Float) {
        canvas.scale(sx, sy)
    }

    override fun setFloatUniform(name: String, value: Float) = remember(name, 1).let { it[0] = value; push(name, it) }
    override fun setFloatUniform(name: String, x: Float, y: Float) =
        remember(name, 2).let { it[0] = x; it[1] = y; push(name, it) }
    override fun setFloatUniform(name: String, x: Float, y: Float, z: Float, w: Float) =
        remember(name, 4).let { it[0] = x; it[1] = y; it[2] = z; it[3] = w; push(name, it) }
    override fun setFloatUniform(name: String, values: FloatArray) =
        remember(name, values.size).let { values.copyInto(it); push(name, it) }

    override fun setColorUniform(name: String, argb: Int) {
        // Unpremultiplied sRGB, like Android's setColorUniform; Skia converts layout(color) uniforms itself.
        val v = remember(name, 4)
        v[0] = ((argb shr 16) and 0xFF) / 255f
        v[1] = ((argb shr 8) and 0xFF) / 255f
        v[2] = (argb and 0xFF) / 255f
        v[3] = ((argb ushr 24) and 0xFF) / 255f
        colorUniforms += name
        push(name, v)
    }

    private fun remember(name: String, size: Int): FloatArray {
        val v = uniforms[name]
        if (v != null && v.size == size) return v
        return FloatArray(size).also { uniforms[name] = it }
    }

    /** A uniform the current shader doesn't declare is ignored (Android would throw; the hot-reloaded file may lag). */
    private fun push(name: String, v: FloatArray) {
        try {
            when (v.size) {
                1 -> builder.uniform(name, v[0])
                2 -> builder.uniform(name, v[0], v[1])
                3 -> builder.uniform(name, v[0], v[1], v[2])
                4 -> builder.uniform(name, v[0], v[1], v[2], v[3])
                else -> builder.uniform(name, v)
            }
        } catch (_: RuntimeException) {
        }
    }

    override fun drawShaderRect(left: Float, top: Float, right: Float, bottom: Float) {
        val shader = builder.makeShader()
        bodyPaint.shader = shader
        canvas.drawRect(left, top, right, bottom, bodyPaint)
        bodyPaint.shader = null
        shader.close()
    }

    override fun drawLines(points: FloatArray, count: Int, width: Float, argb: Int) {
        stroke.strokeWidth = width
        stroke.color = argb
        // Same as Canvas.drawLines: every segment is its own stroke.
        var i = 0
        while (i + 3 < count) {
            canvas.drawLine(points[i], points[i + 1], points[i + 2], points[i + 3], stroke)
            i += 4
        }
    }

    override fun drawTriangles(
        positions: FloatArray, colors: IntArray, firstVertex: Int, vertexCount: Int, indices: ShortArray, indexCount: Int,
    ) {
        // Skiko takes whole arrays, so slice (desktop only; allocation is fine here).
        canvas.drawVertices(
            VertexMode.TRIANGLES,
            positions.copyOfRange(firstVertex * 2, (firstVertex + vertexCount) * 2),
            colors.copyOfRange(firstVertex, firstVertex + vertexCount),
            null,
            indices.copyOf(indexCount),
            BlendMode.MODULATE,
            vertexPaint,
        )
    }

    override fun fillOval(left: Float, top: Float, right: Float, bottom: Float, argb: Int) {
        fill.color = argb
        canvas.drawOval(left, top, right, bottom, fill)
    }

    override fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int) {
        fill.color = argb
        canvas.drawCircle(cx, cy, radius, fill)
    }

    override fun fillRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, argb: Int) {
        fill.color = argb
        canvas.drawRRect(left, top, right, bottom, floatArrayOf(rx, ry), fill)
    }

    override fun strokeArc(
        left: Float, top: Float, right: Float, bottom: Float,
        startDeg: Float, sweepDeg: Float, width: Float, argb: Int,
    ) {
        stroke.strokeWidth = width
        stroke.color = argb
        canvas.drawArc(left, top, right, bottom, startDeg, sweepDeg, false, stroke)
    }

    override fun newPath(): GfxPath = SkiaPath()

    override fun clipPath(path: GfxPath, outside: Boolean) {
        val p = (path as SkiaPath).builder.snapshot()
        canvas.clipPath(p, if (outside) ClipMode.DIFFERENCE else ClipMode.INTERSECT, true)
        p.close()
    }

    private class SkiaPath : GfxPath {
        val builder = PathBuilder()
        override fun rewind() {
            builder.reset()
        }
        override fun moveTo(x: Float, y: Float) {
            builder.moveTo(x, y)
        }
        override fun lineTo(x: Float, y: Float) {
            builder.lineTo(x, y)
        }
        override fun close() {
            builder.closePath()
        }
        override fun addOval(left: Float, top: Float, right: Float, bottom: Float) {
            builder.addOval(Rect.makeLTRB(left, top, right, bottom), PathDirection.CLOCKWISE, 1)
        }
        override fun addRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float) {
            builder.addRRect(left, top, right, bottom, floatArrayOf(rx, ry), PathDirection.CLOCKWISE, 0)
        }
    }
}
