package com.findyourself.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

/**
 * Recognizable platform icon: the user's supplied original icon bundled
 * in assets/platform/, otherwise a vector-style glyph badge placeholder
 * until the supplied icon files arrive — never a plain dot.
 */
object PlatformIcon {

    // package -> (glyph, brand tint)
    private val GLYPHS = mapOf(
        "com.instagram.android" to ("◎" to 0xFFC13584.toInt()),
        "com.google.android.youtube" to ("▶" to 0xFFFF0000.toInt()),
        "com.facebook.katana" to ("f" to 0xFF1877F2.toInt()),
        "com.zhiliaoapp.musically" to ("♪" to 0xFF111111.toInt()),
        "com.ss.android.ugc.trill" to ("♪" to 0xFF111111.toInt()),
        "org.telegram.messenger" to ("✈" to 0xFF229ED9.toInt()),
        "com.twitter.android" to ("𝕏" to 0xFF000000.toInt()),
        "com.snapchat.android" to ("👻" to 0xFFE8C832.toInt()),
        "com.reddit.frontpage" to ("◉" to 0xFFFF4500.toInt()),
        "com.discord" to ("🎮" to 0xFF5865F2.toInt()),
        "com.pinterest" to ("P" to 0xFFE60023.toInt())
    )

    fun view(context: Context, pkg: String, sizeDp: Int = 44): FrameLayout {
        val size = Ui.dp(context, sizeDp)
        val frame = FrameLayout(context).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(size, size).apply {
                marginEnd = Ui.dp(context, 12)
            }
        }
        // User-supplied original icons bundled as assets/platform/<key>.png
        // (or .webp/.jpg). No PackageManager/installed-app dependence.
        val assetKey = when (pkg) {
            "com.instagram.android" -> "instagram"
            "com.google.android.youtube" -> "youtube"
            "com.facebook.katana" -> "facebook"
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> "tiktok"
            "org.telegram.messenger" -> "telegram"
            "com.twitter.android" -> "x"
            "com.snapchat.android" -> "snapchat"
            "com.reddit.frontpage" -> "reddit"
            "com.discord" -> "discord"
            "com.pinterest" -> "pinterest"
            else -> null
        }
        val suppliedIcon = if (!BuildConfig.USE_PLATFORM_LOGOS) null else assetKey?.let { key ->
            listOf("png", "webp", "jpg", "jpeg").firstNotNullOfOrNull { ext ->
                try {
                    context.assets.open("platform/$key.$ext").use {
                        android.graphics.drawable.BitmapDrawable(
                            context.resources, android.graphics.BitmapFactory.decodeStream(it)
                        ).apply { isFilterBitmap = true }
                    }
                } catch (_: Exception) { null }
            }
        }
        val installedIcon = suppliedIcon
        if (installedIcon != null) {
            frame.addView(ImageView(context).apply {
                setImageDrawable(installedIcon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            })
        } else {
            val (glyph, tint) = GLYPHS[pkg] ?: ("◆" to 0xFF555555.toInt())
            frame.addView(TextView(context).apply {
                text = glyph
                gravity = Gravity.CENTER
                textSize = sizeDp * 0.42f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Ui.lighten(tint, 0.25f), tint, Ui.darken(tint, 0.2f))
                ).apply { cornerRadius = Ui.dp(context, 12).toFloat() }
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            })
        }
        return frame
    }
}

/** Bold 7-day bar chart (Sociallite-style analytics), custom Canvas. */
class WeekChartView(context: Context) : android.view.View(context) {
    var values: List<Pair<String, Int>> = emptyList()
    var maxValue: Int = 4
    var accent: Int = 0xFF0E7C6B.toInt()
    var mutedColor: Int = Color.GRAY
    var trackColor: Int = 0xFFE4E4DC.toInt()

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(Ui.dp(context, 320), widthMeasureSpec),
            resolveSize(Ui.dp(context, 150), heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (values.isEmpty()) return
        val labelH = Ui.dp(context, 22).toFloat()
        val chartH = height - labelH - Ui.dp(context, 10)
        val slot = width.toFloat() / values.size
        val barW = slot * 0.52f
        values.forEachIndexed { i, (label, value) ->
            val cx = slot * i + slot / 2f
            val frac = (value.toFloat() / maxValue.coerceAtLeast(1)).coerceIn(0f, 1f)
            val barH = maxOf(chartH * frac, Ui.dp(context, 6).toFloat())
            // track
            barPaint.color = trackColor
            canvas.drawRoundRect(
                RectF(cx - barW / 2, Ui.dp(context, 10).toFloat(), cx + barW / 2, Ui.dp(context, 10) + chartH),
                barW / 2, barW / 2, barPaint
            )
            // value bar (today highlighted full accent, others softer)
            barPaint.color = if (i == values.lastIndex) accent else Ui.lighten(accent, 0.35f)
            canvas.drawRoundRect(
                RectF(cx - barW / 2, Ui.dp(context, 10) + chartH - barH, cx + barW / 2, Ui.dp(context, 10) + chartH),
                barW / 2, barW / 2, barPaint
            )
            labelPaint.color = mutedColor
            labelPaint.textSize = Ui.dp(context, 11).toFloat()
            canvas.drawText(label, cx, height - Ui.dp(context, 4).toFloat(), labelPaint)
            labelPaint.color = accent
            labelPaint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(value.toString(), cx, Ui.dp(context, 10) + chartH - barH - Ui.dp(context, 4), labelPaint)
            labelPaint.typeface = Typeface.DEFAULT
        }
    }
}

/** Sleep/night clock arc showing the protected window (Sociallite-style). */
class NightArcView(context: Context) : android.view.View(context) {
    var startHour: Int = 23
    var endHour: Int = 6
    var accent: Int = 0xFF0E7C6B.toInt()
    var mutedColor: Int = Color.GRAY
    var trackColor: Int = 0xFFE4E4DC.toInt()
    var inkColor: Int = Color.BLACK

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(Ui.dp(context, 220), widthMeasureSpec),
            resolveSize(Ui.dp(context, 150), heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height * 0.78f
        val radius = minOf(width, height) * 0.42f
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        arcPaint.strokeWidth = Ui.dp(context, 14).toFloat()
        arcPaint.color = trackColor
        canvas.drawArc(rect, 180f, 180f, false, arcPaint)
        // Map 24h onto the semicircle: 18:00 at left, 06:00 at right via night span.
        fun angleFor(hour: Int): Float {
            val h = ((hour - 18 + 24) % 24).toFloat() // 18->0 ... 6->12
            return 180f + (h / 12f).coerceIn(0f, 1.5f) * 180f
        }
        val start = angleFor(startHour)
        var sweep = angleFor(endHour) - start
        if (sweep <= 0) sweep += 180f
        arcPaint.color = accent
        arcPaint.setShadowLayer(Ui.dp(context, 10).toFloat(), 0f, 0f, accent)
        canvas.drawArc(rect, start, sweep.coerceAtMost(180f), false, arcPaint)
        arcPaint.clearShadowLayer()
        textPaint.color = inkColor
        textPaint.textSize = Ui.dp(context, 20).toFloat()
        canvas.drawText("🌙", cx, cy - Ui.dp(context, 18).toFloat(), textPaint)
        textPaint.color = mutedColor
        textPaint.textSize = Ui.dp(context, 13).toFloat()
        canvas.drawText(
            String.format("%02d:00 ← %02d:00", endHour, startHour),
            cx, cy + Ui.dp(context, 22).toFloat(), textPaint
        )
    }
}
