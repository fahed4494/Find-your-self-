package com.findyourself.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/** Proper vector icons drawn in code (home/shield/checklist/chart/gear,
 *  pause/prohibition/stopwatch for the segmented control). */
class NavIconView(context: Context, private val kind: String) : View(context) {
    var color: Int = Color.GRAY
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = Ui.dp(context, 24)
        setMeasuredDimension(resolveSize(s, widthMeasureSpec), resolveSize(s, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        val u = w / 24f
        paint.color = color
        paint.strokeWidth = 1.9f * u
        fill.color = color
        fun p(x: Float, y: Float) = Pair(x * u, y * u)
        when (kind) {
            "home" -> {
                val path = Path().apply {
                    moveTo(4f * u, 11f * u); lineTo(12f * u, 4f * u); lineTo(20f * u, 11f * u)
                    moveTo(6.5f * u, 9.5f * u); lineTo(6.5f * u, 20f * u)
                    lineTo(17.5f * u, 20f * u); lineTo(17.5f * u, 9.5f * u)
                    moveTo(10f * u, 20f * u); lineTo(10f * u, 14.5f * u)
                    lineTo(14f * u, 14.5f * u); lineTo(14f * u, 20f * u)
                }
                canvas.drawPath(path, paint)
            }
            "shield" -> {
                val path = Path().apply {
                    moveTo(12f * u, 3f * u)
                    lineTo(19f * u, 5.5f * u); lineTo(19f * u, 11f * u)
                    quadTo(19f * u, 17.5f * u, 12f * u, 21f * u)
                    quadTo(5f * u, 17.5f * u, 5f * u, 11f * u)
                    lineTo(5f * u, 5.5f * u); close()
                }
                canvas.drawPath(path, paint)
                val check = Path().apply {
                    moveTo(9f * u, 11.5f * u); lineTo(11.2f * u, 13.8f * u); lineTo(15.2f * u, 9.2f * u)
                }
                canvas.drawPath(check, paint)
            }
            "checklist" -> {
                for (row in 0..2) {
                    val y = (6 + row * 6) * u
                    canvas.drawRoundRect(RectF(4f * u, y - 1.8f * u, 7.6f * u, y + 1.8f * u),
                        1f * u, 1f * u, paint)
                    canvas.drawLine(10.5f * u, y, 20f * u, y, paint)
                }
                val check = Path().apply {
                    moveTo(4.8f * u, 6f * u); lineTo(5.8f * u, 7.2f * u); lineTo(7.2f * u, 4.8f * u)
                }
                canvas.drawPath(check, paint)
            }
            "chart" -> {
                canvas.drawLine(4f * u, 4f * u, 4f * u, 20f * u, paint)
                canvas.drawLine(4f * u, 20f * u, 20.5f * u, 20f * u, paint)
                val heights = listOf(7f, 11f, 9f, 15f)
                heights.forEachIndexed { i, bh ->
                    val x = (7.5f + i * 3.6f) * u
                    canvas.drawRoundRect(
                        RectF(x, (20f - bh) * u, x + 2.4f * u, 20f * u),
                        1.2f * u, 1.2f * u, fill
                    )
                }
            }
            "gear" -> {
                canvas.drawCircle(12f * u, 12f * u, 3.2f * u, paint)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    canvas.drawLine(
                        12f * u + 5.6f * u * cos(a).toFloat(),
                        12f * u + 5.6f * u * sin(a).toFloat(),
                        12f * u + 8.2f * u * cos(a).toFloat(),
                        12f * u + 8.2f * u * sin(a).toFloat(),
                        paint
                    )
                }
            }
            "pause" -> {
                canvas.drawRoundRect(RectF(7f * u, 5f * u, 10.4f * u, 19f * u), 1.6f * u, 1.6f * u, fill)
                canvas.drawRoundRect(RectF(13.6f * u, 5f * u, 17f * u, 19f * u), 1.6f * u, 1.6f * u, fill)
            }
            "prohibition" -> {
                paint.strokeWidth = 2.6f * u
                canvas.drawCircle(12f * u, 12f * u, 8.6f * u, paint)
                canvas.drawLine(6f * u, 18f * u, 18f * u, 6f * u, paint)
            }
            "stopwatch" -> {
                canvas.drawLine(9.5f * u, 3.5f * u, 14.5f * u, 3.5f * u, paint)
                canvas.drawLine(12f * u, 3.5f * u, 12f * u, 7f * u, paint)
                canvas.drawCircle(12f * u, 14.5f * u, 7f * u, paint)
                canvas.drawLine(12f * u, 14.5f * u, 12f * u, 10.5f * u, paint)
                canvas.drawLine(12f * u, 14.5f * u, 15f * u, 16.5f * u, paint)
            }
            "menu" -> {
                for (i in 0..2) {
                    val y = (6 + i * 6) * u
                    canvas.drawLine(4.5f * u, y, 19.5f * u, y, paint)
                }
            }
            "layers" -> {
                val top = Path().apply {
                    moveTo(12f * u, 4f * u); lineTo(20f * u, 8.5f * u)
                    lineTo(12f * u, 13f * u); lineTo(4f * u, 8.5f * u); close()
                }
                canvas.drawPath(top, paint)
                val mid = Path().apply {
                    moveTo(4.5f * u, 13f * u); lineTo(12f * u, 17.2f * u); lineTo(19.5f * u, 13f * u)
                }
                canvas.drawPath(mid, paint)
                val bot = Path().apply {
                    moveTo(4.5f * u, 17f * u); lineTo(12f * u, 21.2f * u); lineTo(19.5f * u, 17f * u)
                }
                canvas.drawPath(bot, paint)
            }
            "play" -> {
                canvas.drawCircle(12f * u, 12f * u, 8.6f * u, paint)
                val tri = Path().apply {
                    moveTo(10f * u, 8.5f * u); lineTo(16.5f * u, 12f * u)
                    lineTo(10f * u, 15.5f * u); close()
                }
                canvas.drawPath(tri, fill)
            }
            "key" -> {
                canvas.drawCircle(8.5f * u, 15.5f * u, 4.6f * u, paint)
                canvas.drawLine(11.8f * u, 12.2f * u, 19.5f * u, 4.5f * u, paint)
                canvas.drawLine(16.5f * u, 7.5f * u, 19f * u, 10f * u, paint)
                canvas.drawLine(14f * u, 10f * u, 16f * u, 12f * u, paint)
            }
            "grid" -> {
                for (r in 0..1) for (c in 0..1) {
                    val x = (4.5f + c * 8.5f) * u; val y = (4.5f + r * 8.5f) * u
                    canvas.drawRoundRect(RectF(x, y, x + 6.5f * u, y + 6.5f * u),
                        1.8f * u, 1.8f * u, paint)
                }
            }
            "moon" -> {
                val path = Path().apply {
                    moveTo(19.5f * u, 14.5f * u)
                    quadTo(11f * u, 15.5f * u, 9.5f * u, 8f * u)
                    quadTo(9f * u, 5f * u, 11f * u, 3.5f * u)
                    quadTo(5f * u, 5.5f * u, 4.5f * u, 12f * u)
                    quadTo(5f * u, 19f * u, 12.5f * u, 20f * u)
                    quadTo(17f * u, 20.5f * u, 19.5f * u, 14.5f * u)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            "target" -> {
                canvas.drawCircle(12f * u, 12f * u, 8.6f * u, paint)
                canvas.drawCircle(12f * u, 12f * u, 5f * u, paint)
                canvas.drawCircle(12f * u, 12f * u, 1.8f * u, fill)
            }
            "lock" -> {
                canvas.drawRoundRect(RectF(5.5f * u, 10.5f * u, 18.5f * u, 20f * u),
                    2f * u, 2f * u, paint)
                val shackle = Path().apply {
                    moveTo(8.5f * u, 10.5f * u); lineTo(8.5f * u, 8f * u)
                    quadTo(8.5f * u, 4.5f * u, 12f * u, 4.5f * u)
                    quadTo(15.5f * u, 4.5f * u, 15.5f * u, 8f * u)
                    lineTo(15.5f * u, 10.5f * u)
                }
                canvas.drawPath(shackle, paint)
                canvas.drawCircle(12f * u, 15.2f * u, 1.7f * u, fill)
            }
            "heart" -> {
                val path = Path().apply {
                    moveTo(12f * u, 20f * u)
                    quadTo(4f * u, 14.5f * u, 4.5f * u, 9f * u)
                    quadTo(5f * u, 5f * u, 9f * u, 5f * u)
                    quadTo(11.2f * u, 5f * u, 12f * u, 7.2f * u)
                    quadTo(12.8f * u, 5f * u, 15f * u, 5f * u)
                    quadTo(19f * u, 5f * u, 19.5f * u, 9f * u)
                    quadTo(20f * u, 14.5f * u, 12f * u, 20f * u)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            "bolt" -> {
                val path = Path().apply {
                    moveTo(13.5f * u, 3f * u); lineTo(6f * u, 13.5f * u)
                    lineTo(11f * u, 13.5f * u); lineTo(9.5f * u, 21f * u)
                    lineTo(18f * u, 10f * u); lineTo(12.8f * u, 10f * u); close()
                }
                canvas.drawPath(path, fill)
            }
            "palette" -> {
                canvas.drawCircle(12f * u, 12f * u, 8.6f * u, paint)
                listOf(8.5f to 9.5f, 13f to 7.8f, 16.5f to 11f, 9.5f to 14.5f)
                    .forEach { (x, y) -> canvas.drawCircle(x * u, y * u, 1.5f * u, fill) }
            }
            "globe" -> {
                canvas.drawCircle(12f * u, 12f * u, 8.6f * u, paint)
                canvas.drawLine(3.4f * u, 12f * u, 20.6f * u, 12f * u, paint)
                canvas.drawOval(RectF(8f * u, 3.4f * u, 16f * u, 20.6f * u), paint)
            }
            "image" -> {
                canvas.drawRoundRect(RectF(4f * u, 5f * u, 20f * u, 19f * u),
                    2.4f * u, 2.4f * u, paint)
                canvas.drawCircle(9f * u, 10f * u, 1.8f * u, fill)
                val mtn = Path().apply {
                    moveTo(4.5f * u, 18.5f * u); lineTo(10f * u, 13f * u)
                    lineTo(13.5f * u, 16f * u); lineTo(16f * u, 13.8f * u)
                    lineTo(19.5f * u, 18.5f * u)
                }
                canvas.drawPath(mtn, paint)
            }
            "eye" -> {
                val path = Path().apply {
                    moveTo(3f * u, 12f * u)
                    quadTo(8f * u, 5.5f * u, 12f * u, 5.5f * u)
                    quadTo(16f * u, 5.5f * u, 21f * u, 12f * u)
                    quadTo(16f * u, 18.5f * u, 12f * u, 18.5f * u)
                    quadTo(8f * u, 18.5f * u, 3f * u, 12f * u)
                    close()
                }
                canvas.drawPath(path, paint)
                canvas.drawCircle(12f * u, 12f * u, 3f * u, paint)
            }
            "help" -> {
                canvas.drawCircle(12f * u, 12f * u, 8.6f * u, paint)
                val q = Path().apply {
                    moveTo(9.8f * u, 9.2f * u)
                    quadTo(10f * u, 6.8f * u, 12.2f * u, 6.8f * u)
                    quadTo(14.6f * u, 6.8f * u, 14.6f * u, 9.2f * u)
                    quadTo(14.6f * u, 11.2f * u, 12f * u, 12f * u)
                    lineTo(12f * u, 14.2f * u)
                }
                canvas.drawPath(q, paint)
                canvas.drawCircle(12f * u, 17.2f * u, 1.2f * u, fill)
            }
            "info" -> {
                canvas.drawCircle(12f * u, 12f * u, 8.6f * u, paint)
                canvas.drawLine(12f * u, 11f * u, 12f * u, 16.8f * u, paint)
                canvas.drawCircle(12f * u, 7.8f * u, 1.3f * u, fill)
            }
        }
    }
}
