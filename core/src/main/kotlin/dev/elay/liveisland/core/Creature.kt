package dev.elay.liveisland.core

import dev.elay.liveisland.core.body.Anatomy
import dev.elay.liveisland.core.body.ArmPose
import dev.elay.liveisland.core.body.Arms
import dev.elay.liveisland.core.body.HoleShape
import dev.elay.liveisland.core.frame.FrameState
import dev.elay.liveisland.core.frame.FrameStateMachine
import dev.elay.liveisland.core.mood.Blinker
import dev.elay.liveisland.core.mood.CriticalSpring
import dev.elay.liveisland.core.mood.CriticalSprings
import dev.elay.liveisland.core.mood.Mood
import dev.elay.liveisland.core.mood.MoodTargets
import dev.elay.liveisland.core.mood.MoodVector
import dev.elay.liveisland.core.mood.Saccades
import dev.elay.liveisland.core.physics.BodyJiggle
import dev.elay.liveisland.core.physics.DftlSolver
import dev.elay.liveisland.core.physics.HairGroom
import dev.elay.liveisland.core.physics.StrandField
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.SplitMix64
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The one object the renderer and the platform talk to. It owns the face (mood springs, blinks, saccades), the
 * body pose (breathing, jiggle), the hair guide strands and the tiny arms, and advances them all in [step].
 *
 * **The creature:** no visible body. The camera hole is its body: a ball of hair grows all around the hole, two eyes
 * sit in the hair below it and two tiny arms come out of the sides for expressive moments. [anatomy] says where
 * everything is for a round hole; [hole] is the shape it wraps right now (a circle, or a pill while the system island
 * is expanded, see [setHoleShape]).
 *
 * **Coordinates ("body space"):** origin at the camera hole centre, +x right, +y down (screen convention), unit =
 * the hole radius, so the creature scales with the calibrated cutout. The renderer maps body space to pixels.
 *
 * **Who draws what:** [body] is the *final* whole-body transform (mood squash and scale, jiggle and breathing are
 * already folded in) about [BodyPose.pivotX]/[BodyPose.pivotY] (the ball centre). Apply it to the hair ball, the
 * eyes, the strands and the arms alike, but never to the hole, which can't move. [face]'s `bodySquash`/`bodyScale`
 * are informational copies of the mood springs; don't apply them a second time. Strands and arms stay in un-posed
 * body space. The eyes are laid out for a round hole: draw them shifted by ([HoleShape.centerX],
 * [HoleShape.radius] − 1) so they stay centred below a pill.
 *
 * **Moods:** [setMood] sets the brain's base mood. Touch and shakes layer short-lived moods on top (a boop is
 * HAPPY, a slow stroke PETTED, rapid pokes ANNOYED, a shake SURPRISED); [mood] is what's showing now.
 *
 * Not thread-safe: call everything from the thread that draws.
 */
