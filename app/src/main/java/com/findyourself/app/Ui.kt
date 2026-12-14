package com.findyourself.app

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Polished programmatic UI kit (no external UI library is available in
 * the offline toolchain, so these are equivalent custom components):
 * black/white themes, gradient buttons with ripple + press animation,
 * elevated cards, chips. Colors are applied via [applyTheme] before
 * each render so every screen adapts instantly.
 */
object Ui {
    var INK: Int = 0xFF111111.toInt()
    var PAPER: Int = 0xFFFAFAF7.toInt()
    var MUTED: Int = 0xFF6B6B66.toInt()
    var CARD: Int = 0xFFFFFFFF.toInt()
    var LINE: Int = 0xFFE4E4DC.toInt()
    var dark: Boolean = false

    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    var style: AppearanceStyle.Style = AppearanceStyle.ALL[0]

    /**
     * [mode] black/white/system picks the base brightness family;
     * [styleKey] picks the appearance style palette. The style's own
     * dark/light nature wins for its palette so previews match reality,
     * while mode remains the user's black/white preference for the
     * default emerald-glass family.
     */
    fun applyTheme(context: Context, mode: String, styleKey: String = AppearanceStyle.EMERALD_GLASS) {
        style = AppearanceStyle.byKey(styleKey)
        val systemDark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        dark = when {
            styleKey == AppearanceStyle.EMERALD_GLASS && mode == THEME_LIGHT -> false
            styleKey == AppearanceStyle.EMERALD_GLASS && mode == THEME_SYSTEM -> systemDark
            else -> style.dark
        }
        if (styleKey == AppearanceStyle.EMERALD_GLASS && !dark) {
            // White variant of the default emerald-glass style
            INK = 0xFF10201A.toInt(); PAPER = 0xFFF4F8F5.toInt()
            MUTED = 0xFF5F7A6C.toInt(); CARD = 0xFFFFFFFF.toInt()
            LINE = 0xFFD8E6DD.toInt()
        } else {
            INK = style.ink; PAPER = style.paper
            MUTED = style.muted; CARD = style.card
            LINE = style.line
        }
    }

    fun dp(context: Context, v: Int): Int =
        (v * context.resources.displayMetrics.density).toInt()

    fun lighten(color: Int, factor: Float): Int {
        val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
        return Color.rgb(
            (r + (255 - r) * factor).toInt().coerceIn(0, 255),
            (g + (255 - g) * factor).toInt().coerceIn(0, 255),
            (b + (255 - b) * factor).toInt().coerceIn(0, 255)
        )
    }

    fun darken(color: Int, factor: Float): Int = Color.rgb(
        (Color.red(color) * (1 - factor)).toInt().coerceIn(0, 255),
        (Color.green(color) * (1 - factor)).toInt().coerceIn(0, 255),
        (Color.blue(color) * (1 - factor)).toInt().coerceIn(0, 255)
    )

    fun rounded(fill: Int, radiusDp: Int, context: Context, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(fill)
            if (stroke != null) setStroke(dp(context, 1), stroke)
        }

    fun gradient(accent: Int, radiusDp: Int, context: Context): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(lighten(accent, 0.18f), accent, darken(accent, 0.15f))
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
        }

    private fun ripple(content: GradientDrawable, rippleColor: Int): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf(rippleColor), content, null)

    private fun pressable(view: View, onClick: () -> Unit) {
        view.setOnClickListener {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(70).withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
            }.start()
            onClick()
        }
    }

    fun card(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        // Glass-like depth: slightly translucent surface, hairline border,
        // soft elevation over the ambient background.
        val glass = Color.argb(if (dark) 225 else 242,
            Color.red(CARD), Color.green(CARD), Color.blue(CARD))
        background = rounded(glass, 22, context, LINE)
        setPadding(dp(context, 18), dp(context, 16), dp(context, 18), dp(context, 16))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(context, 14)
        }
        elevation = dp(context, 5).toFloat()
    }

    fun title(context: Context, text: String, size: Float = 16.5f): TextView =
        TextView(context).apply {
            this.text = text
            textSize = size
            setTextColor(INK)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(context, 8))
        }

    fun body(context: Context, text: String, size: Float = 13.5f, color: Int = INK): TextView =
        TextView(context).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            setLineSpacing(0f, 1.35f)
            setPadding(0, 0, 0, dp(context, 8))
        }

    fun primaryButton(context: Context, text: String, accent: Int, onClick: () -> Unit): Button =
        Button(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            background = ripple(gradient(accent, 18, context), 0x55FFFFFF)
            elevation = dp(context, 4).toFloat()
            setPadding(dp(context, 14), dp(context, 11), dp(context, 14), dp(context, 11))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(context, 6)
                bottomMargin = dp(context, 6)
            }
            pressable(this, onClick)
        }

    fun ghostButton(context: Context, text: String, onClick: () -> Unit): Button =
        Button(context).apply {
            this.text = text
            setTextColor(INK)
            textSize = 13.5f
            isAllCaps = false
            background = ripple(rounded(CARD, 18, context, LINE), 0x33888888)
            setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(context, 6)
                bottomMargin = dp(context, 6)
            }
            pressable(this, onClick)
        }

    fun chip(context: Context, text: String, selected: Boolean, accent: Int, onClick: () -> Unit): Button =
        Button(context).apply {
            this.text = text
            textSize = 12.5f
            isAllCaps = false
            setTextColor(if (selected) Color.WHITE else INK)
            background = ripple(
                if (selected) gradient(accent, 999, context) else rounded(CARD, 999, context, LINE),
                0x33888888
            )
            setPadding(dp(context, 16), dp(context, 8), dp(context, 16), dp(context, 8))
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                marginEnd = dp(context, 8)
                bottomMargin = dp(context, 8)
            }
            pressable(this, onClick)
        }

    fun row(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun spacer(context: Context, heightDp: Int): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(-1, dp(context, heightDp))
    }
}
