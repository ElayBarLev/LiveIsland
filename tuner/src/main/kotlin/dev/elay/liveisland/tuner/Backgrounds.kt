package dev.elay.liveisland.tuner

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Shader

/** What's behind the creature. The first three match the Creature Lab's background button. */
enum class Background(val label: String) {
    BLACK("Black"),
    GREY("Grey"),
    WHITE("White"),
    WALLPAPER("Wallpaper"),
    ;

    fun draw(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val paint = Paint()
        when (this) {
            BLACK -> paint.color = 0xFF000000.toInt()
            GREY -> paint.color = 0xFF5A6270.toInt()
            WHITE -> paint.color = 0xFFFFFFFF.toInt()
            WALLPAPER -> paint.shader = Shader.makeLinearGradient(
                left, top, right, bottom,
                Gradient(
                    Gradient.Colors(
                        arrayOf(Color4f(0xFF2B3A67.toInt()), Color4f(0xFF7A5C9E.toInt()), Color4f(0xFFE8A37A.toInt())),
                        floatArrayOf(0f, 0.55f, 1f),
                        FilterTileMode.CLAMP,
                        null,
                    ),
                    Gradient.Interpolation(),
                ),
                null,
            )
        }
        canvas.drawRect(left, top, right, bottom, paint)
        paint.shader?.close()
        paint.close()
    }

    companion object {
        fun parse(s: String): Background =
            entries.firstOrNull { it.name.equals(s, ignoreCase = true) || (s.equals("gray", true) && it == GREY) }
                ?: throw IllegalArgumentException("Unknown background '$s' (black, grey, white, wallpaper)")
    }
}
