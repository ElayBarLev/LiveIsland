package dev.elay.liveisland.core.brain

import dev.elay.liveisland.core.mood.Mood

/** Why the rules chose a mood. Doubles as the "trigger class" for cooldowns and dismissals. */
enum class Trigger {
    NOTHING,
    HIDDEN,
    CHARGING_STARTED,
    BACK_AFTER_BREAK,
    LATE_NIGHT_SESSION,
    READING_OPENED,
    LONG_SOCIAL_SCROLL,
    BATTERY_LOW,
    BATTERY_LOW_AT_NIGHT,
    REPEATED_DISMISSALS,
}

/** The brain's answer: which mood to show and how much it wants to say something about it (0..1). */
data class Verdict(val mood: Mood, val urgency: Float, val trigger: Trigger)

/**
 * Signals → mood, covering the mood table in docs/research/02. PETTED and ANNOYED come from touch and SURPRISED
 * from a shake, all inside [dev.elay.liveisland.core.Creature], so they never appear here.
 *
 * Stateful only for edges ("charging just started", "unlocked after a break", "a reading app just opened"): it
 * remembers the last [Signals] it saw. Call [evaluate] whenever the signals change or on a slow tick (≈ 1 min).
 * Urgency is the input to [ReactionLimiter]: the mood itself always shows, only a reaction (a bubble, a bounce)
 * is rate-limited.
 */
class Rules(private val clock: Clock = Clock.SYSTEM, val config: Config = Config()) {
    data class Config(
        val hungryBatteryPercent: Int = 15,
        val worriedBatteryPercent: Int = 25,
        /** Night for "low battery at night": from this hour… */
        val nightStartHour: Int = 22,
        /** …until this hour. */
        val nightEndHour: Int = 6,
        /** "After midnight" for SLEEPY: hours [0, sleepyEndHour). */
        val sleepyEndHour: Int = 5,
        val sleepySessionMinutes: Int = 15,
        val dizzySocialMinutes: Int = 40,
        val breakMinutes: Int = 30,
        val dismissalsForWorried: Int = 3,
        /** How long an edge-triggered mood (charging, back from a break, reading) lasts. */
        val edgeMoodMs: Long = 2 * Clock.MINUTE_MS,
    )

    private var seenAny = false
    private var wasCharging = false
    private var lastForeground: AppCategory? = null
    private var lockedSinceMs: Long? = null
    private var edgeMood: Mood? = null
    private var edgeTrigger = Trigger.NOTHING
    private var edgeUrgency = 0f
    private var edgeUntilMs = 0L

    /**
     * @param recentDismissals how many reactions the user swiped away recently (from [ReactionLimiter]); several in a
     *   row make it WORRIED ("did I bother you?") instead of more insistent.
     */
    fun evaluate(s: Signals, recentDismissals: Int = 0): Verdict {
        val now = clock.nowMs()
        trackEdges(s, now)
        if (s.hideReasons.isNotEmpty()) return Verdict(Mood.CONTENT, 0f, Trigger.HIDDEN)

        var best = Verdict(Mood.CONTENT, 0f, Trigger.NOTHING)
        fun offer(mood: Mood, urgency: Float, trigger: Trigger) {
            if (urgency > best.urgency) best = Verdict(mood, urgency.coerceIn(0f, 1f), trigger)
        }

        val night = s.localHour >= config.nightStartHour || s.localHour < config.nightEndHour
        if (!s.charging && s.batteryPercent <= config.hungryBatteryPercent) {
            offer(Mood.HUNGRY, 0.5f + (config.hungryBatteryPercent - s.batteryPercent) / 30f, Trigger.BATTERY_LOW)
        }
        if (!s.charging && night && s.batteryPercent <= config.worriedBatteryPercent) {
            offer(Mood.WORRIED, 0.55f, Trigger.BATTERY_LOW_AT_NIGHT)
        }
        if (recentDismissals >= config.dismissalsForWorried) {
            offer(Mood.WORRIED, 0.45f, Trigger.REPEATED_DISMISSALS)
        }
        val social = s.categoryMinutesLastHour[AppCategory.SOCIAL] ?: 0
        if (s.foregroundCategory == AppCategory.SOCIAL && social >= config.dizzySocialMinutes) {
            offer(Mood.DIZZY, 0.5f, Trigger.LONG_SOCIAL_SCROLL)
        }
        if (s.screenOn && s.localHour < config.sleepyEndHour && s.sessionMinutes >= config.sleepySessionMinutes) {
            offer(Mood.SLEEPY, 0.4f, Trigger.LATE_NIGHT_SESSION)
        }
        val edge = edgeMood
        if (edge != null && now < edgeUntilMs) offer(edge, edgeUrgency, edgeTrigger)
        return best
    }

    private fun trackEdges(s: Signals, now: Long) {
        val locked = !s.screenOn || s.minutesSinceUnlock == null
        if (locked) {
            if (lockedSinceMs == null) lockedSinceMs = now
        } else {
            val since = lockedSinceMs
            if (seenAny && since != null && now - since >= config.breakMinutes * Clock.MINUTE_MS) {
                setEdge(Mood.HAPPY, 0.5f, Trigger.BACK_AFTER_BREAK, now)
            }
            lockedSinceMs = null
        }
        if (seenAny && s.charging && !wasCharging) setEdge(Mood.HAPPY, 0.6f, Trigger.CHARGING_STARTED, now)
        if (seenAny && s.foregroundCategory == AppCategory.NEWS && lastForeground != AppCategory.NEWS) {
            setEdge(Mood.CURIOUS, 0.3f, Trigger.READING_OPENED, now)
        }
        wasCharging = s.charging
        lastForeground = s.foregroundCategory
        seenAny = true
    }

    private fun setEdge(mood: Mood, urgency: Float, trigger: Trigger, now: Long) {
        // A stronger live edge isn't replaced by a weaker one.
        if (edgeMood != null && now < edgeUntilMs && edgeUrgency > urgency) return
        edgeMood = mood
        edgeUrgency = urgency
        edgeTrigger = trigger
        edgeUntilMs = now + config.edgeMoodMs
    }
}
