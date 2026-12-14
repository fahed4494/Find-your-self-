package com.findyourself.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.sin

/**
 * Ambient background: soft accent glows over the theme paper color with a
 * subtle Islamic geometric dot/star pattern. Drawn once per frame size;
 * cheap enough for 120Hz screens since it only redraws on layout/theme.
 */
class AmbientView(context: Context) : View(context) {
    var accent: Int = 0xFF0E7C6B.toInt()
    var paper: Int = Color.WHITE
    var dark: Boolean = false
    var glowColor: Int = 0xFFB8860B.toInt()
    var patternAlpha: Int = 34

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        canvas.drawColor(paper)

        // Ambient glows
        fun glow(cx: Float, cy: Float, radius: Float, color: Int, alpha: Int) {
            val c = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
            paint.shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(c, Color.TRANSPARENT),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius, paint)
            paint.shader = null
        }
        val glowAlpha = if (dark) 70 else 42
        glow(w * 0.85f, h * 0.08f, w * 0.75f, accent, glowAlpha)
        glow(w * 0.08f, h * 0.42f, w * 0.65f, glowColor, (glowAlpha - 14).coerceAtLeast(8))
        glow(w * 0.9f, h * 0.88f, w * 0.7f, accent, glowAlpha - 20)

        // Subtle geometric dot lattice with occasional 8-point stars
        val step = Ui.dp(context, 34).toFloat()
        val dotAlpha = patternAlpha
        paint.color = Color.argb(dotAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
        var row = 0
        var y = step / 2
        while (y < h) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < w) {
                canvas.drawCircle(x, y, Ui.dp(context, 1).toFloat() + 0.6f, paint)
                x += step
            }
            y += step
            row++
        }
        // Sparse stars
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f
        val starStep = step * 4
        var sy = starStep * 0.7f
        while (sy < h) {
            var sx = starStep * 0.6f
            while (sx < w) {
                val r = Ui.dp(context, 7).toFloat()
                for (k in 0 until 4) {
                    val a = Math.toRadians(k * 45.0)
                    val dx = (r * kotlin.math.cos(a)).toFloat()
                    val dy = (r * kotlin.math.sin(a)).toFloat()
                    canvas.drawLine(sx - dx, sy - dy, sx + dx, sy + dy, paint)
                }
                sx += starStep
            }
            sy += starStep
        }
        paint.style = Paint.Style.FILL
    }
}
