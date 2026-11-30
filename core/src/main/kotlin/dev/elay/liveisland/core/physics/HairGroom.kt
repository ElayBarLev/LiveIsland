package dev.elay.liveisland.core.physics

import dev.elay.liveisland.core.body.Anatomy
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.SplitMix64
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Lays out the guide strands of a [StrandField]: roots on [RINGS] across the hair mass (from just outside the hole
 * to near the ball's edge), growing outward from the hole. Seeded per-strand length, direction scatter and curl, so
 * the hair never looks like evenly spaced spokes. Inner rings are shorter: they lie on the mass as texture, while the
 * outer ring makes the silhouette.
 */
object HairGroom {
    /** Root positions as a fraction of the way from [Anatomy.hairStart] to the ball's edge. */
    val RINGS = floatArrayOf(0.2f, 0.47f, 0.73f, 0.93f)

    /** Share of the strands on each ring (outer rings are longer around and carry the silhouette). */
    private val SHARE = floatArrayOf(0.13f, 0.2f, 0.27f, 0.4f)

    fun layout(f: StrandField, g: Genome, a: Anatomy) {
        val rng = SplitMix64(g.seed xor SALT)
        val n = f.strandCount
        var s = 0
        for (ring in RINGS.indices) {
            val count = if (ring == RINGS.lastIndex) n - s else (SHARE[ring] * n).roundToInt().coerceAtMost(n - s)
            if (count <= 0) continue
            val offset = rng.nextFloat()
            for (k in 0 until count) {
                // Even spacing plus up to ±45% of a gap of jitter: no visible spokes, no clumps.
                val ang = (2.0 * PI * (k + offset + (rng.nextFloat() - 0.5f) * 0.9f) / count).toFloat()
                val ux = cos(ang)
                val uy = sin(ang)
                val edge = a.edgeDistance(ux, uy)
                val t = (RINGS[ring] + (rng.nextFloat() - 0.5f) * 0.12f).coerceIn(0.05f, 0.98f)
                val r = a.hairStart + t * (edge - a.hairStart)
                val root = f.index(s, 0)
                f.x[root] = ux * r
                f.y[root] = uy * r
                f.depth[s] = t
                val scatter = (rng.nextFloat() - 0.5f) * 2f * (0.08f + 0.4f * g.hairFrizz)
                f.normalX[s] = cos(ang + scatter)
                f.normalY[s] = sin(ang + scatter)
                val lenJitter = 1f + (rng.nextFloat() - 0.5f) * (0.3f + 0.7f * g.hairFrizz)
                val len = g.hairLength * (0.35f + 0.65f * t) * lenJitter
                f.segmentLength[s] = len / (f.perStrand - 1)
                val sign = if (rng.nextFloat() < 0.5f) -1f else 1f
                f.curl[s] = sign * g.hairCurl * (0.12f + 0.3f * rng.nextFloat())
                s++
            }
        }
    }

    private const val SALT = 0x4A1E_5EED_0BADL
}
