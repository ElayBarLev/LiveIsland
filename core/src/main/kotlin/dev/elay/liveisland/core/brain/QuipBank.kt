package dev.elay.liveisland.core.brain

import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.seed.SplitMix64

enum class Lang(val code: String) {
    EN("en"),
    HE("he"),
    ;

    companion object {
        /** From a BCP-47 tag or Java language code ("he", "iw", "he-IL", "en-US"). Unknown → English. */
        fun forTag(tag: String?): Lang {
            val l = tag?.substringBefore('-')?.substringBefore('_')?.lowercase()
            return when (l) {
                "he", "iw" -> HE
                else -> EN
            }
        }
    }
}

/**
 * The hand-written quip bank (docs/decisions.md: wave 1 brain = rules + EN/HE quips). Lines live in
 * `quips.txt` next to this class as a resource, ~10 per mood per language.
 *
 * Tracery-lite: `#slot#` expands from the language's `[slots xx]` section (slots may nest a few levels), or from
 * the `vars` the caller passes (caller vars win). [pick] avoids the last [noRepeatWindow] lines it returned; when a
 * mood has fewer fresh lines than that, it takes the least recently used one.
 *
 * File format: `# comment` (hash + space), `[slots en]` then `name = a | b | c`, `[en HAPPY]` then one line per quip.
 */
class QuipBank(
    private val lines: Map<Lang, Map<Mood, List<String>>>,
    private val slots: Map<Lang, Map<String, List<String>>>,
    seed: Long = 0L,
    val noRepeatWindow: Int = 6,
) {
    private val rng = SplitMix64(seed)
    private val recent = ArrayDeque<String>()

    /** The template behind the last [pick], before slot expansion (for dismissal tracking and tests). */
    var lastTemplate: String? = null
        private set

    /** The raw templates for [mood] in [lang]. */
    fun lines(mood: Mood, lang: Lang): List<String> = lines[lang]?.get(mood).orEmpty()

    fun slotNames(lang: Lang): Set<String> = slots[lang]?.keys.orEmpty()

    /** A line for [mood], or null if the bank has none for it. */
    fun pick(mood: Mood, lang: Lang, vars: Map<String, String> = emptyMap()): String? =
        pick(mapOf(mood to 1f), lang, vars)

    /**
     * A line from a blend of moods: the mood is drawn with the given [weights] (e.g. 0.7 HUNGRY, 0.3 WORRIED),
     * then a fresh line within it.
     */
    fun pick(weights: Map<Mood, Float>, lang: Lang, vars: Map<String, String> = emptyMap()): String? {
        val usable = weights.filter { (m, w) -> w > 0f && lines(m, lang).isNotEmpty() }
        if (usable.isEmpty()) return null
        var r = rng.nextFloat() * usable.values.sum()
        var mood = usable.keys.last()
        for ((m, w) in usable) {
            if (r < w) {
                mood = m
                break
            }
            r -= w
        }
        val pool = lines(mood, lang)
        val keyOf = { i: Int -> "${lang.code}:${mood.name}:$i" }
        val fresh = pool.indices.filter { keyOf(it) !in recent }
        val index = if (fresh.isNotEmpty()) {
            fresh[rng.nextInt(fresh.size)]
        } else {
            pool.indices.minBy { recent.indexOf(keyOf(it)) } // least recently used
        }
        remember(keyOf(index))
        lastTemplate = pool[index]
        return expand(pool[index], lang, vars)
    }

    /** Fill every `#slot#` in [template]. Unknown slots are left as written. */
    fun expand(template: String, lang: Lang, vars: Map<String, String> = emptyMap()): String =
        expand(template, lang, vars, depth = 0)

    private fun expand(template: String, lang: Lang, vars: Map<String, String>, depth: Int): String {
        if (depth > MAX_DEPTH || '#' !in template) return template
        return SLOT.replace(template) { m ->
            val name = m.groupValues[1]
            vars[name] ?: slots[lang]?.get(name)?.let { options ->
                expand(options[rng.nextInt(options.size)], lang, vars, depth + 1)
            } ?: m.value
        }
    }

    private fun remember(key: String) {
        recent.remove(key)
        recent.addLast(key)
        while (recent.size > noRepeatWindow) recent.removeFirst()
    }

    companion object {
        const val RESOURCE = "quips.txt"
        private const val MAX_DEPTH = 4
        private val SLOT = Regex("#([A-Za-z_][A-Za-z0-9_]*)#")
        private val HEADER = Regex("""^\[(\w+)\s+(\w+)]$""")

        /** The bundled EN/HE bank. */
        fun load(seed: Long = 0L): QuipBank {
            val text = QuipBank::class.java.getResourceAsStream(RESOURCE)
                ?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: error("quip bank resource $RESOURCE missing")
            return parse(text, seed)
        }

        fun parse(text: String, seed: Long = 0L): QuipBank {
            val lines = HashMap<Lang, HashMap<Mood, MutableList<String>>>()
            val slots = HashMap<Lang, HashMap<String, List<String>>>()
            var lang: Lang? = null
            var mood: Mood? = null
            var inSlots = false
            for ((n, raw) in text.lineSequence().withIndex()) {
                val line = raw.trim()
                if (line.isEmpty() || line == "#" || line.startsWith("# ")) continue
                val header = HEADER.matchEntire(line)
                if (header != null) {
                    val (a, b) = header.destructured
                    if (a == "slots") {
                        inSlots = true
                        lang = langOf(b, n)
                        mood = null
                    } else {
                        inSlots = false
                        lang = langOf(a, n)
                        mood = Mood.entries.firstOrNull { it.name == b } ?: error("line ${n + 1}: unknown mood $b")
                    }
                    continue
                }
                val l = lang ?: error("line ${n + 1}: text before any [section]")
                if (inSlots) {
                    val name = line.substringBefore('=').trim()
                    val options = line.substringAfter('=', "").split('|').map { it.trim() }.filter { it.isNotEmpty() }
                    require(name.isNotEmpty() && options.isNotEmpty()) { "line ${n + 1}: bad slot" }
                    slots.getOrPut(l) { HashMap() }[name] = options
                } else {
                    lines.getOrPut(l) { HashMap() }.getOrPut(mood!!) { ArrayList() }.add(line)
                }
            }
            return QuipBank(lines, slots, seed)
        }

        private fun langOf(code: String, n: Int) =
            Lang.entries.firstOrNull { it.code == code } ?: error("line ${n + 1}: unknown language $code")
    }
}
