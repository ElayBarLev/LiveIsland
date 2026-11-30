package dev.elay.liveisland.paint

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.seed.Appendage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws one [Creature] through a [Gfx]: the shader body, then the guide strands in one `drawLines`, then the eyes.
 * This is the only creature drawing code; Android (`CreatureRenderer`) and the desktop tuner both call it, so what
 * the tuner shows is what the phone draws.
 *
 * Nothing here allocates per frame: arrays are sized when a creature is [bind]-ed.
 * Not thread-safe; use one painter (and one [Gfx]) per thread.
 */
class CreaturePainter(private val gfx: Gfx) {

    private val clip = gfx.newPath()

    private var creature: Creature? = null
    private var lines = FloatArray(0)
    // Per-strand groom variance (visual only): length factor and a small rotation about the root.
    private var groomLen = FloatArray(0)
    private var groomCos = FloatArray(0)
    private var groomSin = FloatArray(0)

    /** Body pose for this frame, applied to strand points (strands live in un-posed body space). */
    private var poseCos = 1f
    private var poseSin = 0f
    private val rim = FloatArray(RIM_BUCKETS * 2)
    private val rimCount = FloatArray(RIM_BUCKETS)
    private val rimTmp = FloatArray(RIM_BUCKETS * 2)

    private var strandColor = 0
    private var eyeColor = 0
    private var blushColor = 0

    /** False = shader-only fur (the strands still bend the shader's edge). */
    var drawStrands = true

    /** Accumulated animation time for shader noise; advance it yourself. */
    var timeSec = 0f

    // Last layout, so touch input can be mapped with the same transform.
    var centerX = 0f
        private set
    var centerY = 0f
        private set
    /** Pixels per body unit (body half-width). */
    var scale = 1f
        private set

    /** Prepare for [c]: sizes the strand line buffer and sets the per-genome uniforms. */
    fun bind(c: Creature) {
        creature = c
        val s = c.strands
        val need = s.strandCount * (s.perStrand - 1) * 4
        if (lines.size != need) lines = FloatArray(need)
        if (groomLen.size != s.strandCount) {
            groomLen = FloatArray(s.strandCount)
            groomCos = FloatArray(s.strandCount)
            groomSin = FloatArray(s.strandCount)
        }
        val rnd = java.util.Random(c.genome.seed * 31 + s.strandCount)
        for (i in 0 until s.strandCount) {
            groomLen[i] = 0.55f + 0.6f * rnd.nextFloat()
            val rot = (rnd.nextFloat() - 0.5f) * 0.7f
            groomCos[i] = cos(rot)
            groomSin[i] = sin(rot)
        }
        setGenomeUniforms()
    }

    /**
     * Pushes the per-genome uniforms of the bound creature again, e.g. after the backend rebuilt its shader
     * (the tuner's shader hot reload). [bind] already does this.
     */
    fun setGenomeUniforms() {
        val c = creature ?: return
        val g = c.genome
        val p = g.palette
        gfx.setFloatUniform("uAspect", g.bodyAspect)
        gfx.setFloatUniform("uTufts", g.tuftCount.toFloat())
        gfx.setFloatUniform("uAppendage", appendageCode(g.appendage))
        gfx.setFloatUniform("uFeet", g.feet.toFloat())
        gfx.setFloatUniform("uSeedOff", ((g.seed xor (g.seed ushr 29)) and 0x3ff).toFloat() * 0.731f)
        val dark = luminance(p.body) < 0.25f
        gfx.setFloatUniform("uGlow", if (dark) 0.8f else 0f)
        gfx.setColorUniform("uBody", p.body)
        gfx.setColorUniform("uTip", p.tip)
        gfx.setColorUniform("uAccent", mixColor(p.body, p.eye, 0.45f))

        strandColor = withAlpha(mixColor(p.tip, p.body, 0.45f), 0.45f)
        eyeColor = p.eye
        blushColor = if (dark) 0x30FF8FA8 else 0x38FF7F96
    }

    /** Body-space frame: fits the creature (with fur, ears and feet) into [width]×[height]. */
    fun layout(width: Int, height: Int) {
        scale = min(width / FRAME_W, height / FRAME_H)
        centerX = width / 2f
        centerY = height / 2f + FRAME_DY * scale
    }

    /** Pixels → body space (no pose), for touch. */
    fun toBodyX(px: Float) = (px - centerX) / scale
    fun toBodyY(py: Float) = (py - centerY) / scale

