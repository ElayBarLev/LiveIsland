package dev.elay.liveisland.core.mood

/**
 * One target [MoodVector] per [Mood], from the mood table in docs/research/02. The numbers are design proposals;
 * tune them in the creature lab. Gaze is −1..1 of the eye's travel (+x right, +y down, like body space).
 */
object MoodTargets {
    private val targets: Array<MoodVector> = Array(Mood.entries.size) { MoodVector.neutral() }

    /** Spring speed (rad/s) when blending *toward* each mood: snappy for surprise, slow for sleep and bliss. */
    private val omega = FloatArray(Mood.entries.size) { 8f }

    init {
        set(Mood.CONTENT, omega = 6f) {}
        set(Mood.HAPPY, omega = 10f) {
            gazeY = -0.1f; squint = 0.3f; lowerLid = 1f; eyeScale = 1.05f; tilt = 0.05f
            bodyScale = 1.03f; furAgitation = 0.2f; furLift = 0.6f
        }
        set(Mood.SLEEPY, omega = 2.5f) {
            gazeY = 0.3f; leftOpen = 0.35f; rightOpen = 0.35f; squint = 0.1f; lidAngle = -0.1f; lowerLid = 0.1f
            eyeScale = 0.95f; tilt = 0.08f; bodySquash = 0.94f; furLift = -0.3f
        }
        set(Mood.CURIOUS, omega = 10f) {
            gazeX = 0.25f; gazeY = -0.15f; lidAngle = 0.1f; eyeScale = 1.1f; tilt = 0.18f
            bodySquash = 1.03f; furAgitation = 0.1f; furLift = 0.3f
        }
        set(Mood.DIZZY, omega = 7f) {
            leftOpen = 0.85f; rightOpen = 0.85f; squint = 0.15f; lidAngle = 0.2f; eyeScale = 0.95f; tilt = -0.12f
            furAgitation = 0.8f; furLift = 0.2f
        }
        set(Mood.HUNGRY, omega = 4f) {
            // Half-lidded, glancing up-right at the status bar's battery icon; shrinks, fur flat.
            gazeX = 0.4f; gazeY = -0.6f; leftOpen = 0.55f; rightOpen = 0.55f; lidAngle = 0.05f; eyeScale = 0.95f
            bodySquash = 0.97f; bodyScale = 0.94f; furLift = -0.6f
        }
        set(Mood.WORRIED, omega = 4f) {
            gazeY = 0.2f; leftOpen = 0.85f; rightOpen = 0.85f; lidAngle = 0.6f; eyeScale = 0.88f
            bodySquash = 0.97f; bodyScale = 0.93f; furAgitation = 0.05f; furLift = -0.5f
        }
        set(Mood.ANNOYED, omega = 14f) {
            leftOpen = 0.6f; rightOpen = 0.6f; squint = 0.2f; lidAngle = -0.6f; lowerLid = 0.15f; eyeScale = 0.95f
            tilt = -0.05f; bodySquash = 0.92f; furAgitation = 0.3f; furLift = 0.4f
        }
        set(Mood.SURPRISED, omega = 18f) {
            lidAngle = 0.15f; eyeScale = 1.2f; bodySquash = 1.06f; furAgitation = 0.6f; furLift = 0.8f
        }
        set(Mood.PETTED, omega = 5f) {
            // Eyes close in bliss (Vector's stroked-owl reference) and it leans into the hand.
            leftOpen = 0.05f; rightOpen = 0.05f; squint = 0.4f; lowerLid = 0.6f; tilt = 0.12f
            bodySquash = 0.96f; furLift = 0.1f
        }
    }

    private inline fun set(mood: Mood, omega: Float, block: MoodVector.() -> Unit) {
        targets[mood.ordinal].block()
        this.omega[mood.ordinal] = omega
    }

    /** The shared target for [mood]. Don't mutate it; copy it if you need to. */
    fun of(mood: Mood): MoodVector = targets[mood.ordinal]

    /** Spring speed in rad/s for blending toward [mood]. */
    fun omega(mood: Mood): Float = omega[mood.ordinal]
}
