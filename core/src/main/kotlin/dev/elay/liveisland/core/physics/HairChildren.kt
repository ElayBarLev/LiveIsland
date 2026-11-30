package dev.elay.liveisland.core.physics

import dev.elay.liveisland.core.body.Anatomy
import dev.elay.liveisland.core.body.HoleShape
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.SplitMix64
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The drawn hair: many **child** strands, each a seeded blend of four neighbouring DFTL guides ([HairGroom]'s grid:
 * two neighbours around the hole × the two rings either side of its depth), standard guide/child hair. A child's
 * shape is the weighted average of its guides' root→particle offsets, scaled by its own length, plus a seeded
 * sideways wave (frizz and curl) that grows toward the tip. Roots fill the whole hair mass at every depth, so the ball
 * reads as a dense volume; [layer] says how deep each one is (the painter draws deep → outer, dark → light).
 *
 * **Two pools.** [capCount] children are spread around the round hole (the caps). When the hole stretches into a
 * pill, [activeSideCount] more children appear along the straight sides at the same density, taken in a
 * low-discrepancy order from a pool sized for [POOL_HALF_LENGTH], so any prefix is spread evenly and they fill in
 * smoothly as the sides grow. Children `capCount until capCount + activeSideCount(hole)` are drawn.
 *
 * Pure data, built once per creature and child count; nothing here runs per frame.
 */
class HairChildren(val guides: StrandField, g: Genome, a: Anatomy, val capCount: Int) {
    /** Side-pool children, enough for a pill of [POOL_HALF_LENGTH]. */
    val sidePool: Int
    val count: Int

    /** Children per hole radius of side length (both sides together), at the caps' density. */
    private val sidePerUnit: Float

    val kind: IntArray
    val nx: FloatArray
    val ny: FloatArray
    val off: FloatArray
    val v: FloatArray
    /** 0 = deep (by the hole), 1 = middle, 2 = outer. */
    val layer: IntArray
    /** Four guide indices and weights per child, at [i]*4 .. [i]*4+3. */
    val guide: IntArray
    val weight: FloatArray
    /** Length relative to the blended guides. */
    val lenScale: FloatArray
    /**
     * Each child's shape is the blended guide shape turned by its own lean angle (cos, sin): deep hair lies across
     * the mass at all angles, outer hair stays closer to its guides. Crossing strands leave no radial gaps.
     */
    val leanCos: FloatArray
    val leanSin: FloatArray
    /** Sideways offset of particle j (perpendicular to the strand), body units, at [i]*perStrand + j. */
    val lateral: FloatArray
    /** Children per layer, for sizing draw buffers. */
    val perLayer = IntArray(LAYERS)

