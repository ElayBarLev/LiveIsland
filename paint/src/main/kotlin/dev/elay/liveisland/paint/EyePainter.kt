package dev.elay.liveisland.paint

import dev.elay.liveisland.core.Creature
import dev.elay.liveisland.core.seed.EyeStyle
import dev.elay.liveisland.core.seed.Genome
import dev.elay.liveisland.core.seed.HighlightStyle
import dev.elay.liveisland.core.seed.Palettes
import kotlin.math.abs
import kotlin.math.min

/**
 * Draws a creature's two eyes in the style its [Genome.eyeStyle] names (docs/research/eyes.md). [CreaturePainter]
 * calls [draw] with the Gfx already in posed body space (origin at the hole centre, unit = hole radius), so every
 * length here is in hole radii.
 *
 * Every style reads the same face ([Creature.face]): per-eye openness (blinks), gaze (mood + saccades), squint,
 * lid angle (+ worried, − annoyed), the lower lid (1 = happy ^ ^) and eye scale (> 1.1 = surprised). The shared lid
 * geometry lives in [computeLids]/[clipLids], so the styles only differ in what they draw between the lids.
 *
 * No per-frame allocation: one reusable path and one small line buffer. Not thread-safe.
 */
class EyePainter(private val gfx: Gfx) {

    private val clip = gfx.newPath()
    private val seg = FloatArray(8)

    private var style = EyeStyle.DEFAULT
    private var highlightStyle = HighlightStyle.CLASSIC
    private var pupilSize = 0.6f

    // Colours, set in [bind].
    private var darkCoat = true
    /** Always light: a sclera, a glow. */
    private var paper = 0
    /** Always dark: pupils, lash lines. */
    private var ink = 0
    /** The one colour that contrasts with the coat: [paper] on dark coats, [ink] on light ones. */
    private var feature = 0
    private var socket = 0
    private var whiteShade = 0
    private var eyeWhite = 0
    private var pupil = 0
    private var irisColor = 0
    private var closedColor = 0
    private var glint = 0
    private var halo = 0
    private var irisLight = 0
    private var irisDark = 0
    private var owlIris = 0
    private var owlRing = 0
    /** Closed and happy marks: the iris colour on dark coats, the darker ring on light ones. */
    private var owlMark = 0

    // Face values for this frame, set at the top of [draw].
    private var r = 0f
    private var squint = 0f
    private var lower = 0f
    private var lidAngle = 0f
    private var gazeX = 0f
    private var gazeY = 0f
    /** 0 until eyeScale passes 1.1 (curious), 1 at 1.2 (surprised). */
    private var surprise = 0f
    private var scaleNow = 1f

    // Per eye.
    private var side = 1f
    private var open = 1f
    private var ex = 0f
    private var ey = 0f

    // Lid geometry from [computeLids], in body space.
    private var lidY = 0f
    private var lidCx = 0f
    private var lidSlope = 0f
    private var lowerOn = false
    private var lowerOy = 0f
    private var lowerRx = 0f
    private var lowerRy = 0f

    /** Picks up the style and colours of [g]. [darkCoat] is the painter's verdict on the coat. */
    fun bind(g: Genome, darkCoat: Boolean) {
        style = g.eyeStyle
        highlightStyle = g.highlight
        pupilSize = g.pupilSize
        this.darkCoat = darkCoat
        val p = g.palette
        val lightEyes = Palettes.hasLightEyes(p)
        eyeWhite = p.eyeWhite
        pupil = p.pupil
        paper = if (lightEyes) p.eyeWhite else PAPER
        ink = p.pupil
        feature = if (darkCoat) paper else ink
        glint = p.highlight
        socket = withAlpha(mix(p.hair, BLACK, 0.5f), 0.7f)
        whiteShade = mix(p.eyeWhite, p.hair, 0.22f)
        irisColor = mix(p.pupil, p.eyeWhite, if (lightEyes) 0.2f else 0.08f)
        closedColor = if (lightEyes) p.eyeWhite else p.pupil
        halo = withAlpha(paper, 0.22f)
        val tint = if (ch(p.tip, 16) > ch(p.tip, 0) + 12) IRIS_WARM else IRIS_COOL
        irisLight = mix(mix(p.tip, tint, 0.6f), PAPER, 0.2f)
        irisDark = mix(p.pupil, tint, 0.38f)
        // Gold in cool and neutral coats, moss green in warm brown ones, a deeper amber in light coats.
        owlIris = when {
            !darkCoat -> OWL_AMBER
            ch(p.tip, 16) > ch(p.tip, 0) + 12 -> OWL_MOSS
            else -> OWL_GOLD
        }
        owlRing = mix(owlIris, ink, 0.45f)
        owlMark = if (darkCoat) owlIris else owlRing
    }

