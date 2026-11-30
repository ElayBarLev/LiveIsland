package dev.elay.liveisland.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RuntimeShader
import dev.elay.liveisland.paint.Gfx
import dev.elay.liveisland.paint.GfxPath

/**
 * [Gfx] over `android.graphics.Canvas`, with the hole drawn by one [RuntimeShader]. Point [canvas] at the frame's
 * canvas before painting. No allocation per call.
 */
class AndroidGfx(shaderSource: String) : Gfx {

    /** The canvas the next calls draw into. */
    lateinit var canvas: Canvas

    private val shader = RuntimeShader(shaderSource)
    private val bodyPaint = Paint().apply { shader = this@AndroidGfx.shader }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private val vertexPaint = Paint().apply { color = android.graphics.Color.WHITE }

    override fun save() = canvas.save()
    override fun restoreToCount(saveCount: Int) = canvas.restoreToCount(saveCount)
    override fun translate(dx: Float, dy: Float) = canvas.translate(dx, dy)
    override fun rotate(degrees: Float) = canvas.rotate(degrees)
    override fun scale(sx: Float, sy: Float) = canvas.scale(sx, sy)

    override fun setFloatUniform(name: String, value: Float) = shader.setFloatUniform(name, value)
    override fun setFloatUniform(name: String, x: Float, y: Float) = shader.setFloatUniform(name, x, y)
    override fun setFloatUniform(name: String, x: Float, y: Float, z: Float, w: Float) =
        shader.setFloatUniform(name, x, y, z, w)
    override fun setFloatUniform(name: String, values: FloatArray) = shader.setFloatUniform(name, values)
    override fun setColorUniform(name: String, argb: Int) = shader.setColorUniform(name, argb)

    override fun drawShaderRect(left: Float, top: Float, right: Float, bottom: Float) =
        canvas.drawRect(left, top, right, bottom, bodyPaint)

    override fun drawLines(points: FloatArray, count: Int, width: Float, argb: Int) {
        stroke.strokeWidth = width
        stroke.color = argb
        canvas.drawLines(points, 0, count, stroke)
    }

    override fun drawTriangles(
        positions: FloatArray, colors: IntArray, firstVertex: Int, vertexCount: Int, indices: ShortArray, indexCount: Int,
    ) {
        // Vertex colours modulated by the white paint = the vertex colours. Hardware-accelerated since API 29.
        canvas.drawVertices(
            Canvas.VertexMode.TRIANGLES, vertexCount * 2, positions, firstVertex * 2, null, 0,
            colors, firstVertex, indices, 0, indexCount, vertexPaint,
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
        canvas.drawRoundRect(left, top, right, bottom, rx, ry, fill)
    }

    override fun strokeArc(
        left: Float, top: Float, right: Float, bottom: Float,
        startDeg: Float, sweepDeg: Float, width: Float, argb: Int,
    ) {
        stroke.strokeWidth = width
        stroke.color = argb
        canvas.drawArc(left, top, right, bottom, startDeg, sweepDeg, false, stroke)
    }

    override fun newPath(): GfxPath = AndroidPath()

    override fun clipPath(path: GfxPath, outside: Boolean) {
        val p = (path as AndroidPath).path
        if (outside) canvas.clipOutPath(p) else canvas.clipPath(p)
    }

    private inner class AndroidPath : GfxPath {
        val path = Path()
        override fun rewind() = path.rewind()
        override fun moveTo(x: Float, y: Float) = path.moveTo(x, y)
        override fun lineTo(x: Float, y: Float) = path.lineTo(x, y)
        override fun close() = path.close()
        override fun addOval(left: Float, top: Float, right: Float, bottom: Float) {
            rect.set(left, top, right, bottom)
            path.addOval(rect, Path.Direction.CW)
        }
        override fun addRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float) {
            rect.set(left, top, right, bottom)
            path.addRoundRect(rect, rx, ry, Path.Direction.CW)
        }
    }
}
