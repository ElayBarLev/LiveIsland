package dev.elay.liveisland

import dev.elay.liveisland.core.seed.EyeStyle
import dev.elay.liveisland.core.seed.Genome
import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.body.HoleShape
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.mood.MoodVector
import dev.elay.liveisland.paint.CreaturePainter
import dev.elay.liveisland.render.CreatureView
import kotlin.random.Random

/** Tune the creature before the overlay exists: seed, mood, hair strand count, island shape, background, live fps. */
@SuppressLint("SetTextI18n") // developer screen, English only until the UI gets string resources (review #12)
class CreatureLabActivity : Activity() {

    private lateinit var view: CreatureView
    /** Mirrors at roughly overlay size (the big view is a magnifier). */
    private lateinit var minis: List<CreatureView>
    private lateinit var readout: TextView
    private lateinit var seedField: EditText
    private var seed = 0L
    private var children = CreaturePainter.DEFAULT_CHILDREN
    private var island = false
    private var bgIndex = 0
    private var hidden = false
    /** Eye style override for every seed (null = the genome's own); `--es eyes owl` from the shell. */
    private var eyeStyle: EyeStyle? = null
    private lateinit var eyesButton: Button

    private val tick = object : Runnable {
        override fun run() {
            updateReadout()
            readout.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        seed = savedInstanceState?.getLong(EXTRA_SEED) ?: intent.getLongExtra(EXTRA_SEED, 1L)
        val eyesName = savedInstanceState?.getString(EXTRA_EYES) ?: intent.getStringExtra(EXTRA_EYES)
        eyeStyle = EyeStyle.entries.firstOrNull { it.name.equals(eyesName, ignoreCase = true) }
        island = intent.getBooleanExtra(EXTRA_ISLAND, false)

        setScrollingColumn {
            addView(text("Creature Lab", 24f))

            view = CreatureView(this@CreatureLabActivity).apply {
                setBackgroundColor(BACKGROUNDS[bgIndex])
                contentDescription = "Creature"
            }
            addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)).apply {
                topMargin = dp(8)
            })

            // Real size: the frame is CreaturePainter.FRAME_W × FRAME_H hole radii, so a frame of
            // FRAME_W × r dp shows the creature as it would sit around a hole of radius r dp.
            minis = MINI_HOLE_DP.map { r ->
                CreatureView(this@CreatureLabActivity).apply {
                    drivesCreature = false
                    setBackgroundColor(BACKGROUNDS[bgIndex])
                    layoutParams = LinearLayout.LayoutParams(
                        dp((CreaturePainter.FRAME_W * r).toInt()),
                        dp((CreaturePainter.FRAME_H * r).toInt()),
                    ).apply { marginEnd = dp(8) }
                }
            }
            view.onFrame = { for (m in minis) m.invalidate() }
            addView(LinearLayout(this@CreatureLabActivity).apply {
                setPadding(0, dp(8), 0, 0)
                for (m in minis) addView(m)
                addView(text("Real size around a hole of radius ${MINI_HOLE_DP.joinToString(" / ")} dp", 12f))
            })

            readout = text("", 12f).apply {
                typeface = Typeface.MONOSPACE
                setPadding(0, dp(6), 0, dp(6))
            }
            addView(readout)

            seedField = EditText(this@CreatureLabActivity).apply {
                hint = "Seed"
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                isSingleLine = true
                imeOptions = EditorInfo.IME_ACTION_GO
                setOnEditorActionListener { _, _, _ ->
                    applySeedField()
                    true
                }
            }
            addView(row(
                seedField to 2f,
                button("Show") { applySeedField() } to 1f,
                button("Random") { setSeed(Random.nextLong(1, 1_000_000)) } to 1f,
            ))

            addView(section("Mood"))
            addView(grid(3, Mood.entries.map { m ->
                button(m.name.lowercase().replaceFirstChar { it.uppercase() }) {
                    view.creature.setMood(m)
                    view.wake()
                }
            }))

            addView(section("Hair strands"))
            addView(grid(4, listOf(600, 1200, CreaturePainter.DEFAULT_CHILDREN, 3600).map { n ->
                button("$n") {
                    children = n
                    rebuild()
                }
            }))