    /** Both eyes of [c]; the Gfx must already carry the body pose in body units. The screen-left eye uses `leftOpen`. */
    fun draw(c: Creature) {
        val a = c.anatomy
        val f = c.face
        val scale = f.eyeScale.coerceIn(0.6f, 1.5f)
        r = a.eyeRadius * scale
        squint = f.squint.coerceIn(0f, 1f)
        lower = (f.lowerLid + 0.35f * squint).coerceIn(0f, 1f)
        lidAngle = f.lidAngle.coerceIn(-1f, 1f)
        gazeX = f.gazeX.coerceIn(-1f, 1f)
        gazeY = f.gazeY.coerceIn(-1f, 1f)
        surprise = ((scale - 1.1f) / 0.1f).coerceIn(0f, 1f)
        scaleNow = scale
        for (s in SIDES) {
            side = s
            open = (if (s < 0) f.leftOpen else f.rightOpen).coerceIn(0f, 1.25f)
            ex = s * a.eyeX
            ey = a.eyeY
            when (style) {
                EyeStyle.CLASSIC -> classic()
                EyeStyle.PIP -> pip()
                EyeStyle.SCREEN -> screen()
                EyeStyle.GLOSSY -> glossy()
                EyeStyle.TALL -> tall()
                EyeStyle.LINE -> line()
                EyeStyle.OWL -> owl()
            }
        }
    }

    // --- shared lid geometry ---------------------------------------------------------------------------------

    /** Height of an eye of half-height [ry] after openness and squint. */
    private fun openHeight(ry: Float) = 2f * ry * open * (1f - 0.45f * squint)

    private fun isClosed(eh: Float, ry: Float) = eh < 2f * ry * 0.16f

    /** 0 below [HAPPY_LOWER], ramping to 1: how far into the ^ ^ crescent the lower lid has gone. */
    private fun happiness() = ((lower - HAPPY_LOWER) / (1f - HAPPY_LOWER)).coerceIn(0f, 1f)

    /**
     * Lids for an eye centred at x [cx] whose open part spans [bottom] − [eh] .. [bottom]: the upper lid is a
     * straight line (+ lidAngle raises the inner corner, − lowers it), the lower lid an oval rising from below.
     */
    private fun computeLids(cx: Float, rx: Float, bottom: Float, eh: Float) {
        val top = bottom - eh
        lidCx = cx
        lidY = top + (if (lidAngle != 0f) eh * LID_DROP * abs(lidAngle) else 0f)
        lidSlope = LID_SLOPE * lidAngle * side // y change per unit x, toward the outer side
        lowerOn = lower > 0.01f
        lowerOy = bottom + eh * (0.95f - 0.85f * lower)
        lowerRx = rx * 1.6f
        lowerRy = eh * 0.8f
    }

    /** Clips away everything above the upper lid and inside the lower lid. Call inside a save. */
    private fun clipLids() {
        val cx = lidCx
        val w = 3f * r
        clip.rewind()
        clip.moveTo(cx - w, lidY - lidSlope * w)
        clip.lineTo(cx + w, lidY + lidSlope * w)
        clip.lineTo(cx + w, ey - 4f * r)
        clip.lineTo(cx - w, ey - 4f * r)
        clip.close()
        gfx.clipPath(clip, outside = true)
        if (lowerOn) {
            clip.rewind()
            clip.addOval(cx - lowerRx, lowerOy - lowerRy, cx + lowerRx, lowerOy + lowerRy)
            gfx.clipPath(clip, outside = true)
        }
    }

