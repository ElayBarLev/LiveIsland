package dev.elay.liveisland.core.mood

import dev.elay.liveisland.core.seed.SplitMix64
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Small gaze darts on top of the mood's gaze. The research's "no leering" rule is built in: a gaze target is
 * never held longer than [MAX_HOLD_SEC], each new target is at least [MIN_JUMP] away from the last, and a
 * [glance] at something (a new notification) is capped at [MAX_GLANCE_SEC].
 *
 * Outputs [x], [y]: a gaze offset in the same −1..1 units as [MoodVector.gazeX]. Moves on a fast critically
 * damped spring, so a saccade takes a few tens of milliseconds.
 */
class Saccades(private val rng: SplitMix64, var ratePerSec: Float) {
    var x = 0f
        private set
    var y = 0f
        private set

    /** Where the eyes are heading. */
    var targetX = 0f
        private set
    var targetY = 0f
        private set

    /** True while the eye is still travelling to its target. */
    val isMoving: Boolean get() = hypot(sx.velocity, sy.velocity) > 0.05f || hypot(targetX - x, targetY - y) > 0.01f

    private val sx = CriticalSpring(omega = 45f)
    private val sy = CriticalSpring(omega = 45f)
    private var holdLeft = 0.5f
    private var glancing = false
    private var wanderPhase = 0f

    /** Look briefly at an offset (e.g. toward a notification). Released after at most [MAX_GLANCE_SEC]. */
    fun glance(dx: Float, dy: Float, holdSec: Float = 0.8f) {
        targetX = dx.coerceIn(-1f, 1f)
        targetY = dy.coerceIn(-1f, 1f)
        holdLeft = holdSec.coerceIn(0.1f, MAX_GLANCE_SEC)
        glancing = true
    }

    fun update(dt: Float, mood: Mood) {
        if (mood == Mood.DIZZY && !glancing) {
            // Eyes wander in loops instead of darting.
            wanderPhase += dt * 3f
            targetX = 0.3f * cos(wanderPhase)
            targetY = 0.22f * sin(wanderPhase * 1.3f)
            holdLeft = 0f
        } else {
            holdLeft -= dt
            if (holdLeft <= 0f) pickNext(mood)
        }
        x = sx.step(targetX, dt)
        y = sy.step(targetY, dt)
    }

    private fun pickNext(mood: Mood) {
        glancing = false
        val rateScale = when (mood) {
            Mood.CURIOUS -> 2.5f // quick darts around what caught its eye
            Mood.SLEEPY -> 0.4f
            Mood.PETTED -> 0.3f
            Mood.SURPRISED -> 1.5f
            else -> 1f
        }
        val amplitude = when (mood) {
            Mood.CURIOUS -> 0.18f
            Mood.SLEEPY -> 0.2f
            Mood.PETTED -> 0.1f
            Mood.SURPRISED -> 0.25f
            else -> 0.35f
        }
        // Pick a point in the disc, far enough from the last one that the eye visibly moves.
        var nx = 0f
        var ny = 0f
        for (attempt in 0 until 8) {
            val r = amplitude * sqrt(rng.nextFloat())
            val a = rng.nextFloat() * TWO_PI
            nx = r * cos(a)
            ny = r * sin(a) * 0.7f // eyes travel less vertically
            if (hypot(nx - targetX, ny - targetY) >= min(MIN_JUMP, amplitude)) break
            if (attempt == 7) {
                // Mirror the last target as a guaranteed move.
                nx = -targetX + if (targetX >= 0f) -MIN_JUMP else MIN_JUMP
                ny = -targetY
            }
        }
        targetX = nx.coerceIn(-1f, 1f)
        targetY = ny.coerceIn(-1f, 1f)
        val mean = 1f / (ratePerSec * rateScale).coerceAtLeast(0.05f)
        // A near-centre target means looking straight at the person, so it gets the shortest hold of all.
        val cap = if (hypot(targetX, targetY) < CENTRE_RADIUS) MAX_CENTRE_HOLD_SEC else MAX_HOLD_SEC
        holdLeft = rng.exponential(mean).coerceIn(MIN_HOLD_SEC, cap)
    }

    companion object {
        const val MIN_HOLD_SEC = 0.3f
        const val MAX_HOLD_SEC = 2f
        const val MAX_CENTRE_HOLD_SEC = 0.8f
        const val MAX_GLANCE_SEC = 1f
        const val MIN_JUMP = 0.12f
        private const val CENTRE_RADIUS = 0.08f
        private const val TWO_PI = (2 * Math.PI).toFloat()
    }
}
