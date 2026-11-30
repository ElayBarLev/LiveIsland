package dev.elay.liveisland.core.body

import dev.elay.liveisland.core.mood.Mood
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** What the tiny arms are doing. One per [Mood] (see [Arms.poseFor]); touch can override it with [REACH_FINGER]. */
enum class ArmPose {
    /** Content: hanging loosely at the sides. */
    REST,
    /** Happy: one hand waves for a couple of seconds, the other goes up a little. */
    WAVE,
    /** Sleepy: one hand rubs an eye, then both droop. */
    RUB_EYES,
    /** Curious: reaches toward where it's looking. */
    REACH,
    /** Dizzy: slow wobbly circles that wind down. */
    WOBBLE,
    /** Hungry: limp, hanging straight down. */
    DROOP,
    /** Worried: hands over the lower half of the eyes (it still peeks). */
    COVER_EYES,
    /** Annoyed: hands on hips with two little huffs. */
    HUFF,
    /** Surprised: both hands up, flailing, winding down. */
    FLAIL,
    /** Petted: hands on its cheeks. */
    CHEEKS,
    /** A finger is down nearby: the nearer hand reaches for it. */
    REACH_FINGER,
}

/**
 * Two tiny arms, each a shoulder pinned inside the hair, a hand on an under-damped spring toward its pose target,
 * and an elbow solved by two-bone IK (bending outward, away from the ball). Gravity makes the hands sag, the phone's
 * acceleration makes them lag, and pose changes swing them over with a little overshoot.
 *
 * Index 0 is the screen-left arm, 1 the right. Body space, un-posed (the painter applies the body pose like it does
 * for the strands). [step] runs at the creature's fixed physics step and allocates nothing.
 */
class Arms(private val a: Anatomy, stiffness: Float = 260f, dampingRatio: Float = 0.55f) {
    val shoulderX = floatArrayOf(-a.shoulderX, a.shoulderX)
    val shoulderY = floatArrayOf(a.shoulderY, a.shoulderY)
    val handX = FloatArray(2)
    val handY = FloatArray(2)
    val elbowX = FloatArray(2)
    val elbowY = FloatArray(2)
    val prevHandX = FloatArray(2)
    val prevHandY = FloatArray(2)
    val prevElbowX = FloatArray(2)
    val prevElbowY = FloatArray(2)

    var pose = ArmPose.REST
        private set

    /** Gravity and the inertial (−phone and −body) acceleration, m/s² in body-space directions. */
    var gravityX = 0f
    var gravityY = 0f
    var inertialX = 0f
    var inertialY = 0f

    /** Where the eyes look (−1..1), for [ArmPose.REACH]. */
    var gazeX = 0f
    var gazeY = 0f

    /** Finger position for [ArmPose.REACH_FINGER]. */
    var fingerX = 0f
    var fingerY = 0f

    private val vx = FloatArray(2)
    private val vy = FloatArray(2)
    private val tx = FloatArray(2)
    private val ty = FloatArray(2)
    private val k = stiffness
    private val c = 2f * dampingRatio * sqrt(stiffness)
    private val reach = a.upperArm + a.foreArm
    private var poseTime = 0f
    private var reachSide = 1
    private val restOutX: Float
    private val restOutY: Float

    init {
        // Rest direction: the shoulder's angle from straight down, minus 26°, at 88% of the reach.
        val ang = kotlin.math.atan2(a.shoulderX - a.ballCX, a.shoulderY - a.ballCY) - 0.45f
        restOutX = 0.88f * sin(ang)
        restOutY = 0.88f * cos(ang)
        for (i in 0..1) {
            target(i)
            handX[i] = tx[i]
            handY[i] = ty[i]
            solveElbow(i)
        }
        syncPrev()
    }

    /** Switch pose; the hands swing over on their springs. Re-setting the same pose doesn't restart its animation. */
    fun setPose(p: ArmPose) {
        if (p == pose) return
        pose = p
        poseTime = 0f
        if (p == ArmPose.REACH_FINGER) reachSide = if (fingerX < 0f) 0 else 1
        if (p == ArmPose.REACH) reachSide = if (gazeX < -0.05f) 0 else 1
    }

