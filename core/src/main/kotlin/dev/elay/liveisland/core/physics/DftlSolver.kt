package dev.elay.liveisland.core.physics

import dev.elay.liveisland.core.body.HoleShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dynamic Follow-the-Leader (Müller, Kim & Chentanez 2012) over a [StrandField], in body space.
 *
 * One pass per step and zero stretch by construction: every segment is projected back to its strand's
 * [StrandField.segmentLength] from its parent, then the velocity is corrected by −[sDamp]·d(i+1)/dt so the chain
 * doesn't swing as if each particle were infinitely heavier than the next. Roots (i = 0) are pinned to the [hole]
 * where [HairGroom] put them and ride along when it changes shape (the rest of each strand lags behind and settles:
 * secondary motion); particles can't enter the hole (the creature's "body").
 *
 * Forces, all as accelerations in body units/s²: [gravityX]/[gravityY], a uniform [inertialX]/[inertialY] (the
 * phone's −linear acceleration and the body's jiggle, set by the caller), a spring back to the groom, finger
 * combing, and a small noise for [agitation]. The groom grows along each strand's normal and bends by its curl;
 * [lift] fluffs it out (+1: straighter, stiffer) or lays it flat (−1), and per-strand [lean] that combing leaves
 * behind relaxes over a few seconds.
 *
 * Everything lives in preallocated FloatArrays: [step] allocates nothing.
 */
class DftlSolver(val field: StrandField, val hole: HoleShape = HoleShape()) {
    var sDamp = 0.9f
    /** Spring back to the groom, 1/s². */
    var groomStiffness = 70f
    /** Velocity damping, 1/s. */
    var drag = 4f

    var gravityX = 0f
    var gravityY = 0f
    var inertialX = 0f
    var inertialY = 0f

    /** 0..1 fur jitter (dizzy, surprised). */
    var agitation = 0f
    /** −1 flat .. +1 fluffed out. */
    var lift = 0f

    var fingerActive = false
    var fingerX = 0f
    var fingerY = 0f
    var fingerVx = 0f
    var fingerVy = 0f
    /** Finger influence radius in body units (a fingertip is about three hole radii across). */
    var fingerRadius = 1.0f

    /** Per-strand groom rotation left by combing, radians. Relaxes back to 0. */
    val lean = FloatArray(field.strandCount)

    /** Fastest particle displacement in the last step, as a speed in body units/s. */
    var maxSpeed = 0f
        private set

    private val n = field.perStrand
    private val px = FloatArray(field.size)
    private val py = FloatArray(field.size)
    private val cx = FloatArray(field.size)
    private val cy = FloatArray(field.size)
    private val phase = FloatArray(field.strandCount)
    private val pushed = FloatArray(2)
    private var time = 0f
    private var holeRevision = -1

    init {
        for (s in 0 until field.strandCount) {
            phase[s] = (s * 2.399963f) % (2f * PI.toFloat()) // golden angle: neighbours jitter out of step
        }
        field.placeRoots(hole)
        holeRevision = hole.revision
        // The plain groom, for measuring displacement (no lean, no lift).
        updateRest()
        field.restX.copyInto(field.groomX)
        field.restY.copyInto(field.groomY)
        layoutAtRest()
    }

    /** Put every particle on its groom (roots on the hole's current shape), at rest. */
    fun layoutAtRest() {
        field.placeRoots(hole)
        holeRevision = hole.revision
        updateRest()
        for (k in 0 until field.size) {
            field.x[k] = field.restX[k]
            field.y[k] = field.restY[k]
            field.vx[k] = 0f
            field.vy[k] = 0f
        }
        syncPrev()
        maxSpeed = 0f
    }

    /** prev = current, so render interpolation shows no motion while the sim is frozen. */
    fun syncPrev() {
        field.x.copyInto(field.prevX)
        field.y.copyInto(field.prevY)
    }