    /** Draws the bound creature into the rect (0, 0)–([width], [height]) of the Gfx's current coordinates. */
    fun draw(width: Int, height: Int) {
        val c = creature ?: return
        layout(width, height)
        val face = c.face
        val pose = c.body
        val g = c.genome

        // `body` is the final transform: core already folds mood squash/scale/tilt, jiggle and breathing into it.
        val sx = pose.scaleX
        val sy = pose.scaleY
        val tilt = pose.tilt
        poseCos = cos(tilt)
        poseSin = sin(tilt)
        val furLen = g.furLength * (1f + 0.6f * face.furLift).coerceIn(0.3f, 2f)

        updateRim(c)
        gfx.setFloatUniform("uCenter", centerX, centerY)
        gfx.setFloatUniform("uScale", scale)
        gfx.setFloatUniform("uPose", pose.offsetX, pose.offsetY, sx, sy)
        gfx.setFloatUniform("uTilt", tilt)
        gfx.setFloatUniform("uFurLen", furLen)
        gfx.setFloatUniform("uTime", timeSec)
        gfx.setFloatUniform("uAgitation", face.furAgitation.coerceIn(0f, 1f))
        gfx.setFloatUniform("uBreath", pose.breath)
        gfx.setFloatUniform("uRim", rim)
        gfx.drawShaderRect(0f, 0f, width.toFloat(), height.toFloat())

        if (drawStrands) drawStrandLines(c)

        val save = gfx.save()
        gfx.translate(centerX, centerY)
        gfx.scale(scale, scale)
        gfx.translate(pose.offsetX, pose.offsetY)
        gfx.rotate(tilt * RAD_TO_DEG)
        gfx.scale(sx, sy)
        drawFace(c)
        gfx.restoreToCount(save)
    }

    /** Strand tips vs. their rest direction → per-angle-bucket (radial, tangential) offsets for the shader. */
    private fun updateRim(c: Creature) {
        val s = c.strands
        val a = c.alpha
        val aspect2 = c.genome.bodyAspect * c.genome.bodyAspect
        rim.fill(0f)
        rimCount.fill(0f)
        for (i in 0 until s.strandCount) {
            val k0 = s.index(i, 0)
            val rx = lerp(s.prevX[k0], s.x[k0], a)
            val ry = lerp(s.prevY[k0], s.y[k0], a)
            // Rest direction = outward ellipse normal at the root.
            var nx = rx
            var ny = ry * aspect2
            val nl = sqrt(nx * nx + ny * ny)
            if (nl < 1e-5f) continue
            nx /= nl
            ny /= nl
            var len = 0f
            var px = rx
            var py = ry
            for (j in 1 until s.perStrand) {
                val k = s.index(i, j)
                val x = lerp(s.prevX[k], s.x[k], a)
                val y = lerp(s.prevY[k], s.y[k], a)
                val dx = x - px
                val dy = y - py
                len += sqrt(dx * dx + dy * dy)
                px = x
                py = y
            }
            val ox = px - (rx + nx * len)
            val oy = py - (ry + ny * len)
            val radial = ox * nx + oy * ny
            val tangential = -ox * ny + oy * nx // + = toward increasing atan2 angle
            var b = ((atan2(ry, rx) / TAU) * RIM_BUCKETS + 0.5f).toInt() % RIM_BUCKETS
            if (b < 0) b += RIM_BUCKETS
            rim[b * 2] += radial
            rim[b * 2 + 1] += tangential
            rimCount[b] += 1f
        }
        for (b in 0 until RIM_BUCKETS) {
            val n = rimCount[b]
            if (n > 0f) {
                rim[b * 2] /= n
                rim[b * 2 + 1] /= n
            }
        }
        // One [1 2 1] pass around the ring so neighbouring buckets don't step.
        for (b in 0 until RIM_BUCKETS) {
            val l = (b + RIM_BUCKETS - 1) % RIM_BUCKETS
            val r = (b + 1) % RIM_BUCKETS
            for (k in 0..1) rimTmp[b * 2 + k] = 0.25f * rim[l * 2 + k] + 0.5f * rim[b * 2 + k] + 0.25f * rim[r * 2 + k]
        }
        rimTmp.copyInto(rim)
    }

