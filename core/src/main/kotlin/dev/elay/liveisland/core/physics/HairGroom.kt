package dev.elay.liveisland.core.physics

import dev.elay.liveisland.core.body.Anatomy
import dev.elay.liveisland.core.body.HoleShape
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.SplitMix64
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lays out the DFTL **guide** strands on a regular grid around the hole shape, so child strands ([HairChildren]) can
 * interpolate between neighbours:
 *
 * - [RINGS] depths across the hair mass (0 = by the hole, 1 = at the ball's edge);
 * - on each ring, a loop of [PER_RING] guides: the right cap at [CAP_SEGMENTS]+1 evenly spaced angles from top to
 *   bottom, [SIDE_GUIDES] along the bottom side (right to left), the left cap from bottom to top, then
 *   [SIDE_GUIDES] along the top side (left to right). The cap end guides double as the sides' end points.
 *
 * On a round hole the two sides have zero length, so their guides sit on top of the cap ends and the hair is the
 * same as a plain ring. As the hole stretches into a pill the caps slide apart and the side guides spread along the
 * straight parts. Each guide gets a seeded length, direction scatter and curl; the children add their own on top.
 */
object HairGroom {
    /** Guide ring depths (fraction of the hair thickness). */
    val RINGS = floatArrayOf(0.06f, 0.36f, 0.66f, 0.94f)
    /** Angular segments per half cap (so CAP_SEGMENTS + 1 guides per cap, 180°/16 = 11.25° apart). */
    const val CAP_SEGMENTS = 16
    /** Guides along each straight side, between the cap ends. */
    const val SIDE_GUIDES = 10
    const val PER_RING = 2 * (CAP_SEGMENTS + 1) + 2 * SIDE_GUIDES
    /** All guides: 4 rings × 54 = 216. */
    val GUIDE_COUNT = RINGS.size * PER_RING

    /** Roots at depth 0 sit this far outside the hole edge (hole radii). */
    const val ROOT_GAP = 0.06f
    /** …and at depth 1 this far inside the ball's edge, so the outer strands make the silhouette. */
    const val EDGE_INSET = 0.12f

    private const val SALT = 0x4A1E_5EED_0BADL

    /** Loop index of the right cap's guide [k] (0 = top … CAP_SEGMENTS = bottom). */
    fun rightCap(k: Int) = k

    /** Loop index of the left cap's guide [k] (0 = bottom … CAP_SEGMENTS = top). */
    fun leftCap(k: Int) = CAP_SEGMENTS + 1 + SIDE_GUIDES + k

    /**
     * Loop index of the guide at position [j] along a side counted from its **left** end: 0 = the left cap's end,
     * SIDE_GUIDES + 1 = the right cap's end, 1..SIDE_GUIDES = the side's own guides (fraction j / (SIDE_GUIDES + 1)).
     */
    fun sideGuide(top: Boolean, j: Int): Int = when {
        j <= 0 -> if (top) leftCap(CAP_SEGMENTS) else leftCap(0)
        j >= SIDE_GUIDES + 1 -> if (top) rightCap(0) else rightCap(CAP_SEGMENTS)
        top -> 2 * (CAP_SEGMENTS + 1) + SIDE_GUIDES + (j - 1)
        else -> CAP_SEGMENTS + 1 + (SIDE_GUIDES - j)
    }

    /** Hair thickness (root at depth 0 → root at depth 1) along outward normal ([nx], [ny]) of a round hole. */
    fun thickness(a: Anatomy, nx: Float, ny: Float): Float =
        (a.edgeDistance(nx, ny) - 1f - ROOT_GAP - EDGE_INSET).coerceAtLeast(0.2f)

    /** How far beyond the hole edge a root at [depth] sits along that normal. */
    fun rootOffset(a: Anatomy, nx: Float, ny: Float, depth: Float): Float = ROOT_GAP + depth * thickness(a, nx, ny)

    /**
     * Guide length at [depth]: inner hair is a bit shorter (it lies on the mass and covers the core), the outer ring
     * makes the silhouette.
     */
    fun lengthAt(g: Genome, depth: Float) = g.hairLength * (0.7f + 0.3f * depth)

    fun layout(f: StrandField, g: Genome, a: Anatomy) {
        require(f.strandCount == GUIDE_COUNT) { "HairGroom needs $GUIDE_COUNT guides" }
        val rng = SplitMix64(g.seed xor SALT)
        val capStep = (PI / CAP_SEGMENTS).toFloat()
        for (ring in RINGS.indices) {
            val t = RINGS[ring]
            for (i in 0 until PER_RING) {
                val s = ring * PER_RING + i
                val kind: Int
                val nx: Float
                val ny: Float
                var v = 0f
                when {
                    i <= CAP_SEGMENTS -> {
                        kind = HoleShape.CAP_RIGHT
                        val ang = -HoleShape.HALF_PI + i * capStep
                        nx = cos(ang)
                        ny = sin(ang)
                    }
                    i < leftCap(0) -> {
                        kind = HoleShape.SIDE_BOTTOM
                        val j = SIDE_GUIDES - (i - (CAP_SEGMENTS + 1))
                        v = j / (SIDE_GUIDES + 1f)
                        nx = 0f
                        ny = 1f
                    }
                    i <= leftCap(CAP_SEGMENTS) -> {
                        kind = HoleShape.CAP_LEFT
                        val ang = HoleShape.HALF_PI + (i - leftCap(0)) * capStep
                        nx = cos(ang)
                        ny = sin(ang)
                    }
                    else -> {
                        kind = HoleShape.SIDE_TOP
                        val j = i - (2 * (CAP_SEGMENTS + 1) + SIDE_GUIDES) + 1
                        v = j / (SIDE_GUIDES + 1f)
                        nx = 0f
                        ny = -1f
                    }
                }
                f.rootKind[s] = kind
                f.rootNx[s] = nx
                f.rootNy[s] = ny
                f.rootV[s] = v
                f.rootOff[s] = rootOffset(a, nx, ny, t)
                f.depth[s] = t
                val baseAng = kotlin.math.atan2(ny, nx)
                val scatter = (rng.nextFloat() - 0.5f) * 2f * (0.06f + 0.3f * g.hairFrizz)
                f.normalX[s] = cos(baseAng + scatter)
                f.normalY[s] = sin(baseAng + scatter)
                val lenJitter = 1f + (rng.nextFloat() - 0.5f) * (0.25f + 0.5f * g.hairFrizz)
                f.segmentLength[s] = lengthAt(g, t) * lenJitter / (f.perStrand - 1)
                val sign = if (rng.nextFloat() < 0.5f) -1f else 1f
                f.curl[s] = sign * g.hairCurl * (0.1f + 0.28f * rng.nextFloat())
            }
        }
    }
}
