package dev.elay.liveisland.core.body

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HoleShapeTest {
    private val h = 1f / 60f

    @Test
    fun squeezesFirstThenOvershootsAndSettles() {
        val hole = HoleShape()
        hole.setTarget(3f, 0f, 1.3f)
        hole.step(h)
        hole.step(h)
        assertTrue(hole.radius < 1f, "anticipation: the radius dips before it grows (${hole.radius})")
        var maxHalf = 0f
        var t = 0f
        while (!hole.isAtRest() && t < 5f) {
            hole.step(h)
            t += h
            maxHalf = maxOf(maxHalf, hole.halfLength)
        }
        assertTrue(maxHalf in 3.05f..3.8f, "one modest overshoot ($maxHalf)")
        assertTrue(t in 0.3f..2.5f, "settles in $t s")
        assertEquals(3f, hole.halfLength)
        assertEquals(1.3f, hole.radius)
    }

    @Test
    fun collapsingNeverGoesNegativeAndSnapJumps() {
        val hole = HoleShape()
        hole.setTarget(5f)
        hole.snap()
        assertTrue(hole.isAtRest())
        hole.setTarget(0f)
        repeat(300) {
            hole.step(h)
            assertTrue(hole.halfLength >= 0f && hole.radius > 0f)
        }
        assertTrue(hole.isAtRest())
        assertEquals(0f, hole.halfLength)
        hole.setTarget(Float.NaN, Float.POSITIVE_INFINITY, -1f)
        hole.snap()
        assertTrue(hole.halfLength.isFinite() && hole.centerX.isFinite() && hole.radius > 0f)
    }

    @Test
    fun rootsAreContinuousAroundTheStadium() {
        val hole = HoleShape()
        hole.setTarget(2.5f, -0.7f, 1.2f)
        hole.snap()
        val off = 0.3f
        // Cap roots at ±90° meet the side roots at v = 0 / 1.
        val top = -HoleShape.HALF_PI
        assertEquals(hole.rootX(HoleShape.SIDE_TOP, 0f, off, 1f), hole.rootX(HoleShape.CAP_RIGHT, cos(top), off, 0f), 1e-5f)
        assertEquals(hole.rootY(-1f, off), hole.rootY(sin(top), off), 1e-5f)
        assertEquals(hole.rootX(HoleShape.SIDE_BOTTOM, 0f, off, 0f), hole.rootX(HoleShape.CAP_LEFT, cos(PI.toFloat() / 2), off, 0f), 1e-5f)
        // Every root sits exactly `off` outside the shape.
        for (k in 0 until 32) {
            val a = (2 * PI * k / 32).toFloat()
            val kind = if (cos(a) >= 0f) HoleShape.CAP_RIGHT else HoleShape.CAP_LEFT
            assertEquals(off, hole.signedDistance(hole.rootX(kind, cos(a), off, 0f), hole.rootY(sin(a), off)), 1e-4f)
        }
        for (v in listOf(0f, 0.3f, 1f)) assertEquals(off, hole.signedDistance(hole.rootX(HoleShape.SIDE_TOP, 0f, off, v), hole.rootY(-1f, off)), 1e-4f)
    }

    @Test
    fun pushOutMovesPointsToTheGrownEdge() {
        val hole = HoleShape()
        hole.setTarget(2f)
        hole.snap()
        val out = FloatArray(2)
        assertTrue(hole.pushOut(1.5f, 0.2f, 1.04f, out))
        assertEquals(1.04f, hole.signedDistance(out[0], out[1]) + 1f, 1e-4f)
        assertFalse(hole.pushOut(4f, 0f, 1.04f, out))
        assertTrue(hole.pushOut(0f, 0f, 1.04f, out))
        assertEquals(1.04f, hypot(out[0], out[1]), 1e-4f)
    }
}
