package dev.elay.liveisland.paint

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.seed.Palettes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws one [Creature] through a [Gfx]: the shader (hair mass + the black hole), the tiny arms, the guide strands in
 * a few batched `drawLines` calls, then the eyes ([EyePainter]). This is the only creature drawing code; Android
 * (`CreatureRenderer`) and the desktop tuner both call it, so what the tuner shows is what the phone draws.
 *
 * Body space is centred on the camera hole with the hole radius as unit ([Creature]); [scale] is pixels per hole
 * radius. [layout] fits the creature into a rect, [layoutHole] puts the hole at a known pixel position and size
 * (the overlay, the tuner's phone context).
 *
 * Nothing here allocates per frame: arrays are sized when a creature is [bind]-ed.
 * Not thread-safe; use one painter (and one [Gfx]) per thread.
 */
class CreaturePainter(private val gfx: Gfx) {

    private val eyes = EyePainter(gfx)

    private var creature: Creature? = null
    private var innerLines = FloatArray(0)
    private var outerLines = FloatArray(0)
    private var tipLines = FloatArray(0)
    private var pts = FloatArray(0)
    private val armLines = FloatArray(2 * ARM_SEGS * 4)
    private val armRimLines = FloatArray(2 * ARM_SEGS * 4)
    private val armUpperLines = FloatArray(2 * ARM_SEGS * 4)

    /** Body pose for this frame, applied to strand and arm points (they live in un-posed body space). */
    private var poseCos = 1f
    private var poseSin = 0f
    private val rim = FloatArray(RIM_BUCKETS * 2)
    private val rimCount = FloatArray(RIM_BUCKETS)
    private val rimTmp = FloatArray(RIM_BUCKETS * 2)
    private val handPx = FloatArray(4)

    private var innerColor = 0
    private var outerColor = 0
    private var tipColor = 0
    private var armColor = 0
    private var armRimColor = 0
    private var handGlint = 0
    private var darkCoat = true

    /** False = shader-only hair (the strands still bend the shader's silhouette). */
    var drawStrands = true

    /** Accumulated animation time for shader noise; advance it yourself. */
    var timeSec = 0f

    // Last layout, so touch input can be mapped with the same transform.
    /** Hole centre, px. */
    var centerX = 0f
        private set
    var centerY = 0f
        private set
    /** Pixels per body unit (the hole radius). */
    var scale = 1f
        private set

    /** Prepare for [c]: sizes the strand line buffers and sets the per-genome uniforms and colours. */
    fun bind(c: Creature) {
        creature = c
        val s = c.strands
        val segs = s.strandCount * (2 * (s.perStrand - 1) + 1) * 4
        if (pts.size != s.perStrand * 2) pts = FloatArray(s.perStrand * 2)
        if (innerLines.size != segs) {
            innerLines = FloatArray(segs)
            outerLines = FloatArray(segs)
            tipLines = FloatArray(segs)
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
        val a = c.anatomy
        val p = g.palette
        darkCoat = Palettes.isDark(p) || luminance(p.hair) < 0.25f
        gfx.setFloatUniform("uBall", a.ballCX, a.ballCY, a.ballRX, a.ballRY)
        gfx.setFloatUniform("uHair", g.hairDensity, g.hairCurl, g.hairFrizz, g.hairLength)
        gfx.setFloatUniform("uSeedOff", ((g.seed xor (g.seed ushr 29)) and 0x3ff).toFloat() * 0.731f)
        gfx.setFloatUniform("uGlow", if (darkCoat) 1f else 0f)
        gfx.setColorUniform("uHairColor", p.hair)
        gfx.setColorUniform("uTipColor", p.tip)

        innerColor = withAlpha(mixColor(p.hair, p.tip, 0.3f), 0.38f)
        outerColor = withAlpha(if (darkCoat) mixColor(p.hair, p.tip, 0.12f) else mixColor(p.hair, 0xFF000000.toInt(), 0.18f), 0.95f)
        tipColor = withAlpha(mixColor(p.hair, p.tip, 0.5f), 0.75f)
        armColor = if (darkCoat) mixColor(p.hair, p.tip, 0.18f) else mixColor(p.hair, 0xFF000000.toInt(), 0.35f)
        armRimColor = withAlpha(p.tip, if (darkCoat) 0.55f else 0f)
        handGlint = withAlpha(p.tip, 0.35f)
        eyes.bind(g, darkCoat)
    }

    /** Fits the creature (any genome, any pose) into [width]×[height]; the same frame for every seed. */
    fun layout(width: Int, height: Int) {
        scale = min(width / FRAME_W, height / FRAME_H)
        centerX = width / 2f
        centerY = height / 2f - FRAME_CY * scale
    }

    /** Puts the hole centre at ([holeX], [holeY]) px with radius [holeRadiusPx]. */
    fun layoutHole(holeX: Float, holeY: Float, holeRadiusPx: Float) {
        centerX = holeX
        centerY = holeY
        scale = holeRadiusPx
    }

    /** Pixels → body space (no pose), for touch. */
    fun toBodyX(px: Float) = (px - centerX) / scale
    fun toBodyY(py: Float) = (py - centerY) / scale

    /** [layout]s into [width]×[height] and draws the bound creature there. */
    fun draw(width: Int, height: Int) {
        layout(width, height)
        drawLaidOut(width, height)
    }

    /**
     * Draws the bound creature with the current layout ([layout] or [layoutHole]), clipped to the rect
     * (0, 0)–([width], [height]) of the Gfx's current coordinates.
     */
    fun drawLaidOut(width: Int, height: Int) {
        val c = creature ?: return
        val face = c.face
        val pose = c.body
        val a = c.anatomy

        // `body` is the final transform: core already folds mood squash/scale/tilt, jiggle and breathing into it.
        poseCos = cos(pose.tilt)
        poseSin = sin(pose.tilt)

        updateRim(c)
        gfx.setFloatUniform("uCenter", centerX, centerY)
        gfx.setFloatUniform("uScale", scale)
        gfx.setFloatUniform("uPose", pose.offsetX, pose.offsetY, pose.scaleX, pose.scaleY)
        gfx.setFloatUniform("uTilt", pose.tilt)
        gfx.setFloatUniform("uPivot", pose.pivotX, pose.pivotY)
        gfx.setFloatUniform("uFluff", face.furLift.coerceIn(-1f, 1f))
        gfx.setFloatUniform("uTime", timeSec)
        gfx.setFloatUniform("uAgitation", face.furAgitation.coerceIn(0f, 1f))
        gfx.setFloatUniform("uBreath", pose.breath)
        gfx.setFloatUniform("uRim", rim)
        // Only the creature's bounding box runs the shader.
        val reach = max(a.ballRX, a.ballRY) * 1.15f + c.genome.hairLength + 1f
        val bx = centerX + (a.ballCX + pose.offsetX) * scale
        val by = centerY + (a.ballCY + pose.offsetY) * scale
        val left = max(0f, bx - reach * scale)
        val top = max(0f, by - reach * scale)
        val right = min(width.toFloat(), bx + reach * scale)
        val bottom = min(height.toFloat(), by + reach * scale)
        if (right > left && bottom > top) gfx.drawShaderRect(left, top, right, bottom)

        val handsOverEyes = handsNearEyes(c)
        if (!handsOverEyes) drawArms(c)
        if (drawStrands) drawStrandLines(c)

        val save = gfx.save()
        gfx.translate(centerX, centerY)
        gfx.scale(scale, scale)
        gfx.translate(pose.pivotX + pose.offsetX, pose.pivotY + pose.offsetY)
        gfx.rotate(pose.tilt * RAD_TO_DEG)
        gfx.scale(pose.scaleX, pose.scaleY)
        gfx.translate(-pose.pivotX, -pose.pivotY)
        eyes.draw(c)
        gfx.restoreToCount(save)

        if (handsOverEyes) drawArms(c)
    }

    /** Strand tips vs. their groom → per-angle-bucket (radial, tangential) offsets for the shader's silhouette. */
    private fun updateRim(c: Creature) {
        val s = c.strands
        val a = c.alpha
        rim.fill(0f)
        rimCount.fill(0f)
        val last = s.perStrand - 1
        for (i in 0 until s.strandCount) {
            if (s.depth[i] < OUTER_DEPTH) continue
            val k0 = s.index(i, 0)
            val rx = s.x[k0]
            val ry = s.y[k0]
            val rl = sqrt(rx * rx + ry * ry)
            if (rl < 1e-5f) continue
            val nx = rx / rl
            val ny = ry / rl
            val kt = s.index(i, last)
            val ox = lerp(s.prevX[kt], s.x[kt], a) - s.groomX[kt]
            val oy = lerp(s.prevY[kt], s.y[kt], a) - s.groomY[kt]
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

    /**
     * Inner-ring strands are a faint sheen over the mass; outer-ring strands make the silhouette, dark at the root
     * and lighter at the tip. Three batched calls.
     */
    private fun drawStrandLines(c: Creature) {
        val s = c.strands
        val a = c.alpha
        val n = s.perStrand
        var oi = 0
        var oo = 0
        var ot = 0
        // One Chaikin pass (corner cutting, endpoints kept): 2(n−1)+1 segments per strand, so curls are curves.
        val segs = 2 * (n - 1) + 1
        val tipFrom = segs - segs / 3
        for (i in 0 until s.strandCount) {
            val inner = s.depth[i] < INNER_DEPTH
            for (j in 0 until n) {
                val k = s.index(i, j)
                val bx = lerp(s.prevX[k], s.x[k], a)
                val by = lerp(s.prevY[k], s.y[k], a)
                pts[j * 2] = posedX(c, bx, by)
                pts[j * 2 + 1] = posedY(c, bx, by)
            }
            var px = pts[0]
            var py = pts[1]
            for (seg in 0 until segs) {
                val x: Float
                val y: Float
                if (seg == segs - 1) {
                    x = pts[(n - 1) * 2]
                    y = pts[(n - 1) * 2 + 1]
                } else {
                    val j = seg / 2
                    val t = if (seg % 2 == 0) 0.25f else 0.75f
                    x = lerp(pts[j * 2], pts[j * 2 + 2], t)
                    y = lerp(pts[j * 2 + 1], pts[j * 2 + 3], t)
                }
                val buf: FloatArray
                val o: Int
                when {
                    inner -> { buf = innerLines; o = oi; oi += 4 }
                    seg >= tipFrom -> { buf = tipLines; o = ot; ot += 4 }
                    else -> { buf = outerLines; o = oo; oo += 4 }
                }
                buf[o] = px
                buf[o + 1] = py
                buf[o + 2] = x
                buf[o + 3] = y
                px = x
                py = y
            }
        }
        val w = (scale * STRAND_WIDTH).coerceAtLeast(1f)
        gfx.drawLines(innerLines, oi, w * 0.8f, innerColor)
        gfx.drawLines(outerLines, oo, w, outerColor)
        gfx.drawLines(tipLines, ot, w * 0.7f, tipColor)
    }

    private fun handsNearEyes(c: Creature): Boolean {
        val a = c.anatomy
        val arms = c.arms
        val near = a.eyeRadius + a.handRadius * 1.5f
        for (i in 0..1) {
            val hx = lerp(arms.prevHandX[i], arms.handX[i], c.alpha)
            val hy = lerp(arms.prevHandY[i], arms.handY[i], c.alpha)
            if (hypot(abs(hx) - a.eyeX, hy - a.eyeY) < near) return true
        }
        return false
    }

    /**
     * Each arm is a quadratic curve shoulder → hand bowing through the IK elbow, one round-capped stroke, with a
     * round hand. Dark coats get a faint light rim around both, so they read on dark wallpapers.
     */
    private fun drawArms(c: Creature) {
        val arms = c.arms
        val an = c.anatomy
        val al = c.alpha
        var o = 0
        var ou = 0
        for (i in 0..1) {
            val sx = arms.shoulderX[i]
            val sy = arms.shoulderY[i]
            val ex = lerp(arms.prevElbowX[i], arms.elbowX[i], al)
            val ey = lerp(arms.prevElbowY[i], arms.elbowY[i], al)
            val hx = lerp(arms.prevHandX[i], arms.handX[i], al)
            val hy = lerp(arms.prevHandY[i], arms.handY[i], al)
            // Control point so the curve passes through the elbow at t = 0.5.
            val cx = 2f * ex - 0.5f * (sx + hx)
            val cy = 2f * ey - 0.5f * (sy + hy)
            var px = posedX(c, sx, sy)
            var py = posedY(c, sx, sy)
            for (k in 1..ARM_SEGS) {
                val t = k / ARM_SEGS.toFloat()
                val u = 1f - t
                val bx = u * u * sx + 2f * u * t * cx + t * t * hx
                val by = u * u * sy + 2f * u * t * cy + t * t * hy
                val x = posedX(c, bx, by)
                val y = posedY(c, bx, by)
                armLines[o] = px
                armLines[o + 1] = py
                armLines[o + 2] = x
                armLines[o + 3] = y
                if (k <= ARM_SEGS / 2) {
                    armUpperLines[ou++] = px
                    armUpperLines[ou++] = py
                    armUpperLines[ou++] = x
                    armUpperLines[ou++] = y
                }
                // The rim only along the outer two thirds: the root is buried in hair.
                if (k > ARM_SEGS / 3) {
                    armRimLines[o] = px
                    armRimLines[o + 1] = py
                    armRimLines[o + 2] = x
                    armRimLines[o + 3] = y
                } else {
                    armRimLines[o] = x
                    armRimLines[o + 1] = y
                    armRimLines[o + 2] = x
                    armRimLines[o + 3] = y
                }
                o += 4
                px = x
                py = y
            }
            handPx[i * 2] = px
            handPx[i * 2 + 1] = py
        }
        val w = max(an.armThickness * scale, 1.2f)
        val hr = an.handRadius * scale * c.body.scaleX
        val rimW = max(scale * 0.05f, 1f)
        if (darkCoat) {
            gfx.drawLines(armRimLines, o, w + 2f * rimW, armRimColor)
            for (i in 0..1) gfx.fillCircle(handPx[i * 2], handPx[i * 2 + 1], hr + rimW, armRimColor)
        }
        // Tapered: the shoulder half is a bit thicker.
        gfx.drawLines(armLines, o, w, armColor)
        gfx.drawLines(armUpperLines, ou, w * 1.3f, armColor)
        for (i in 0..1) {
            val hx = handPx[i * 2]
            val hy = handPx[i * 2 + 1]
            gfx.fillCircle(hx, hy, hr, armColor)
            gfx.fillCircle(hx - hr * 0.35f, hy - hr * 0.38f, hr * 0.3f, handGlint)
        }
    }

    /** Un-posed body space → pixels through the body pose about its pivot. */
    private fun posedX(c: Creature, x: Float, y: Float): Float {
        val p = c.body
        val qx = (x - p.pivotX) * p.scaleX
        val qy = (y - p.pivotY) * p.scaleY
        return centerX + (p.pivotX + p.offsetX + qx * poseCos - qy * poseSin) * scale
    }

    private fun posedY(c: Creature, x: Float, y: Float): Float {
        val p = c.body
        val qx = (x - p.pivotX) * p.scaleX
        val qy = (y - p.pivotY) * p.scaleY
        return centerY + (p.pivotY + p.offsetY + qx * poseSin + qy * poseCos) * scale
    }

    companion object {
        /** Uniform array length in creature.agsl; keep in sync. */
        const val RIM_BUCKETS = 24

        /** Classpath location of the body shader (in this module's resources, packaged into the APK too). */
        const val SHADER_RESOURCE = "/dev/elay/liveisland/paint/creature.agsl"

        /**
         * The body-space window [layout] fits, in hole radii: wide enough for the biggest seed with fluffed hair and
         * flailing arms. The hole sits [FRAME_CY] above the frame's centre.
         */
        const val FRAME_W = 8.8f
        const val FRAME_H = 8.0f
        const val FRAME_CY = 0.55f

        /** Strands on rings below this depth are sheen on the mass; the rest make the silhouette. */
        private const val INNER_DEPTH = 0.6f
        /** Strands at least this deep drive the shader's silhouette. */
        private const val OUTER_DEPTH = 0.8f
        private const val STRAND_WIDTH = 0.045f
        private const val ARM_SEGS = 8

        private const val TAU = (2 * PI).toFloat()
        private const val RAD_TO_DEG = (180 / PI).toFloat()

        @Volatile private var source: String? = null

        /** The body shader source from the classpath, read once per process. */
        fun shaderSource(): String = source ?: readShaderResource().also { source = it }

        /** Reads the bundled shader every time (no cache). */
        fun readShaderResource(): String {
            val stream = CreaturePainter::class.java.getResourceAsStream(SHADER_RESOURCE)
                ?: error("Shader resource $SHADER_RESOURCE is missing from the classpath")
            return stream.bufferedReader().use { it.readText() }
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
