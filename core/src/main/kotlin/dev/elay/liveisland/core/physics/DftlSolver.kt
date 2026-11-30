package dev.elay.liveisland.core.physics

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dynamic Follow-the-Leader (Müller, Kim & Chentanez 2012) over a [StrandField], in body space.
 *
 * One pass per step and zero stretch by construction: every segment is projected back to [StrandField.segmentLength]
 * from its parent, then the velocity is corrected by −[sDamp]·d(i+1)/dt so the chain doesn't swing as if each
 * particle were infinitely heavier than the next. Roots (i = 0) are pinned on the body rim.
 *
 * Forces, all as accelerations in body units/s²: [gravityX]/[gravityY], a uniform [inertialX]/[inertialY] (the
 * phone's −linear acceleration and the body's jiggle, set by the caller), a spring back to the groom, finger
 * combing, and a small noise for [agitation]. The groom points outward along the rim normal, bent by [lift]
 * (−1 = lies flat) and by per-strand [lean] that combing leaves behind and that relaxes over a few seconds.
 *
 * Everything lives in preallocated FloatArrays: [step] allocates nothing.
 */
class DftlSolver(
    val field: StrandField,
    /** Body width : height, as in the genome. The rim is x² + (y·aspect)² = 1. */
    val bodyAspect: Float,
    /** Total strand length in body units. */
    furLength: Float,
) {
    var sDamp = 0.9f
    /** Spring back to the groom, 1/s². */
    var groomStiffness = 160f
    /** Velocity damping, 1/s. */
    var drag = 3f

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
    /** Finger influence radius in body units. */
    var fingerRadius = 0.35f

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
    private var time = 0f

    init {
        field.segmentLength = furLength / (n - 1)
        val a2 = bodyAspect * bodyAspect
        for (s in 0 until field.strandCount) {
            val ang = 2.0 * PI * s / field.strandCount
            val rx = cos(ang).toFloat()
            val ry = (sin(ang) / bodyAspect).toFloat()
            // Gradient of x² + (a·y)² is (2x, 2a²y): the outward normal of the ellipse.
            val gx = rx
            val gy = a2 * ry
            val gl = sqrt(gx * gx + gy * gy)
            field.normalX[s] = gx / gl
            field.normalY[s] = gy / gl
            val root = field.index(s, 0)
            field.x[root] = rx
            field.y[root] = ry
            phase[s] = (s * 2.399963f) % (2f * PI.toFloat()) // golden angle: neighbours jitter out of step
        }
        updateRest()
        layoutAtRest()
    }

    /** Put every particle on its groom, at rest. */
    fun layoutAtRest() {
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
        time += h
        if (time > 1000f) time -= 1000f // keep float precision; the jitter is aperiodic anyway
        val leanDecay = exp(-h / LEAN_RELAX_SEC)
        val combBlend = (COMB_GAIN * h).coerceAtMost(1f)
        val r2 = fingerRadius * fingerRadius
        val groomK = groomStiffness * (1f + 0.6f * lift.coerceAtLeast(0f))
        val dragFactor = exp(-drag * h)
        val agitationAccel = agitation * AGITATION_ACCEL
        val l = field.segmentLength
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
                val reach = fingerRadius + l * (n - 1)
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

            // Follow the leader: collide with the body, then pull back to exactly l from the parent.
            for (i in 1 until n) {
                val k = base + i
                val qx = px[k]
                val qy = py[k]
                var tx = qx
                var ty = qy
                val e = tx * tx + (ty * bodyAspect) * (ty * bodyAspect)
                if (e < 1f) {
                    val inv = 1f / sqrt(e.coerceAtLeast(1e-6f))
                    tx *= inv
                    ty *= inv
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

    /** True when the slowest-to-settle part (fur) is still: under [speed] body units/s and leans relaxed. */
    fun isAtRest(speed: Float = REST_SPEED): Boolean {
        if (maxSpeed > speed) return false
        for (s in 0 until field.strandCount) if (abs(lean[s]) > 0.02f) return false
        return true
    }

    private fun updateRest() {
        val flatten = (-lift).coerceIn(0f, 1f) * MAX_FLATTEN
        val l = field.segmentLength
        for (s in 0 until field.strandCount) {
            val nx = field.normalX[s]
            val ny = field.normalY[s]
            // Counter-clockwise tangent; flat fur lies "downhill" whichever side of the body it's on.
            val tx = -ny
            val ty = nx
            val down = if (ty >= 0f) 1f else -1f
            val theta = (lean[s] + down * flatten).coerceIn(-MAX_BEND, MAX_BEND)
            val c = cos(theta)
            val sn = sin(theta)
            val dirX = nx * c + tx * sn
            val dirY = ny * c + ty * sn
            val base = s * n
            val rx = field.x[base]
            val ry = field.y[base]
            for (i in 0 until n) {
                field.restX[base + i] = rx + dirX * l * i
                field.restY[base + i] = ry + dirY * l * i
            }
        }
    }

    companion object {
        /** Below this the fur counts as still (body units/s). Fur is ~0.07 long, so this is ~10% of a length per second. */
        const val REST_SPEED = 0.008f
        private const val COMB_GAIN = 20f
        private const val LEAN_GAIN = 6f
        private const val LEAN_RELAX_SEC = 1.5f
        private const val MAX_LEAN = 1f
        private const val MAX_FLATTEN = 1.1f
        private const val MAX_BEND = 1.35f
        private const val AGITATION_ACCEL = 6f
        private const val AGITATION_HZ = 7f
    }
}
