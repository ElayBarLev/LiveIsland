package dev.elay.liveisland.core.frame

/**
 * The battery strategy (docs/research/02 § "The frame-rate state machine"): the real win is time spent
 * drawing zero frames. [targetFps] 0 means "draw nothing"; null means "let the system decide" (touch boost).
 */
enum class FrameState(val targetFps: Float?, val simRuns: Boolean, val sensorsOn: Boolean) {
    /** Sim at rest or screen off: keep the last frame. */
    SLEEP(0f, simRuns = false, sensorsOn = false),
    /** Breathing and blinking. */
    IDLE(30f, simRuns = false, sensorsOn = true),
    /** Shake, drag, mood transition. */
    ACTIVE(60f, simRuns = true, sensorsOn = true),
    /** Finger on the creature. */
    TOUCH(null, simRuns = true, sensorsOn = true),
    /** Fullscreen, call, DND, power save, hot: nothing runs. */
    HIDDEN(0f, simRuns = false, sensorsOn = false),
}
