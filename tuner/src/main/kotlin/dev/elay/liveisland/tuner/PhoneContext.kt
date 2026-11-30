package dev.elay.liveisland.tuner

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Typeface

/** Wallpapers for the phone-context mock. */
enum class Wallpaper(val label: String, val darkIcons: Boolean) {
    LIGHT("Light", darkIcons = true),
    DARK("Dark", darkIcons = false),
    BUSY("Busy", darkIcons = false),
    ;

    companion object {
        fun parse(s: String): Wallpaper = entries.firstOrNull { it.name.equals(s, ignoreCase = true) }
            ?: throw IllegalArgumentException("Unknown wallpaper '$s' (light, dark, busy)")
    }
}

/**
 * A mock top-of-screen strip at real phone size: wallpaper, a status bar (fake clock, signal, Wi-Fi, battery) and
 * the punch-hole. Everything is in dp, scaled by [density] (phone px per dp), so a frame drawn at 1:1 phone pixels
 * looks like a screenshot. Defaults roughly match a 6.8" 1.5K phone with a centred punch-hole; the hole on the
 * OnePlus 15R hasn't been measured yet (M6), so tune [holeRadiusDp]/[holeCenterYDp] to the real phone.
 */
class PhoneContext(
    var density: Float = 3f,
    var screenWidthDp: Float = 360f,
    var holeRadiusDp: Float = 9f,
    var holeCenterYDp: Float = 21f,
    var statusBarDp: Float = 38f,
) {
    val holeRadiusPx get() = holeRadiusDp * density
    val holeCenterYPx get() = holeCenterYDp * density
    val widthPx get() = screenWidthDp * density

    /** Draws the wallpaper and status bar into (0, 0)–([w], [h]) px (the hole and creature come on top). */
    fun drawBackground(canvas: Canvas, w: Float, h: Float, wallpaper: Wallpaper, clock: String = "9:41") {
        drawWallpaper(canvas, w, h, wallpaper)
        drawStatusBar(canvas, w, wallpaper, clock)
    }

    fun drawWallpaper(canvas: Canvas, w: Float, h: Float, wallpaper: Wallpaper) {
        val p = Paint()
        when (wallpaper) {
            Wallpaper.LIGHT -> {
                p.shader = linear(0f, 0f, w * 0.3f, h, 0xFFF6EFE6.toInt(), 0xFFE3EAF3.toInt())
                canvas.drawRect(Rect.makeWH(w, h), p)
                blob(canvas, w * 0.85f, h * 0.2f, w * 0.35f, 0x55FFD9B8)
                blob(canvas, w * 0.1f, h * 0.9f, w * 0.3f, 0x44B8D4FF)
            }
            Wallpaper.DARK -> {
                p.shader = linear(0f, 0f, 0f, h, 0xFF0C0E13.toInt(), 0xFF1A2030.toInt())
                canvas.drawRect(Rect.makeWH(w, h), p)
                blob(canvas, w * 0.75f, h * 0.7f, w * 0.4f, 0x33405C9A)
            }
            Wallpaper.BUSY -> {
                // A photo-ish mess: warm sky, bright blobs, foliage-like dark shapes and stripes.
                p.shader = linear(0f, 0f, w, h, 0xFF6C8FB8.toInt(), 0xFFE0A070.toInt())
                canvas.drawRect(Rect.makeWH(w, h), p)
                val colors = intArrayOf(0xCCF4D35E.toInt(), 0xAAEE6C4D.toInt(), 0xAA3DA5D9.toInt(), 0xBB2E6B3A.toInt(), 0xCCFFFFFF.toInt(), 0xAA20242C.toInt())
                val rnd = java.util.Random(7)
                repeat(46) {
                    val c = colors[rnd.nextInt(colors.size)]
                    blob(canvas, rnd.nextFloat() * w, rnd.nextFloat() * h, (0.02f + rnd.nextFloat() * 0.12f) * w, c, hard = rnd.nextBoolean())
                }
                val stripe = Paint().apply {
                    color = 0x55FFFFFF
                    mode = PaintMode.STROKE
                    strokeWidth = 3f * density
                }
                for (i in 0 until 12) {
                    val x = i * w / 8f - h
                    canvas.drawLine(x, h, x + h, 0f, stripe)
                }
                stripe.close()
            }
        }
        p.shader?.close()
        p.close()
    }

    /** Clock on the left, signal/Wi-Fi/battery on the right, vertically centred on the hole like real status bars. */
    fun drawStatusBar(canvas: Canvas, w: Float, wallpaper: Wallpaper, clock: String) {
        val d = density
        val ink = if (wallpaper.darkIcons) 0xFF1B1B1F.toInt() else 0xFFFFFFFF.toInt()
        val cy = holeCenterYPx
        val text = Paint().apply {
            color = ink
            isAntiAlias = true
        }
        val font = Font(typeface, 14.5f * d)
        canvas.drawString(clock, 22f * d, cy + 5f * d, font, text)
        font.close()

        // Battery: outline, fill and nub.
        val bw = 22f * d
        val bh = 11f * d
        val bx = w - 20f * d - bw
        val by = cy - bh / 2f
        val line = Paint().apply {
            color = ink
            isAntiAlias = true
            mode = PaintMode.STROKE
            strokeWidth = 1.3f * d
        }
        canvas.drawRRect(org.jetbrains.skia.RRect.makeXYWH(bx, by, bw, bh, 3f * d), line)
        canvas.drawRRect(org.jetbrains.skia.RRect.makeXYWH(bx + 2f * d, by + 2f * d, (bw - 4f * d) * 0.78f, bh - 4f * d, 1.5f * d), text)
        canvas.drawRect(Rect.makeXYWH(bx + bw + 0.8f * d, cy - 2.2f * d, 1.6f * d, 4.4f * d), text)

        // Wi-Fi: three arcs and a dot.
        val wx = bx - 16f * d
        val wy = cy + 5f * d
        line.strokeCap = PaintStrokeCap.ROUND
        line.strokeWidth = 1.8f * d
        for (k in 1..3) {
            val r = k * 3.6f * d
            canvas.drawArc(wx - r, wy - r, wx + r, wy + r, -135f, 90f, false, line)
        }
        canvas.drawCircle(wx, wy - 0.6f * d, 1.3f * d, text)

        // Signal: four rising bars.
        val sx = wx - 30f * d
        for (k in 0 until 4) {
            val hgt = (3.5f + k * 2.6f) * d
            canvas.drawRRect(org.jetbrains.skia.RRect.makeXYWH(sx + k * 4.2f * d, cy + 5.5f * d - hgt, 3f * d, hgt, 0.8f * d), text)
        }
        line.close()
        text.close()
    }

    /** The punch-hole itself (the creature's shader draws one too; this keeps the mock honest when hidden). */
    fun drawHole(canvas: Canvas, cx: Float) {
        val p = Paint().apply {
            color = 0xFF000000.toInt()
            isAntiAlias = true
        }
        canvas.drawCircle(cx, holeCenterYPx, holeRadiusPx, p)
        p.close()
    }

    private fun blob(canvas: Canvas, x: Float, y: Float, r: Float, argb: Int, hard: Boolean = false) {
        val p = Paint().apply { isAntiAlias = true }
        if (hard) {
            p.color = argb
        } else {
            p.shader = Shader.makeRadialGradient(
                x, y, r,
                Gradient(
                    Gradient.Colors(arrayOf(Color4f(argb), Color4f(argb and 0x00FFFFFF)), floatArrayOf(0f, 1f), FilterTileMode.CLAMP, null),
                    Gradient.Interpolation(),
                ),
                null,
            )
        }
        canvas.drawCircle(x, y, r, p)
        p.shader?.close()
        p.close()
    }

    private fun linear(x0: Float, y0: Float, x1: Float, y1: Float, c0: Int, c1: Int): Shader = Shader.makeLinearGradient(
        x0, y0, x1, y1,
        Gradient(
            Gradient.Colors(arrayOf(Color4f(c0), Color4f(c1)), floatArrayOf(0f, 1f), FilterTileMode.CLAMP, null),
            Gradient.Interpolation(),
        ),
        null,
    )

    companion object {
        val typeface: Typeface by lazy {
            FontMgr.default.matchFamiliesStyle(arrayOf("Inter", "Roboto", "Noto Sans", "DejaVu Sans", "sans-serif"), FontStyle.NORMAL)
                ?: FontMgr.default.legacyMakeTypeface("", FontStyle.NORMAL)
                ?: error("no typeface")
        }
    }
}
