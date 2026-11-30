package dev.elay.liveisland.core.brain

import dev.elay.liveisland.core.mood.Mood
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RulesTest {
    private val clock = ManualClock(now = 1_000_000_000_000L)
    private val rules = Rules(clock)

    @Test
    fun nothingNotableIsContent() {
        val v = rules.evaluate(Signals(minutesSinceUnlock = 3))
        assertEquals(Mood.CONTENT, v.mood)
        assertEquals(0f, v.urgency)
    }

    @Test
    fun lowBatteryIsHungryAndChargingFixesIt() {
        assertEquals(Mood.HUNGRY, rules.evaluate(Signals(batteryPercent = 12, minutesSinceUnlock = 1)).mood)
        clock.advance(10_000)
        val charging = rules.evaluate(Signals(batteryPercent = 12, charging = true, minutesSinceUnlock = 1))
        assertEquals(Mood.HAPPY, charging.mood)
        assertEquals(Trigger.CHARGING_STARTED, charging.trigger)
        clock.advance(5 * Clock.MINUTE_MS)
        assertEquals(Mood.CONTENT, rules.evaluate(Signals(batteryPercent = 14, charging = true, minutesSinceUnlock = 6)).mood)
    }

    @Test
    fun lowBatteryAtNightIsWorried() {
        val v = rules.evaluate(Signals(batteryPercent = 22, localHour = 23, minutesSinceUnlock = 1))
        assertEquals(Mood.WORRIED, v.mood)
        assertEquals(Trigger.BATTERY_LOW_AT_NIGHT, v.trigger)
        assertEquals(Mood.CONTENT, Rules(clock).evaluate(Signals(batteryPercent = 22, localHour = 14, minutesSinceUnlock = 1)).mood)
    }

    @Test
    fun longSessionAfterMidnightIsSleepy() {
        assertEquals(Mood.SLEEPY, rules.evaluate(Signals(localHour = 1, sessionMinutes = 30, minutesSinceUnlock = 30)).mood)
        assertEquals(Mood.CONTENT, Rules(clock).evaluate(Signals(localHour = 1, sessionMinutes = 2, minutesSinceUnlock = 2)).mood)
    }

    @Test
    fun longSocialScrollingIsDizzy() {
        val s = Signals(
            minutesSinceUnlock = 50,
            sessionMinutes = 50,
            foregroundCategory = AppCategory.SOCIAL,
            categoryMinutesLastHour = mapOf(AppCategory.SOCIAL to 45),
        )
        assertEquals(Mood.DIZZY, rules.evaluate(s).mood)
        assertEquals(Mood.CONTENT, Rules(clock).evaluate(s.copy(foregroundCategory = AppCategory.MAPS)).mood)
    }

    @Test
    fun openingANewsAppIsBrieflyCurious() {
        rules.evaluate(Signals(minutesSinceUnlock = 1, foregroundCategory = AppCategory.SOCIAL))
        clock.advance(1_000)
        val v = rules.evaluate(Signals(minutesSinceUnlock = 1, foregroundCategory = AppCategory.NEWS))
        assertEquals(Mood.CURIOUS, v.mood)
        clock.advance(10 * Clock.MINUTE_MS)
        assertEquals(Mood.CONTENT, rules.evaluate(Signals(minutesSinceUnlock = 11, foregroundCategory = AppCategory.NEWS)).mood)
    }

    @Test
    fun unlockAfterABreakIsHappy() {
        rules.evaluate(Signals(screenOn = false))
        clock.advance(45 * Clock.MINUTE_MS)
        val v = rules.evaluate(Signals(minutesSinceUnlock = 0))
        assertEquals(Mood.HAPPY, v.mood)
        assertEquals(Trigger.BACK_AFTER_BREAK, v.trigger)

        val short = Rules(clock)
        short.evaluate(Signals(screenOn = false))
        clock.advance(5 * Clock.MINUTE_MS)
        assertEquals(Mood.CONTENT, short.evaluate(Signals(minutesSinceUnlock = 0)).mood)
    }

    @Test
    fun repeatedDismissalsMakeItWorriedNotLouder() {
        assertEquals(Mood.WORRIED, rules.evaluate(Signals(minutesSinceUnlock = 1), recentDismissals = 3).mood)
    }

    @Test
    fun hiddenHasNoUrgency() {
        val v = rules.evaluate(Signals(batteryPercent = 5, hideReasons = setOf(HideReason.IN_CALL), minutesSinceUnlock = 1))
        assertEquals(0f, v.urgency)
        assertEquals(Trigger.HIDDEN, v.trigger)
    }

    @Test
    fun rulesNeverProduceTouchOrShakeMoods() {
        val r = Rules(clock)
        for (battery in listOf(5, 20, 60)) for (hour in listOf(0, 3, 12, 23)) for (charging in listOf(false, true)) {
            for (cat in AppCategory.entries) {
                clock.advance(Clock.MINUTE_MS)
                val v = r.evaluate(
                    Signals(
                        batteryPercent = battery, charging = charging, localHour = hour, minutesSinceUnlock = 30,
                        sessionMinutes = 45, foregroundCategory = cat, categoryMinutesLastHour = mapOf(cat to 50),
                    ),
                )
                assertTrue(v.mood !in setOf(Mood.PETTED, Mood.ANNOYED, Mood.SURPRISED))
                assertTrue(v.urgency in 0f..1f)
            }
        }
    }
}

