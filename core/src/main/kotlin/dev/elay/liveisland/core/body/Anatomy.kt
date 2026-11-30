package dev.elay.liveisland.core.body

import dev.elay.liveisland.core.seed.Genome
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where everything sits, in body space (origin at the camera hole centre, +y down, unit = hole radius), derived once
 * from a [Genome]. Shared by the simulation (strand roots, arm shoulders) and the painter (shader ball, eyes).
 *
 * The hair ball is an ellipse that contains the hole. It hangs below the hole so the eyes have room: its top is
 * [Genome.crownHeight] above the hole centre and its bottom [Genome.chinDepth] below the eyes. Its width is
 * [Genome.ballWidth] × its height, widened if needed so there's [EYE_MARGIN] of hair beside each eye.
 */
class Anatomy(g: Genome) {
    /** Hair starts this far out from the hole centre (just outside the hole). */
    val hairStart = HAIR_START

    val eyeRadius = g.eyeSize
    /** Right eye centre; the left eye mirrors it (−[eyeX]). */
    val eyeX: Float
    val eyeY: Float

    val ballCX = 0f
    val ballCY: Float
    val ballRX: Float
    val ballRY: Float

    /** Right shoulder; the left one mirrors it. Shoulders sit inside the hair, so the arm pokes out of it. */
    val shoulderX: Float
    val shoulderY: Float
    val upperArm: Float
    val foreArm: Float
    val armThickness = g.armThickness
    val handRadius = g.handSize

    init {
        val a = g.eyeAngle * DEG
        eyeX = g.eyeDistance * sin(a)
        eyeY = g.eyeDistance * cos(a)
        val top = -g.crownHeight
        val bottom = eyeY + eyeRadius + g.chinDepth
        ballCY = (top + bottom) * 0.5f
        ballRY = (bottom - top) * 0.5f
        // Wide enough that the eyes sit well inside the hair even for big, wide-set eyes on a small ball.
        val v = ((eyeY - ballCY) / ballRY).coerceIn(-0.95f, 0.95f)
        val needX = (eyeX + eyeRadius + EYE_MARGIN) / sqrt(1f - v * v)
        ballRX = max(ballRY * g.ballWidth, needX)

        val s = g.armAngle * DEG
        shoulderX = ballCX + SHOULDER_DEPTH * ballRX * sin(s)
        shoulderY = ballCY + SHOULDER_DEPTH * ballRY * cos(s)
        upperArm = g.armLength * 0.52f
        foreArm = g.armLength * 0.48f
    }

    /**
     * Distance from the hole centre along the unit direction ([ux], [uy]) to the ball's edge. The hole centre is
     * inside the ellipse, so there is always exactly one positive hit.
     */
    fun edgeDistance(ux: Float, uy: Float): Float {
        val ax = ux / ballRX
        val ay = uy / ballRY
        val bx = (0f - ballCX) / ballRX
        val by = (0f - ballCY) / ballRY
        val aa = ax * ax + ay * ay
        val ab = ax * bx + ay * by
        val bb = bx * bx + by * by
        return (-ab + sqrt((ab * ab - aa * (bb - 1f)).coerceAtLeast(0f))) / aa
    }

    /** True if (x, y) lies inside the ball's ellipse scaled by [k]. */
    fun insideBall(x: Float, y: Float, k: Float = 1f): Boolean {
        val dx = (x - ballCX) / (ballRX * k)
        val dy = (y - ballCY) / (ballRY * k)
        return dx * dx + dy * dy < 1f
    }

    companion object {
        const val HAIR_START = 1.12f
        /** Hair beyond the outer edge of each eye, at eye height. */
        const val EYE_MARGIN = 0.4f
        /** Shoulders sit at this fraction of the ball radius, under the outer hair. */
        const val SHOULDER_DEPTH = 0.9f
        private const val DEG = (PI / 180).toFloat()
    }
}
