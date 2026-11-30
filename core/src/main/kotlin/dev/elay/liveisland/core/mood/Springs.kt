package dev.elay.liveisland.core.mood

import kotlin.math.abs
import kotlin.math.exp

/**
 * A bank of critically damped springs over flat arrays, integrated with the exact closed-form solution, so it is
 * stable for any dt (a dropped frame can't make it explode) and allocates nothing.
 *
 * x'' = ω²(target − x) − 2ω·x'  →  with y = x − target, e = e^(−ωdt):
 * y(dt) = (y + (v + ωy)·dt)·e,  v(dt) = (v − (v + ωy)·ω·dt)·e
 */
class CriticalSprings(val size: Int) {
    val position = FloatArray(size)
    val velocity = FloatArray(size)

    /** Advance every spring toward [target] (same length) with speed [omega] rad/s. */
    fun step(target: FloatArray, omega: Float, dt: Float) {
        if (dt <= 0f) return
        val e = exp(-omega * dt)
        for (k in 0 until size) {
            val y = position[k] - target[k]
            val j = velocity[k] + omega * y
            position[k] = target[k] + (y + j * dt) * e
            velocity[k] = (velocity[k] - j * omega * dt) * e
        }
    }

    fun snapTo(values: FloatArray) {
        values.copyInto(position, endIndex = size)
        velocity.fill(0f)
    }

    /** True when every spring is within [posEps] of [target] and moving slower than [velEps] per second. */
    fun isSettled(target: FloatArray, posEps: Float = 0.01f, velEps: Float = 0.05f): Boolean {
        for (k in 0 until size) {
            if (abs(position[k] - target[k]) > posEps || abs(velocity[k]) > velEps) return false
        }
        return true
    }
}

/** One critically damped scalar spring, same maths as [CriticalSprings]. */
class CriticalSpring(var position: Float = 0f, var omega: Float = 8f) {
    var velocity = 0f

    fun step(target: Float, dt: Float): Float {
        if (dt <= 0f) return position
        val e = exp(-omega * dt)
        val y = position - target
        val j = velocity + omega * y
        position = target + (y + j * dt) * e
        velocity = (velocity - j * omega * dt) * e
        return position
    }
}