class ReactionLimiterTest {
    private val start = 1_700_000_000_000L - Math.floorMod(1_700_000_000_000L, Clock.DAY_MS) + 8 * Clock.HOUR_MS
    private val clock = ManualClock(now = start) // 08:00 UTC
    private val config = ReactionLimiter.Config(
        dailyBudget = 3,
        minGapMs = 10 * Clock.MINUTE_MS,
        baseCooldownMs = Clock.HOUR_MS,
        cooldownMs = emptyMap(),
        maxShift = 3,
    )

    @Test
    fun perMoodCooldownAndGlobalGap() {
        val l = ReactionLimiter(clock, config)
        assertTrue(l.tryReact(Mood.HAPPY))
        assertFalse(l.allowed(Mood.CURIOUS), "global gap")
        clock.advance(11 * Clock.MINUTE_MS)
        assertTrue(l.allowed(Mood.CURIOUS))
        assertFalse(l.allowed(Mood.HAPPY), "happy cooldown is an hour")
        clock.advance(50 * Clock.MINUTE_MS)
        assertTrue(l.allowed(Mood.HAPPY))
    }

    @Test
    fun dailyBudgetResetsAtLocalMidnight() {
        val l = ReactionLimiter(clock, config)
        for (m in listOf(Mood.HAPPY, Mood.CURIOUS, Mood.SLEEPY)) {
            assertTrue(l.tryReact(m))
            clock.advance(15 * Clock.MINUTE_MS)
        }
        assertEquals(0, l.remainingToday())
        assertFalse(l.allowed(Mood.HUNGRY), "budget spent")
        clock.now = start + 16 * Clock.HOUR_MS + 1 // 00:00:00.001 next day
        assertEquals(3, l.remainingToday())
        assertTrue(l.allowed(Mood.HUNGRY))
    }

    @Test
    fun dismissalDoublesThatMoodsCooldownOnly() {
        val l = ReactionLimiter(clock, config)
        assertEquals(Clock.HOUR_MS, l.cooldownMs(Mood.HAPPY))
        l.dismissed(Mood.HAPPY)
        assertEquals(2 * Clock.HOUR_MS, l.cooldownMs(Mood.HAPPY))
        l.dismissed(Mood.HAPPY)
        assertEquals(4 * Clock.HOUR_MS, l.cooldownMs(Mood.HAPPY))
        repeat(5) { l.dismissed(Mood.HAPPY) }
        assertEquals(8 * Clock.HOUR_MS, l.cooldownMs(Mood.HAPPY), "capped at maxShift")
        assertEquals(Clock.HOUR_MS, l.cooldownMs(Mood.CURIOUS))
        assertEquals(7, l.dismissalsInARow)

        l.record(Mood.HAPPY)
        clock.advance(7 * Clock.HOUR_MS)
        assertFalse(l.allowed(Mood.HAPPY))
        clock.advance(Clock.HOUR_MS)
        assertTrue(l.allowed(Mood.HAPPY))

        l.engaged(Mood.HAPPY)
        assertEquals(Clock.HOUR_MS, l.cooldownMs(Mood.HAPPY))
        assertEquals(0, l.dismissalsInARow)
    }

    @Test
    fun snoozeForAnHour() {
        val l = ReactionLimiter(clock, config)
        l.snooze(ReactionLimiter.Snooze.HOUR)
        assertTrue(l.isSnoozed)
        assertFalse(l.allowed(Mood.HAPPY))
        clock.advance(59 * Clock.MINUTE_MS)
        assertFalse(l.allowed(Mood.HAPPY))
        clock.advance(2 * Clock.MINUTE_MS)
        assertTrue(l.allowed(Mood.HAPPY))
    }

