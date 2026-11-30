package dev.elay.liveisland.core.frame

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FrameStateMachineTest {
    private fun FrameStateMachine.run(seconds: Float, atRest: Boolean) {
        var t = 0f
        while (t < seconds) {
            update(0.1f, atRest)
            t += 0.1f
        }
    }

    @Test
    fun stimulusGoesActiveThenIdleOnceAtRest() {
        val m = FrameStateMachine(settleSec = 0.75f, idleBeforeSleepSec = 20f)
        assertEquals(FrameState.IDLE, m.state)
        m.stimulus()
        assertEquals(FrameState.ACTIVE, m.state)
        m.run(5f, atRest = false)
        assertEquals(FrameState.ACTIVE, m.state, "still moving")
        m.run(0.5f, atRest = true)
        assertEquals(FrameState.ACTIVE, m.state, "not at rest long enough")
        m.run(0.4f, atRest = true)
        assertEquals(FrameState.IDLE, m.state)
    }

    @Test
    fun restIsInterruptedByMotion() {
        val m = FrameStateMachine(settleSec = 0.75f)
        m.stimulus()
        m.run(0.6f, atRest = true)
        m.run(0.1f, atRest = false)
        m.run(0.6f, atRest = true)
        assertEquals(FrameState.ACTIVE, m.state)
    }

    @Test
    fun sleepsAfterIdleAndRest() {
        val m = FrameStateMachine(settleSec = 0.75f, idleBeforeSleepSec = 10f)
        m.run(9.5f, atRest = true)
        assertEquals(FrameState.IDLE, m.state)
        assertFalse(m.isDrowsy)
        m.run(0.6f, atRest = true)
        assertTrue(m.isDrowsy)
        m.run(1f, atRest = true)
        assertEquals(FrameState.SLEEP, m.state)
        assertEquals(0f, m.state.targetFps)
        assertFalse(m.state.simRuns || m.state.sensorsOn)
        // Asleep stays asleep without a stimulus.
        m.run(100f, atRest = true)
        assertEquals(FrameState.SLEEP, m.state)
        m.stimulus()
        assertEquals(FrameState.ACTIVE, m.state)
    }

    @Test
    fun drowsyWaitsForRestBeforeSleeping() {
        val m = FrameStateMachine(settleSec = 0.75f, idleBeforeSleepSec = 1f)
        m.run(5f, atRest = false)
        assertEquals(FrameState.IDLE, m.state)
        assertTrue(m.isDrowsy)
        m.run(1f, atRest = true)
        assertEquals(FrameState.SLEEP, m.state)
    }

    @Test
    fun touchBoostsAndReleaseSettlesThroughActive() {
        val m = FrameStateMachine()
        m.touch(true)
        assertEquals(FrameState.TOUCH, m.state)
        assertEquals(null, m.state.targetFps, "touch boost is the system's call")
        m.stimulus()
        m.run(5f, atRest = true)
        assertEquals(FrameState.TOUCH, m.state, "nothing leaves TOUCH but lifting the finger")
        m.touch(false)
        assertEquals(FrameState.ACTIVE, m.state)
        m.run(1f, atRest = true)
        assertEquals(FrameState.IDLE, m.state)
    }

    @Test
    fun touchWakesFromSleep() {
        val m = FrameStateMachine(idleBeforeSleepSec = 0f)
        m.run(1f, atRest = true)
        assertEquals(FrameState.SLEEP, m.state)
        m.touch(true)
        assertEquals(FrameState.TOUCH, m.state)
    }

    @Test
    fun hiddenOverridesEverything() {
        val m = FrameStateMachine()
        m.touch(true)
        m.setHidden(true)
        assertEquals(FrameState.HIDDEN, m.state)
        m.stimulus()
        m.touch(true)
        m.wake()
        m.run(60f, atRest = true)
        m.run(1f, atRest = false)
        assertEquals(FrameState.HIDDEN, m.state)
        m.setHidden(false)
        assertEquals(FrameState.IDLE, m.state, "un-hiding returns to IDLE")
        assertFalse(m.touching, "a finger that was down when hidden doesn't count")
    }

    @Test
    fun wakeGoesToIdleNotActive() {
        val m = FrameStateMachine(idleBeforeSleepSec = 0f)
        m.run(1f, atRest = true)
        m.wake()
        assertEquals(FrameState.IDLE, m.state)
    }
}