    /** One fixed step of [h] seconds. Copies current → prev first, for render interpolation. */
    fun step(h: Float) {
        syncPrev()
        if (hole.revision != holeRevision) {
            // The hole changed shape: the roots move with it (after syncPrev, so they interpolate smoothly).
            holeRevision = hole.revision
            field.placeRoots(hole)
        }
        time += h
        if (time > 1000f) time -= 1000f // keep float precision; the jitter is aperiodic anyway
        val leanDecay = exp(-h / LEAN_RELAX_SEC)
        val combBlend = (COMB_GAIN * h).coerceAtMost(1f)
        val r2 = fingerRadius * fingerRadius
        val groomK = groomStiffness * (1f + 0.6f * lift.coerceAtLeast(0f))
        val dragFactor = exp(-drag * h)
        val agitationAccel = agitation * AGITATION_ACCEL
        val x = field.x
        val y = field.y
        val vx = field.vx
        val vy = field.vy
        var maxV2 = 0f

        // Combing leaves a lean on strands whose root is under the finger.
        for (s in 0 until field.strandCount) {
            var ln = lean[s] * leanDecay
            if (fingerActive) {
                val root = field.index(s, 0)
                val dx = x[root] - fingerX
                val dy = y[root] - fingerY
                val reach = fingerRadius + field.length(s)
                val d2 = dx * dx + dy * dy
                if (d2 < reach * reach) {
                    val w = 1f - sqrt(d2) / reach
                    // Tangential finger speed, counter-clockwise tangent = (−ny, nx).
                    val vt = -fingerVx * field.normalY[s] + fingerVy * field.normalX[s]
                    ln += vt * LEAN_GAIN * w * h
                }
            }
            lean[s] = ln.coerceIn(-MAX_LEAN, MAX_LEAN)
        }
        updateRest()

        for (s in 0 until field.strandCount) {
            val base = s * n
            val l = field.segmentLength[s]
            px[base] = x[base]
            py[base] = y[base]
            val jitterPhase = time * AGITATION_HZ * 2f * PI.toFloat() + phase[s]
            val jx = agitationAccel * sin(jitterPhase)
            val jy = agitationAccel * cos(jitterPhase * 1.37f)

            // Predict.
            for (i in 1 until n) {
                val k = base + i
                var fx = gravityX + inertialX + jx + groomK * (field.restX[k] - x[k])
                var fy = gravityY + inertialY + jy + groomK * (field.restY[k] - y[k])
                if (fingerActive) {
                    val dx = x[k] - fingerX
                    val dy = y[k] - fingerY
                    val d2 = dx * dx + dy * dy
                    if (d2 < r2) {
                        val w = 1f - sqrt(d2 / r2)
                        val blend = combBlend * w * w
                        vx[k] += (fingerVx - vx[k]) * blend
                        vy[k] += (fingerVy - vy[k]) * blend
                    }
                }
                vx[k] *= dragFactor
                vy[k] *= dragFactor
                px[k] = x[k] + h * vx[k] + h * h * fx
                py[k] = y[k] + h * vy[k] + h * h * fy
            }

            // Follow the leader: keep out of the hole, then pull back to exactly l from the parent.
            for (i in 1 until n) {
                val k = base + i
                val qx = px[k]
                val qy = py[k]
                var tx = qx
                var ty = qy
                if (hole.pushOut(tx, ty, HOLE_MARGIN, pushed)) {
                    tx = pushed[0]
                    ty = pushed[1]
                }
                var dx = tx - px[k - 1]
                var dy = ty - py[k - 1]
                var len = sqrt(dx * dx + dy * dy)
                if (len < 1e-6f) {
                    dx = field.normalX[s]
                    dy = field.normalY[s]
                    len = 1f
                }
                px[k] = px[k - 1] + dx * (l / len)
                py[k] = py[k - 1] + dy * (l / len)
                cx[k] = px[k] - qx
                cy[k] = py[k] - qy
            }

            // Velocities with the DFTL correction, then commit.
            val invH = 1f / h
            for (i in 1 until n) {
                val k = base + i
                var nvx = (px[k] - x[k]) * invH
                var nvy = (py[k] - y[k]) * invH
                if (i + 1 < n) {
                    nvx -= sDamp * cx[k + 1] * invH
                    nvy -= sDamp * cy[k + 1] * invH
                }
                vx[k] = nvx
                vy[k] = nvy
                // Rest is judged on how far particles actually moved, not on v: the DFTL correction leaves a
                // steady phantom velocity on strands lying along a force (gravity on the bottom fur) that the
                // projection cancels every step, so those strands never move yet never report v = 0.
                val mx = px[k] - x[k]
                val my = py[k] - y[k]
                val m2 = mx * mx + my * my
                if (m2 > maxV2) maxV2 = m2
                x[k] = px[k]
                y[k] = py[k]
            }
        }
        maxSpeed = sqrt(maxV2) / h
    }

