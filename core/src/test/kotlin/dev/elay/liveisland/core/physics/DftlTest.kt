package dev.elay.liveisland.core.physics

import dev.elay.liveisland.core.seed.SplitMix64
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DftlTest {
    private val h = 1f / 60f

    private fun segmentLengths(f: StrandField, check: (Float) -> Unit) {
        for (s in 0 until f.strandCount) for (i in 1 until f.perStrand) {
            val a = f.index(s, i - 1)
            val b = f.index(s, i)
            check(hypot(f.x[b] - f.x[a], f.y[b] - f.y[a]))
        }
    }

    @Test
    fun restGroomPointsOutwardAlongTheRimNormal() {
        for (aspect in listOf(0.85f, 1f, 1.1f)) {
            val f = StrandField(64, 5)
            DftlSolver(f, aspect, furLength = 0.08f)
            for (s in 0 until f.strandCount) {
                val r = f.index(s, 0)
                val rim = f.x[r] * f.x[r] + (f.y[r] * aspect) * (f.y[r] * aspect)
                assertEquals(1f, rim, 1e-4f, "root on the rim")
                assertEquals(1f, hypot(f.normalX[s], f.normalY[s]), 1e-4f)
                // Normal points away from the centre.
                assertTrue(f.normalX[s] * f.x[r] + f.normalY[s] * f.y[r] > 0f)
                for (i in 1 until f.perStrand) {
                    val k = f.index(s, i)
                    val dx = f.x[k] - f.x[r]
                    val dy = f.y[k] - f.y[r]
                    assertEquals(f.segmentLength * i, dx * f.normalX[s] + dy * f.normalY[s], 1e-5f)
                    assertEquals(0f, -dx * f.normalY[s] + dy * f.normalX[s], 1e-5f)
                }
            }
            assertEquals(0.08f / 4, f.segmentLength, 1e-6f)
        }
    }

    @Test
    fun tenMinutesOfRandomForcesKeepZeroStretchAndNoNaN() {
        val f = StrandField(96, 5)
        val solver = DftlSolver(f, bodyAspect = 0.95f, furLength = 0.1f)
        val rootsX = FloatArray(f.strandCount) { f.x[f.index(it, 0)] }
        val rootsY = FloatArray(f.strandCount) { f.y[f.index(it, 0)] }
        val rng = SplitMix64(99L)
        var worst = 0f
        val steps = 60 * 60 * 10
        for (step in 0 until steps) {
            if (step % 30 == 0) {
                // Shakes up to ~4 g, any gravity direction, random fluff and finger swipes.
                solver.inertialX = rng.range(-40f, 40f)
                solver.inertialY = rng.range(-40f, 40f)
                solver.gravityX = rng.range(-2.5f, 2.5f)
                solver.gravityY = rng.range(-2.5f, 2.5f)
                solver.agitation = rng.nextFloat()
                solver.lift = rng.range(-1f, 1f)
                solver.fingerActive = rng.chance(0.4f)
                solver.fingerX = rng.range(-1.2f, 1.2f)
                solver.fingerY = rng.range(-1.2f, 1.2f)
                solver.fingerVx = rng.range(-8f, 8f)
                solver.fingerVy = rng.range(-8f, 8f)
            }
            solver.step(h)
            if (step % 600 == 0 || step == steps - 1) {
                segmentLengths(f) { len -> worst = maxOf(worst, abs(len - f.segmentLength) / f.segmentLength) }
                for (k in 0 until f.size) {
                    assertTrue(f.x[k].isFinite() && f.y[k].isFinite() && f.vx[k].isFinite() && f.vy[k].isFinite())
                    assertTrue(f.prevX[k].isFinite() && f.prevY[k].isFinite())
                }
            }
        }
        assertTrue(worst < 1e-4f, "segment stretch $worst")
        for (s in 0 until f.strandCount) {
            assertEquals(rootsX[s], f.x[f.index(s, 0)], "roots stay pinned")
            assertEquals(rootsY[s], f.y[f.index(s, 0)])
        }
    }

    @Test
    fun furSettlesBackToRestAfterAShake() {
        val f = StrandField(48, 4)
        val solver = DftlSolver(f, 1f, 0.07f)
        solver.gravityY = 2.45f
        solver.inertialX = 30f
        repeat(30) { solver.step(h) }
        assertTrue(!solver.isAtRest())
        solver.inertialX = 0f
        var t = 0f
        while (!solver.isAtRest() && t < 10f) {
            solver.step(h)
            t += h
        }
        assertTrue(solver.isAtRest(), "fur still moving after 10 s")
        assertTrue(t < 6f, "fur took $t s to settle")
    }

    @Test
    fun combingLeavesALeanThatRelaxes() {
        val f = StrandField(48, 4)
        val solver = DftlSolver(f, 1f, 0.07f)
        solver.fingerActive = true
        solver.fingerX = 1f
        solver.fingerY = 0f
        solver.fingerVx = 0f
        solver.fingerVy = 2f
        repeat(20) { solver.step(h) }
        assertTrue(solver.lean.any { abs(it) > 0.05f })
        solver.fingerActive = false
        repeat(60 * 10) { solver.step(h) }
        assertTrue(solver.lean.all { abs(it) < 0.02f })
    }

    @Test
    fun bodyJiggleRingsThenSettles() {
        val j = BodyJiggle(stiffness = 180f, dampingRatio = 0.45f)
        j.bounce(-1.5f)
        var crossings = 0
        var last = 0f
        repeat(60 * 5) {
            j.step(h, 0f, 0f)
            if (last != 0f && (last < 0f) != (j.offsetY < 0f)) crossings++
            last = j.offsetY
        }
        assertTrue(crossings >= 1, "under-damped: it should overshoot")
        assertTrue(j.isAtRest(), "settled after 5 s")
    }
}
