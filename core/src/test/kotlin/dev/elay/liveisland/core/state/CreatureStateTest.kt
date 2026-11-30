package dev.elay.liveisland.core.state

import dev.elay.liveisland.core.brain.LimiterState
import dev.elay.liveisland.core.mood.Mood
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CreatureStateTest {
    private val full = CreatureState(
        seed = -8_123_456_789_012L,
        mood = Mood.SLEEPY,
        limiter = LimiterState(
            day = 20_000L,
            countToday = 4,
            lastAnyMs = 1_728_000_000_123L,
            lastByMood = mapOf(Mood.HAPPY to 1_728_000_000_000L, Mood.HUNGRY to 1_727_999_000_000L),
            cooldownShift = mapOf(Mood.HAPPY to 2),
            recentDismissals = 2,
            snoozeUntilMs = 1_728_003_600_000L,
        ),
        calibration = Calibration(offsetX = -3.25f, offsetY = 1.1f, scale = 0.875f),
    )

    @Test
    fun roundTrips() {
        assertEquals(full, CreatureState.decode(full.encode()))
        val fresh = CreatureState(seed = 0L)
        assertEquals(fresh, CreatureState.decode(fresh.encode()))
    }

    @Test
    fun floatsRoundTripExactly() {
        val odd = full.copy(calibration = Calibration(0.1f + 0.2f, Float.MIN_VALUE, 1f / 3f))
        assertEquals(odd, CreatureState.decode(odd.encode()))
    }

    @Test
    fun encodingIsVersionedPlainText() {
        val text = full.encode()
        assertEquals("liveisland-creature", text.lineSequence().first())
        assertEquals(true, text.contains("version=${CreatureState.VERSION}\n"))
    }

    @Test
    fun toleratesUnknownKeysAndMoods() {
        val text = full.encode() + "future.key=whatever\nlimiter.last.GRUMPY=5\n"
        assertEquals(full, CreatureState.decode(text))
        val unknownMood = full.encode().replace("mood=SLEEPY", "mood=GRUMPY")
        assertEquals(Mood.CONTENT, CreatureState.decode(unknownMood).mood)
    }

    @Test
    fun refusesGarbageAndNewerVersions() {
        assertFailsWith<IllegalArgumentException> { CreatureState.decode("hello") }
        assertFailsWith<IllegalArgumentException> { CreatureState.decode(full.encode().replace("version=1", "version=99")) }
        assertFailsWith<IllegalArgumentException> { CreatureState.decode("liveisland-creature\nversion=1\n") }
        assertNull(CreatureState.decodeOrNull("liveisland-creature\nversion=2\nseed=1"))
        assertNull(CreatureState.decodeOrNull(null))
    }
}