    init {
        require(capCount >= 0)
        val n = guides.perStrand
        // Cap area (hole edge → ball edge) and side thickness, for an even density everywhere.
        var capArea = 0f
        val samples = 72
        for (k in 0 until samples) {
            val ang = (2 * PI * (k + 0.5) / samples).toFloat()
            val r1 = 1f + HairGroom.rootOffset(a, cos(ang), sin(ang), 1f)
            val r0 = 1f + CHILD_MIN_OFF
            capArea += 0.5f * (r1 * r1 - r0 * r0) * (2 * PI / samples).toFloat()
        }
        val thickTop = HairGroom.rootOffset(a, 0f, -1f, 1f) - CHILD_MIN_OFF
        val thickBottom = HairGroom.rootOffset(a, 0f, 1f, 1f) - CHILD_MIN_OFF
        val density = if (capArea > 0f) capCount / capArea else 0f
        // A side of half-length L is 2L long, top and bottom.
        sidePerUnit = 2f * (thickTop + thickBottom) * density
        sidePool = (sidePerUnit * POOL_HALF_LENGTH).roundToInt()
        count = capCount + sidePool

        kind = IntArray(count)
        nx = FloatArray(count)
        ny = FloatArray(count)
        off = FloatArray(count)
        v = FloatArray(count)
        layer = IntArray(count)
        guide = IntArray(count * 4)
        weight = FloatArray(count * 4)
        lenScale = FloatArray(count)
        leanCos = FloatArray(count)
        leanSin = FloatArray(count)
        lateral = FloatArray(count * n)

        val rng = SplitMix64(g.seed xor SALT)
        val capStep = (PI / HairGroom.CAP_SEGMENTS).toFloat()
        val pTop = thickTop / (thickTop + thickBottom)
        val sideSeed = rng.nextFloat()
        for (c in 0 until count) {
            var t: Float
            if (c < capCount) {
                // Stratified around the hole: one child per angular slot, jittered; depth ∝ area (more outside).
                val ang = (2 * PI * (c + rng.nextFloat()) / capCount).toFloat() - HoleShape.HALF_PI
                val cx = cos(ang)
                val cy = sin(ang)
                val r0 = 1f + CHILD_MIN_OFF
                val r1 = 1f + HairGroom.rootOffset(a, cx, cy, 1f)
                // Half by area, half evenly by radius: strands only grow outward, so the inner hair needs more
                // roots to cover as densely as the outer hair.
                val q = rng.nextFloat()
                val r = if (rng.nextFloat() < INNER_BIAS) r0 + q * (r1 - r0) else sqrt(r0 * r0 + q * (r1 * r1 - r0 * r0))
                val o = r - 1f
                val th = HairGroom.thickness(a, cx, cy)
                t = ((o - HairGroom.ROOT_GAP) / th).coerceIn(-0.2f, 1f)
                nx[c] = cx
                ny[c] = cy
                off[c] = o
                // Angle within the cap: the right cap spans −π/2..π/2 (k = 0 at the top), the left π/2..3π/2.
                val right = ang < HoleShape.HALF_PI
                kind[c] = if (right) HoleShape.CAP_RIGHT else HoleShape.CAP_LEFT
                val u = (if (right) ang + HoleShape.HALF_PI else ang - HoleShape.HALF_PI) / capStep
                val k = floor(u).toInt().coerceIn(0, HairGroom.CAP_SEGMENTS - 1)
                val wl = (u - k).coerceIn(0f, 1f)
                val ga = if (right) HairGroom.rightCap(k) else HairGroom.leftCap(k)
                val gb = if (right) HairGroom.rightCap(k + 1) else HairGroom.leftCap(k + 1)
                setGuides(c, ga, gb, wl, t)
            } else {
                // Side pool in golden-ratio order: any prefix covers both sides evenly.
                val q = c - capCount
                val vv = frac(sideSeed + q * GOLDEN)
                val top = frac(q * SQRT2_FRAC + 0.5f) < pTop
                val thick = if (top) thickTop else thickBottom
                val o = CHILD_MIN_OFF + rng.nextFloat() * thick
                val cny = if (top) -1f else 1f
                t = ((o - HairGroom.ROOT_GAP) / HairGroom.thickness(a, 0f, cny)).coerceIn(-0.2f, 1f)
                kind[c] = if (top) HoleShape.SIDE_TOP else HoleShape.SIDE_BOTTOM
                nx[c] = 0f
                ny[c] = cny
                off[c] = o
                v[c] = vv
                val u = vv * (HairGroom.SIDE_GUIDES + 1)
                val j = floor(u).toInt().coerceIn(0, HairGroom.SIDE_GUIDES)
                setGuides(c, HairGroom.sideGuide(top, j), HairGroom.sideGuide(top, j + 1), (u - j).coerceIn(0f, 1f), t)
            }
            val tl = t.coerceIn(0f, 1f)
            layer[c] = when {
                tl < 0.34f -> 0
                tl < 0.68f -> 1
                else -> 2
            }
            perLayer[layer[c]]++
            lenScale[c] = (1f + (rng.nextFloat() - 0.5f) * (0.35f + 0.6f * g.hairFrizz)).coerceAtLeast(0.4f)
            val maxLean = LEAN_DEEP + (LEAN_OUTER - LEAN_DEEP) * tl + 0.15f * g.hairFrizz
            val lean = (rng.nextFloat() - 0.5f) * 2f * maxLean
            leanCos[c] = cos(lean)
            leanSin[c] = sin(lean)
            // Sideways: a frizz drift that grows toward the tip, plus a little curl wave of its own.
            val len = HairGroom.lengthAt(g, tl)
            val drift = (rng.nextFloat() - 0.5f) * 2f * (0.04f + 0.16f * g.hairFrizz) * len
            val wave = g.hairCurl * (0.03f + 0.07f * rng.nextFloat()) * len
            val phase = rng.nextFloat() * 2f * PI.toFloat()
            val freq = 2f + 3f * rng.nextFloat()
            for (j in 0 until n) {
                val s = j / (n - 1f)
                lateral[c * n + j] = drift * s.pow(1.5f) + wave * s * sin(phase + s * freq)
            }
        }
    }

    /** Side children to draw for the current shape, 0..[sidePool]. */
    fun activeSideCount(hole: HoleShape): Int =
        min(sidePool, (sidePerUnit * hole.halfLength).roundToInt().coerceAtLeast(0))

    private fun setGuides(c: Int, loopA: Int, loopB: Int, wl: Float, t: Float) {
        val rings = HairGroom.RINGS
        var lo = 0
        while (lo < rings.size - 2 && t > rings[lo + 1]) lo++
        val wr = ((t - rings[lo]) / (rings[lo + 1] - rings[lo])).coerceIn(0f, 1f)
        val per = HairGroom.PER_RING
        val b = c * 4
        guide[b] = lo * per + loopA
        guide[b + 1] = lo * per + loopB
        guide[b + 2] = (lo + 1) * per + loopA
        guide[b + 3] = (lo + 1) * per + loopB
        weight[b] = (1f - wr) * (1f - wl)
        weight[b + 1] = (1f - wr) * wl
        weight[b + 2] = wr * (1f - wl)
        weight[b + 3] = wr * wl
    }

    companion object {
        const val LAYERS = 3
        /** The side pool covers pills up to this half-length (hole radii); longer pills get sparser sides. */
        const val POOL_HALF_LENGTH = 6f
        /**
         * The deepest children are rooted a little *inside* the hole: the hole is drawn on top, so the hair seems to
         * come out from under its edge and there is no bald ring around it.
         */
        const val CHILD_MIN_OFF = -0.22f
        /** Largest lean (radians) for the deepest and the outermost children. */
        private const val LEAN_DEEP = 0.75f
        private const val LEAN_OUTER = 0.18f
        /** Share of cap children placed evenly by radius rather than by area (more of them near the hole). */
        private const val INNER_BIAS = 0.5f
        private const val GOLDEN = 0.618034f
        private const val SQRT2_FRAC = 0.41421356f
        private const val SALT = 0x0C41_1D5E_EDL

        private fun frac(x: Float) = x - floor(x)
    }
}
