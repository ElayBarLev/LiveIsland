package dev.elay.liveisland.core.physics

/**
 * 2D guide strands around the body rim, simulated with Dynamic Follow-the-Leader (Müller et al. 2012).
 * Struct-of-arrays FloatArrays, so stepping allocates nothing. Particle (s, i) lives at index s * perStrand + i;
 * i = 0 is the root, pinned to the body.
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

    /** Outward rim normal at each strand's root (per strand, unit length). Handy for shading. */
    val normalX = FloatArray(strandCount)
    val normalY = FloatArray(strandCount)

    /** Where each particle wants to be (the groom), per particle. Equals the outward normal layout at rest. */
    val restX = FloatArray(size)
    val restY = FloatArray(size)

    /** Rest length of every segment, in body units. DFTL keeps each segment exactly this long. */
    var segmentLength = 0f
}
