package dev.elay.liveisland.core.brain

import java.util.TimeZone

/** Wall clock, injected so the brain is testable. Local days matter for "today" budgets and snoozes. */
interface Clock {
    fun nowMs(): Long

    /** Offset of local time from UTC at [ms], in ms. */
    fun utcOffsetMs(ms: Long): Long = 0L

    /** Local calendar day number (days since 1970-01-01 local). */
    fun localDay(ms: Long): Long = Math.floorDiv(ms + utcOffsetMs(ms), DAY_MS)

    /** The first instant of the next local day after [ms]. Ignores a DST change landing exactly at midnight. */
    fun nextLocalMidnight(ms: Long): Long = (localDay(ms) + 1) * DAY_MS - utcOffsetMs(ms)

    companion object {
        const val MINUTE_MS = 60_000L
        const val HOUR_MS = 60 * MINUTE_MS
        const val DAY_MS = 24 * HOUR_MS

        val SYSTEM: Clock = object : Clock {
            override fun nowMs() = System.currentTimeMillis()
            override fun utcOffsetMs(ms: Long) = TimeZone.getDefault().getOffset(ms).toLong()
        }
    }
}

/** A clock you move by hand, for tests and the lab. */
class ManualClock(var now: Long = 0L, var offsetMs: Long = 0L) : Clock {
    override fun nowMs() = now
    override fun utcOffsetMs(ms: Long) = offsetMs
    fun advance(ms: Long) {
        now += ms
    }
}