    fun syncPrev() {
        handX.copyInto(prevHandX)
        handY.copyInto(prevHandY)
        elbowX.copyInto(prevElbowX)
        elbowY.copyInto(prevElbowY)
    }

    fun step(h: Float) {
        syncPrev()
        poseTime += h
        if (poseTime > 1000f) poseTime = 100f
        for (i in 0..1) {
            target(i)
            val ax = k * (tx[i] - handX[i]) - c * vx[i] + gravityX * SAG + inertialX * LAG
            val ay = k * (ty[i] - handY[i]) - c * vy[i] + gravityY * SAG + inertialY * LAG
            vx[i] += ax * h
            vy[i] += ay * h
            handX[i] += vx[i] * h
            handY[i] += vy[i] * h
            // The arm can't stretch or fold all the way.
            val dx = handX[i] - shoulderX[i]
            val dy = handY[i] - shoulderY[i]
            val d = hypot(dx, dy)
            val maxD = reach * 0.97f
            val minD = reach * 0.35f
            if (d > maxD || d < minD) {
                val want = d.coerceIn(minD, maxD)
                val s = if (d < 1e-5f) 0f else want / d
                handX[i] = shoulderX[i] + (if (d < 1e-5f) 0f else dx * s)
                handY[i] = shoulderY[i] + (if (d < 1e-5f) want else dy * s)
            }
            solveElbow(i)
        }
    }

    /** Hands still, on target, and no animation running. */
    fun isAtRest(): Boolean {
        if (animating()) return false
        for (i in 0..1) {
            if (abs(vx[i]) > REST_V || abs(vy[i]) > REST_V) return false
        }
        return true
    }

    private fun animating(): Boolean = when (pose) {
        ArmPose.WAVE -> poseTime < WAVE_SEC + 1f
        ArmPose.RUB_EYES -> poseTime < RUB_SEC + 1f
        ArmPose.FLAIL -> poseTime < 2.5f
        ArmPose.WOBBLE -> poseTime < WOBBLE_SEC + 1f
        ArmPose.HUFF -> poseTime < 1.2f
        else -> false
    }

    /** Pose target for arm [i] into (tx, ty). Written for the right arm and mirrored for the left. */
    private fun target(i: Int) {
        val side = if (i == 0) -1f else 1f
        val sx = shoulderX[i]
        val sy = shoulderY[i]
        val l = reach
        val t = poseTime
        // Resting pose, the base most poses blend back to: hanging down and a little out.
        var x = sx + side * l * restOutX
        var y = sy + l * restOutY
        when (pose) {
            ArmPose.REST -> Unit
            ArmPose.WAVE -> {
                val back = smooth(WAVE_SEC, WAVE_SEC + 0.8f, t)
                if (i == 1) {
                    val wig = sin(TAU * 2.6f * t) * (1f - back)
                    val ang = -0.75f + 0.45f * wig // radians from straight out, − = up
                    x = mix(sx + l * 0.9f * cos(ang), x, back)
                    y = mix(sy + l * 0.9f * sin(ang), y, back)
                } else {
                    x = mix(sx - l * 0.62f, x, back)
                    y = mix(sy - l * 0.05f, y, back)
                }
            }
            ArmPose.RUB_EYES -> {
                val back = smooth(RUB_SEC, RUB_SEC + 0.8f, t)
                if (i == 1) {
                    val ph = TAU * 2.2f * t
                    val ex = a.eyeX - 0.08f + 0.09f * cos(ph)
                    val ey = a.eyeY + 0.3f * a.eyeRadius + 0.07f * sin(ph)
                    x = mix(ex, sx + l * 0.12f, back)
                    y = mix(ey, sy + l * 0.85f, back)
                } else {
                    x = sx - l * 0.12f
                    y = sy + l * 0.85f
                }
            }
            ArmPose.REACH -> if (i == reachSide) {
                val dx = side * 0.75f + 0.25f * gazeX
                val dy = -0.45f + 0.5f * gazeY
                val n = hypot(dx, dy).coerceAtLeast(1e-3f)
                x = sx + l * 0.95f * dx / n
                y = sy + l * 0.95f * dy / n
            }
            ArmPose.WOBBLE -> {
                val env = 1f - smooth(WOBBLE_SEC - 0.6f, WOBBLE_SEC + 0.6f, t)
                val ph = TAU * 1.3f * t + side * 1.6f
                x = sx + side * l * 0.62f + 0.3f * l * cos(ph) * env
                y = sy + l * 0.28f + 0.3f * l * sin(ph) * env
            }
            ArmPose.DROOP -> {
                x = sx + side * l * 0.1f
                y = sy + l * 0.95f
            }
            ArmPose.COVER_EYES -> {
                x = side * (a.eyeX - 0.05f)
                y = a.eyeY + 0.38f * a.eyeRadius
            }
            ArmPose.HUFF -> {
                val beat = abs(sin(TAU * 1.6f * t)) * (1f - smooth(0.6f, 1.2f, t))
                x = sx + side * l * 0.62f
                y = sy + l * 0.32f - 0.14f * l * beat
            }
            ArmPose.FLAIL -> {
                val env = exp(-t / 0.9f)
                val ang = -0.8f + 0.45f * sin(TAU * 5f * t + (if (i == 0) PI.toFloat() else 0f)) * env
                x = sx + side * l * 0.9f * cos(ang)
                y = sy + l * 0.9f * sin(ang)
            }
            ArmPose.CHEEKS -> {
                x = side * (a.eyeX + a.eyeRadius * 0.75f)
                y = a.eyeY + a.eyeRadius * 0.95f
            }
            ArmPose.REACH_FINGER -> if (i == reachSide) {
                x = fingerX
                y = fingerY
            }
        }
        tx[i] = x
        ty[i] = y
    }