    /**
     * A velocity kick ([vx], [vy], body units/s) to every particle within [radius] of ([x], [y]), fading with
     * distance: e.g. an arm pushing out through the hair parts it.
     */
    fun poke(x: Float, y: Float, radius: Float, vx: Float, vy: Float) {
        val r2 = radius * radius
        for (s in 0 until field.strandCount) {
            for (i in 1 until n) {
                val k = s * n + i
                val dx = field.x[k] - x
                val dy = field.y[k] - y
                val d2 = dx * dx + dy * dy
                if (d2 >= r2) continue
                val w = 1f - sqrt(d2 / r2)
                field.vx[k] += vx * w
                field.vy[k] += vy * w
            }
        }
    }

    /** True when the slowest-to-settle part (fur) is still: under [speed] body units/s and leans relaxed. */
    fun isAtRest(speed: Float = REST_SPEED): Boolean {
        if (maxSpeed > speed) return false
        for (s in 0 until field.strandCount) if (abs(lean[s]) > 0.02f) return false
        return true
    }

    private fun updateRest() {
        val flatten = (-lift).coerceIn(0f, 1f) * MAX_FLATTEN
        // Fluffed-out hair stands straighter; flat hair keeps its curl.
        val curlScale = 1f - 0.6f * lift.coerceIn(0f, 1f)
        for (s in 0 until field.strandCount) {
            val l = field.segmentLength[s]
            val bend = field.curl[s] * curlScale
            val nx = field.normalX[s]
            val ny = field.normalY[s]
            // Counter-clockwise tangent; flat fur lies "downhill" whichever side of the body it's on.
            val tx = -ny
            val ty = nx
            val down = if (ty >= 0f) 1f else -1f
            val theta = (lean[s] + down * flatten).coerceIn(-MAX_BEND, MAX_BEND)
            val base = s * n
            var rx = field.x[base]
            var ry = field.y[base]
            field.restX[base] = rx
            field.restY[base] = ry
            for (i in 1 until n) {
                // Segment i turns by the strand's curl once more than segment i−1: a smooth arc.
                val a = theta + bend * (i - 0.5f)
                val c = cos(a)
                val sn = sin(a)
                rx += (nx * c + tx * sn) * l
                ry += (ny * c + ty * sn) * l
                field.restX[base + i] = rx
                field.restY[base + i] = ry
            }
        }
    }

    companion object {
        /** Below this the hair counts as still (body units/s): ~2% of a strand length per second. */
        const val REST_SPEED = 0.012f
        /** Particles stay outside the hole grown by this factor of its radius. */
        const val HOLE_MARGIN = 1.04f
        private const val COMB_GAIN = 20f
        private const val LEAN_GAIN = 2f
        private const val LEAN_RELAX_SEC = 1.5f
        private const val MAX_LEAN = 1f
        private const val MAX_FLATTEN = 1.1f
        private const val MAX_BEND = 1.35f
        private const val AGITATION_ACCEL = 16f
        private const val AGITATION_HZ = 7f
    }
}
