package dev.elay.liveisland.core.physics

import dev.elay.liveisland.core.body.HoleShape

/**
 * 2D guide strands in the hair ball, simulated with Dynamic Follow-the-Leader (Müller et al. 2012).
 * Struct-of-arrays FloatArrays, so stepping allocates nothing. Particle (s, i) lives at index s * perStrand + i;
 * i = 0 is the root, pinned to the hole shape (roots sit on a grid of rings × positions around it, see [HairGroom]).
 * Guides only shape the motion; the painter draws many more child strands interpolated from them.
 */
class StrandField(val strandCount: Int, val perStrand: Int) {
    init {
        require(strandCount > 0 && perStrand >= 2)
    }

    val size = strandCount * perStrand
    val x = FloatArray(size)
    val y = FloatArray(size)
    val vx = FloatArray(size)
    val vy = FloatArray(size)

    /** Positions at the previous fixed step, for render interpolation. */
    val prevX = FloatArray(size)
    val prevY = FloatArray(size)

    fun index(strand: Int, particle: Int) = strand * perStrand + particle

    /** Growth direction at each strand's root (per strand, unit length): the hole's outward normal, plus scatter. */
    val normalX = FloatArray(strandCount)
    val normalY = FloatArray(strandCount)

    /** Rest length of every segment of each strand, in body units. DFTL keeps each segment exactly this long. */
    val segmentLength = FloatArray(strandCount)

    /** Groom bend per segment, radians (+ = clockwise on screen). Curly hair bends more. */
    val curl = FloatArray(strandCount)

    /** Where the root sits across the hair mass: 0 = by the hole … 1 = at the ball's edge. */
    val depth = FloatArray(strandCount)

    /**
     * Where each root sits on the [HoleShape] (see [HoleShape.rootX]): which cap or side, the outward normal there
     * (fixed: caps keep their angle, sides point straight up or down), how far beyond the edge, and the fraction
     * along a side.
     */
    val rootKind = IntArray(strandCount)
    val rootNx = FloatArray(strandCount)
    val rootNy = FloatArray(strandCount)
    val rootOff = FloatArray(strandCount)
    val rootV = FloatArray(strandCount)

    /** Where each particle wants to be now (groom + combing lean + mood flattening), per particle. */
    val restX = FloatArray(size)
    val restY = FloatArray(size)

    /** The plain groom (no lean, no mood) at creation, per particle. */
    val groomX = FloatArray(size)
    val groomY = FloatArray(size)

    /** Total length of strand [s]. */
    fun length(s: Int) = segmentLength[s] * (perStrand - 1)

    /** Moves every root (particle 0) onto [hole]'s current shape. The rest of each strand follows by simulation. */
    fun placeRoots(hole: HoleShape) {
        for (s in 0 until strandCount) {
            val k = s * perStrand
            x[k] = hole.rootX(rootKind[s], rootNx[s], rootOff[s], rootV[s])
            y[k] = hole.rootY(rootNy[s], rootOff[s])
        }
    }
}
