package dev.elay.liveisland.render

import android.graphics.Canvas
import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.paint.CreaturePainter

/**
 * Draws one [Creature] onto any Canvas. A thin Android wrapper: the drawing itself is the shared
 * [CreaturePainter] (in :paint, also used by the desktop tuner) over an [AndroidGfx].
 * Used by [CreatureView] every frame and by offscreen bitmap rendering (the seed gallery).
 *
 * Not thread-safe; use one renderer per thread.
 */
class CreatureRenderer(shaderSource: String = CreaturePainter.shaderSource()) {

    private val gfx = AndroidGfx(shaderSource)
    private val painter = CreaturePainter(gfx)

    /** Child hair strands around a round hole (a pill adds more); takes effect at the next [bind]. */
    var childCount: Int
        get() = painter.childCount
        set(value) {
            painter.childCount = value
        }

    /** Debug: draw the DFTL guide strands on top. */
    var showGuides: Boolean
        get() = painter.showGuides
        set(value) {
            painter.showGuides = value
        }

    /** Hole radii added on each side of the frame [layout] fits, e.g. for a pill-shaped hole. */
    var extraHalfWidth = 0f

    /** Accumulated animation time for shader noise; advance it yourself. */
    var timeSec: Float
        get() = painter.timeSec
        set(value) {
            painter.timeSec = value
        }

    /** Camera-hole centre of the last layout, px. */
    val centerX get() = painter.centerX
    val centerY get() = painter.centerY
    /** Pixels per body unit (the hole radius). */
    val scale get() = painter.scale

    /** Prepare for [c]: builds its child strands, sizes the buffers and sets the per-genome colours. */
    fun bind(c: Creature) = painter.bind(c)

    /** Fits the creature (any seed, any pose) into [width]×[height], the same frame for every seed. */
    fun layout(width: Int, height: Int) = painter.layout(width, height, extraHalfWidth)

    /** Puts the camera hole at ([holeX], [holeY]) px with radius [holeRadiusPx] (the overlay's calibrated cutout). */
    fun layoutHole(holeX: Float, holeY: Float, holeRadiusPx: Float) = painter.layoutHole(holeX, holeY, holeRadiusPx)

    /** Pixels → body space (no pose), for touch. */
    fun toBodyX(px: Float) = painter.toBodyX(px)
    fun toBodyY(py: Float) = painter.toBodyY(py)

    /** [layout]s into [width]×[height] and draws. */
    fun draw(canvas: Canvas, width: Int, height: Int) {
        gfx.canvas = canvas
        painter.draw(width, height, extraHalfWidth)
    }

    /** Draws with the current layout (e.g. after [layoutHole]), clipped to [width]×[height]. */
    fun drawLaidOut(canvas: Canvas, width: Int, height: Int) {
        gfx.canvas = canvas
        painter.drawLaidOut(width, height)
    }

    companion object {
        /** The hole shader (`creature.agsl` from :paint's Java resources, packaged into the APK). */
        fun create() = CreatureRenderer(CreaturePainter.shaderSource())
    }
}
