package dev.elay.liveisland.core.physics

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The body's centre offset and squash on a slightly under-damped spring (the temperament's stiffness and damping
 * ratio), integrated with semi-implicit Euler at the fixed physics step. The phone's linear acceleration pushes the
 * body the other way (inertia), and [bounce]/[squashImpulse] give the mood beats (happy hop, surprise anticipation,
 * annoyed huff). [accelX]/[accelY] is the body's own acceleration, which the fur feels as −a.
 */
class BodyJiggle(var stiffness: Float, var dampingRatio: Float) {
    var offsetX = 0f
        private set
    var offsetY = 0f
        private set
    /** Squash deviation: scaleY = 1 + squash on top of the mood's squash. */
    var squash = 0f
        private set

    var velocityX = 0f
        private set
    var velocityY = 0f
        private set
    var squashVelocity = 0f
        private set

    var accelX = 0f
        private set
    var accelY = 0f
        private set

    /** Phone linear acceleration in body space, m/s². */
    fun step(h: Float, phoneAccelX: Float, phoneAccelY: Float) {
        val k = stiffness
        val c = 2f * dampingRatio * sqrt(k)
        accelX = -k * offsetX - c * velocityX - ACCEL_GAIN * phoneAccelX
        accelY = -k * offsetY - c * velocityY - ACCEL_GAIN * phoneAccelY
        velocityX += accelX * h
        velocityY += accelY * h
        offsetX = (offsetX + velocityX * h).coerceIn(-MAX_OFFSET, MAX_OFFSET)
        offsetY = (offsetY + velocityY * h).coerceIn(-MAX_OFFSET, MAX_OFFSET)

        // Squash is a bit stiffer than the position so it reads as a wobble, not a slow breath.
        val ks = k * 1.5f
        val cs = 2f * dampingRatio * sqrt(ks)
        squashVelocity += (-ks * squash - cs * squashVelocity) * h
        squash = (squash + squashVelocity * h).coerceIn(-MAX_SQUASH, MAX_SQUASH)
    }

    /** Vertical kick, body units/s (negative = up, a hop). */
    fun bounce(vy: Float) {
        velocityY += vy
    }

    /** Squash kick, 1/s (negative = squash down first, positive = stretch). */
    fun squashImpulse(v: Float) {
        squashVelocity += v
    }

    fun isAtRest(): Boolean =
        abs(offsetX) < POS_EPS && abs(offsetY) < POS_EPS && abs(squash) < POS_EPS &&
            abs(velocityX) < VEL_EPS && abs(velocityY) < VEL_EPS && abs(squashVelocity) < VEL_EPS

    fun reset() {
        offsetX = 0f; offsetY = 0f; squash = 0f
        velocityX = 0f; velocityY = 0f; squashVelocity = 0f
        accelX = 0f; accelY = 0f
    }

    companion object {
        /** Body units/s² per m/s² of phone acceleration: a 15 m/s² shake shifts the body ~0.1 at k = 180. */
        const val ACCEL_GAIN = 1.2f
        const val MAX_OFFSET = 0.35f
        const val MAX_SQUASH = 0.3f
        private const val POS_EPS = 0.004f
        private const val VEL_EPS = 0.02f
    }
}
