package dev.elay.liveisland.paint

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.body.Anatomy
import dev.elay.liveisland.core.physics.HairChildren
import dev.elay.liveisland.core.seed.HighlightStyle
import dev.elay.liveisland.core.seed.Palettes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws one [Creature] through a [Gfx]. This is the only creature drawing code; Android (`CreatureRenderer`) and the
 * desktop tuner both call it, so what the tuner shows is what the phone draws.
 *
 * **All hair is strands.** The ball is [childCount] child strands ([HairChildren]: each a seeded blend of four DFTL
 * guides, standard guide/child hair) around a round hole, plus more along a pill's sides. Each strand is a
 * feathered triangle strip (opaque centre line, transparent edges, so it looks antialiased) with per-vertex colour:
 * thinner, lighter and more see-through from root to tip, and darker the deeper it is rooted, so the ball reads as a
 * dense volume with a soft, light fringe. One `drawTriangles` call per depth layer (deep → middle → outer), with a
 * static index buffer: thousands of strands cost a few draw calls (stroked lines would cost one path per segment).
 *
 * Back to front: deep hair, the shoulder half of any arm that is out (so the outer hair covers where it comes out
 * of the fur), middle and outer hair, the rest of the arms and the hands, the eyes, and last the black hole shape
 * (the camera cutout sits on top of everything on a real phone). The shader (`creature.agsl`) only draws that hole.
 *
 * Body space is centred on the camera hole with the hole radius as unit ([Creature]); [scale] is pixels per hole
 * radius. [layout] fits the creature into a rect, [layoutHole] puts the hole at a known pixel position and size
 * (the overlay, the tuner's phone context).
 *
 * Nothing here allocates per frame: arrays are sized when a creature is [bind]-ed.
 * Not thread-safe; use one painter (and one [Gfx]) per thread.
 */
class CreaturePainter(private val gfx: Gfx) {

    private val clip = gfx.newPath()

    private var creature: Creature? = null
    private var children: HairChildren? = null
    private var boundChildren = -1

    /** Guide root→particle offsets for this frame, interpolated (body space), per particle. */
    private var gdx = FloatArray(0)
    private var gdy = FloatArray(0)
    /** One child's points: body space, then posed px (with the Chaikin pass when magnified). */
    private var raw = FloatArray(0)
    private var pts = FloatArray(0)
    /**
     * Hair vertices per layer and per chunk of [STRIP_CHUNK] strands: 3 per strand point (left edge, centre, right
     * edge). Each chunk has its own arrays and is drawn from vertex 0: Android's `drawVertices` crashed (SIGSEGV in
     * SkVertices::MakeCopy, API 37 emulator) when given a non-zero vertex offset.
     */
    private var hairPos = Array(HairChildren.LAYERS) { emptyArray<FloatArray>() }
    private var hairCol = Array(HairChildren.LAYERS) { emptyArray<IntArray>() }
    private val hairStrands = IntArray(HairChildren.LAYERS)
    /** Points per strand this frame, and the static index buffers for both point counts. */
    private var hairPoints = 0
    private var indicesPlain = ShortArray(0)
    private var indicesSmooth = ShortArray(0)
    /** Per layer × point along the strand: colour (RGB + alpha 0..1) and width factor, and this frame's ARGB/width. */
    private var tableRgb = IntArray(0)
    private var tableAlpha = FloatArray(0)
    private var tableWidth = FloatArray(0)
    private var frameColor = IntArray(0)
    private var frameHalfWidth = FloatArray(0)
    private var guideLines = FloatArray(0)

    private val armInner = FloatArray(2 * ARM_SEGS * 4)
    private val armOuter = FloatArray(2 * ARM_SEGS * 4)
    private val armRim = FloatArray(2 * ARM_SEGS * 4)
    private var armInnerLen = 0
    private var armOuterLen = 0
    private val armShown = BooleanArray(2)
    private val armGrow = FloatArray(2)

    /** Body pose for this frame, applied to strand and arm points (they live in un-posed body space). */
    private var poseCos = 1f
    private var poseSin = 0f
    private val handPx = FloatArray(4)

    private var armColor = 0
    private var armRimColor = 0
    private var handGlint = 0
    private var socketColor = 0
    private var whiteShade = 0
    private var irisColor = 0
    private var closedColor = 0
    private var darkCoat = true

    /**
     * Child strands around a round hole; a pill adds more along its sides at the same density. Takes effect at the
     * next [bind]. The cost is linear in this (see docs/tuner.md for timings).
     */
    var childCount = DEFAULT_CHILDREN

    /** Debug: draw the DFTL guide strands as thin red lines on top. */
    var showGuides = false

    /** Child strands drawn in the last frame (round-hole children plus a pill's side children). */
    var strandsDrawn = 0
        private set

    /** Accumulated animation time; advance it yourself (kept for shader effects, unused by the hole). */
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

    /** Prepare for [c]: builds the child strands, sizes the line buffers, sets the per-genome colours. */
    fun bind(c: Creature) {
        val f = c.strands
        if (creature !== c || boundChildren != childCount) {
            val ch = HairChildren(f, c.genome, c.anatomy, childCount.coerceAtLeast(0))
            children = ch
            boundChildren = childCount
            val maxPts = 2 * f.perStrand // with the Chaikin pass
            for (layer in 0 until HairChildren.LAYERS) {
                val chunks = (ch.perLayer[layer] + STRIP_CHUNK - 1) / STRIP_CHUNK
                hairPos[layer] = Array(chunks) { k ->
                    FloatArray(min(STRIP_CHUNK, ch.perLayer[layer] - k * STRIP_CHUNK) * maxPts * 3 * 2)
                }
                hairCol[layer] = Array(chunks) { k -> IntArray(min(STRIP_CHUNK, ch.perLayer[layer] - k * STRIP_CHUNK) * maxPts * 3) }
            }
            indicesPlain = stripIndices(f.perStrand)
            indicesSmooth = stripIndices(maxPts)
            if (raw.size != f.perStrand * 2) raw = FloatArray(f.perStrand * 2)
            if (pts.size != maxPts * 2) pts = FloatArray(maxPts * 2)
            if (gdx.size != f.size) {
                gdx = FloatArray(f.size)
                gdy = FloatArray(f.size)
                guideLines = FloatArray(f.strandCount * (f.perStrand - 1) * 4)
            }
        }
        creature = c
        setGenomeUniforms()
    }

    /**
     * Recomputes the per-genome colours of the bound creature, e.g. after the backend rebuilt its shader (the
     * tuner's shader hot reload). [bind] already does this.
     */
    fun setGenomeUniforms() {
        val c = creature ?: return
        val g = c.genome
        val p = g.palette
        darkCoat = Palettes.isDark(p) || luminance(p.hair) < 0.25f
        val black = 0xFF000000.toInt()
        // Colour, alpha and width along a strand, per layer, for both point counts (plain at index 0.., Chaikin after).
        val plain = c.strands.perStrand
        val rows = plain + 2 * plain
        tableRgb = IntArray(HairChildren.LAYERS * rows)
        tableAlpha = FloatArray(HairChildren.LAYERS * rows)
        tableWidth = FloatArray(HairChildren.LAYERS * rows)
        frameColor = IntArray(HairChildren.LAYERS * rows)
        frameHalfWidth = FloatArray(HairChildren.LAYERS * rows)
        val wisp = 0.55f + 0.45f * g.hairDensity.coerceIn(0f, 1f)
        for (layer in 0 until HairChildren.LAYERS) {
            // Darker toward the core; the outer layer carries the palette colour and the lightest tips.
            val base = mixColor(p.hair, black, LAYER_DARKEN[layer])
            for (row in 0 until rows) {
                val count = if (row < plain) plain else 2 * plain
                val i = if (row < plain) row else row - plain
                val t = i / (count - 1f) // 0 = root … 1 = tip
                val k = layer * rows + row
                tableRgb[k] = mixColor(base, p.tip, LAYER_TIP_MIX[layer] * t.pow(1.3f)) and 0x00FFFFFF
                // Roots fade in a little (they're under other hair anyway), tips fade out; wispy coats more so.
                val rootFade = 0.55f + 0.45f * smooth(0f, 0.2f, t)
                val tipFade = 1f - (1f - wisp * 0.8f) * t * t
                tableAlpha[k] = LAYER_ALPHA[layer] * rootFade * tipFade
                tableWidth[k] = LAYER_WIDTH[layer] * (1f - TAPER * t)
            }
        }
        armColor = if (darkCoat) mixColor(p.hair, p.tip, 0.18f) else mixColor(p.hair, black, 0.35f)
        armRimColor = withAlpha(p.tip, if (darkCoat) 0.55f else 0f)
        handGlint = withAlpha(p.tip, 0.35f)
        socketColor = withAlpha(mixColor(p.hair, black, 0.5f), 0.7f)
        whiteShade = mixColor(p.eyeWhite, p.hair, 0.22f)
        irisColor = mixColor(p.pupil, p.eyeWhite, if (Palettes.hasLightEyes(p)) 0.2f else 0.08f)
        closedColor = if (Palettes.hasLightEyes(p)) p.eyeWhite else p.pupil
    }

    /**
     * Fits the creature (any genome, any pose) into [width]×[height]; the same frame for every seed. [extraHalfWidth]
     * (hole radii) widens the frame on both sides, e.g. by the longest pill you are about to show, so the view
     * doesn't zoom while the hole changes shape.
     */
    fun layout(width: Int, height: Int, extraHalfWidth: Float = 0f) {
        scale = min(width / (FRAME_W + 2f * extraHalfWidth), height / FRAME_H)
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
    fun draw(width: Int, height: Int, extraHalfWidth: Float = 0f) {
        layout(width, height, extraHalfWidth)
        drawLaidOut(width, height)
    }

    /**
     * Draws the bound creature with the current layout ([layout] or [layoutHole]), clipped to the rect
     * (0, 0)–([width], [height]) of the Gfx's current coordinates.
     */
    fun drawLaidOut(width: Int, height: Int) {
        val c = creature ?: return
        val pose = c.body
        val hole = c.hole

        // `body` is the final transform: core already folds mood squash/scale/tilt, jiggle and breathing into it.
        poseCos = cos(pose.tilt)
        poseSin = sin(pose.tilt)

        fillHair(c)
        prepareArms(c)
        val handsOverEyes = handsNearEyes(c)

        drawHairLayer(0)
        if (armInnerLen > 0) gfx.drawLines(armInner, armInnerLen, armWidth(c) * ARM_UPPER_WIDTH, armColor)
        drawHairLayer(1)
        drawHairLayer(2)
        if (!handsOverEyes) drawArmsOuter(c)
        if (showGuides) drawGuides(c)

        val save = gfx.save()
        gfx.translate(centerX, centerY)
        gfx.scale(scale, scale)
        gfx.translate(pose.pivotX + pose.offsetX, pose.pivotY + pose.offsetY)
        gfx.rotate(pose.tilt * RAD_TO_DEG)
        gfx.scale(pose.scaleX, pose.scaleY)
        gfx.translate(-pose.pivotX, -pose.pivotY)
        // The face is laid out for a round hole: keep it centred below a pill (and below a taller one).
        gfx.translate(hole.centerX, hole.radius - 1f)
        drawEyes(c)
        gfx.restoreToCount(save)

        if (handsOverEyes) drawArmsOuter(c)
        drawHole(c, width, height)
    }

    /** The black hole shape on top of everything, unposed (the camera never moves). */
    private fun drawHole(c: Creature, width: Int, height: Int) {
        val hole = c.hole
        gfx.setFloatUniform("uCenter", centerX, centerY)
        gfx.setFloatUniform("uScale", scale)
        gfx.setFloatUniform("uHole", hole.centerX, 0f, hole.halfLength, hole.radius)
        val pad = 2f
        val left = max(0f, centerX + (hole.centerX - hole.halfLength - hole.radius) * scale - pad)
        val right = min(width.toFloat(), centerX + (hole.centerX + hole.halfLength + hole.radius) * scale + pad)
        val top = max(0f, centerY - hole.radius * scale - pad)
        val bottom = min(height.toFloat(), centerY + hole.radius * scale + pad)
        if (right > left && bottom > top) gfx.drawShaderRect(left, top, right, bottom)
    }

    /**
     * Child strands → per-layer feathered strips (posed px). Magnified, one Chaikin pass so curls are curves; at
     * phone size (segments only a few px long) the plain polyline looks the same with half the vertices.
     */
    private fun fillHair(c: Creature) {
        val ch = children ?: return
        val f = c.strands
        val al = c.alpha
        val n = f.perStrand
        val px = f.prevX
        val py = f.prevY
        val x = f.x
        val y = f.y
        for (s in 0 until f.strandCount) {
            val k0 = s * n
            val rx = lerp(px[k0], x[k0], al)
            val ry = lerp(py[k0], y[k0], al)
            for (j in 1 until n) {
                gdx[k0 + j] = lerp(px[k0 + j], x[k0 + j], al) - rx
                gdy[k0 + j] = lerp(py[k0 + j], y[k0 + j], al) - ry
            }
        }
        val chaikin = scale * c.genome.hairLength / (n - 1) >= SMOOTH_MIN_SEGMENT_PX
        val np = if (chaikin) 2 * n else n
        hairPoints = np
        // This frame's colour and half-width per (layer, point): strands thinner than MIN_STRAND_PX are drawn at
        // that width with less alpha instead (thin triangles drop pixels; the coverage stays the same).
        val rows = n + 2 * n
        val rowBase = if (chaikin) n else 0
        for (layer in 0 until HairChildren.LAYERS) {
            for (i in 0 until np) {
                val k = layer * rows + rowBase + i
                var w = scale * STRAND_WIDTH * tableWidth[k]
                var a = tableAlpha[k]
                if (w < MIN_STRAND_PX) {
                    a *= w / MIN_STRAND_PX
                    w = MIN_STRAND_PX
                }
                frameColor[k] = tableRgb[k] or ((a.coerceIn(0f, 1f) * 255f).toInt() shl 24)
                frameHalfWidth[k] = w
            }
        }
        hairStrands.fill(0)
        val hole = c.hole
        val last = ch.capCount + ch.activeSideCount(hole)
        strandsDrawn = last
        val gi = ch.guide
        val gw = ch.weight
        for (k in 0 until last) {
            val rootX = hole.rootX(ch.kind[k], ch.nx[k], ch.off[k], ch.v[k])
            val rootY = hole.rootY(ch.ny[k], ch.off[k])
            raw[0] = posedX(c, rootX, rootY)
            raw[1] = posedY(c, rootX, rootY)
            val b = k * 4
            val g0 = gi[b] * n
            val g1 = gi[b + 1] * n
            val g2 = gi[b + 2] * n
            val g3 = gi[b + 3] * n
            val w0 = gw[b]
            val w1 = gw[b + 1]
            val w2 = gw[b + 2]
            val w3 = gw[b + 3]
            // Length scale and lean folded into one 2×2: (lc −ls; ls lc) · lenScale.
            val lc = ch.leanCos[k] * ch.lenScale[k]
            val lsn = ch.leanSin[k] * ch.lenScale[k]
            val lb = k * n
            for (j in 1 until n) {
                val ux = w0 * gdx[g0 + j] + w1 * gdx[g1 + j] + w2 * gdx[g2 + j] + w3 * gdx[g3 + j]
                val uy = w0 * gdy[g0 + j] + w1 * gdy[g1 + j] + w2 * gdy[g2 + j] + w3 * gdy[g3 + j]
                val dx = ux * lc - uy * lsn
                val dy = ux * lsn + uy * lc
                val len = sqrt(dx * dx + dy * dy)
                val lat = if (len > 1e-5f) ch.lateral[lb + j] / len else 0f
                val bx = rootX + dx - dy * lat
                val by = rootY + dy + dx * lat
                raw[j * 2] = posedX(c, bx, by)
                raw[j * 2 + 1] = posedY(c, bx, by)
            }
            if (chaikin) {
                // Corner cutting, endpoints kept: p0, then ¼ and ¾ along every segment, then the tip.
                pts[0] = raw[0]
                pts[1] = raw[1]
                for (j in 0 until n - 1) {
                    val o = 2 + j * 4
                    pts[o] = lerp(raw[j * 2], raw[j * 2 + 2], 0.25f)
                    pts[o + 1] = lerp(raw[j * 2 + 1], raw[j * 2 + 3], 0.25f)
                    pts[o + 2] = lerp(raw[j * 2], raw[j * 2 + 2], 0.75f)
                    pts[o + 3] = lerp(raw[j * 2 + 1], raw[j * 2 + 3], 0.75f)
                }
                pts[np * 2 - 2] = raw[n * 2 - 2]
                pts[np * 2 - 1] = raw[n * 2 - 1]
            } else {
                raw.copyInto(pts, 0, 0, n * 2)
            }
            emitStrip(ch.layer[k], np, rows * ch.layer[k] + rowBase)
        }
    }

    /** One strand ([pts], [np] points) → three vertices per point in [layer]'s buffers. */
    private fun emitStrip(layer: Int, np: Int, row: Int) {
        val strand = hairStrands[layer]
        val pos = hairPos[layer][strand / STRIP_CHUNK]
        val col = hairCol[layer][strand / STRIP_CHUNK]
        var v = (strand % STRIP_CHUNK) * np * 3
        for (i in 0 until np) {
            // Direction along the strand (central difference), and its normal.
            val a = if (i == 0) 0 else i - 1
            val b = if (i == np - 1) np - 1 else i + 1
            var tx = pts[b * 2] - pts[a * 2]
            var ty = pts[b * 2 + 1] - pts[a * 2 + 1]
            val tl = sqrt(tx * tx + ty * ty)
            if (tl > 1e-4f) {
                tx /= tl
                ty /= tl
            } else {
                tx = 1f
                ty = 0f
            }
            val hw = frameHalfWidth[row + i]
            val cx = pts[i * 2]
            val cy = pts[i * 2 + 1]
            val o = v * 2
            pos[o] = cx - ty * hw
            pos[o + 1] = cy + tx * hw
            pos[o + 2] = cx
            pos[o + 3] = cy
            pos[o + 4] = cx + ty * hw
            pos[o + 5] = cy - tx * hw
            val centre = frameColor[row + i]
            val edge = centre and 0x00FFFFFF
            col[v] = edge
            col[v + 1] = centre
            col[v + 2] = edge
            v += 3
        }
        hairStrands[layer]++
    }

    private fun drawHairLayer(layer: Int) {
        val np = hairPoints
        if (np == 0) return
        val indices = if (np == creature?.strands?.perStrand) indicesPlain else indicesSmooth
        val perStrand = np * 3
        var first = 0
        val total = hairStrands[layer]
        var chunk = 0
        while (first < total) {
            val count = min(STRIP_CHUNK, total - first)
            gfx.drawTriangles(hairPos[layer][chunk], hairCol[layer][chunk], 0, count * perStrand, indices, count * (np - 1) * 12)
            first += count
            chunk++
        }
    }

    private fun drawGuides(c: Creature) {
        val f = c.strands
        val al = c.alpha
        var o = 0
        for (s in 0 until f.strandCount) {
            for (j in 1 until f.perStrand) {
                val a = f.index(s, j - 1)
                val b = f.index(s, j)
                val ax = lerp(f.prevX[a], f.x[a], al)
                val ay = lerp(f.prevY[a], f.y[a], al)
                val bx = lerp(f.prevX[b], f.x[b], al)
                val by = lerp(f.prevY[b], f.y[b], al)
                guideLines[o++] = posedX(c, ax, ay)
                guideLines[o++] = posedY(c, ax, ay)
                guideLines[o++] = posedX(c, bx, by)
                guideLines[o++] = posedY(c, bx, by)
            }
        }
        gfx.drawLines(guideLines, o, max(1f, scale * 0.02f), 0xCCFF3030.toInt())
    }

    private fun handsNearEyes(c: Creature): Boolean {
        val a = c.anatomy
        val arms = c.arms
        val hole = c.hole
        val near = a.eyeRadius + a.handRadius * 1.5f
        val eyeY = a.eyeY + hole.radius - 1f
        for (i in 0..1) {
            if (!armShown[i]) continue
            val hx = lerp(arms.prevHandX[i], arms.handX[i], c.alpha) - hole.centerX
            val hy = lerp(arms.prevHandY[i], arms.handY[i], c.alpha)
            if (hypot(abs(hx) - a.eyeX, hy - eyeY) < near) return true
        }
        return false
    }

    private fun armWidth(c: Creature) = max(c.anatomy.armThickness * scale, 1.2f)

    /**
     * Each arm that is out is a quadratic curve shoulder → hand bowing through the IK elbow: the shoulder half goes
     * into [armInner] (drawn under the outer hair), the rest into [armOuter] (on top), with a round hand. Arms grow
     * in as they pop out ([dev.elay.liveisland.core.body.Arms.extension]).
     */
    private fun prepareArms(c: Creature) {
        val arms = c.arms
        val al = c.alpha
        var oi = 0
        var oo = 0
        for (i in 0..1) {
            val ext = lerp(arms.prevExtension[i], arms.extension[i], al)
            armShown[i] = ext > ARM_MIN_EXT
            armGrow[i] = smooth(ARM_MIN_EXT, 0.55f, ext) * (0.85f + 0.15f * ext.coerceIn(0f, 1.3f))
            if (!armShown[i]) continue
            val sx = lerp(arms.prevShoulderX[i], arms.shoulderX[i], al)
            val sy = lerp(arms.prevShoulderY[i], arms.shoulderY[i], al)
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
                if (k <= ARM_SEGS / 2) {
                    armInner[oi++] = px
                    armInner[oi++] = py
                    armInner[oi++] = x
                    armInner[oi++] = y
                } else {
                    armOuter[oo] = px
                    armOuter[oo + 1] = py
                    armOuter[oo + 2] = x
                    armOuter[oo + 3] = y
                    armRim[oo] = px
                    armRim[oo + 1] = py
                    armRim[oo + 2] = x
                    armRim[oo + 3] = y
                    oo += 4
                }
                px = x
                py = y
            }
            handPx[i * 2] = px
            handPx[i * 2 + 1] = py
        }
        armInnerLen = oi
        armOuterLen = oo
    }

    /** The outer half of each arm and the hands, on top of the hair. Dark coats get a faint light rim. */
    private fun drawArmsOuter(c: Creature) {
        if (armOuterLen == 0) return
        val an = c.anatomy
        val w = armWidth(c)
        val rimW = max(scale * 0.05f, 1f)
        val hr = an.handRadius * scale * c.body.scaleX
        if (darkCoat) {
            gfx.drawLines(armRim, armOuterLen, w + 2f * rimW, armRimColor)
            for (i in 0..1) if (armShown[i]) gfx.fillCircle(handPx[i * 2], handPx[i * 2 + 1], hr * armGrow[i] + rimW, armRimColor)
        }
        gfx.drawLines(armOuter, armOuterLen, w, armColor)
        for (i in 0..1) {
            if (!armShown[i]) continue
            val r = hr * armGrow[i]
            val hx = handPx[i * 2]
            val hy = handPx[i * 2 + 1]
            gfx.fillCircle(hx, hy, r, armColor)
            gfx.fillCircle(hx - r * 0.35f, hy - r * 0.38f, r * 0.3f, handGlint)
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

    /** Eyes in body space (the Gfx already carries the pose). The screen-left eye uses `leftOpen`. */
    private fun drawEyes(c: Creature) {
        val a: Anatomy = c.anatomy
        val g = c.genome
        val p = g.palette
        val f = c.face
        val r = a.eyeRadius * f.eyeScale.coerceIn(0.6f, 1.5f)
        val rx = r * 0.94f
        val ry = r * 1.04f
        val squint = f.squint.coerceIn(0f, 1f)
        val lower = (f.lowerLid + 0.35f * squint).coerceIn(0f, 1f)
        val lidAngle = f.lidAngle.coerceIn(-1f, 1f)
        val gazeX = f.gazeX.coerceIn(-1f, 1f)
        val gazeY = f.gazeY.coerceIn(-1f, 1f)
        val pr = r * g.pupilSize

        for (side in SIDES) {
            val open = (if (side < 0) f.leftOpen else f.rightOpen).coerceIn(0f, 1.25f)
            val cx = side * a.eyeX + gazeX * r * 0.08f
            val cy = a.eyeY + gazeY * r * 0.06f
            val bottom = cy + ry
            // The upper lid comes down; the bottom edge stays put.
            val eh = 2f * ry * open * (1f - 0.45f * squint)
            if (eh < 2f * ry * 0.16f) {
                // Closed: a soft curved line, light on dark coats.
                val ly = bottom - ry * 0.75f
                gfx.strokeArc(cx - rx * 0.85f, ly - ry * 0.45f, cx + rx * 0.85f, ly + ry * 0.45f, 15f, 150f, r * 0.17f, closedColor)
                continue
            }
            if (lower > HAPPY_LOWER) {
                // Beaming: a thick ^ arc instead of a sliced disc, fading in over the last stretch of the lower lid.
                val k = ((lower - HAPPY_LOWER) / (1f - HAPPY_LOWER)).coerceIn(0f, 1f)
                val ly = cy + ry * 0.2f
                val w = r * (0.2f + 0.08f * k)
                gfx.strokeArc(cx - rx * 0.8f, ly - ry * 0.7f, cx + rx * 0.8f, ly + ry * 0.7f, 200f, 140f, w * 1.5f, socketColor)
                gfx.strokeArc(cx - rx * 0.8f, ly - ry * 0.7f, cx + rx * 0.8f, ly + ry * 0.7f, 200f, 140f, w, closedColor)
                continue
            }
            val top = bottom - eh

            val save = gfx.save()
            // Upper lid: a straight line; + lidAngle raises the inner corner (worried), − lowers it (annoyed).
            val lidY = top + (if (lidAngle != 0f) eh * 0.26f * abs(lidAngle) else 0f)
            val slope = 0.55f * lidAngle * side // y change per unit x, toward the outer side
            clip.rewind()
            clip.moveTo(cx - 3f * r, lidY - slope * 3f * r)
            clip.lineTo(cx + 3f * r, lidY + slope * 3f * r)
            clip.lineTo(cx + 3f * r, cy - 4f * r)
            clip.lineTo(cx - 3f * r, cy - 4f * r)
            clip.close()
            gfx.clipPath(clip, outside = true)
            // Lower lid: an oval rising from below turns the eye into a ^ crescent.
            if (lower > 0.01f) {
                val oy = bottom + eh * (0.95f - 0.85f * lower)
                clip.rewind()
                clip.addOval(cx - rx * 1.6f, oy - eh * 0.8f, cx + rx * 1.6f, oy + eh * 0.8f)
                gfx.clipPath(clip, outside = true)
            }
            // A soft socket so the eye sits in the hair, then the eye disc with a lid shadow along its top.
            gfx.fillOval(cx - rx * 1.14f, cy - ry * 1.12f, cx + rx * 1.14f, cy + ry * 1.16f, socketColor)
            gfx.fillOval(cx - rx, cy - ry, cx + rx, cy + ry, whiteShade)
            clip.rewind()
            clip.addOval(cx - rx, cy - ry, cx + rx, cy + ry)
            gfx.clipPath(clip, outside = false)
            gfx.fillOval(cx - rx * 0.99f, cy - ry * 0.86f, cx + rx * 0.99f, cy + ry * 1.12f, p.eyeWhite)

            // Pupil follows the gaze, with a lighter iris crescent along its bottom for gloss.
            val travel = r - pr
            val pcx = cx + gazeX * travel * 0.8f
            val pcy = cy + gazeY * travel * 0.7f + r * 0.05f
            gfx.fillCircle(pcx, pcy, pr, irisColor)
            gfx.fillCircle(pcx, pcy - pr * 0.12f, pr * 0.9f, p.pupil)
            val hs = (eh / (2f * ry)).coerceIn(0.5f, 1f)
            val hl = p.highlight
            when (g.highlight) {
                HighlightStyle.CLASSIC -> {
                    gfx.fillCircle(pcx - pr * 0.36f, pcy - pr * 0.38f, pr * 0.36f * hs, hl)
                    gfx.fillCircle(pcx + pr * 0.42f, pcy + pr * 0.36f, pr * 0.15f * hs, hl)
                }
                HighlightStyle.SPARKLE -> {
                    gfx.fillCircle(pcx - pr * 0.34f, pcy - pr * 0.36f, pr * 0.33f * hs, hl)
                    gfx.fillCircle(pcx + pr * 0.42f, pcy + pr * 0.34f, pr * 0.15f * hs, hl)
                    gfx.fillCircle(pcx + pr * 0.22f, pcy - pr * 0.58f, pr * 0.09f * hs, hl)
                }
                HighlightStyle.TWIN -> {
                    gfx.fillCircle(pcx - pr * 0.42f, pcy - pr * 0.3f, pr * 0.26f * hs, hl)
                    gfx.fillCircle(pcx + pr * 0.08f, pcy - pr * 0.48f, pr * 0.2f * hs, hl)
                }
            }
            gfx.restoreToCount(save)
        }
    }

    companion object {
        /** Classpath location of the hole shader (in this module's resources, packaged into the APK too). */
        const val SHADER_RESOURCE = "/dev/elay/liveisland/paint/creature.agsl"

        /** Child strands around a round hole. Dense enough to read as a volume, cheap enough for the UI thread. */
        const val DEFAULT_CHILDREN = 2400

        /**
         * The body-space window [layout] fits, in hole radii: wide enough for the biggest seed with fluffed hair and
         * flailing arms. The hole sits [FRAME_CY] above the frame's centre.
         */
        const val FRAME_W = 8.8f
        const val FRAME_H = 8.0f
        const val FRAME_CY = 0.55f

        /**
         * Strand half-width at the root in body units (× [LAYER_WIDTH]); the feathered strip is twice that wide,
         * so it covers like a line of this width. Strands taper to 1 − [TAPER] of it at the tip.
         */
        private const val STRAND_WIDTH = 0.042f
        private const val TAPER = 0.6f
        /** Thinner strands are drawn this wide (px) with proportionally less alpha. */
        private const val MIN_STRAND_PX = 1.1f
        /** Smooth strands (Chaikin) only when a guide segment is at least this long on screen. */
        private const val SMOOTH_MIN_SEGMENT_PX = 8f
        /** Strands per drawTriangles call (keeps the vertex count under the 16-bit index limit). */
        private const val STRIP_CHUNK = 1024
        /** Deep hair is a bit thicker and fully opaque, so the core reads as a solid mass. */
        private val LAYER_WIDTH = floatArrayOf(1.8f, 1.25f, 1f)
        private val LAYER_ALPHA = floatArrayOf(1f, 0.95f, 0.92f)
        /** How much each layer is darkened toward black (deep = darkest). */
        private val LAYER_DARKEN = floatArrayOf(0.5f, 0.22f, 0f)
        /** How far toward the tip colour each layer's tips go: lighter toward the outside. */
        private val LAYER_TIP_MIX = floatArrayOf(0.2f, 0.4f, 0.65f)

        /** Triangle indices for [STRIP_CHUNK] strips of [np] points (3 vertices each), 4 triangles per segment. */
        private fun stripIndices(np: Int): ShortArray {
            val out = ShortArray(STRIP_CHUNK * (np - 1) * 12)
            var o = 0
            for (s in 0 until STRIP_CHUNK) {
                val base = s * np * 3
                for (i in 0 until np - 1) {
                    val l0 = base + i * 3
                    val c0 = l0 + 1
                    val r0 = l0 + 2
                    val l1 = l0 + 3
                    val c1 = l0 + 4
                    val r1 = l0 + 5
                    for (v in intArrayOf(l0, c0, l1, c0, c1, l1, c0, r0, c1, r0, r1, c1)) out[o++] = v.toShort()
                }
            }
            return out
        }

        private const val ARM_SEGS = 8
        /** The shoulder half is a bit thicker (it tapers toward the hand). */
        private const val ARM_UPPER_WIDTH = 1.3f
        /** Arms tucked further than this aren't drawn at all. */
        private const val ARM_MIN_EXT = 0.04f
        /** Lower lid above this: the eye is drawn as a ^ arc. */
        private const val HAPPY_LOWER = 0.8f

        private const val RAD_TO_DEG = (180 / PI).toFloat()
        private val SIDES = floatArrayOf(-1f, 1f)

        @Volatile private var source: String? = null

        /** The shader source from the classpath, read once per process. */
        fun shaderSource(): String = source ?: readShaderResource().also { source = it }

        /** Reads the bundled shader every time (no cache). */
        fun readShaderResource(): String {
            val stream = CreaturePainter::class.java.getResourceAsStream(SHADER_RESOURCE)
                ?: error("Shader resource $SHADER_RESOURCE is missing from the classpath")
            return stream.bufferedReader().use { it.readText() }
        }

        private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

        private fun smooth(e0: Float, e1: Float, x: Float): Float {
            val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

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