    private fun clipOval(l: Float, t: Float, rr: Float, b: Float) {
        clip.rewind()
        clip.addOval(l, t, rr, b)
        gfx.clipPath(clip, outside = false)
    }

    /** A shut eye: a soft ∪ (content, relaxed). */
    private fun closedArc(cx: Float, cy: Float, rx: Float, ry: Float, width: Float, color: Int) {
        val ly = cy + ry * 0.25f
        gfx.strokeArc(cx - rx * 0.85f, ly - ry * 0.45f, cx + rx * 0.85f, ly + ry * 0.45f, 15f, 150f, width, color)
    }

    /** A beaming eye: a thick ^ arc, with an optional darker under-stroke so it sits in the hair. */
    private fun happyArc(cx: Float, cy: Float, rx: Float, ry: Float, color: Int, under: Int) {
        val k = happiness()
        val ly = cy + ry * 0.2f
        val w = r * (0.2f + 0.08f * k)
        if (under != 0) gfx.strokeArc(cx - rx * 0.8f, ly - ry * 0.7f, cx + rx * 0.8f, ly + ry * 0.7f, 200f, 140f, w * 1.5f, under)
        gfx.strokeArc(cx - rx * 0.8f, ly - ry * 0.7f, cx + rx * 0.8f, ly + ry * 0.7f, 200f, 140f, w, color)
    }

    /** One stroked segment through the reusable buffer (round caps). */
    private fun line(x0: Float, y0: Float, x1: Float, y1: Float, width: Float, color: Int) {
        seg[0] = x0
        seg[1] = y0
        seg[2] = x1
        seg[3] = y1
        gfx.drawLines(seg, 4, width, color)
    }

    // --- the styles ------------------------------------------------------------------------------------------

    /** White disc in a soft socket, big pupil with a lighter iris crescent, glints per [HighlightStyle]. */
    private fun classic() {
        val rx = r * 0.94f
        val ry = r * 1.04f
        val pr = r * pupilSize
        val cx = ex + gazeX * r * 0.08f
        val cy = ey + gazeY * r * 0.06f
        val bottom = cy + ry
        // The upper lid comes down; the bottom edge stays put.
        val eh = openHeight(ry)
        if (isClosed(eh, ry)) {
            closedArc(cx, cy - ry * 0.5f, rx, ry, r * 0.17f, closedColor)
            return
        }
        if (lower > HAPPY_LOWER) {
            happyArc(cx, cy, rx, ry, closedColor, socket)
            return
        }
        val save = gfx.save()
        computeLids(cx, rx, bottom, eh)
        clipLids()
        // A soft socket so the eye sits in the hair, then the eye disc with a lid shadow along its top.
        gfx.fillOval(cx - rx * 1.14f, cy - ry * 1.12f, cx + rx * 1.14f, cy + ry * 1.16f, socket)
        gfx.fillOval(cx - rx, cy - ry, cx + rx, cy + ry, whiteShade)
        clipOval(cx - rx, cy - ry, cx + rx, cy + ry)
        gfx.fillOval(cx - rx * 0.99f, cy - ry * 0.86f, cx + rx * 0.99f, cy + ry * 1.12f, eyeWhite)

        // Pupil follows the gaze, with a lighter iris crescent along its bottom for gloss.
        val travel = r - pr
        val pcx = cx + gazeX * travel * 0.8f
        val pcy = cy + gazeY * travel * 0.7f + r * 0.05f
        gfx.fillCircle(pcx, pcy, pr, irisColor)
        gfx.fillCircle(pcx, pcy - pr * 0.12f, pr * 0.9f, pupil)
        val hs = (eh / (2f * ry)).coerceIn(0.5f, 1f)
        when (highlightStyle) {
            HighlightStyle.CLASSIC -> {
                gfx.fillCircle(pcx - pr * 0.36f, pcy - pr * 0.38f, pr * 0.36f * hs, glint)
                gfx.fillCircle(pcx + pr * 0.42f, pcy + pr * 0.36f, pr * 0.15f * hs, glint)
            }
            HighlightStyle.SPARKLE -> {
                gfx.fillCircle(pcx - pr * 0.34f, pcy - pr * 0.36f, pr * 0.33f * hs, glint)
                gfx.fillCircle(pcx + pr * 0.42f, pcy + pr * 0.34f, pr * 0.15f * hs, glint)
                gfx.fillCircle(pcx + pr * 0.22f, pcy - pr * 0.58f, pr * 0.09f * hs, glint)
            }
            HighlightStyle.TWIN -> {
                gfx.fillCircle(pcx - pr * 0.42f, pcy - pr * 0.3f, pr * 0.26f * hs, glint)
                gfx.fillCircle(pcx + pr * 0.08f, pcy - pr * 0.48f, pr * 0.2f * hs, glint)
            }
        }
        gfx.restoreToCount(save)
    }