    /** Two-bone IK: elbows down, so the arms droop softly like little noodles whatever the hands do. */
    private fun solveElbow(i: Int) {
        val sx = shoulderX[i]
        val sy = shoulderY[i]
        val dx = handX[i] - sx
        val dy = handY[i] - sy
        val d = hypot(dx, dy).coerceAtLeast(1e-4f)
        val ua = a.upperArm
        val fa = a.foreArm
        val cosA = ((ua * ua + d * d - fa * fa) / (2f * ua * d)).coerceIn(-1f, 1f)
        val sinA = sqrt(1f - cosA * cosA)
        val ux = dx / d
        val uy = dy / d
        val e1x = sx + ua * (cosA * ux - sinA * uy)
        val e1y = sy + ua * (cosA * uy + sinA * ux)
        val e2x = sx + ua * (cosA * ux + sinA * uy)
        val e2y = sy + ua * (cosA * uy - sinA * ux)
        if (e1y >= e2y) {
            elbowX[i] = e1x
            elbowY[i] = e1y
        } else {
            elbowX[i] = e2x
            elbowY[i] = e2y
        }
    }

    companion object {
        /** Hand sag per m/s² of gravity: at k = 260, 1 g sags the hands ≈ 0.11 hole radii. */
        private const val SAG = 3f
        /** Hand lag per m/s² of inertial acceleration. */
        private const val LAG = 0.8f
        private const val REST_V = 0.03f
        private const val WAVE_SEC = 2.2f
        private const val RUB_SEC = 2.4f
        private const val WOBBLE_SEC = 2.6f
        private const val TAU = (2 * PI).toFloat()

        fun poseFor(m: Mood): ArmPose = when (m) {
            Mood.CONTENT -> ArmPose.REST
            Mood.HAPPY -> ArmPose.WAVE
            Mood.SLEEPY -> ArmPose.RUB_EYES
            Mood.CURIOUS -> ArmPose.REACH
            Mood.DIZZY -> ArmPose.WOBBLE
            Mood.HUNGRY -> ArmPose.DROOP
            Mood.WORRIED -> ArmPose.COVER_EYES
            Mood.ANNOYED -> ArmPose.HUFF
            Mood.SURPRISED -> ArmPose.FLAIL
            Mood.PETTED -> ArmPose.CHEEKS
        }

        private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

        private fun smooth(e0: Float, e1: Float, x: Float): Float {
            val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
    }
}
