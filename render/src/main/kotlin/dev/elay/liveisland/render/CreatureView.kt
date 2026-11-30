package dev.elay.liveisland.render

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.TouchInput
import dev.elay.liveisland.core.seed.Genome

/**
 * Draws a [Creature] and drives its clock.
 *
 * Frames are requested only while the creature's frame state wants them: `targetFps == 0` stops the loop
 * (the last frame stays on screen) until a touch or [wake]. A numeric target is honoured by pacing frames
 * ourselves on every API level and, on API 35+, also voted through `requestedFrameRate`; `null` (touch) runs
 * at vsync and leaves the rate to the system's touch boost.
 *
 * Call [wake] after changing the creature from outside (mood, hidden, sensors) so a sleeping view picks it up.
 */
class CreatureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val renderer = CreatureRenderer.create()

    /** The creature drawn here. Setting it rebinds the renderer and wakes the loop. */
    var creature: Creature = Creature(Genome.DEFAULT)
        set(value) {
            field = value
            renderer.bind(value)
            wake()
        }

    /** Child hair strands around a round hole; set it before [creature] (it applies at the next bind). */
    var childCount: Int
        get() = renderer.childCount
        set(value) {
            renderer.childCount = value
            renderer.bind(creature)
            wake()
        }

    /** Hole radii added on each side of the fitted frame, so a pill-shaped hole fits. */
    var extraHalfWidth: Float
        get() = renderer.extraHalfWidth
        set(value) {
            renderer.extraHalfWidth = value
            wake()
        }

    /**
     * False = this view only mirrors a creature another view steps (e.g. a real-size preview next to the lab's
     * big view): it never calls `step` and draws only when [wake]-d or invalidated.
     */
    var drivesCreature = true

    /** Called after each frame this view draws, e.g. to invalidate a mirror view. */
    var onFrame: (() -> Unit)? = null

    /** Frames drawn per second over the last ~half second; 0 while the loop is stopped. */
    val measuredFps: Float
        get() = if (SystemClock.uptimeMillis() - lastFrameMs > 1000) 0f else fps

    private var lastFrameNs = 0L
    private var lastFrameMs = 0L
    private var fps = 0f
    private var fpsFrames = 0
    private var fpsWindowStartNs = 0L
    private var looping = false
    private var visibleToUser = false
    private var velocity: VelocityTracker? = null
    private val nextFrame = Runnable { invalidate() }

    init {
        renderer.bind(creature)
    }

    /** Draw at least one more frame and resume the loop if the frame state wants it. */
    fun wake() {
        if (!looping) {
            lastFrameNs = 0L // first frame after a pause steps one nominal frame, not the whole pause
        }
        removeCallbacks(nextFrame)
        invalidate()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        visibleToUser = isVisible
        if (isVisible) wake() else stopLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        velocity?.recycle()
        velocity = null
        super.onDetachedFromWindow()
    }

    private fun stopLoop() {
        looping = false
        removeCallbacks(nextFrame)
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (lastFrameNs == 0L) NOMINAL_DT else ((now - lastFrameNs) / 1e9f).coerceIn(0f, MAX_DT)
        lastFrameNs = now
        renderer.timeSec += dt
        if (!drivesCreature) {
            renderer.draw(canvas, width, height)
            return
        }
        creature.step(dt)
        renderer.draw(canvas, width, height)
        countFrame(now)
        scheduleNext(now)
        onFrame?.invoke()
    }

    private fun countFrame(now: Long) {
        lastFrameMs = SystemClock.uptimeMillis()
        if (fpsWindowStartNs == 0L || now - fpsWindowStartNs > 2_000_000_000L) {
            fpsWindowStartNs = now
            fpsFrames = 0
        }
        fpsFrames++
        val span = now - fpsWindowStartNs
        if (span >= 500_000_000L) {
            fps = (fpsFrames - 1) * 1e9f / span
            fpsWindowStartNs = now
            fpsFrames = 1
        }
    }

    private fun scheduleNext(now: Long) {
        val target = creature.frameState.targetFps
        voteFrameRate(target)
        if (target == 0f || !visibleToUser) {
            stopLoop()
            return
        }
        looping = true
        if (target == null) {
            postInvalidateOnAnimation()
            return
        }
        // Pace to the target: wait out the rest of this frame's interval, then take the next vsync.
        val intervalNs = (1e9f / target).toLong()
        val elapsedNs = System.nanoTime() - now
        val waitMs = (intervalNs - elapsedNs - VSYNC_SLACK_NS) / 1_000_000L
        if (waitMs <= 0) postInvalidateOnAnimation() else postOnAnimationDelayed(nextFrame, waitMs)
    }

    private fun voteFrameRate(target: Float?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        requestedFrameRate = when (target) {
            null -> REQUESTED_FRAME_RATE_CATEGORY_DEFAULT
            0f -> REQUESTED_FRAME_RATE_CATEGORY_NO_PREFERENCE
            else -> target
        }
    }

    @SuppressLint("ClickableViewAccessibility") // performClick() is called on a tap (UP close to DOWN)
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!drivesCreature) return false
        val vt = velocity ?: VelocityTracker.obtain().also { velocity = it }
        vt.addMovement(event)
        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true) // strokes belong to the creature, not a scroller
                TouchInput.Action.DOWN
            }
            MotionEvent.ACTION_MOVE -> TouchInput.Action.MOVE
            MotionEvent.ACTION_UP -> TouchInput.Action.UP
            MotionEvent.ACTION_CANCEL -> TouchInput.Action.CANCEL
            else -> return true
        }
        vt.computeCurrentVelocity(1000)
        val s = renderer.scale
        creature.onTouch(
            TouchInput(
                action = action,
                x = renderer.toBodyX(event.x),
                y = renderer.toBodyY(event.y),
                vx = vt.xVelocity / s,
                vy = vt.yVelocity / s,
                timeMs = event.eventTime,
            ),
        )
        if (action == TouchInput.Action.UP && event.eventTime - event.downTime < TAP_MS) performClick()
        if (action == TouchInput.Action.UP || action == TouchInput.Action.CANCEL) vt.clear()
        wake()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private companion object {
        const val NOMINAL_DT = 1f / 60f
        /** Longest step we hand the sim, so a stall doesn't explode the springs. */
        const val MAX_DT = 1f / 15f
        const val VSYNC_SLACK_NS = 4_000_000L
        const val TAP_MS = 250L
    }
}
