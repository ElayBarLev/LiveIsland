package dev.elay.liveisland.core

import dev.elay.liveisland.core.mood.MoodVector
import kotlin.test.Test
import kotlin.test.assertEquals

class MoodVectorTest {
    @Test
    fun namedSlotsWriteThroughToTheBackingArray() {
        val v = MoodVector.neutral()
        v.gazeX = 0.5f
        assertEquals(0.5f, v.values[MoodVector.GAZE_X])
        assertEquals(1f, v.leftOpen)
    }

    @Test
    fun copyFromCopiesEverySlot() {
        val a = MoodVector.neutral().apply { tilt = 0.2f; furLift = -1f }
        val b = MoodVector()
        b.copyFrom(a)
        assertEquals(a.values.toList(), b.values.toList())
    }
}
