package dev.elay.liveisland.paint

/**
 * The few drawing calls [CreaturePainter] needs, so the same painting code runs on Android (`AndroidGfx` over
 * `android.graphics.Canvas` + `RuntimeShader`, in :render) and on the PC (`SkiaGfx` over Skiko, in :tuner).
 *
 * A Gfx is long-lived: it owns the creature body shader (built from [CreaturePainter.shaderSource]) and the
 * backend's paints, and the backend points it at the current frame's canvas before each draw.
 *
 * Semantics follow `android.graphics.Canvas`: pixel coordinates, +y down, angles in degrees clockwise,
 * colours as 0xAARRGGBB (sRGB, not premultiplied). Every fill and stroke is anti-aliased; strokes have round caps.
 * Implementations should not allocate per call on Android (the painter runs every frame).
 */
interface Gfx {
    fun save(): Int
    fun restoreToCount(saveCount: Int)
    fun translate(dx: Float, dy: Float)
    /** Degrees, clockwise on screen. */
    fun rotate(degrees: Float)
    fun scale(sx: Float, sy: Float)

    // --- the body shader: uniforms are addressed by their name in creature.agsl -----------------------------

    fun setFloatUniform(name: String, value: Float)
    fun setFloatUniform(name: String, x: Float, y: Float)
    fun setFloatUniform(name: String, x: Float, y: Float, z: Float, w: Float)
    /** A uniform array (e.g. `float2 uRim[24]` takes 48 values). */
    fun setFloatUniform(name: String, values: FloatArray)
    /** A `layout(color) half4` uniform; the backend converts sRGB to its working colour space. */
    fun setColorUniform(name: String, argb: Int)

    /** Fills the rect with the body shader. The shader sees the same local coordinates as the rect. */
    fun drawShaderRect(left: Float, top: Float, right: Float, bottom: Float)

    // --- plain vector drawing -------------------------------------------------------------------------------

    /** Separate segments: [count] floats from [points], 4 per segment (x0, y0, x1, y1), like `Canvas.drawLines`. */
    fun drawLines(points: FloatArray, count: Int, width: Float, argb: Int)
    /**
     * Gouraud-shaded triangles, like `Canvas.drawVertices(VertexMode.TRIANGLES, …)` with an opaque white paint and
     * MODULATE: [vertexCount] vertices starting at vertex [firstVertex] (x, y pairs in [positions] and 0xAARRGGBB
     * unpremultiplied in [colors]), joined by the first [indexCount] [indices], which count from [firstVertex].
     * Not antialiased: soften edges with transparent edge vertices. [vertexCount] ≤ 65 536. Prefer [firstVertex] = 0:
     * Android's drawVertices crashed natively with a non-zero offset on the API 37 emulator.
     */
    fun drawTriangles(positions: FloatArray, colors: IntArray, firstVertex: Int, vertexCount: Int, indices: ShortArray, indexCount: Int)

    fun fillOval(left: Float, top: Float, right: Float, bottom: Float, argb: Int)
    fun fillCircle(cx: Float, cy: Float, radius: Float, argb: Int)
    fun fillRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, argb: Int)
    /** An open arc of the oval in the given bounds, like `Canvas.drawArc(..., useCenter = false, strokePaint)`. */
    fun strokeArc(left: Float, top: Float, right: Float, bottom: Float, startDeg: Float, sweepDeg: Float, width: Float, argb: Int)

    /** A reusable path for clipping. Make it once (not per frame) and [GfxPath.rewind] it. */
    fun newPath(): GfxPath
    /** Intersects the clip with [path] ([outside] = false) or cuts [path] out of it ([outside] = true). */
    fun clipPath(path: GfxPath, outside: Boolean)
}

/** A backend path. Only usable with the [Gfx] that made it. */
interface GfxPath {
    fun rewind()
    fun moveTo(x: Float, y: Float)
    fun lineTo(x: Float, y: Float)
    fun close()
    fun addOval(left: Float, top: Float, right: Float, bottom: Float)
    fun addRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float)
}
