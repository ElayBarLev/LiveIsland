package dev.elay.liveisland.core.mood

import dev.elay.liveisland.core.seed.SplitMix64

/**
 * Blinks on their own timer, as an override layer on top of the mood springs (Vector does the same: blinks are
 * stepped, not interpolated). Close in 60–80 ms, a tiny hold, open in 100–150 ms. Intervals are exponential
 * around the temperament's mean, clamped so it never stares unblinking or flutters.
 *
 * Outputs [left] and [right] closure, 0 = open, 1 = shut. Multiply the eye openness by (1 − closure).
 */
class Blinker(private val rng: SplitMix64, var meanIntervalSec: Float) {
    var left = 0f
        private set
    var right = 0f
        private set

    /** True while a blink (or the gap of a double blink) is in progress. */
    val isBlinking: Boolean get() = blinkT >= 0f || gapLeft > 0f

    private var untilNext = nextInterval()
    private var blinkT = -1f
    private var closeSec = 0.07f
    private var holdSec = 0.03f
    private var openSec = 0.12f
    /** Right-eye lag for unsynced (dizzy) blinks. */
    private var lagSec = 0f
    private var doublesLeft = 0
    private var gapLeft = 0f

    /** Start a blink now (e.g. as an acknowledgement after a tap). */
    fun blinkNow(mood: Mood = Mood.CONTENT) {
        start(mood, allowDouble = false)
    }

    fun update(dt: Float, mood: Mood) {
        if (gapLeft > 0f) {
            gapLeft -= dt
            if (gapLeft <= 0f) start(mood, allowDouble = false)
            return
        }
        if (blinkT < 0f) {
            // Bliss and surprise hold the eyes in place; the timer waits.
            if (mood == Mood.PETTED || mood == Mood.SURPRISED) return
            untilNext -= dt
            if (untilNext <= 0f) start(mood, allowDouble = true)
            return
        }
        blinkT += dt
        left = closure(blinkT)
        right = closure(blinkT - lagSec)
        if (blinkT >= closeSec + holdSec + openSec + lagSec) {
            blinkT = -1f
            left = 0f
            right = 0f
            if (doublesLeft > 0) {
                doublesLeft--
                gapLeft = DOUBLE_GAP_SEC
            } else {
                untilNext = nextInterval() * intervalScale(mood)
            }
        }
    }

    private fun start(mood: Mood, allowDouble: Boolean) {
        val slow = when (mood) {
            Mood.SLEEPY -> 1.8f
            Mood.ANNOYED -> 2f // the flat-lidded slow blink
            else -> 1f
        }
        closeSec = rng.range(0.06f, 0.08f) * slow
        holdSec = rng.range(0.02f, 0.04f) * slow
        openSec = rng.range(0.10f, 0.15f) * slow
        lagSec = if (mood == Mood.DIZZY) rng.range(0.06f, 0.12f) else 0f
        if (allowDouble) {
            val p = when (mood) {
                Mood.SLEEPY -> 0.5f
                Mood.CURIOUS -> 0.2f
                else -> 0.12f
            }
            doublesLeft = if (rng.chance(p)) 1 else 0
        }
        blinkT = 0f
        left = 0f
        right = 0f
    }

    private fun closure(t: Float): Float = when {
        t <= 0f -> 0f
        t < closeSec -> easeInOut(t / closeSec)
        t < closeSec + holdSec -> 1f
        t < closeSec + holdSec + openSec -> 1f - easeInOut((t - closeSec - holdSec) / openSec)
        else -> 0f
    }

    private fun nextInterval(): Float =
        rng.exponential(meanIntervalSec).coerceIn(MIN_INTERVAL_SEC, meanIntervalSec * 2.5f)

    private fun intervalScale(mood: Mood) = when (mood) {
        Mood.SLEEPY -> 0.8f
        Mood.SURPRISED -> 1.5f
        else -> 1f
    }

    private fun easeInOut(x: Float) = x * x * (3f - 2f * x)

    companion object {
        const val MIN_INTERVAL_SEC = 1f
        private const val DOUBLE_GAP_SEC = 0.12f
    }
}