            addView(section("Test"))
            addView(grid(3, listOf(
                button("Hidden") {
                    hidden = !hidden
                    view.creature.setHidden(hidden)
                    view.wake()
                },
                button("Background") {
                    bgIndex = (bgIndex + 1) % BACKGROUNDS.size
                    view.setBackgroundColor(BACKGROUNDS[bgIndex])
                    for (m in minis) m.setBackgroundColor(BACKGROUNDS[bgIndex])
                },
                button("Jolt") { jolt() },
                button("Island") {
                    island = !island
                    applyIsland(animate = true)
                },
            )))
            eyeTestButton = button("Eye test: off") { cycleEyeTest() }
            eyesButton = button("Eyes") { cycleEyeStyle() }
            addView(row(eyesButton to 1f, eyeTestButton to 1f))
        }
        rebuild()
        // Scripted screenshots: `am start ... --ei eyeTest N` jumps to preset N.
        repeat(intent.getIntExtra(EXTRA_EYE_TEST, -1) + 1) { cycleEyeTest() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(EXTRA_SEED, seed)
        eyeStyle?.let { outState.putString(EXTRA_EYES, it.name) }
    }

    override fun onResume() {
        super.onResume()
        readout.post(tick)
    }

    override fun onPause() {
        readout.removeCallbacks(tick)
        super.onPause()
    }

    private fun applySeedField() {
        seedField.text.toString().trim().toLongOrNull()?.let { setSeed(it) }
    }

    private fun setSeed(s: Long) {
        seed = s
        rebuild()
    }

    private fun rebuild() {
        seedField.setText(seed.toString())
        val mood = if (::view.isInitialized) view.creature.mood else Mood.CONTENT
        val genome = Genome.from(seed).let { g -> eyeStyle?.let { g.copy(eyeStyle = it) } ?: g }
        eyesButton.text = "Eyes: ${genome.eyeStyle.name.lowercase()}"
        val c = Creature(genome).also {
            it.setMood(mood)
            it.setHidden(hidden)
        }
        view.childCount = children
        view.creature = c
        for (m in minis) {
            m.childCount = children
            m.creature = c
        }
        applyIsland(animate = false)
        updateReadout()
    }

    /** The hole as a typical island capsule (a guess until measured) or the round camera hole. */
    private fun applyIsland(animate: Boolean) {
        val c = view.creature
        if (island) {
            c.setHoleShape(HoleShape.TYPICAL_ISLAND_HALF_LENGTH, 0f, HoleShape.TYPICAL_ISLAND_RADIUS, animate)
        } else {
            c.setHoleShape(0f, animate = animate)
        }
        // Fit the pill in the big view; the real-size minis keep their frame (the pill may be cropped there).
        view.extraHalfWidth = if (island) HoleShape.TYPICAL_ISLAND_HALF_LENGTH + HoleShape.TYPICAL_ISLAND_RADIUS - 1f else 0f
        view.wake()
    }

    /** A sideways shove, as if the phone was flicked. Does nothing until M1's sim reads the acceleration. */
    private fun jolt() {
        val c = view.creature
        c.setLinearAcceleration(30f, -12f)
        view.wake()
        view.postDelayed({
            c.setLinearAcceleration(0f, 0f)
            view.wake()
        }, 120)
    }

    /** Next eye style, kept across seeds. */
    private fun cycleEyeStyle() {
        val current = eyeStyle ?: view.creature.genome.eyeStyle
        eyeStyle = EyeStyle.entries[(current.ordinal + 1) % EyeStyle.entries.size]
        rebuild()
    }

    private var eyeTest = -1
    private lateinit var eyeTestButton: Button

    /**
     * Writes fixed face values so every eye shape can be checked before M1's mood springs exist. Once M1 lands,
     * `step` rewrites `face` every frame, so these presets only flash; delete this when moods drive the face.
     */
    private fun cycleEyeTest() {
        eyeTest = (eyeTest + 1) % EYE_TESTS.size
        val (name, set) = EYE_TESTS[eyeTest]
        val f = view.creature.face
        f.copyFrom(MoodVector.neutral())
        set(f)
        eyeTestButton.text = "Eye test: $name"
        view.wake()
        for (m in minis) m.invalidate()
    }

    private fun updateReadout() {
        val c = view.creature
        val target = c.frameState.targetFps?.let { "%.0f".format(it) } ?: "system"
        readout.text = buildString {
            append("state ${c.frameState}  target $target  measured %.1f fps\n".format(view.measuredFps))
            append("mood ${c.mood}  arms ${c.arms.pose}  hair $children strands on ${Creature.GUIDES} guides\n")
            append("hole L %.2f r %.2f%s\n".format(c.hole.halfLength, c.hole.radius, if (island) "  (island)" else ""))
            append(c.genome.describe())
        }
    }

    private fun section(title: String) = text(title, 16f).apply { setPadding(0, dp(12), 0, dp(4)) }

    private fun row(vararg items: Pair<View, Float>) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        for ((v, w) in items) addView(v, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w))
    }

    private fun grid(columns: Int, items: List<View>) = GridLayout(this).apply {
        columnCount = columns
        for (v in items) {
            addView(v, GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
            ).apply { width = 0 })
        }
    }

    companion object {
        const val EXTRA_SEED = "seed"
        const val EXTRA_EYE_TEST = "eyeTest"
        const val EXTRA_EYES = "eyes"
        /** `--ez island true`: start with the hole as a typical island capsule. */
        const val EXTRA_ISLAND = "island"

        private val EYE_TESTS: List<Pair<String, (MoodVector) -> Unit>> = listOf(
            "neutral" to { _ -> },
            "blink" to { f -> f.leftOpen = 0f; f.rightOpen = 0f },
            "happy ^ ^" to { f -> f.lowerLid = 1f; f.furLift = 0.5f; f.bodySquash = 0.94f },
            "sleepy" to { f -> f.leftOpen = 0.45f; f.rightOpen = 0.4f; f.bodySquash = 0.95f; f.furLift = -0.4f },
            "curious" to { f -> f.eyeScale = 1.12f; f.gazeX = 0.9f; f.gazeY = -0.4f; f.tilt = 0.14f },
            "worried" to { f -> f.lidAngle = 0.8f; f.eyeScale = 0.9f; f.gazeY = 0.5f; f.bodyScale = 0.95f },
            "annoyed" to { f -> f.lidAngle = -0.7f; f.leftOpen = 0.75f; f.rightOpen = 0.75f; f.bodySquash = 0.92f },
            "squint" to { f -> f.squint = 0.8f },
            "surprised" to { f -> f.eyeScale = 1.25f; f.leftOpen = 1.15f; f.rightOpen = 1.15f; f.bodySquash = 1.1f; f.furLift = 1f },
            "wink + agitated" to { f -> f.leftOpen = 0f; f.furAgitation = 1f; f.gazeX = -0.6f },
        )

        /** Hole radii for the real-size mirrors, dp (the OnePlus 15R's cutout is ~9 dp; M6 measures it). */
        private val MINI_HOLE_DP = listOf(9f, 7f)

        /** Status-bar black (where it will live), a mid wallpaper grey, and white. */
        private val BACKGROUNDS = intArrayOf(Color.BLACK, 0xFF5A6270.toInt(), Color.WHITE)
    }
}
