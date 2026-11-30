package dev.elay.liveisland.core.mood

/**
 * The continuous face/body state the renderer draws. Backed by one FloatArray so spring blending is a
 * tight loop with no allocation. A [Mood] maps to a target MoodVector; springs move the current one toward it.
 */
class MoodVector(val values: FloatArray = FloatArray(SIZE)) {
    init {
        require(values.size == SIZE)
    }

    var gazeX by Slot(GAZE_X)
    var gazeY by Slot(GAZE_Y)
    var leftOpen by Slot(LEFT_OPEN)
    var rightOpen by Slot(RIGHT_OPEN)
    var squint by Slot(SQUINT)
    /** Upper lid angle: + = inner corners raised (worried), − = flat/annoyed. */
    var lidAngle by Slot(LID_ANGLE)
    /** Lower lid rise, 1 = ^ ^ happy crescents. */
    var lowerLid by Slot(LOWER_LID)
    var eyeScale by Slot(EYE_SCALE)
    var tilt by Slot(TILT)
    /** Vertical squash; the renderer keeps area constant (sx = 1/√sy). */
    var bodySquash by Slot(BODY_SQUASH)
    var bodyScale by Slot(BODY_SCALE)
    var furAgitation by Slot(FUR_AGITATION)
    /** Fur lift: + fluffed out, − flat. */
    var furLift by Slot(FUR_LIFT)

    fun copyFrom(other: MoodVector) = other.values.copyInto(values)

    private class Slot(private val index: Int) {
        operator fun getValue(v: MoodVector, p: Any?): Float = v.values[index]
        operator fun setValue(v: MoodVector, p: Any?, value: Float) {
            v.values[index] = value
        }
    }

    companion object {
        const val GAZE_X = 0
        const val GAZE_Y = 1
        const val LEFT_OPEN = 2
        const val RIGHT_OPEN = 3
        const val SQUINT = 4
        const val LID_ANGLE = 5
        const val LOWER_LID = 6
        const val EYE_SCALE = 7
        const val TILT = 8
        const val BODY_SQUASH = 9
        const val BODY_SCALE = 10
        const val FUR_AGITATION = 11
        const val FUR_LIFT = 12
        const val SIZE = 13

        /** Neutral resting face. */
        fun neutral() = MoodVector().apply {
            leftOpen = 1f
            rightOpen = 1f
            eyeScale = 1f
            bodySquash = 1f
            bodyScale = 1f
        }
    }
}
