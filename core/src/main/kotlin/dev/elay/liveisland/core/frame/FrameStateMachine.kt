package dev.elay.liveisland.core.frame

/**
 * The battery strategy from docs/research/02 § "The frame-rate state machine", as a small pure state machine.
 *
 * - **ACTIVE** on a stimulus (shake, drag, tilt, mood transition). Drops to **IDLE** once everything has been
 *   [atRest][update] for [settleSec].
 * - **IDLE** breathes and blinks at 30 fps with the fur frozen. After [idleBeforeSleepSec] without a stimulus it
 *   becomes [isDrowsy] (the creature eases its eyes shut), and once that has been at rest for [settleSec] it goes
 *   to **SLEEP**: zero frames, the last frame stays on screen.
 * - **TOUCH** while a finger is down; lifting it goes to ACTIVE so the fur can settle.
 * - **HIDDEN** overrides everything while any hide reason holds; un-hiding returns to IDLE.
 *
 * Pure: no clock, no Android. The owner feeds it elapsed time and rest detection.
 */
class FrameStateMachine(
    var settleSec: Float = 0.75f,
    var idleBeforeSleepSec: Float = 20f,
) {
    var state: FrameState = FrameState.IDLE
        private set

    var hidden = false
        private set
    var touching = false
        private set

    /** Seconds spent in IDLE since the last stimulus. */
    var idleSec = 0f
        private set

    private var restSec = 0f

    /** IDLE long enough that the creature should start dozing off (eyes closing) before SLEEP. */
    val isDrowsy: Boolean get() = state == FrameState.IDLE && idleSec >= idleBeforeSleepSec

    fun setHidden(h: Boolean) {
        hidden = h
        if (h) {
            touching = false
            state = FrameState.HIDDEN
        } else if (state == FrameState.HIDDEN) {
            enterIdle()
        }
    }

    fun touch(down: Boolean) {
        if (hidden) return
        if (down) {
            touching = true
            state = FrameState.TOUCH
        } else if (touching) {
            touching = false
            enterActive()
        }
    }

    /** Shake, drag, tilt, mood transition: something worth 60 fps. Wakes from SLEEP. */
    fun stimulus() {
        if (hidden || touching) return
        enterActive()
    }

    /** Leave SLEEP for IDLE without asking for 60 fps (e.g. a periodic brain tick that changed nothing visible). */
    fun wake() {
        if (state == FrameState.SLEEP) enterIdle()
    }

    fun update(dtSec: Float, atRest: Boolean): FrameState {
        when (state) {
            FrameState.HIDDEN, FrameState.TOUCH, FrameState.SLEEP -> Unit
            FrameState.ACTIVE -> {
                restSec = if (atRest) restSec + dtSec else 0f
                if (restSec >= settleSec) enterIdle()
            }
            FrameState.IDLE -> {
                idleSec += dtSec
                if (isDrowsy) {
                    restSec = if (atRest) restSec + dtSec else 0f
                    if (restSec >= settleSec) {
                        state = FrameState.SLEEP
                        restSec = 0f
                    }
                }
            }
        }
        return state
    }

    private fun enterActive() {
        state = FrameState.ACTIVE
        restSec = 0f
        idleSec = 0f
    }

    private fun enterIdle() {
        state = FrameState.IDLE
        restSec = 0f
        idleSec = 0f
    }
}