    private fun drawStrandLines(c: Creature) {
        val s = c.strands
        val a = c.alpha
        // Strands rooted where the feet join the body would cross the feet; the shader fur covers that seam.
        val footY = if (c.genome.feet > 0) 0.62f / c.genome.bodyAspect else Float.MAX_VALUE
        var o = 0
        for (i in 0 until s.strandCount) {
            val k0 = s.index(i, 0)
            val rx = lerp(s.prevX[k0], s.x[k0], a)
            val ry = lerp(s.prevY[k0], s.y[k0], a)
            if (ry > footY && abs(rx) in 0.12f..0.78f) continue
            val gl = groomLen[i]
            val gc = groomCos[i] * gl
            val gs = groomSin[i] * gl
            var px = posedX(c, rx, ry)
            var py = posedY(c, rx, ry)
            for (j in 1 until s.perStrand) {
                val k = s.index(i, j)
                val vx = lerp(s.prevX[k], s.x[k], a) - rx
                val vy = lerp(s.prevY[k], s.y[k], a) - ry
                val bx = rx + gc * vx - gs * vy
                val by = ry + gs * vx + gc * vy
                val x = posedX(c, bx, by)
                val y = posedY(c, bx, by)
                lines[o++] = px
                lines[o++] = py
                lines[o++] = x
                lines[o++] = y
                px = x
                py = y
            }
        }
        gfx.drawLines(lines, o, (scale * 0.010f).coerceAtLeast(1f), strandColor)
    }

    /** Un-posed body space → pixels through the body pose: offset + rotate(tilt) · scale(sx, sy). */
    private fun posedX(c: Creature, x: Float, y: Float): Float {
        val p = c.body
        val qx = x * p.scaleX
        val qy = y * p.scaleY
        return centerX + (p.offsetX + qx * poseCos - qy * poseSin) * scale
    }

    private fun posedY(c: Creature, x: Float, y: Float): Float {
        val p = c.body
        val qx = x * p.scaleX
        val qy = y * p.scaleY
        return centerY + (p.offsetY + qx * poseSin + qy * poseCos) * scale
    }

    /** Eyes in body space (the Gfx already carries the pose). Screen-left eye uses `leftOpen`. */
    private fun drawFace(c: Creature) {
        val g = c.genome
        val f = c.face
        val h0 = 1f / g.bodyAspect
        val eyeH = g.eyeSize * 2f * f.eyeScale.coerceIn(0.5f, 1.6f)
        val eyeW = eyeH * 0.80f
        val eyeY = -h0 + g.eyeLine * 2f * h0
        val gx = f.gazeX.coerceIn(-1f, 1f) * 0.08f
        val gy = f.gazeY.coerceIn(-1f, 1f) * 0.06f
        val squint = f.squint.coerceIn(0f, 1f)
        val lower = (f.lowerLid + 0.35f * squint).coerceIn(0f, 1f)
        val lidAngle = f.lidAngle.coerceIn(-1f, 1f)
        val lightEyes = luminance(g.palette.eye) > 0.5f

        // Blush sits under and outside the eyes; drawn first so the eyes overlap it.
        for (side in SIDES) {
            val bx = side * (g.eyeSpacing + eyeW * 0.35f)
            val by = eyeY + eyeH * 0.62f
            gfx.fillOval(bx - 0.13f, by - 0.06f, bx + 0.13f, by + 0.06f, blushColor)
        }

        for (side in SIDES) {
            val open = (if (side < 0) f.leftOpen else f.rightOpen).coerceIn(0f, 1.2f)
            val cx = side * g.eyeSpacing + gx
            val bottom = eyeY + gy + eyeH * 0.5f
            // The upper lid comes down; the bottom edge stays put.
            val eh = eyeH * open * (1f - 0.45f * squint)
            if (eh < eyeH * 0.16f) {
                // Closed: a soft downward arc.
                val cy = bottom - eyeH * 0.42f
                gfx.strokeArc(
                    cx - eyeW * 0.5f, cy - eyeW * 0.35f, cx + eyeW * 0.5f, cy + eyeW * 0.35f,
                    20f, 140f, eyeW * 0.16f, eyeColor,
                )
                continue
            }
            val top = bottom - eh
            val left = cx - eyeW * 0.5f
            val right = cx + eyeW * 0.5f

            val save = gfx.save()
            // Upper lid: a straight line; + lidAngle raises the inner corner (worried), − lowers it (annoyed).
            if (lidAngle != 0f) {
                val drop = eh * 0.28f * abs(lidAngle)
                val slope = 0.55f * lidAngle * side // y change per unit x, toward the outer side
                val y0 = top + drop
                clip.rewind()
                clip.moveTo(cx - 2f, y0 - slope * 2f)
                clip.lineTo(cx + 2f, y0 + slope * 2f)
                clip.lineTo(cx + 2f, top - 3f)
                clip.lineTo(cx - 2f, top - 3f)
                clip.close()
                gfx.clipPath(clip, outside = true)
            }
            // Lower lid: an oval rising from below turns the eye into a ^ crescent.
            if (lower > 0.01f) {
                val oy = bottom + eh * (0.95f - 0.85f * lower)
                clip.rewind()
                clip.addOval(cx - eyeW * 0.85f, oy - eh * 0.8f, cx + eyeW * 0.85f, oy + eh * 0.8f)
                gfx.clipPath(clip, outside = true)
            }
            val r = min(eyeW, eh) * 0.48f
            gfx.fillRoundRect(left, top, right, bottom, r, r, g.palette.eye)
            // Pupil and highlights stay inside the eye.
            clip.rewind()
            clip.addRoundRect(left, top, right, bottom, r, r)
            gfx.clipPath(clip, outside = false)

            var hx = cx - eyeW * 0.17f
            var hy = top + eh * 0.30f
            if (lightEyes) {
                // Light eyes (dark palettes) get a pupil that follows the gaze.
                val pr = eyeW * 0.36f
                val pcx = cx + gx * 1.2f
                val pcy = (top + bottom) * 0.5f + gy * 1.2f + eh * 0.06f
                gfx.fillCircle(pcx, pcy, pr, PUPIL)
                hx = pcx - pr * 0.35f
                hy = pcy - pr * 0.40f
            }
            val hs = (eh / eyeH).coerceIn(0.4f, 1f)
            gfx.fillCircle(hx, hy, eyeW * 0.15f * hs, g.palette.eyeHighlight)
            gfx.fillCircle(cx + eyeW * 0.17f, top + eh * 0.66f, eyeW * 0.065f * hs, g.palette.eyeHighlight)
            gfx.restoreToCount(save)
        }
    }

