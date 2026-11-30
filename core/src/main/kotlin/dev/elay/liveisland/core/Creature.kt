package dev.elay.liveisland.core

import dev.elay.liveisland.core.frame.FrameState
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.mood.MoodVector
import dev.elay.liveisland.core.physics.StrandField
import dev.elay.liveisland.core.seed.Genome
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The one object the renderer and the platform talk to. It owns the face (mood springs, blinks, saccades), the
 * body pose (breathing, jiggle) and the fur guide strands, and advances them all in [step].
 *
 * **Coordinates ("body space"):** origin at the body centre, +x right, +y down (screen convention), unit = body
 * half-width. The rim sits at roughly x² + (y·aspect)² = 1. The renderer maps body space to pixels.
 *
 * This is the wave 1 contract between :core and :render. The internals here are placeholders (breathing only,
 * strands at rest); M1 replaces them without changing the public signatures.
 */
class Creature(
    val genome: Genome,
    strandCount: Int = DEFAULT_STRANDS,
    particlesPerStrand: Int = DEFAULT_PARTICLES,
) {
    /** What to draw this frame: mood springs with blink and saccade overrides already applied. */
    val face: MoodVector = MoodVector.neutral()

    /** Whole-body transform on top of the genome shape. */
    val body = BodyPose()

    /** Fur guide strands in body space. Draw segment (s, i-1)→(s, i), lerping prev→current by [alpha]. */
    val strands = StrandField(strandCount, particlesPerStrand)

    var mood: Mood = Mood.CONTENT
        private set

    var frameState: FrameState = FrameState.IDLE
        private set

    /** Render interpolation between the previous and the current fixed physics step, 0..1. */
    var alpha: Float = 1f
        private set

    private var time = 0.0

    init {
        layoutStrandsAtRest()
    }

    fun setMood(m: Mood) {
        mood = m
    }

    /** Advance by real elapsed time. Internally the physics runs at a fixed 60 Hz step. */
    fun step(dtSec: Float) {
        if (frameState == FrameState.HIDDEN) return
        time += dtSec
        body.breath = sin(time * 2 * PI / BREATH_PERIOD_SEC).toFloat()
        body.scaleY = 1f + 0.02f * body.breath
        body.scaleX = 1f / kotlin.math.sqrt(body.scaleY)
    }

    /** Finger input in body space. Velocities in body units per second. */
    fun onTouch(t: TouchInput) {
        frameState = when (t.action) {
            TouchInput.Action.DOWN, TouchInput.Action.MOVE -> FrameState.TOUCH
            TouchInput.Action.UP, TouchInput.Action.CANCEL -> FrameState.ACTIVE
        }
    }

    /** Gravity direction in body space (from TYPE_GRAVITY, rotated to the screen), in m/s². */
    fun setGravity(x: Float, y: Float) {}

    /** Linear acceleration of the phone in body space (from TYPE_LINEAR_ACCELERATION), in m/s². */
    fun setLinearAcceleration(x: Float, y: Float) {}

    /** HIDDEN stops everything; un-hiding returns to IDLE. */
    fun setHidden(hidden: Boolean) {
        frameState = if (hidden) FrameState.HIDDEN else FrameState.IDLE
    }

    private fun layoutStrandsAtRest() {
        val n = strands.strandCount
        val segment = genome.furLength / (strands.perStrand - 1)
        for (s in 0 until n) {
            val a = 2 * PI * s / n
            val dx = cos(a).toFloat()
            val dy = (sin(a) / genome.bodyAspect).toFloat()
            for (i in 0 until strands.perStrand) {
                val k = strands.index(s, i)
                strands.x[k] = dx * (1f + i * segment)
                strands.y[k] = dy * (1f + i * segment)
                strands.prevX[k] = strands.x[k]
                strands.prevY[k] = strands.y[k]
            }
        }
    }

    companion object {
        const val DEFAULT_STRANDS = 96
        const val DEFAULT_PARTICLES = 4
        private const val BREATH_PERIOD_SEC = 3.5
    }
}

/** Whole-body transform. Area-preserving squash: scaleX ≈ 1/√scaleY. */
class BodyPose {
    var offsetX = 0f
    var offsetY = 0f
    var scaleX = 1f
    var scaleY = 1f
    var tilt = 0f

    /** −1..1 breathing phase, for subtle fur/eye motion. */
    var breath = 0f
}

/** A finger event in body space. */
data class TouchInput(
    val action: Action,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val timeMs: Long = 0L,
) {
    enum class Action { DOWN, MOVE, UP, CANCEL }
}
