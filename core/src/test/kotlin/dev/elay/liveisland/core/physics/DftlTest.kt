package dev.elay.liveisland.core.physics

import dev.elay.liveisland.core.body.Anatomy
import dev.elay.liveisland.core.seed.Genome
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
            check(hypot(f.x[b] - f.x[a], f.y[b] - f.y[a]) / f.segmentLength[s])
        }
    }

    private fun groomed(strands: Int, per: Int, g: Genome = Genome.DEFAULT): StrandField =
        StrandField(strands, per).also { HairGroom.layout(it, g, Anatomy(g)) }

    @Test
    fun groomGrowsOutwardFromTheHoleOnSeveralRings() {
        for (seed in listOf(1L, 7L, 12345L)) {
            val g = Genome.from(seed)
            val a = Anatomy(g)
            val f = groomed(240, 5, g)
            DftlSolver(f)
            val rings = HashSet<Int>()
            for (s in 0 until f.strandCount) {
                val r = f.index(s, 0)
                val rootR = hypot(f.x[r], f.y[r])
                assertTrue(rootR > a.hairStart - 1e-3f, "root outside the hole")
                assertTrue(a.insideBall(f.x[r], f.y[r]), "root inside the ball")
                assertEquals(1f, hypot(f.normalX[s], f.normalY[s]), 1e-4f)
                // Growth points away from the hole (scatter stays well under 90°).
                assertTrue(f.normalX[s] * f.x[r] + f.normalY[s] * f.y[r] > 0.5f * rootR)
                assertTrue(f.segmentLength[s] > 0f)
                rings += (f.depth[s] * 4).toInt()
                // The groom keeps every segment at its rest length.
                for (i in 1 until f.perStrand) {
                    val k = f.index(s, i)
                    assertEquals(f.segmentLength[s], hypot(f.x[k] - f.x[k - 1], f.y[k] - f.y[k - 1]), 1e-4f)
                    assertEquals(f.groomX[k], f.x[k], 1e-6f)
                }
            }
            assertTrue(rings.size >= 3, "roots on several rings, got $rings")
        }
    }

    @Test
    fun strandsVaryInLengthAndCurl() {
        val g = Genome.DEFAULT.copy(hairCurl = 0.8f, hairFrizz = 0.8f)
        val f = groomed(240, 5, g)
        val outer = (0 until f.strandCount).filter { f.depth[it] > 0.8f }
        val lens = outer.map { f.length(it) }
        assertTrue(lens.max() / lens.min() > 1.4f, "outer lengths vary: ${lens.min()}..${lens.max()}")
        assertTrue(outer.any { f.curl[it] > 0.1f } && outer.any { f.curl[it] < -0.1f }, "curls both ways")
    }

    @Test
    fun tenMinutesOfRandomForcesKeepZeroStretchAndNoNaN() {
        val f = groomed(240, 5, Genome.from(3L))
        val solver = DftlSolver(f)
        val rootsX = FloatArray(f.strandCount) { f.x[f.index(it, 0)] }
        val rootsY = FloatArray(f.strandCount) { f.y[f.index(it, 0)] }
        val rng = SplitMix64(99L)
        var worst = 0f
        val steps = 60 * 60 * 10
        for (step in 0 until steps) {
            if (step % 30 == 0) {
                // Shakes up to ~4 g, any gravity direction, random fluff and finger swipes.
                solver.inertialX = rng.range(-120f, 120f)
                solver.inertialY = rng.range(-120f, 120f)
                solver.gravityX = rng.range(-9f, 9f)
                solver.gravityY = rng.range(-9f, 9f)
                solver.agitation = rng.nextFloat()
                solver.lift = rng.range(-1f, 1f)
                solver.fingerActive = rng.chance(0.4f)
                solver.fingerX = rng.range(-4f, 4f)
                solver.fingerY = rng.range(-4f, 4f)
                solver.fingerVx = rng.range(-25f, 25f)
                solver.fingerVy = rng.range(-25f, 25f)
            }
            solver.step(h)
            if (step % 600 == 0 || step == steps - 1) {
                segmentLengths(f) { ratio -> worst = maxOf(worst, abs(ratio - 1f)) }
                for (k in 0 until f.size) {
                    assertTrue(f.x[k].isFinite() && f.y[k].isFinite() && f.vx[k].isFinite() && f.vy[k].isFinite())
                    assertTrue(f.prevX[k].isFinite() && f.prevY[k].isFinite())
                    assertTrue(hypot(f.x[k], f.y[k]) >= 1f, "no hair in the hole")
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
        val f = groomed(120, 5)
        val solver = DftlSolver(f)
        solver.gravityY = 8.8f
        solver.inertialX = 90f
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
        val f = groomed(120, 5)
        val solver = DftlSolver(f)
        solver.fingerActive = true
        solver.fingerX = 2.5f
        solver.fingerY = 0f
        solver.fingerVx = 0f
        solver.fingerVy = 6f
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
