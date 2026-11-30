package dev.elay.liveisland.core.brain

/**
 * What the creature knows about the phone, as aggregates only. Never raw screen text, never URLs, and no
 * package names (apps are reduced to their category before they get here).
 */
data class Signals(
    val batteryPercent: Int = 100,
    val charging: Boolean = false,
    val screenOn: Boolean = true,
    /** Minutes since the last unlock, or null if locked. */
    val minutesSinceUnlock: Int? = null,
    /** Length of the current screen-on session in minutes. */
    val sessionMinutes: Int = 0,
    /** Foreground minutes per app category over the last hour. */
    val categoryMinutesLastHour: Map<AppCategory, Int> = emptyMap(),
    /** Category of the current foreground app, if Usage Access is granted. */
    val foregroundCategory: AppCategory? = null,
    /** Local hour, 0–23. */
    val localHour: Int = 12,
    val hideReasons: Set<HideReason> = emptySet(),
)

/** Mirrors android.content.pm.ApplicationInfo.CATEGORY_*, plus OTHER for "undefined". */
enum class AppCategory { GAME, AUDIO, VIDEO, IMAGE, SOCIAL, NEWS, MAPS, PRODUCTIVITY, ACCESSIBILITY, OTHER }

/** Any of these puts the creature in HIDDEN. */
enum class HideReason { SCREEN_OFF, FULLSCREEN, IN_CALL, DO_NOT_DISTURB, POWER_SAVE, THERMAL, USER_SNOOZE }
