package com.findyourself.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * Appearance styles. Default is near-black (StopScroll/Sociallite-style:
 * black background, black glass cards, emerald/gold accents only); the
 * rich emerald-glass and other styles are optional in settings.
 * A style sets the base palette (dark/light), ambient glow/pattern
 * intensity, and a suggested accent the user can still override.
 */
object AppearanceStyle {
    const val NEAR_BLACK = "near_black"
    const val EMERALD_GLASS = "emerald_glass"
    const val WHITE_GOLD = "white_gold"
    const val NIGHT_CRESCENT = "night_crescent"
    const val BLACK_NEON = "black_neon"
    const val ISLAMIC_ARCH = "islamic_arch"
    const val CLEAN_ANALYTICS = "clean_analytics"

    data class Style(
        val key: String,
        val labelAr: String,
        val dark: Boolean,
        val paper: Int,
        val card: Int,
        val ink: Int,
        val muted: Int,
        val line: Int,
        val accent: Int,
        val glow: Int,
        val patternAlpha: Int
    )

    val ALL = listOf(
        Style(NEAR_BLACK, "أسود", true,
            0xFF050807.toInt(), 0xFF0D100E.toInt(), 0xFFF5F7F5.toInt(),
            0xFF9AA39D.toInt(), 0xFF222825.toInt(), 0xFF10B981.toInt(),
            0xFFB8860B.toInt(), 18),
        Style(EMERALD_GLASS, "زمردي زجاجي", true,
            0xFF07120E.toInt(), 0xFF10201A.toInt(), 0xFFF2F7F3.toInt(),
            0xFF9DB8AB.toInt(), 0xFF1E3A2E.toInt(), 0xFF10B981.toInt(),
            0xFFB8860B.toInt(), 40),
        Style(WHITE_GOLD, "أبيض وذهبي", false,
            0xFFFBF8F1.toInt(), 0xFFFFFFFF.toInt(), 0xFF1A1710.toInt(),
            0xFF8A7D63.toInt(), 0xFFE9DFC8.toInt(), 0xFFB8860B.toInt(),
            0xFFD4AF37.toInt(), 22),
        Style(NIGHT_CRESCENT, "ليل وهلال", true,
            0xFF070B1A.toInt(), 0xFF10172E.toInt(), 0xFFEFF2FF.toInt(),
            0xFF93A0C4.toInt(), 0xFF232D52.toInt(), 0xFF5B8DEF.toInt(),
            0xFFF5D67B.toInt(), 46),
        Style(BLACK_NEON, "أسود نيون", true,
            0xFF000000.toInt(), 0xFF0D0D10.toInt(), 0xFFF5F5F5.toInt(),
            0xFF8E8E93.toInt(), 0xFF222228.toInt(), 0xFF00E676.toInt(),
            0xFF00E5FF.toInt(), 18),
        Style(ISLAMIC_ARCH, "قوس إسلامي", true,
            0xFF06231F.toInt(), 0xFF0B332C.toInt(), 0xFFF3E9C8.toInt(),
            0xFFA8C3B8.toInt(), 0xFF17473C.toInt(), 0xFFC98F3D.toInt(),
            0xFF0E7C6B.toInt(), 64),
        Style(CLEAN_ANALYTICS, "تحليلات نظيفة", false,
            0xFFFFFFFF.toInt(), 0xFFF7F7F7.toInt(), 0xFF111111.toInt(),
            0xFF6B6B6B.toInt(), 0xFFE5E5E5.toInt(), 0xFF111111.toInt(),
            0xFF111111.toInt(), 8)
    )

    fun byKey(key: String): Style = ALL.firstOrNull { it.key == key } ?: ALL[0]
}

/** Mini preview thumbnail for a style: gradient bg, ring, bars. */
class StylePreviewView(context: Context, private val style: AppearanceStyle.Style) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(Ui.dp(context, 92), widthMeasureSpec),
            resolveSize(Ui.dp(context, 120), heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        val r = Ui.dp(context, 14).toFloat()
        // Background with soft glow
        paint.shader = android.graphics.LinearGradient(
            0f, 0f, w, h,
            intArrayOf(style.paper, Ui.lighten(style.paper, if (style.dark) 0.10f else 0.0f)),
            null, android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(RectF(0f, 0f, w, h), r, r, paint)
        paint.shader = android.graphics.RadialGradient(
            w * 0.85f, h * 0.1f, w * 0.8f,
            intArrayOf(
                Color.argb(90, Color.red(style.accent), Color.green(style.accent), Color.blue(style.accent)),
                Color.TRANSPARENT
            ), null, android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(RectF(0f, 0f, w, h), r, r, paint)
        paint.shader = null
        // Ring
        val cx = w / 2; val cy = h * 0.38f; val radius = w * 0.27f
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = Ui.dp(context, 6).toFloat()
        paint.color = style.line
        canvas.drawCircle(cx, cy, radius, paint)
        paint.color = style.accent
        canvas.drawArc(RectF(cx - radius, cy - radius, cx + radius, cy + radius),
            -90f, 250f, false, paint)
        paint.style = Paint.Style.FILL
        paint.color = style.ink
        canvas.drawCircle(cx, cy, Ui.dp(context, 3).toFloat(), paint)
        // Segmented cards
        val segY = h * 0.68f
        for (i in 0 until 3) {
            val x = w * 0.12f + i * w * 0.27f
            paint.color = if (i == 1) Color.WHITE else style.card
            canvas.drawRoundRect(
                RectF(x, segY, x + w * 0.22f, segY + h * 0.13f),
                Ui.dp(context, 6).toFloat(), Ui.dp(context, 6).toFloat(), paint
            )
            if (i == 1) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = Ui.dp(context, 2).toFloat()
                paint.color = 0xFFE53935.toInt()
                val ccx = x + w * 0.11f; val ccy = segY + h * 0.065f
                canvas.drawCircle(ccx, ccy, Ui.dp(context, 6).toFloat(), paint)
                canvas.drawLine(ccx - Ui.dp(context, 4), ccy + Ui.dp(context, 4),
                    ccx + Ui.dp(context, 4), ccy - Ui.dp(context, 4), paint)
                paint.style = Paint.Style.FILL
            }
        }
        // Mini bars
        val heights = listOf(0.05f, 0.09f, 0.07f, 0.11f)
        heights.forEachIndexed { i, bh ->
            val x = w * 0.16f + i * w * 0.19f
            paint.color = style.accent
            canvas.drawRoundRect(
                RectF(x, h * 0.96f - h * bh, x + w * 0.11f, h * 0.96f),
                Ui.dp(context, 3).toFloat(), Ui.dp(context, 3).toFloat(), paint
            )
        }
    }
}
