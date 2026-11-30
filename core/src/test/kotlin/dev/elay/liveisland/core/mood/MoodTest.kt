package dev.elay.liveisland.core.mood

import dev.elay.liveisland.core.seed.SplitMix64
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MoodTest {
    @Test
    fun criticalSpringsConvergeWithoutOvershoot() {
        val s = CriticalSprings(MoodVector.SIZE)
        s.snapTo(MoodTargets.of(Mood.CONTENT).values)
        val target = MoodTargets.of(Mood.SURPRISED).values
        val start = s.position.copyOf()
        repeat(120) { s.step(target, 8f, 1f / 60f) } // 2 s at ω = 8
        for (k in 0 until MoodVector.SIZE) {
            assertEquals(target[k], s.position[k], 0.01f, "slot $k")
        }
        assertTrue(s.isSettled(target, posEps = 0.01f, velEps = 0.1f))
        // Critically damped from rest never passes the target.
        s.snapTo(start)
        repeat(600) {
            s.step(target, 8f, 1f / 60f)
            for (k in 0 until MoodVector.SIZE) {
                val lo = minOf(start[k], target[k]) - 1e-5f
                val hi = maxOf(start[k], target[k]) + 1e-5f
                assertTrue(s.position[k] in lo..hi, "slot $k overshot: ${s.position[k]}")
            }
        }
    }

    @Test
    fun springsAreStableForHugeSteps() {
        val s = CriticalSpring(position = 5f, omega = 40f)
        repeat(10) { s.step(0f, 2f) }
        assertTrue(abs(s.position) < 1e-3f && s.position.isFinite())
    }

    @Test
    fun everyMoodHasATargetInRange() {
        for (m in Mood.entries) {
            val v = MoodTargets.of(m)
            assertTrue(v.values.all { it.isFinite() })
            assertTrue(v.gazeX in -1f..1f && v.gazeY in -1f..1f)
            assertTrue(v.leftOpen in 0f..1.5f && v.rightOpen in 0f..1.5f)
            assertTrue(v.bodySquash > 0.5f && v.bodyScale > 0.5f)
            assertTrue(MoodTargets.omega(m) > 0f)
        }
        assertTrue(MoodTargets.of(Mood.PETTED).leftOpen < 0.2f, "petted closes its eyes")
        assertTrue(MoodTargets.of(Mood.HAPPY).lowerLid > 0.8f, "happy makes ^ ^ crescents")
        assertTrue(MoodTargets.of(Mood.SURPRISED).eyeScale >= 1.2f)
    }

    @Test
    fun blinksCloseFastAndOpenSlower() {
        val b = Blinker(SplitMix64(7L), meanIntervalSec = 4f)
        val dt = 0.001f
        var t = 0f
        var blinks = 0
        var closingStart = -1f
        var shutAt = -1f
        val closeTimes = ArrayList<Float>()
        val openTimes = ArrayList<Float>()
        var wasBlinking = false
        while (t < 120f) {
            b.update(dt, Mood.CONTENT)
            t += dt
            val c = b.left
            if (c > 0f && closingStart < 0f) closingStart = t
            if (c >= 0.999f && shutAt < 0f && closingStart >= 0f) {
                shutAt = t
                closeTimes += t - closingStart
            }
            if (c == 0f && shutAt >= 0f) {
                openTimes += t - shutAt
                closingStart = -1f
                shutAt = -1f
            }
            if (b.isBlinking && !wasBlinking) blinks++
            wasBlinking = b.isBlinking
            assertEquals(b.left, b.right, "content blinks are synced")
        }
        assertTrue(blinks in 15..60, "blinks in 2 min at a 4 s mean: $blinks")
        assertTrue(closeTimes.all { it in 0.05f..0.085f }, "close $closeTimes")
        // Open time includes the short hold at the bottom of the blink.
        assertTrue(openTimes.all { it in 0.1f..0.2f }, "open $openTimes")
    }

    @Test
    fun dizzyBlinksAreUnsynced() {
        val b = Blinker(SplitMix64(3L), meanIntervalSec = 3f)
        var differs = false
        repeat(60_000) {
            b.update(0.001f, Mood.DIZZY)
            if (abs(b.left - b.right) > 0.2f) differs = true
        }
        assertTrue(differs)
    }

    @Test
    fun saccadesNeverHoldAStare() {
        for (mood in listOf(Mood.CONTENT, Mood.CURIOUS, Mood.SLEEPY, Mood.PETTED, Mood.HUNGRY)) {
            val s = Saccades(SplitMix64(11L), ratePerSec = 0.25f) // the slowest temperament
            val dt = 1f / 60f
            var lastX = Float.NaN
            var lastY = Float.NaN
            var held = 0f
            var longest = 0f
            repeat(60 * 600) {
                s.update(dt, mood)
                if (hypot(s.targetX - lastX, s.targetY - lastY) < 1e-6f) {
                    held += dt
                } else {
                    held = 0f
                    lastX = s.targetX
                    lastY = s.targetY
                }
                longest = maxOf(longest, held)
                assertTrue(s.x.isFinite() && s.y.isFinite())
            }
            assertTrue(longest <= Saccades.MAX_HOLD_SEC + 0.05f, "$mood held a gaze for $longest s")
        }
    }

    @Test
    fun aGlanceIsBrief() {
        val s = Saccades(SplitMix64(1L), ratePerSec = 0.25f)
        s.glance(0.8f, -0.5f, holdSec = 10f)
        var t = 0f
        while (s.targetX == 0.8f && t < 5f) {
            s.update(1f / 60f, Mood.CONTENT)
            t += 1f / 60f
        }
        assertTrue(t <= Saccades.MAX_GLANCE_SEC + 0.05f, "glance held $t s")
    }
}
