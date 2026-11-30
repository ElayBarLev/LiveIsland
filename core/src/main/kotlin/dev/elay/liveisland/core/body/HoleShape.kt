package dev.elay.liveisland.core.body

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The black shape the creature wraps, in body space: normally the round camera hole (radius 1, the unit of body
 * space), and a horizontal **pill** (stadium) when the system island (ColorOS Fluid Cloud capsule) expands around
 * the lens.
 *
 * A stadium is every point within [radius] of the horizontal segment from (`centerX − halfLength`, 0) to
 * (`centerX + halfLength`, 0). [halfLength] = 0 is a circle. [centerX] lets the capsule sit off-centre on the lens
 * (capsules aren't always symmetric around the camera); the lens itself stays at the origin.
 *
 * The current shape follows the target ([setTarget]) on an under-damped spring with a short anticipation, so the
 * hole squeezes a touch before it stretches and overshoots a little before settling; the hair roots ride on it and
 * the strands lag behind (secondary motion). [step] runs at the creature's fixed physics step and allocates nothing.
 *
 * **Roots:** the hair is parametrised around the stadium so it glides smoothly as the shape changes. Two half-circle
 * caps keep their angle (a root on the right cap at angle θ is always at `capRight + (radius + off)·(cosθ, sinθ)`), and
 * the two straight sides carry roots at a fraction `v` (0 = left end, 1 = right end) of their length, so the caps
 * slide apart and the sides stretch between them. See [rootX]/[rootY].
 */
class HoleShape {
    /** Current (animated) shape. */
    var centerX = 0f
        private set
    var halfLength = 0f
        private set
    var radius = 1f
        private set

    /** Where the shape is heading. */
    var targetCenterX = 0f
        private set
    var targetHalfLength = 0f
        private set
    var targetRadius = 1f
        private set

    /** Bumped whenever the current shape changes, so drawing code can cache anything derived from it. */
    var revision = 0
        private set

    private var vCenter = 0f
    private var vHalf = 0f
    private var vRadius = 0f
    private var anticipateLeft = 0f
    private var fromHalf = 0f
    private var fromCenter = 0f
    private var fromRadius = 1f

    /** Animate toward a new shape. [halfLength] ≥ 0 and [radius] > 0 in hole radii; [centerX] in hole radii. */
    fun setTarget(halfLength: Float, centerX: Float = 0f, radius: Float = 1f) {
        val l = if (halfLength.isFinite()) halfLength.coerceIn(0f, MAX_HALF_LENGTH) else 0f
        val c = if (centerX.isFinite()) centerX.coerceIn(-MAX_HALF_LENGTH, MAX_HALF_LENGTH) else 0f
        val r = if (radius.isFinite()) radius.coerceIn(MIN_RADIUS, MAX_RADIUS) else 1f
        if (l == targetHalfLength && c == targetCenterX && r == targetRadius) return
        fromHalf = this.halfLength
        fromCenter = this.centerX
        fromRadius = this.radius
        targetHalfLength = l
        targetCenterX = c
        targetRadius = r
        anticipateLeft = ANTICIPATION_SEC
    }

    /** Jump straight to the target (no animation), e.g. for a snapshot or when the overlay first appears. */
    fun snap() {
        centerX = targetCenterX
        halfLength = targetHalfLength
        radius = targetRadius
        vCenter = 0f
        vHalf = 0f
        vRadius = 0f
        anticipateLeft = 0f
        revision++
    }

    fun step(h: Float) {
        if (isAtRest()) return
        // Anticipation: for a moment the spring pulls a little the *other* way (a squeeze before the stretch).
        val k: Float
        val tl: Float
        val tc: Float
        val tr: Float
        if (anticipateLeft > 0f) {
            anticipateLeft -= h
            tl = (fromHalf - ANTICIPATION * (targetHalfLength - fromHalf)).coerceAtLeast(0f)
            tc = fromCenter - ANTICIPATION * (targetCenterX - fromCenter)
            tr = fromRadius - ANTICIPATION * (targetRadius - fromRadius)
            k = STIFFNESS * 1.6f
        } else {
            tl = targetHalfLength
            tc = targetCenterX
            tr = targetRadius
            k = STIFFNESS
        }
        val c = 2f * DAMPING * sqrt(k)
        vHalf += (k * (tl - halfLength) - c * vHalf) * h
        vCenter += (k * (tc - centerX) - c * vCenter) * h
        vRadius += (k * (tr - radius) - c * vRadius) * h
        halfLength += vHalf * h
        centerX += vCenter * h
        radius += vRadius * h
        if (halfLength < 0f) {
            // Collapsing into a circle: the overshoot goes into the radius instead (a little "gulp").
            vRadius += -vHalf * GULP
            halfLength = 0f
            vHalf = 0f
        }
        radius = radius.coerceIn(MIN_RADIUS * 0.8f, MAX_RADIUS * 1.2f)
        if (anticipateLeft <= 0f && settled()) {
            centerX = targetCenterX
            halfLength = targetHalfLength
            radius = targetRadius
            vCenter = 0f
            vHalf = 0f
            vRadius = 0f
        }
        revision++
    }

    fun isAtRest(): Boolean = anticipateLeft <= 0f && vCenter == 0f && vHalf == 0f && vRadius == 0f &&
        centerX == targetCenterX && halfLength == targetHalfLength && radius == targetRadius

    private fun settled() =
        abs(halfLength - targetHalfLength) < POS_EPS && abs(centerX - targetCenterX) < POS_EPS &&
            abs(radius - targetRadius) < POS_EPS && abs(vHalf) < VEL_EPS && abs(vCenter) < VEL_EPS && abs(vRadius) < VEL_EPS

    /** Velocity of the right cap's centre, body units/s (the left cap moves at `vCenter − vHalf`). For hair inertia. */
    val rightCapVelocity get() = vCenter + vHalf
    val leftCapVelocity get() = vCenter - vHalf

    /** Pushes (x, y) out of the shape grown by [margin]·[radius]; returns false if it was already outside. */
    fun pushOut(x: Float, y: Float, margin: Float, out: FloatArray): Boolean {
        val sx = (x).coerceIn(centerX - halfLength, centerX + halfLength)
        val dx = x - sx
        val r = radius * margin
        val d2 = dx * dx + y * y
        if (d2 >= r * r) return false
        val d = sqrt(d2)
        if (d < 1e-6f) {
            out[0] = x
            out[1] = if (y < 0f) -r else r
        } else {
            out[0] = sx + dx * (r / d)
            out[1] = y * (r / d)
        }
        return true
    }

    /** Distance from (x, y) to the shape's edge: negative inside. */
    fun signedDistance(x: Float, y: Float): Float {
        val dx = x - x.coerceIn(centerX - halfLength, centerX + halfLength)
        return sqrt(dx * dx + y * y) - radius
    }

    /** Root x for a root of [kind] with unit outward normal x [nx], [off] beyond the edge, side fraction [v]. */
    fun rootX(kind: Int, nx: Float, off: Float, v: Float): Float = when (kind) {
        CAP_RIGHT -> centerX + halfLength + (radius + off) * nx
        CAP_LEFT -> centerX - halfLength + (radius + off) * nx
        else -> centerX - halfLength + v * 2f * halfLength
    }

    /** Root y; the outward normal y [ny] is −1 on the top side and +1 on the bottom side. */
    fun rootY(ny: Float, off: Float): Float = (radius + off) * ny

    companion object {
        /** Root kinds: on a cap (keeps its angle) or on a straight side (keeps its fraction of the side). */
        const val CAP_RIGHT = 0
        const val CAP_LEFT = 1
        const val SIDE_TOP = 2
        const val SIDE_BOTTOM = 3

        /**
         * A typical expanded island capsule around the lens, in hole radii: ≈ 8.6 radii wide (4.3× the hole's
         * diameter) and a bit taller than the hole. **A guess** until the OnePlus 15R's Fluid Cloud capsule is
         * measured (M6); real ones span roughly 3–6× the hole's diameter.
         */
        const val TYPICAL_ISLAND_HALF_LENGTH = 3f
        const val TYPICAL_ISLAND_RADIUS = 1.3f

        const val MAX_HALF_LENGTH = 8f
        const val MIN_RADIUS = 0.6f
        const val MAX_RADIUS = 2.5f

        /** ω² of the shape spring, 1/s²: ≈ 2.2 Hz, so a full circle→pill takes ~0.4 s plus a settle. */
        private const val STIFFNESS = 190f
        /** Under-damped: one visible overshoot. */
        private const val DAMPING = 0.5f
        /** The squeeze before the stretch: this fraction of the change, for [ANTICIPATION_SEC]. */
        private const val ANTICIPATION = 0.08f
        private const val ANTICIPATION_SEC = 0.07f
        private const val GULP = 0.12f
        private const val POS_EPS = 0.002f
        private const val VEL_EPS = 0.01f

        /** Angle of the cap roots' range: the right cap spans −π/2..π/2, the left cap π/2..3π/2. */
        const val HALF_PI = (PI / 2).toFloat()
    }
}
