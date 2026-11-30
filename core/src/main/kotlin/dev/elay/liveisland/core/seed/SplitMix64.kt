package dev.elay.liveisland.core.seed

import kotlin.math.ln

/**
 * SplitMix64 (Steele, Lea & Flood 2014). Tiny, fast, and fully specified here, so a seed gives the same creature on
 * every JVM, every Android version and every future Kotlin release, which `kotlin.random.Random` doesn't promise.
 * Not thread-safe; give each user its own instance.
 */
class SplitMix64(seed: Long) {
    private var state = seed

    fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        return z xor (z ushr 31)
    }

    /** Uniform in [0, 1). */
    fun nextFloat(): Float = (nextLong() ushr 40).toFloat() * FLOAT_UNIT

    /** Uniform in [0, 1) with double precision. */
    fun nextDouble(): Double = (nextLong() ushr 11).toDouble() * DOUBLE_UNIT

    /** Uniform in [0, bound). */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        return ((nextLong() ushr 33) % bound).toInt()
    }

    /** Uniform in [min, max]. */
    fun range(min: Float, max: Float): Float = min + (max - min) * nextFloat()

    /** Triangular in [min, max], peaked at the middle: mid-range creatures are commoner than extreme ones. */
    fun centred(min: Float, max: Float): Float = min + (max - min) * 0.5f * (nextFloat() + nextFloat())

    fun chance(p: Float): Boolean = nextFloat() < p

    /** Exponentially distributed with the given mean, for timers like blinks and gaze holds. */
    fun exponential(mean: Float): Float = (-ln(1.0 - nextDouble()) * mean).toFloat()

    companion object {
        private const val GOLDEN_GAMMA = -0x61c8864680b583ebL // 0x9E3779B97F4A7C15
        private const val MIX_1 = -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
        private const val MIX_2 = -0x6b2fb644ecceee15L // 0x94D049BB133111EB
        private const val FLOAT_UNIT = 1f / (1 shl 24)
        private const val DOUBLE_UNIT = 1.0 / (1L shl 53)
    }
}