    /**
     * Big round white eyes with a small dark pupil that roams far, so gaze reads from across the room; one tiny
     * glint. Surprise shrinks the pupil to a pinprick (more white = startle).
     */
    private fun pip() {
        val rx = r * 0.98f
        val ry = r * 1.0f
        val cx = ex
        val cy = ey
        val bottom = cy + ry
        val eh = openHeight(ry)
        val mark = if (darkCoat) paper else ink
        if (isClosed(eh, ry)) {
            closedArc(cx, cy - ry * 0.5f, rx, ry, r * 0.17f, mark)
            return
        }
        if (lower > HAPPY_LOWER) {
            happyArc(cx, cy, rx, ry, mark, if (darkCoat) socket else 0)
            return
        }
        val save = gfx.save()
        computeLids(cx, rx, bottom, eh)
        clipLids()
        gfx.fillOval(cx - rx * 1.12f, cy - ry * 1.12f, cx + rx * 1.12f, cy + ry * 1.14f, socket)
        gfx.fillOval(cx - rx, cy - ry, cx + rx, cy + ry, paper)
        clipOval(cx - rx, cy - ry, cx + rx, cy + ry)
        val pr = r * (0.34f + 0.06f * (pupilSize - 0.5f) / 0.18f) * (1f - 0.35f * surprise)
        val travel = r - pr
        val pcx = cx + gazeX * travel * 0.95f
        val pcy = cy + gazeY * travel * 0.85f + r * 0.08f * (1f - surprise)
        gfx.fillCircle(pcx, pcy, pr, ink)
        gfx.fillCircle(pcx - pr * 0.38f, pcy - pr * 0.4f, pr * 0.3f, glint)
        gfx.restoreToCount(save)
    }

    /**
     * Glowing rounded-rect "screen" eyes, no pupil: gaze slides the whole eye (and the eye on the gaze side grows a
     * little, for depth), blinks squash it to a flat bar, the lower lid cuts it into a ∩ dome for happy.
     */
    private fun screen() {
        val persp = 1f + 0.12f * gazeX * side
        val w = r * 1.45f * persp * (1f + 0.08f * surprise)
        val h = r * 1.9f * persp * (1f + 0.1f * surprise)
        val cx = ex + gazeX * r * 0.3f
        val cy = ey + gazeY * r * 0.25f
        val eh = h * open * (1f - 0.45f * squint)
        val color = feature
        if (eh < h * 0.16f) {
            // Shut: a thin bar, a touch wider than the eye.
            val bh = r * 0.2f
            if (darkCoat) gfx.fillRoundRect(cx - w * 0.6f, cy + h * 0.2f - bh, cx + w * 0.6f, cy + h * 0.2f + bh, bh, bh, halo)
            gfx.fillRoundRect(cx - w * 0.55f, cy + h * 0.2f - bh * 0.5f, cx + w * 0.55f, cy + h * 0.2f + bh * 0.5f, bh * 0.5f, bh * 0.5f, color)
            return
        }
        // Closing squashes toward a line a little below the centre.
        val mid = cy + (h - eh) * 0.2f
        val top = mid - eh * 0.5f
        val bottom = mid + eh * 0.5f
        val corner = min(w, eh) * 0.42f
        val save = gfx.save()
        computeLids(cx, w * 0.5f, bottom, eh)
        clipLids()
        val l = cx - w * 0.5f
        val rr = cx + w * 0.5f
        if (darkCoat) {
            val g = r * 0.12f
            gfx.fillRoundRect(l - g, top - g, rr + g, bottom + g, corner + g, corner + g, halo)
        } else {
            val g = r * 0.1f
            gfx.fillRoundRect(l - g, top - g, rr + g, bottom + g, corner + g, corner + g, socket)
        }
        gfx.fillRoundRect(l, top, rr, bottom, corner, corner, color)
        if (!darkCoat) {
            // Dark screens on a light coat read as holes without a glint.
            val gw = w * 0.22f
            gfx.fillRoundRect(l + w * 0.18f, top + w * 0.16f, l + w * 0.18f + gw, top + w * 0.16f + gw * 1.2f, gw * 0.5f, gw * 0.5f, glint)
        }
        gfx.restoreToCount(save)
    }

