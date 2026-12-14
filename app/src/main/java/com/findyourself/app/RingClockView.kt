package com.findyourself.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Beautiful clock/ring recovery counter: gradient progress arc with glow,
 * 60 clock tick marks, large day count and live h:m:s since the chosen
 * start date/time. Animates in on appear and ticks every second.
 */
class RingClockView(context: Context) : View(context) {

    var startMs: Long = System.currentTimeMillis()
    var accent: Int = 0xFF0E7C6B.toInt()
    var nextMilestoneDays: Int? = 90
    var inkColor: Int = Color.BLACK
    var mutedColor: Int = Color.GRAY
    var trackColor: Int = 0xFFE4E4DC.toInt()

    private var animatedFraction = 0f
    private var animator: ValueAnimator? = null
    private val tickRunnable = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 1000L)
        }
    }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = Ui.dp(context, 300)
        setMeasuredDimension(
            resolveSize(size, widthMeasureSpec),
            resolveSize(size, heightMeasureSpec)
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animateIn()
        removeCallbacks(tickRunnable)
        postDelayed(tickRunnable, 1000L)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tickRunnable)
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    private fun targetFraction(): Float {
        val goal = (nextMilestoneDays ?: 90).coerceAtLeast(1)
        val elapsedDays = (System.currentTimeMillis() - startMs).coerceAtLeast(0L) /
            86_400_000.0
        return (elapsedDays / goal).toFloat().coerceIn(0f, 1f)
    }

    private fun animateIn() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, targetFraction()).apply {
            setDuration(1100L)
            setInterpolator(DecelerateInterpolator())
            addUpdateListener {
                this@RingClockView.animatedFraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f - Ui.dp(context, 26)
        val stroke = Ui.dp(context, 16).toFloat()
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        // Clock tick marks (60, longer every 5)
        tickPaint.color = mutedColor
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0 - 90.0)
            val major = i % 5 == 0
            val inner = radius + Ui.dp(context, if (major) 12 else 16)
            val outer = radius + Ui.dp(context, 21)
            tickPaint.strokeWidth = Ui.dp(context, if (major) 3 else 1).toFloat()
            tickPaint.alpha = if (major) 200 else 110
            canvas.drawLine(
                cx + inner * cos(angle).toFloat(), cy + inner * sin(angle).toFloat(),
                cx + outer * cos(angle).toFloat(), cy + outer * sin(angle).toFloat(),
                tickPaint
            )
        }

        // Track
        trackPaint.color = trackColor
        trackPaint.strokeWidth = stroke
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        // Gradient progress arc with glow
        val fraction = maxOf(animatedFraction, targetFraction().coerceAtMost(animatedFraction + 0.02f))
        arcPaint.strokeWidth = stroke
        arcPaint.shader = SweepGradient(
            cx, cy,
            intArrayOf(Ui.lighten(accent, 0.35f), accent, Ui.darken(accent, 0.2f), Ui.lighten(accent, 0.35f)),
            floatArrayOf(0f, 0.45f, 0.8f, 1f)
        )
        arcPaint.setShadowLayer(Ui.dp(context, 14).toFloat(), 0f, 0f, accent)
        canvas.drawArc(rect, -90f, 360f * fraction, false, arcPaint)
        arcPaint.clearShadowLayer()
        // Glowing endpoint dot at the progress head
        if (fraction > 0.005f) {
            val endAngle = Math.toRadians(-90.0 + 360.0 * fraction)
            val ex = cx + radius * cos(endAngle).toFloat()
            val ey = cy + radius * sin(endAngle).toFloat()
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                setShadowLayer(Ui.dp(context, 10).toFloat(), 0f, 0f, accent)
            }
            canvas.drawCircle(ex, ey, Ui.dp(context, 7).toFloat(), dotPaint)
            dotPaint.clearShadowLayer()
            dotPaint.color = accent
            canvas.drawCircle(ex, ey, Ui.dp(context, 4).toFloat(), dotPaint)
        }
        arcPaint.shader = null

        // Center text: days + live h:m:s
        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        val days = elapsedMs / 86_400_000L
        val hours = (elapsedMs / 3_600_000L) % 24
        val minutes = (elapsedMs / 60_000L) % 60
        val seconds = (elapsedMs / 1000L) % 60

        textPaint.color = inkColor
        textPaint.textSize = Ui.dp(context, 54).toFloat()
        canvas.drawText(days.toString(), cx, cy + Ui.dp(context, 8), textPaint)

        subPaint.color = accent
        subPaint.typeface = Typeface.DEFAULT_BOLD
        subPaint.textSize = Ui.dp(context, 14).toFloat()
        canvas.drawText(L10n.tr(context, "يومًا نظيفًا"), cx, cy + Ui.dp(context, 36), subPaint)

        subPaint.color = mutedColor
        subPaint.typeface = Typeface.DEFAULT
        subPaint.textSize = Ui.dp(context, 13).toFloat()
        canvas.drawText(
            String.format("%02d:%02d:%02d", hours, minutes, seconds),
            cx, cy - Ui.dp(context, 52), subPaint
        )
        val goal = nextMilestoneDays
        if (goal != null) {
            subPaint.textSize = Ui.dp(context, 14).toFloat()
            canvas.drawText(L10n.tr(context, "الهدف: $goal يوم"), cx, cy + Ui.dp(context, 60), subPaint)
        }
    }
}
