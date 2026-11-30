package dev.elay.liveisland.core.brain

import dev.elay.liveisland.core.mood.Mood

/**
 * The persisted counters of a [ReactionLimiter]. Plain data so [dev.elay.liveisland.core.state.CreatureState] can
 * encode it.
 */
data class LimiterState(
    /** Local day ([Clock.localDay]) that [countToday] belongs to. */
    val day: Long = Long.MIN_VALUE,
    val countToday: Int = 0,
    val lastAnyMs: Long = Long.MIN_VALUE,
    val lastByMood: Map<Mood, Long> = emptyMap(),
    /** Each dismissal doubles a mood's cooldown: cooldown = base · 2^shift. */
    val cooldownShift: Map<Mood, Int> = emptyMap(),
    /** Recent dismissals in a row, reset by an engagement. Feeds [Rules.evaluate]. */
    val recentDismissals: Int = 0,
    val snoozeUntilMs: Long = Long.MIN_VALUE,
)

/**
 * Gate for *unprompted* reactions (a bubble, a bounce the user didn't ask for). Docs/research/02 § "Anti-annoyance
 * rules are the actual product": a global daily budget, a minimum gap between any two reactions, a per-mood
 * cooldown, a dismissal doubles that mood's cooldown, and the user can snooze for an hour or for the rest of today.
 *
 * Reactions to the user's own touch (boop, petting) are prompted and never go through here.
 */
class ReactionLimiter(
    private val clock: Clock = Clock.SYSTEM,
    val config: Config = Config(),
    initial: LimiterState = LimiterState(),
) {
    data class Config(
        val dailyBudget: Int = 6,
        val minGapMs: Long = 20 * Clock.MINUTE_MS,
        val baseCooldownMs: Long = 2 * Clock.HOUR_MS,
        /** Per-mood overrides of [baseCooldownMs]. */
        val cooldownMs: Map<Mood, Long> = mapOf(
            Mood.HUNGRY to 3 * Clock.HOUR_MS, // "rare reminders only"
            Mood.WORRIED to 3 * Clock.HOUR_MS,
        ),
        /** Dismissals stop doubling past base · 2^maxShift (2 h · 16 = 32 h by default). */
        val maxShift: Int = 4,
    )

    enum class Snooze { HOUR, TODAY }

    private var day = initial.day
    private var countToday = initial.countToday
    private var lastAnyMs = initial.lastAnyMs
    private val lastByMood = HashMap(initial.lastByMood)
    private val shift = HashMap(initial.cooldownShift)
    private var recentDismissals = initial.recentDismissals
    private var snoozeUntilMs = initial.snoozeUntilMs

    val state: LimiterState
        get() = LimiterState(day, countToday, lastAnyMs, HashMap(lastByMood), HashMap(shift), recentDismissals, snoozeUntilMs)

    val isSnoozed: Boolean get() = clock.nowMs() < snoozeUntilMs

    val dismissalsInARow: Int get() = recentDismissals

    fun remainingToday(): Int {
        rollDay(clock.nowMs())
        return (config.dailyBudget - countToday).coerceAtLeast(0)
    }

    fun cooldownMs(mood: Mood): Long {
        val base = config.cooldownMs[mood] ?: config.baseCooldownMs
        return base shl (shift[mood] ?: 0)
    }

    /** May an unprompted [mood] reaction happen now? Doesn't record anything. */
    fun allowed(mood: Mood): Boolean {
        val now = clock.nowMs()
        rollDay(now)
        if (now < snoozeUntilMs) return false
        if (countToday >= config.dailyBudget) return false
        if (lastAnyMs != Long.MIN_VALUE && now - lastAnyMs < config.minGapMs) return false
        val last = lastByMood[mood]
        if (last != null && now - last < cooldownMs(mood)) return false
        return true
    }

    /** [allowed], and if so record the reaction. */
    fun tryReact(mood: Mood): Boolean {
        if (!allowed(mood)) return false
        record(mood)
        return true
    }

    /** Count a reaction that happened. */
    fun record(mood: Mood) {
        val now = clock.nowMs()
        rollDay(now)
        countToday++
        lastAnyMs = now
        lastByMood[mood] = now
    }

    /** The user swiped a [mood] reaction away: double that mood's cooldown. */
    fun dismissed(mood: Mood) {
        shift[mood] = ((shift[mood] ?: 0) + 1).coerceAtMost(config.maxShift)
        recentDismissals++
    }

    /** The user engaged with a [mood] reaction (tapped it, petted back): reset its cooldown to base. */
    fun engaged(mood: Mood) {
        shift.remove(mood)
        recentDismissals = 0
    }

    fun snooze(kind: Snooze) {
        val now = clock.nowMs()
        snoozeUntilMs = when (kind) {
            Snooze.HOUR -> now + Clock.HOUR_MS
            Snooze.TODAY -> clock.nextLocalMidnight(now)
        }
    }

    fun unsnooze() {
        snoozeUntilMs = Long.MIN_VALUE
    }

    private fun rollDay(now: Long) {
        val today = clock.localDay(now)
        if (today != day) {
            day = today
            countToday = 0
        }
    }
}