    /**
     * Tall glossy eyes: a white oval almost filled by a two-tone iris (dark top, light bottom), a dark pupil, two
     * big highlights and a dark lash line that rides the upper lid.
     */
    private fun glossy() {
        val rx = r * 0.86f
        val ry = r * 1.1f
        val cx = ex
        val cy = ey
        val bottom = cy + ry
        val eh = openHeight(ry)
        val mark = if (darkCoat) paper else ink
        if (isClosed(eh, ry)) {
            // Closed: the lash line as a ∪ with a little flick at the outer corner.
            closedArc(cx, cy - ry * 0.5f, rx, ry, r * 0.19f, mark)
            return
        }
        if (lower > HAPPY_LOWER) {
            happyArc(cx, cy, rx, ry, mark, if (darkCoat) socket else 0)
            return
        }
        val save = gfx.save()
        computeLids(cx, rx, bottom, eh)
        clipLids()
        gfx.fillOval(cx - rx * 1.16f, cy - ry * 1.14f, cx + rx * 1.16f, cy + ry * 1.12f, socket)
        // A dark outline, thicker on top (the lash), thin at the bottom.
        gfx.fillOval(cx - rx * 1.08f, cy - ry * 1.1f, cx + rx * 1.08f, cy + ry * 1.04f, ink)
        gfx.fillOval(cx - rx, cy - ry, cx + rx, cy + ry, paper)
        clipOval(cx - rx, cy - ry, cx + rx, cy + ry)
        val ir = rx * (0.84f - 0.12f * surprise)
        val icx = cx + gazeX * (rx - ir) * 0.9f + gazeX * r * 0.08f
        val icy = cy + ry * 0.12f + gazeY * r * 0.12f
        // Iris: light, then a dark disc shifted up leaves a light crescent at the bottom.
        val s2 = gfx.save()
        clipOval(icx - ir, icy - ir * 1.08f, icx + ir, icy + ir * 1.08f)
        gfx.fillOval(icx - ir, icy - ir * 1.08f, icx + ir, icy + ir * 1.08f, irisLight)
        gfx.fillOval(icx - ir * 1.05f, icy - ir * 1.5f, icx + ir * 1.05f, icy + ir * 0.62f, irisDark)
        gfx.restoreToCount(s2)
        val pr = ir * 0.5f
        gfx.fillOval(icx - pr, icy - pr * 1.1f, icx + pr, icy + pr * 1.1f, ink)
        // Highlights: a big soft oval up-left, a small dot down-right.
        gfx.fillOval(icx - ir * 0.72f, icy - ir * 0.78f, icx - ir * 0.02f, icy - ir * 0.16f, glint)
        gfx.fillCircle(icx + ir * 0.42f, icy + ir * 0.44f, ir * 0.15f, glint)
        // Lash line along the upper lid (drawn half inside the eye: the other half is clipped).
        val lw = r * 0.26f
        val y0 = lidY + lidSlope * (-rx * 1.2f)
        val y1 = lidY + lidSlope * (rx * 1.2f)
        line(cx - rx * 1.2f, y0, cx + rx * 1.2f, y1, lw, ink)
        gfx.restoreToCount(save)
    }

