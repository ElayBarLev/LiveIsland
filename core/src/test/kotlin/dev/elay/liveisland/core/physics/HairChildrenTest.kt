package dev.elay.liveisland.core.physics

import dev.elay.liveisland.core.body.Anatomy
import dev.elay.liveisland.core.body.HoleShape
import dev.elay.liveisland.core.seed.Genome
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HairChildrenTest {
    private fun children(g: Genome, count: Int = 2400): HairChildren {
        val f = StrandField(HairGroom.GUIDE_COUNT, 5).also { HairGroom.layout(it, g, Anatomy(g)) }
        return HairChildren(f, g, Anatomy(g), count)
    }

    @Test
    fun everyChildBlendsFourValidGuidesWithWeightsSummingToOne() {
        for (seed in listOf(1L, 7L, 999L)) {
            val ch = children(Genome.from(seed))
            for (c in 0 until ch.count) {
                var sum = 0f
                for (k in 0..3) {
                    val gi = ch.guide[c * 4 + k]
                    assertTrue(gi in 0 until HairGroom.GUIDE_COUNT)
                    assertTrue(ch.weight[c * 4 + k] in -1e-6f..1f)
                    sum += ch.weight[c * 4 + k]
                }
                assertEquals(1f, sum, 1e-4f)
                assertTrue(ch.lenScale[c] > 0f)
                assertEquals(1f, hypot(ch.leanCos[c], ch.leanSin[c]), 1e-4f)
            }
            assertEquals(ch.count, ch.perLayer.sum())
        }
    }

    @Test
    fun childRootsFillTheWholeHairMassAroundARoundHole() {
        // Genome guarantee for the strand-only ball: for every seed, roots cover hole edge → ball edge, at all angles.
        for (seed in 1L..40L) {
            val g = Genome.from(seed)
            val a = Anatomy(g)
            val ch = children(g)
            val hole = HoleShape()
            val angleBins = BooleanArray(36)
            val depthBins = BooleanArray(5)
            for (c in 0 until ch.capCount) {
                val x = hole.rootX(ch.kind[c], ch.nx[c], ch.off[c], ch.v[c])
                val y = hole.rootY(ch.ny[c], ch.off[c])
                assertTrue(a.insideBall(x, y), "root inside the ball (seed $seed)")
                assertTrue(hypot(x, y) > 1f + HairChildren.CHILD_MIN_OFF - 1e-3f, "root at most a little under the hole edge")
                val ang = kotlin.math.atan2(y, x)
                angleBins[(((ang / (2 * Math.PI) + 1.0) % 1.0) * 36).toInt().coerceIn(0, 35)] = true
                val edge = a.edgeDistance(x / hypot(x, y), y / hypot(x, y))
                depthBins[(((hypot(x, y) - 1f) / (edge - 1f)) * 5).toInt().coerceIn(0, 4)] = true
            }
            assertTrue(angleBins.all { it }, "no bald angle (seed $seed)")
            assertTrue(depthBins.all { it }, "roots at every depth (seed $seed)")
        }
    }

    @Test
    fun sideChildrenFillInEvenlyAsThePillStretches() {
        val ch = children(Genome.DEFAULT)
        val hole = HoleShape()
        assertEquals(0, ch.activeSideCount(hole))
        hole.setTarget(3f)
        hole.snap()
        val n3 = ch.activeSideCount(hole)
        hole.setTarget(6f)
        hole.snap()
        val n6 = ch.activeSideCount(hole)
        assertTrue(n3 > 100 && abs(n6 - 2 * n3) <= 2, "density stays the same: $n3 at 3, $n6 at 6")
        // Any prefix of the side pool is spread along both sides: no gap wider than 1/8 of a side.
        for (top in listOf(true, false)) {
            val vs = (ch.capCount until ch.capCount + n3)
                .filter { (ch.kind[it] == HoleShape.SIDE_TOP) == top }
                .map { ch.v[it] }.sorted()
            assertTrue(vs.size > 30)
            val gaps = (listOf(0f) + vs + listOf(1f)).zipWithNext { p, q -> q - p }
            assertTrue(gaps.max() < 0.125f, "max gap ${gaps.max()} (top=$top)")
        }
    }
}
