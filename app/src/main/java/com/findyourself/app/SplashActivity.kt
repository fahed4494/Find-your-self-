package com.findyourself.app

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Animated loading screen shown on entry: near-black ambient
 * background, a drawing logo ring with a shield, the app name and a
 * slim progress bar. It lasts about 1.2s (initialisation time), never
 * an artificial long delay, then fades into onboarding/home.
 */
class SplashActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        RefreshRate.requestHighest(this)
        Ui.applyTheme(this, store.themeMode, store.appearanceStyle)
        val accent = store.accentColor

        val frame = FrameLayout(this)
        frame.addView(AmbientView(this).apply {
            this.accent = accent
            paper = Ui.PAPER
            dark = Ui.dark
            glowColor = Ui.style.glow
            patternAlpha = Ui.style.patternAlpha + 14
        }, FrameLayout.LayoutParams(-1, -1))

        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            alpha = 0f
            translationY = Ui.dp(this@SplashActivity, 18).toFloat()
        }
        center.addView(LogoRingView(this).apply {
            this.accent = accent
            inkColor = Ui.INK
            trackColor = Ui.LINE
            layoutParams = LinearLayout.LayoutParams(
                Ui.dp(this@SplashActivity, 190), Ui.dp(this@SplashActivity, 190)
            ).apply { gravity = Gravity.CENTER_HORIZONTAL }
        })
        center.addView(TextView(this).apply {
            text = "Find Your Self"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Ui.INK)
            gravity = Gravity.CENTER
            setPadding(0, Ui.dp(this@SplashActivity, 14), 0, 0)
        })
        center.addView(TextView(this).apply {
            text = L10n.tr(this@SplashActivity, "خطوة ثابتة كل يوم")
            textSize = 13.5f
            setTextColor(Ui.MUTED)
            gravity = Gravity.CENTER
            setPadding(0, Ui.dp(this@SplashActivity, 4), 0, Ui.dp(this@SplashActivity, 26))
        })
        val progress = ProgressBar(
            this, null, android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(accent)
            progressBackgroundTintList =
                android.content.res.ColorStateList.valueOf(Ui.LINE)
            layoutParams = LinearLayout.LayoutParams(
                Ui.dp(this@SplashActivity, 190), Ui.dp(this@SplashActivity, 5)
            ).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }
        center.addView(progress)

        frame.addView(center, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER
        })
        setContentView(frame)

        center.animate().alpha(1f).translationY(0f)
            .setDuration(650).setInterpolator(DecelerateInterpolator()).start()
        ValueAnimator.ofInt(0, 100).apply {
            duration = 1150
            interpolator = DecelerateInterpolator()
            addUpdateListener { progress.progress = it.animatedValue as Int }
            start()
        }
        handler.postDelayed({ goNext() }, 1250)
    }

    private fun goNext() {
        if (navigated || isFinishing) return
        navigated = true
        val next = Intent(this, MainActivity::class.java)
        intent.extras?.let { next.putExtras(it) }
        startActivity(next)
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}

/** Logo ring that draws itself, with clock ticks and a shield mark. */
class LogoRingView(context: android.content.Context) : View(context) {
    var accent: Int = 0xFF0E7C6B.toInt()
    var inkColor: Int = Color.BLACK
    var trackColor: Int = 0xFFE4E4DC.toInt()

    private var fraction = 0f
    private var animator: ValueAnimator? = null
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1150
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                fraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f - Ui.dp(context, 14)
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        // Clock ticks
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0 - 90)
            val major = i % 5 == 0
            val inner = radius - Ui.dp(context, if (major) 13 else 8)
            tickPaint.color = if (major) accent else trackColor
            tickPaint.strokeWidth = Ui.dp(context, if (major) 2 else 1).toFloat()
            canvas.drawLine(
                cx + (cos(angle) * inner).toFloat(),
                cy + (sin(angle) * inner).toFloat(),
                cx + (cos(angle) * (radius - Ui.dp(context, 3))).toFloat(),
                cy + (sin(angle) * (radius - Ui.dp(context, 3))).toFloat(),
                tickPaint
            )
        }
        // Track + gradient progress arc with endpoint dot
        arcPaint.shader = null
        arcPaint.color = trackColor
        arcPaint.strokeWidth = Ui.dp(context, 7).toFloat()
        canvas.drawArc(rect, 0f, 360f, false, arcPaint)
        arcPaint.shader = SweepGradient(
            cx, cy,
            intArrayOf(Ui.lighten(accent, 0.35f), accent, Ui.darken(accent, 0.1f),
                Ui.lighten(accent, 0.35f)),
            null
        )
        val sweep = 300f * fraction
        canvas.drawArc(rect, -90f, sweep, false, arcPaint)
        arcPaint.shader = null
        val endAngle = Math.toRadians((sweep - 90).toDouble())
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawCircle(
            cx + (cos(endAngle) * radius).toFloat(),
            cy + (sin(endAngle) * radius).toFloat(),
            Ui.dp(context, 7).toFloat(), dotPaint
        )
        dotPaint.color = Color.WHITE
        canvas.drawCircle(
            cx + (cos(endAngle) * radius).toFloat(),
            cy + (sin(endAngle) * radius).toFloat(),
            Ui.dp(context, 3).toFloat(), dotPaint
        )

        // Shield mark, gently scaling in with the ring
        val s = Ui.dp(context, 34).toFloat() * (0.7f + 0.3f * fraction)
        shieldPaint.color = accent
        shieldPaint.strokeWidth = Ui.dp(context, 5).toFloat()
        val shield = Path().apply {
            moveTo(cx, cy - s)
            lineTo(cx + s * 0.82f, cy - s * 0.62f)
            lineTo(cx + s * 0.82f, cy + s * 0.18f)
            quadTo(cx + s * 0.82f, cy + s * 0.78f, cx, cy + s * 1.05f)
            quadTo(cx - s * 0.82f, cy + s * 0.78f, cx - s * 0.82f, cy + s * 0.18f)
            lineTo(cx - s * 0.82f, cy - s * 0.62f)
            close()
        }
        canvas.drawPath(shield, shieldPaint)
        // Check inside the shield
        val check = Path().apply {
            moveTo(cx - s * 0.36f, cy + s * 0.02f)
            lineTo(cx - s * 0.1f, cy + s * 0.3f)
            lineTo(cx + s * 0.4f, cy - s * 0.28f)
        }
        shieldPaint.color = inkColor
        canvas.drawPath(check, shieldPaint)
    }
}