class Creature(
    val genome: Genome,
    particlesPerStrand: Int = DEFAULT_PARTICLES,
) {
    /** What to draw this frame: mood springs with blink and saccade overrides already applied. */
    val face: MoodVector = MoodVector.neutral()

    /** Where the ball, eyes and shoulders sit for this genome. */
    val anatomy = Anatomy(genome)

    /** Whole-body transform on top of the genome shape. */
    val body = BodyPose(anatomy.ballCX, anatomy.ballCY)

    /** The hole the hair wraps, animated toward [setHoleShape]'s target. */
    val hole = HoleShape()

    /**
     * Hair guide strands in body space (particle i of strand s, lerp prev→current by [alpha]). They only shape the
     * motion: the painter draws many more child strands blended from them (`HairChildren`).
     */
    val strands = StrandField(HairGroom.GUIDE_COUNT, particlesPerStrand).also { HairGroom.layout(it, genome, anatomy) }

    /** The tiny arms in body space: shoulder → elbow → hand, lerp prev→current by [alpha]. */
    val arms = Arms(anatomy)

    /** The mood showing now: a touch/shake reaction if one is running, otherwise [baseMood]. */
    var mood: Mood = Mood.CONTENT
        private set

    /** The mood the brain asked for with [setMood]. */
    var baseMood: Mood = Mood.CONTENT
        private set

    var frameState: FrameState = FrameState.IDLE
        private set

    /** Render interpolation between the previous and the current fixed physics step, 0..1. */
    var alpha: Float = 1f
        private set

    /** Seconds of IDLE before the creature dozes off into SLEEP (zero frames). */
    var sleepAfterIdleSec: Float
        get() = machine.idleBeforeSleepSec
        set(v) {
            machine.idleBeforeSleepSec = v
        }

    /** True when fur, body and face springs have all settled (what SLEEP waits for). */
    var isAtRest: Boolean = true
        private set

    private val rng = SplitMix64(genome.seed xor RNG_SALT)
    private val springs = CriticalSprings(MoodVector.SIZE)
    private val blinker = Blinker(rng, genome.temperament.blinkMeanSec)
    private val saccades = Saccades(rng, genome.temperament.saccadeRate)
    private val solver = DftlSolver(strands, hole)
    private val jiggle = BodyJiggle(genome.temperament.stiffness, genome.temperament.damping)
    private val machine = FrameStateMachine()
    private val doze = CriticalSpring(omega = 2.5f)

    private var time = 0.0
    private var accumulator = 0f
    private var breathPhase = 0f
    private var moodChangedAt = -100.0

    private var transient: Mood? = null
    private var transientLeft = 0f

    private var gravityX = 0f
    private var gravityY = STANDARD_GRAVITY
    private var settledGravityX = 0f
    private var settledGravityY = STANDARD_GRAVITY
    private var linAccelX = 0f
    private var linAccelY = 0f

    private var fingerDown = false
    private var fingerX = 0f
    private var fingerY = 0f
    private var fingerVx = 0f
    private var fingerVy = 0f
    private var downAt = 0.0
    private var lastMoveAt = 0.0
    private var strokeDistance = 0f
    private val pokeTimes = DoubleArray(POKES_FOR_ANNOYED) { -100.0 }
    private var pokeIndex = 0

    init {
        springs.snapTo(MoodTargets.of(Mood.CONTENT).values)
        compose()
    }

    /** The brain's mood. A running touch/shake reaction keeps showing until it ends. */
    fun setMood(m: Mood) {
        baseMood = m
        refreshMood()
    }

    /**
     * The shape of the black hole to wrap, in hole radii: [halfLength] = 0 is the round camera hole; > 0 is a
     * horizontal pill (the system island's capsule) [halfLength] beyond the [radius] on each side of its centre,
     * which sits [offsetX] right of the lens. The hole springs over (a squeeze, a stretch with a little overshoot)
     * and the hair rides along and settles; [animate] = false jumps there.
     */
    fun setHoleShape(halfLength: Float, offsetX: Float = 0f, radius: Float = 1f, animate: Boolean = true) {
        hole.setTarget(halfLength, offsetX, radius)
        if (!animate) {
            hole.snap()
            arms.setAnchor(hole.centerX, hole.halfLength, hole.radius - 1f)
            solver.layoutAtRest()
            arms.syncPrev()
            compose()
            return
        }
        if (!hole.isAtRest()) stimulus()
    }

    /** Advance by real elapsed time. Internally the physics runs at a fixed 60 Hz step. */
    fun step(dtSec: Float) {
        val state = machine.state
        if (state == FrameState.HIDDEN || state == FrameState.SLEEP) {
            alpha = 1f
            return
        }
        val dt = if (dtSec.isFinite()) dtSec.coerceIn(0f, MAX_DT) else 0f
        time += dt

        if (transient != null) {
            transientLeft -= dt
            if (transientLeft <= 0f) {
                transient = null
                refreshMood()
            }
        }

        val m = mood
        val target = MoodTargets.of(m)
        springs.step(target.values, MoodTargets.omega(m), dt)
        blinker.update(dt, m)
        val drowsy = machine.isDrowsy
        saccades.update(dt, if (drowsy) Mood.SLEEPY else m)
        doze.step(if (drowsy) 1f else 0f, dt)
        breathPhase += dt * 2f * PI.toFloat() / breathPeriod(m)
        if (breathPhase > 2f * PI.toFloat()) breathPhase -= 2f * PI.toFloat()

        // Fixed 60 Hz physics with an accumulator; drop the backlog after a long stall instead of spiralling.
        val simRuns = machine.state.simRuns
        accumulator += dt
        var steps = 0
        while (accumulator >= FIXED_STEP && steps < MAX_STEPS_PER_FRAME) {
            jiggle.step(FIXED_STEP, linAccelX, linAccelY)
            if (simRuns) {
                hole.step(FIXED_STEP)
                configureSolver()
                solver.step(FIXED_STEP)
                configureArms()
                arms.step(FIXED_STEP)
                pokeHairForArms()
            } else if (drowsy && arms.apply { forceHidden = true }.let { !it.isAtRest() }) {
                // Dozing off in IDLE (no sim): the arms still slip back into the hair before it sleeps.
                configureArms()
                arms.step(FIXED_STEP)
            }
            accumulator -= FIXED_STEP
            steps++
        }
        if (accumulator >= FIXED_STEP) accumulator %= FIXED_STEP
        alpha = if (simRuns) accumulator / FIXED_STEP else 1f

        compose()

        val settled = solver.isAtRest() && arms.isAtRest() && hole.isAtRest() && jiggle.isAtRest() &&
            springs.isSettled(target.values)
        isAtRest = settled && (!drowsy || (!blinker.isBlinking && !saccades.isMoving && doze.position > 0.95f))
        val before = machine.state
        frameState = machine.update(dt, isAtRest)
        if (before.simRuns && !frameState.simRuns) {
            solver.syncPrev()
            arms.syncPrev()
        }
        if (frameState == FrameState.SLEEP) alpha = 1f
    }

    /** Finger input in body space. Velocities in body units per second. */
    fun onTouch(t: TouchInput) {
        if (machine.hidden) return
        when (t.action) {
            TouchInput.Action.DOWN -> {
                machine.touch(true)
                fingerDown = true
                fingerX = t.x
                fingerY = t.y
                fingerVx = t.vx
                fingerVy = t.vy
                downAt = time
                lastMoveAt = time
                strokeDistance = 0f
                pokeTimes[pokeIndex] = time
                pokeIndex = (pokeIndex + 1) % pokeTimes.size
                if (pokeTimes.all { time - it <= POKE_WINDOW_SEC }) {
                    // Rapid repeated pokes: a playful huff, then it forgives.
                    setTransient(Mood.ANNOYED, ANNOYED_SEC)
                    jiggle.squashImpulse(-1.5f)
                }
            }
            TouchInput.Action.MOVE -> {
                if (!fingerDown) return
                val dx = t.x - fingerX
                val dy = t.y - fingerY
                val since = (time - lastMoveAt).toFloat()
                if (t.vx != 0f || t.vy != 0f || since <= 0f) {
                    fingerVx = t.vx
                    fingerVy = t.vy
                } else {
                    fingerVx = dx / since
                    fingerVy = dy / since
                }
                fingerX = t.x
                fingerY = t.y
                lastMoveAt = time
                strokeDistance += hypot(dx, dy)
                val speed = hypot(fingerVx, fingerVy)
                if (transient != Mood.ANNOYED && strokeDistance >= PET_DISTANCE &&
                    time - downAt >= PET_MIN_SEC && speed <= PET_MAX_SPEED
                ) {
                    setTransient(Mood.PETTED, Float.POSITIVE_INFINITY)
                }
            }
            TouchInput.Action.UP, TouchInput.Action.CANCEL -> {
                if (!fingerDown) return
                fingerDown = false
                machine.touch(false)
                if (transient == Mood.PETTED) {
                    transientLeft = PETTED_LINGER_SEC
                } else if (t.action == TouchInput.Action.UP && transient != Mood.ANNOYED &&
                    time - downAt <= TAP_MAX_SEC && strokeDistance <= TAP_MAX_DISTANCE
                ) {
                    boop()
                }
            }
        }
        frameState = machine.state
    }

    /** Gravity direction in body space (from TYPE_GRAVITY, rotated to the screen), in m/s². */
    fun setGravity(x: Float, y: Float) {
        if (!x.isFinite() || !y.isFinite()) return
        gravityX = x
        gravityY = y
        if (hypot(x - settledGravityX, y - settledGravityY) > TILT_STIMULUS) {
            settledGravityX = x
            settledGravityY = y
            stimulus()
        }
    }

    /** Linear acceleration of the phone in body space (from TYPE_LINEAR_ACCELERATION), in m/s². */
    fun setLinearAcceleration(x: Float, y: Float) {
        if (!x.isFinite() || !y.isFinite()) return
        linAccelX = x
        linAccelY = y
        val a = hypot(x, y)
        if (a > SHAKE_THRESHOLD && !fingerDown && !machine.hidden) {
            setTransient(Mood.SURPRISED, SURPRISED_SEC)
            stimulus()
        } else if (a > MOVE_STIMULUS) {
            stimulus()
        }
    }

    /** HIDDEN stops everything; un-hiding returns to IDLE. */
    fun setHidden(hidden: Boolean) {
        machine.setHidden(hidden)
        if (hidden) {
            fingerDown = false
        } else {
            accumulator = 0f
            alpha = 1f
            solver.syncPrev()
            arms.syncPrev()
        }
        frameState = machine.state
    }

    /** Look briefly toward a gaze point (−1..1, like [MoodVector.gazeX]), e.g. at a new notification. ≤ 1 s. */
    fun glance(x: Float, y: Float) {
        saccades.glance(x - springs.position[MoodVector.GAZE_X], y - springs.position[MoodVector.GAZE_Y])
        machine.wake()
        frameState = machine.state
    }

    /** Leave SLEEP for IDLE (e.g. the screen came back on) without asking for 60 fps. */
    fun wake() {
        machine.wake()
        frameState = machine.state
    }

    private fun boop() {
        setTransient(Mood.HAPPY, BOOP_SEC)
        jiggle.bounce(-1.2f)
        jiggle.squashImpulse(-2f)
        blinker.blinkNow(Mood.HAPPY)
    }

    private fun stimulus() {
        machine.stimulus()
        frameState = machine.state
    }

    private fun setTransient(m: Mood, seconds: Float) {
        transient = m
        transientLeft = seconds
        refreshMood()
    }

    private fun refreshMood() {
        val next = transient ?: baseMood
        if (next == mood) return
        mood = next
        moodChangedAt = time
        when (next) {
            Mood.SURPRISED -> jiggle.squashImpulse(-2.5f) // anticipation squash, then the spring overshoots tall
            Mood.HAPPY -> jiggle.bounce(-0.8f)
            Mood.ANNOYED -> jiggle.squashImpulse(-1f)
            else -> Unit
        }
        if (machine.state == FrameState.SLEEP) machine.wake()
        stimulus()
    }

    private fun configureSolver() {
        solver.gravityX = gravityX * FUR_GRAVITY_GAIN
        solver.gravityY = gravityY * FUR_GRAVITY_GAIN
        // The fur lags the phone (−linear acceleration) and the body's own jiggle.
        solver.inertialX = -linAccelX * FUR_ACCEL_GAIN - jiggle.accelX * FUR_BODY_GAIN
        solver.inertialY = -linAccelY * FUR_ACCEL_GAIN - jiggle.accelY * FUR_BODY_GAIN
        // Agitation is a short burst after a mood change ("short loop, then rest"), not a permanent jitter.
        val sinceChange = (time - moodChangedAt).toFloat()
        solver.agitation = face.furAgitation * exp(-sinceChange / AGITATION_DECAY_SEC)
        solver.lift = face.furLift
        solver.fingerActive = fingerDown
        solver.fingerX = fingerX
        solver.fingerY = fingerY
        solver.fingerVx = fingerVx
        solver.fingerVy = fingerVy
    }

    private fun configureArms() {
        arms.setAnchor(hole.centerX, hole.halfLength, hole.radius - 1f)
        arms.forceHidden = machine.isDrowsy
        arms.gravityX = gravityX
        arms.gravityY = gravityY
        arms.inertialX = -linAccelX - jiggle.accelX * ARM_BODY_GAIN
        arms.inertialY = -linAccelY - jiggle.accelY * ARM_BODY_GAIN
        arms.gazeX = face.gazeX
        arms.gazeY = face.gazeY
        arms.fingerX = fingerX
        arms.fingerY = fingerY
        val reachFinger = fingerDown && transient != Mood.PETTED && transient != Mood.ANNOYED && fingerNearArm()
        arms.setPose(if (reachFinger) ArmPose.REACH_FINGER else Arms.poseFor(mood))
    }

    /** The finger is close enough to a shoulder that a hand could almost touch it. */
    private fun fingerNearArm(): Boolean {
        val r = (anatomy.upperArm + anatomy.foreArm) * 1.8f
        return hypot(fingerX - arms.shoulderX[0], fingerY - arms.shoulderY[0]) < r ||
            hypot(fingerX - arms.shoulderX[1], fingerY - arms.shoulderY[1]) < r
    }

    /** An arm popping out pushes the hair over its shoulder outward, so it looks like it parts the fur. */
    private fun pokeHairForArms() {
        for (i in 0..1) {
            if (!arms.poppedOut[i]) continue
            val sx = arms.shoulderX[i]
            val sy = arms.shoulderY[i]
            val dx = sx - (anatomy.ballCX + hole.centerX)
            val dy = sy - (anatomy.ballCY + hole.radius - 1f)
            val d = hypot(dx, dy).coerceAtLeast(1e-3f)
            solver.poke(sx, sy, ARM_POKE_RADIUS, dx / d * ARM_POKE_SPEED, dy / d * ARM_POKE_SPEED)
        }
    }

    private fun compose() {
        // The pose pivots about the ball's centre, which follows a pill's centre and grows with its radius.
        body.pivotX = anatomy.ballCX + hole.centerX
        body.pivotY = anatomy.ballCY + (hole.radius - 1f)
        springs.position.copyInto(face.values)
        val d = doze.position.coerceIn(0f, 1f)
        face.gazeX = (face.gazeX + saccades.x).coerceIn(-1f, 1f)
        face.gazeY = (face.gazeY + saccades.y + 0.25f * d).coerceIn(-1f, 1f)
        val lidDoze = 1f - 0.9f * d
        face.leftOpen = (face.leftOpen * (1f - blinker.left) * lidDoze).coerceIn(0f, 1.5f)
        face.rightOpen = (face.rightOpen * (1f - blinker.right) * lidDoze).coerceIn(0f, 1.5f)

        body.breath = sin(breathPhase)
        val sy = face.bodySquash * (1f + jiggle.squash) * (1f + BREATH_AMPLITUDE * body.breath)
        body.scaleY = face.bodyScale * sy
        body.scaleX = face.bodyScale / sqrt(sy)
        body.offsetX = jiggle.offsetX * JIGGLE_SCALE
        body.offsetY = jiggle.offsetY * JIGGLE_SCALE
        body.tilt = face.tilt + TILT_FROM_SWAY * jiggle.offsetX
    }

    private fun breathPeriod(m: Mood) = when (m) {
        Mood.SLEEPY -> 5f
        Mood.HAPPY, Mood.SURPRISED -> 2.8f
        Mood.DIZZY, Mood.WORRIED -> 2.6f
        Mood.PETTED -> 4.5f
        else -> 3.5f
    }

    companion object {
        /** DFTL guide strands (fixed grid, see HairGroom); cost is ~1 µs per guide per step. */
        val GUIDES = HairGroom.GUIDE_COUNT
        const val DEFAULT_PARTICLES = 5

        /** Physics step, seconds. */
        const val FIXED_STEP = 1f / 60f
        private const val MAX_STEPS_PER_FRAME = 8
        private const val MAX_DT = 0.25f
        private const val RNG_SALT = 0x5EED_F00D_CAFEL

        private const val STANDARD_GRAVITY = 9.81f
        /** Hair response, body units/s² per m/s² (body units are hole radii). Tune in the tuner. */
        private const val FUR_GRAVITY_GAIN = 2.2f
        private const val FUR_ACCEL_GAIN = 0.9f
        private const val FUR_BODY_GAIN = 1.2f
        private const val ARM_BODY_GAIN = 1.5f
        /** How hard (body units/s) and how wide an arm coming out pushes the hair aside. */
        private const val ARM_POKE_SPEED = 2.2f
        private const val ARM_POKE_RADIUS = 0.9f
        /** The jiggle spring's offsets, scaled to hole radii: the ball wobbles around the fixed hole. */
        private const val JIGGLE_SCALE = 1.5f
        private const val AGITATION_DECAY_SEC = 1.5f
        private const val BREATH_AMPLITUDE = 0.02f
        private const val TILT_FROM_SWAY = -0.4f

        /** m/s². A shake above this is SURPRISED; above [MOVE_STIMULUS] just wakes the fur. */
        const val SHAKE_THRESHOLD = 12f
        const val MOVE_STIMULUS = 1.2f
        private const val TILT_STIMULUS = 1f

        private const val POKES_FOR_ANNOYED = 3
        private const val POKE_WINDOW_SEC = 1.6
        private const val ANNOYED_SEC = 1.2f
        private const val SURPRISED_SEC = 1.5f
        private const val BOOP_SEC = 1.5f
        private const val TAP_MAX_SEC = 0.3
        // Touch distances and speeds in hole radii (a fingertip is about three across).
        private const val TAP_MAX_DISTANCE = 0.45f
        private const val PET_DISTANCE = 1.8f
        private const val PET_MIN_SEC = 0.35
        private const val PET_MAX_SPEED = 12f
        private const val PETTED_LINGER_SEC = 1.2f
    }
}

/**
 * Whole-body transform about the pivot (the hair ball's centre): posed = pivot + offset + rotate(tilt)·scale·(p − pivot).
 * Area-preserving squash: scaleX ≈ 1/√scaleY.
 */
class BodyPose(pivotX: Float = 0f, pivotY: Float = 0f) {
    /** The ball's centre (follows the hole's shape). */
    var pivotX = pivotX
        internal set
    var pivotY = pivotY
        internal set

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
