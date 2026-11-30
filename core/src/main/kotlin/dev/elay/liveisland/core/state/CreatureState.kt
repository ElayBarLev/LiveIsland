package dev.elay.liveisland.core.state

import dev.elay.liveisland.core.brain.LimiterState
import dev.elay.liveisland.core.mood.Mood

/**
 * Manual placement correction on top of the reported display cutout (OEM values drift; research/01, Lagoon).
 * Offsets in dp from the cutout centre, +y down; [scale] multiplies the default creature size.
 */
data class Calibration(val offsetX: Float = 0f, val offsetY: Float = 0f, val scale: Float = 1f)

/**
 * Everything about the creature that must survive process death (ColorOS kills background apps freely).
 * Small, and deliberately free of screen content: a seed, a mood, counters and calibration.
 *
 * [encode]/[decode] use a dependency-free `key=value` text format with a version line, so `:platform` can store it
 * in a file or SharedPreferences string without a serialisation library. Unknown keys are ignored (forward
 * compatible), unknown moods fall back to CONTENT, and a newer major version is refused.
 */
data class CreatureState(
    val seed: Long,
    val mood: Mood = Mood.CONTENT,
    val limiter: LimiterState = LimiterState(),
    val calibration: Calibration = Calibration(),
) {
    fun encode(): String = buildString {
        appendLine(MAGIC)
        appendLine("version=$VERSION")
        appendLine("seed=$seed")
        appendLine("mood=${mood.name}")
        appendLine("calibration.offsetX=${calibration.offsetX}")
        appendLine("calibration.offsetY=${calibration.offsetY}")
        appendLine("calibration.scale=${calibration.scale}")
        appendLine("limiter.day=${limiter.day}")
        appendLine("limiter.countToday=${limiter.countToday}")
        appendLine("limiter.lastAnyMs=${limiter.lastAnyMs}")
        appendLine("limiter.recentDismissals=${limiter.recentDismissals}")
        appendLine("limiter.snoozeUntilMs=${limiter.snoozeUntilMs}")
        for (m in Mood.entries) limiter.lastByMood[m]?.let { appendLine("limiter.last.${m.name}=$it") }
        for (m in Mood.entries) limiter.cooldownShift[m]?.let { appendLine("limiter.shift.${m.name}=$it") }
    }

    companion object {
        const val VERSION = 1
        private const val MAGIC = "liveisland-creature"

        /** @throws IllegalArgumentException on text that isn't a creature state or comes from a newer version. */
        fun decode(text: String): CreatureState {
            val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            require(lines.firstOrNull() == MAGIC) { "not a creature state" }
            val kv = HashMap<String, String>()
            for (line in lines.drop(1)) {
                val eq = line.indexOf('=')
                if (eq > 0) kv[line.substring(0, eq)] = line.substring(eq + 1)
            }
            val version = kv["version"]?.toIntOrNull() ?: throw IllegalArgumentException("missing version")
            require(version in 1..VERSION) { "unsupported creature state version $version" }
            val seed = kv["seed"]?.toLongOrNull() ?: throw IllegalArgumentException("missing seed")

            fun long(key: String, default: Long) = kv[key]?.toLongOrNull() ?: default
            fun int(key: String, default: Int) = kv[key]?.toIntOrNull() ?: default
            fun float(key: String, default: Float) = kv[key]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: default
            fun mood(name: String?) = Mood.entries.firstOrNull { it.name == name }

            val last = HashMap<Mood, Long>()
            val shift = HashMap<Mood, Int>()
            for ((k, v) in kv) {
                when {
                    k.startsWith("limiter.last.") -> {
                        val m = mood(k.removePrefix("limiter.last.")) ?: continue
                        last[m] = v.toLongOrNull() ?: continue
                    }
                    k.startsWith("limiter.shift.") -> {
                        val m = mood(k.removePrefix("limiter.shift.")) ?: continue
                        shift[m] = v.toIntOrNull() ?: continue
                    }
                }
            }
            return CreatureState(
                seed = seed,
                mood = mood(kv["mood"]) ?: Mood.CONTENT,
                limiter = LimiterState(
                    day = long("limiter.day", Long.MIN_VALUE),
                    countToday = int("limiter.countToday", 0),
                    lastAnyMs = long("limiter.lastAnyMs", Long.MIN_VALUE),
                    lastByMood = last,
                    cooldownShift = shift,
                    recentDismissals = int("limiter.recentDismissals", 0),
                    snoozeUntilMs = long("limiter.snoozeUntilMs", Long.MIN_VALUE),
                ),
                calibration = Calibration(
                    offsetX = float("calibration.offsetX", 0f),
                    offsetY = float("calibration.offsetY", 0f),
                    scale = float("calibration.scale", 1f),
                ),
            )
        }

        /** [decode], or null for missing/corrupt/newer data (start a fresh creature instead of crashing). */
        fun decodeOrNull(text: String?): CreatureState? =
            text?.let { runCatching { decode(it) }.getOrNull() }
    }
}