    /** Tall white jelly-bean eyes with a tall pupil that slides with the gaze; surprise narrows the pupil. */
    private fun tall() {
        val rx = r * 0.68f
        val ry = r * 1.12f
        val cx = ex
        val cy = ey
        val bottom = cy + ry
        val eh = openHeight(ry)
        val mark = if (darkCoat) paper else ink
        if (isClosed(eh, ry)) {
            closedArc(cx, cy - ry * 0.3f, rx * 1.15f, ry * 0.8f, r * 0.17f, mark)
            return
        }
        if (lower > HAPPY_LOWER) {
            happyArc(cx, cy, rx * 1.15f, ry * 0.85f, mark, if (darkCoat) socket else 0)
            return
        }
        val save = gfx.save()
        computeLids(cx, rx, bottom, eh)
        clipLids()
        gfx.fillOval(cx - rx * 1.2f, cy - ry * 1.08f, cx + rx * 1.2f, cy + ry * 1.1f, socket)
        gfx.fillOval(cx - rx, cy - ry, cx + rx, cy + ry, paper)
        clipOval(cx - rx, cy - ry, cx + rx, cy + ry)
        val px = rx * (0.66f - 0.2f * surprise)
        val py = ry * (0.64f - 0.18f * surprise)
        val pcx = cx + gazeX * (rx - px) * 1.1f
        val pcy = cy + gazeY * (ry - py) * 0.8f + ry * 0.1f
        gfx.fillOval(pcx - px, pcy - py, pcx + px, pcy + py, ink)
        gfx.fillOval(pcx - px * 0.62f, pcy - py * 0.66f, pcx - px * 0.02f, pcy - py * 0.18f, glint)
        gfx.restoreToCount(save)
    }

    /**
     * Ink marks: a short vertical capsule per eye in the coat's contrast colour. Low openness turns it into a
     * flat dash (sleepy − −), happy is a sharp ^, and the lid angle shows as a small floating brow.
     */
    private fun line() {
        val color = feature
        val cx = ex + gazeX * r * 0.35f
        val cy = ey + gazeY * r * 0.3f
        val bw = r * 0.44f * (1f + 0.25f * surprise)
        val k = happiness()
        if (lower > HAPPY_LOWER) {
            val hw = r * 0.55f
            val hh = r * (0.4f + 0.1f * k)
            seg[0] = cx - hw; seg[1] = cy + hh * 0.5f; seg[2] = cx; seg[3] = cy - hh * 0.5f
            seg[4] = cx; seg[5] = cy - hh * 0.5f; seg[6] = cx + hw; seg[7] = cy + hh * 0.5f
            if (darkCoat) gfx.drawLines(seg, 8, bw * 0.75f * 1.5f, socket)
            gfx.drawLines(seg, 8, bw * 0.75f, color)
            brow(cx, cy, color)
            return
        }
        val o = open * (1f - 0.5f * squint)
        if (o < 0.6f) {
            // Sleepy or shut: a dash, drooping a little at the outer end.
            val hw = r * (0.42f + 0.1f * (0.6f - o))
            val y = cy + r * 0.25f
            line(cx - hw, y - r * 0.02f * side, cx + hw, y + r * 0.02f * side, bw * 0.55f, color)
            brow(cx, cy, color)
            return
        }
        val bh = r * 1.35f * o * (1f + 0.15f * surprise)
        val top = cy + r * 0.62f - bh
        val save = gfx.save()
        computeLids(cx, bw, cy + r * 0.62f, bh)
        clipLids()
        if (darkCoat) {
            val g = r * 0.09f
            gfx.fillRoundRect(cx - bw * 0.5f - g, top - g, cx + bw * 0.5f + g, cy + r * 0.62f + g, bw * 0.5f + g, bw * 0.5f + g, socket)
        }
        gfx.fillRoundRect(cx - bw * 0.5f, top, cx + bw * 0.5f, cy + r * 0.62f, bw * 0.5f, bw * 0.5f, color)
        gfx.restoreToCount(save)
        brow(cx, cy, color)
    }