    @Test
    fun snoozeForTodayEndsAtLocalMidnight() {
        // UTC+2: local 10:00. Snooze lasts until local midnight, i.e. 22:00 UTC.
        val tz = ManualClock(now = start, offsetMs = 2 * Clock.HOUR_MS)
        val l = ReactionLimiter(tz, config)
        l.snooze(ReactionLimiter.Snooze.TODAY)
        tz.now = start + 14 * Clock.HOUR_MS - 1 // 23:59:59.999 local
        assertFalse(l.allowed(Mood.HAPPY))
        tz.now = start + 14 * Clock.HOUR_MS
        assertTrue(l.allowed(Mood.HAPPY))
        l.snooze(ReactionLimiter.Snooze.HOUR)
        l.unsnooze()
        assertTrue(l.allowed(Mood.HAPPY))
    }

    @Test
    fun stateSurvivesARestart() {
        val l = ReactionLimiter(clock, config)
        l.tryReact(Mood.HAPPY)
        l.dismissed(Mood.HAPPY)
        l.snooze(ReactionLimiter.Snooze.HOUR)
        val revived = ReactionLimiter(clock, config, l.state)
        assertEquals(l.state, revived.state)
        assertTrue(revived.isSnoozed)
        assertEquals(2, revived.remainingToday())
        assertEquals(2 * Clock.HOUR_MS, revived.cooldownMs(Mood.HAPPY))
    }
}

class QuipBankTest {
    private val bank = QuipBank.load(seed = 5L)

    @Test
    fun everyMoodHasLinesInBothLanguages() {
        for (lang in Lang.entries) for (mood in Mood.entries) {
            val n = bank.lines(mood, lang).size
            assertTrue(n >= 8, "$lang $mood has only $n lines")
        }
    }

    @Test
    fun hebrewLinesAreHebrew() {
        for (mood in Mood.entries) {
            assertTrue(bank.lines(mood, Lang.HE).all { line -> line.any { it in 'א'..'ת' } }, "$mood")
        }
    }

    @Test
    fun linesAreShortAndFullyExpanded() {
        for (lang in Lang.entries) for (mood in Mood.entries) {
            repeat(200) {
                val q = assertNotNull(bank.pick(mood, lang))
                assertTrue(q.length <= 60, "too long: $q")
                assertFalse('#' in q, "unexpanded slot: $q")
            }
        }
    }

    @Test
    fun noRepeatInsideTheWindow() {
        for (lang in Lang.entries) for (mood in Mood.entries) {
            val b = QuipBank.load(seed = mood.ordinal.toLong())
            val recent = ArrayDeque<String>()
            val templates = b.lines(mood, lang)
            repeat(100) {
                b.pick(mood, lang)
                // Identify the template that was used by trying each one's slot-free prefix.
                val used = b.lastTemplate
                assertFalse(used in recent, "$lang $mood repeated '$used' within ${b.noRepeatWindow}")
                recent.addLast(used!!)
                if (recent.size > b.noRepeatWindow) recent.removeFirst()
                assertTrue(used in templates)
            }
        }
    }

    @Test
    fun callerVarsFillSlots() {
        val b = QuipBank.parse("[slots en]\nfood = toast\n[en HUNGRY]\n#n#% left, #food# please\n")
        assertEquals("12% left, toast please", b.pick(Mood.HUNGRY, Lang.EN, mapOf("n" to "12")))
        assertEquals(null, b.pick(Mood.HAPPY, Lang.EN))
    }

    @Test
    fun moodWeightsPickTheWeightedMood() {
        val b = QuipBank.parse("[en HUNGRY]\nh1\nh2\n[en WORRIED]\nw1\nw2\n")
        repeat(50) { assertTrue(b.pick(mapOf(Mood.HUNGRY to 1f, Mood.WORRIED to 0f), Lang.EN)!!.startsWith("h")) }
        val seen = (0 until 200).map { b.pick(mapOf(Mood.HUNGRY to 1f, Mood.WORRIED to 1f), Lang.EN)!!.first() }.toSet()
        assertEquals(setOf('h', 'w'), seen)
    }

    @Test
    fun languageTags() {
        assertEquals(Lang.HE, Lang.forTag("iw"))
        assertEquals(Lang.HE, Lang.forTag("he-IL"))
        assertEquals(Lang.EN, Lang.forTag("fr"))
        assertEquals(Lang.EN, Lang.forTag(null))
    }
}