    companion object {
        /** Uniform array length in creature.agsl; keep in sync. */
        const val RIM_BUCKETS = 24

        /** Classpath location of the body shader (in this module's resources, packaged into the APK too). */
        const val SHADER_RESOURCE = "/dev/elay/liveisland/paint/creature.agsl"

        // The body-space window the creature is fitted into: x ±1.5, y from −1.85 (antenna) to +1.45 (feet).
        private const val FRAME_W = 3.0f
        private const val FRAME_H = 3.3f
        private const val FRAME_DY = 0.2f

        private const val TAU = (2 * PI).toFloat()
        private const val RAD_TO_DEG = (180 / PI).toFloat()
        private val SIDES = floatArrayOf(-1f, 1f)
        private const val PUPIL = 0xFF16141A.toInt()

        @Volatile private var source: String? = null

        /** The body shader source from the classpath, read once per process. */
        fun shaderSource(): String = source ?: readShaderResource().also { source = it }

        /** Reads the bundled shader every time (no cache). */
        fun readShaderResource(): String {
            val stream = CreaturePainter::class.java.getResourceAsStream(SHADER_RESOURCE)
                ?: error("Shader resource $SHADER_RESOURCE is missing from the classpath")
            return stream.bufferedReader().use { it.readText() }
        }

        private fun appendageCode(a: Appendage) = when (a) {
            Appendage.NONE -> 0f
            Appendage.ROUND_EARS -> 1f
            Appendage.SOFT_POINTY_EARS -> 2f
            Appendage.ANTENNA -> 3f
            Appendage.TINY_HORNS -> 4f
        }

        private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

        private fun red(c: Int) = (c shr 16) and 0xFF
        private fun green(c: Int) = (c shr 8) and 0xFF
        private fun blue(c: Int) = c and 0xFF

        private fun luminance(c: Int) = (0.2126f * red(c) + 0.7152f * green(c) + 0.0722f * blue(c)) / 255f

        private fun mixColor(a: Int, b: Int, t: Float): Int {
            val r = (red(a) + (red(b) - red(a)) * t).toInt()
            val g = (green(a) + (green(b) - green(a)) * t).toInt()
            val bl = (blue(a) + (blue(b) - blue(a)) * t).toInt()
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }

        private fun withAlpha(c: Int, a: Float) = (c and 0x00FFFFFF) or ((a * 255).toInt() shl 24)
    }
}