    /** LINE's brow: fades in with |lidAngle|; + raises the inner end (worried), − drops it (annoyed). */
    private fun brow(cx: Float, cy: Float, color: Int) {
        val a = abs(lidAngle)
        if (a < 0.25f) return
        val alpha = ((a - 0.25f) / 0.2f).coerceIn(0f, 1f)
        val by = cy - r * 1.0f
        val hl = r * 0.42f
        val dy = r * 0.32f * lidAngle
        // Inner end is toward the face's centre line (−side).
        val innerX = cx - side * hl
        val outerX = cx + side * hl
        line(innerX, by - dy, outerX, by + dy, r * 0.2f, withAlpha(color, alpha))
    }

    /**
     * Owl/kitten eyes: no white at all, a big tinted iris with a darker limbal ring in a dark rim, and a pupil that
     * does the acting: wide when curious, small when surprised. Closed and happy marks take the iris colour on dark
     * coats, so they glow like the eyes did.
     */
    private fun owl() {
        val rx = r * 0.94f
        val ry = r * 0.98f
        val cx = ex
        val cy = ey
        val bottom = cy + ry
        val eh = openHeight(ry)
        if (isClosed(eh, ry)) {
            closedArc(cx, cy - ry * 0.5f, rx, ry, r * 0.18f, owlMark)
            return
        }
        if (lower > HAPPY_LOWER) {
            happyArc(cx, cy, rx, ry, owlMark, socket)
            return
        }
        val save = gfx.save()
        computeLids(cx, rx, bottom, eh)
        clipLids()
        gfx.fillOval(cx - rx * 1.14f, cy - ry * 1.12f, cx + rx * 1.14f, cy + ry * 1.14f, if (darkCoat) socket else ink)
        gfx.fillOval(cx - rx, cy - ry, cx + rx, cy + ry, owlRing)
        gfx.fillOval(cx - rx * 0.84f, cy - ry * 0.84f, cx + rx * 0.84f, cy + ry * 0.84f, owlIris)
        // Pupil: dilates with eye scale up to curious (1.1), then snaps small for surprise.
        val dilate = ((scaleNow - 1f) / 0.1f).coerceIn(0f, 1f) * (1f - surprise) + 0.6f * happiness()
        val pr = r * (0.4f + 0.12f * dilate - 0.15f * surprise) * (0.85f + 0.3f * (pupilSize - 0.5f) / 0.18f)
        val pcx = cx + gazeX * r * 0.32f
        val pcy = cy + gazeY * r * 0.26f + r * 0.04f
        gfx.fillCircle(pcx, pcy, pr, ink)
        gfx.fillCircle(cx - rx * 0.36f, cy - ry * 0.38f, r * 0.17f, glint)
        gfx.fillCircle(cx + rx * 0.3f, cy + ry * 0.36f, r * 0.07f, glint)
        gfx.restoreToCount(save)
    }

    companion object {
        /** Lower lid above this: the eye is drawn as a ^ crescent. */
        private const val HAPPY_LOWER = 0.8f
        /** Upper-lid drop and slope per unit of |lidAngle|: strong enough that worried/annoyed read at ~10 px. */
        private const val LID_DROP = 0.3f
        private const val LID_SLOPE = 0.7f
        /** GLOSSY iris tints, picked by the coat's warmth. */
        private const val IRIS_COOL = 0xFF7FA6D6.toInt()
        private const val IRIS_WARM = 0xFFD39A5C.toInt()
        /** OWL iris colours. */
        private const val OWL_GOLD = 0xFFF0C24E.toInt()
        private const val OWL_MOSS = 0xFFB9D36A.toInt()
        private const val OWL_AMBER = 0xFFD9892E.toInt()
        private val SIDES = floatArrayOf(-1f, 1f)
        private const val PAPER = 0xFFF8F6F1.toInt()
        private const val BLACK = 0xFF000000.toInt()

        private fun ch(c: Int, shift: Int) = (c shr shift) and 0xFF

        internal fun mix(a: Int, b: Int, t: Float): Int {
            fun l(shift: Int) = (ch(a, shift) + (ch(b, shift) - ch(a, shift)) * t).toInt()
            return (0xFF shl 24) or (l(16) shl 16) or (l(8) shl 8) or l(0)
        }

        internal fun withAlpha(c: Int, a: Float) = (c and 0x00FFFFFF) or ((a * 255).toInt() shl 24)
    }
}
