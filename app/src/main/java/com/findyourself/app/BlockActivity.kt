package com.findyourself.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.sin
import kotlin.random.Random

/**
 * Block screen: an Islamic paradise-inspired scene (arches, garden,
 * river, light) drawn on-device, with an encouraging message.
 * The artwork is symbolic — it does not claim to depict Paradise itself.
 */
class BlockActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RefreshRate.requestHighest(this)

        val root = FrameLayout(this)
        val store = Store(this)
        val image = android.widget.ImageView(this).apply {
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
        }
        val customFile = java.io.File(filesDir, "block_custom.img")
        val loaded = try {
            when (store.blockImage) {
                "dawn" -> image.setImageResource(R.drawable.block_dawn)
                "night" -> image.setImageResource(R.drawable.block_night)
                "white_gold" -> image.setImageResource(R.drawable.block_white_gold)
                "custom" -> if (customFile.exists()) {
                    image.setImageBitmap(android.graphics.BitmapFactory.decodeFile(customFile.path))
                } else image.setImageResource(R.drawable.block_emerald)
                else -> image.setImageResource(R.drawable.block_emerald)
            }
            image.drawable != null
        } catch (_: Exception) { false }
        if (loaded) {
            root.addView(image, FrameLayout.LayoutParams(-1, -1))
            // Dark gradient overlay so the message stays readable on any image.
            val overlay = View(this).apply {
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0x66000000, 0x33000000, 0xB3000000.toInt())
                )
            }
            root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        } else {
            root.addView(ParadiseView(this), FrameLayout.LayoutParams(-1, -1))
        }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(32), dp(64), dp(32), dp(40))
        }
        column.addView(TextView(this).apply {
            text = L10n.tr(this@BlockActivity, "توقّف لحظة")
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        column.addView(TextView(this).apply {
            text = L10n.tr(this@BlockActivity, "هذه اللحظة عابرة، وأنت تستطيع تخطيها.\nلا شيء يستحق أن تدمر نفسك من أجله.")
            textSize = 19f
            setTextColor(0xFFF3E9C8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(36))
            setLineSpacing(0f, 1.35f)
        })
        if (store.whyIStarted.isNotBlank()) {
            column.addView(TextView(this).apply {
                text = L10n.tr(this@BlockActivity, "تذكّر:") + " " + store.whyIStarted
                textSize = 16f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(12), 0, dp(12), dp(28))
                setShadowLayer(6f, 0f, 2f, Color.BLACK)
            })
        }
        column.addView(Button(this).apply {
            text = L10n.tr(this@BlockActivity, "ابدأ مهمة الآن")
            setOnClickListener {
                startActivity(
                    Intent(this@BlockActivity, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_OPEN_TASKS, true)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
                finish()
            }
        })
        column.addView(Button(this).apply {
            text = L10n.tr(this@BlockActivity, "العودة للرئيسية")
            setOnClickListener {
                val home = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(home)
                finish()
            }
        })
        root.addView(
            column,
            FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)
        )
        root.layoutDirection = if (L10n.isRtl(this)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        setContentView(root)
    }

    override fun onBackPressed() {
        // Back goes home rather than back into the blocked content.
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /** Animated, vsync-driven scene; frame rate follows the display. */
    private class ParadiseView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val startNs = System.nanoTime()
        private val stars = List(90) {
            Triple(Random.nextFloat(), Random.nextFloat() * 0.45f, Random.nextFloat())
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val t = (System.nanoTime() - startNs) / 1_000_000_000f

            // Sky: deep teal night to warm dawn.
            paint.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(0xFF06231F.toInt(), 0xFF0B4A42.toInt(), 0xFFC98F3D.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            // Stars with gentle twinkle.
            for ((sx, sy, phase) in stars) {
                val alpha = (120 + 100 * sin(t * 1.6f + phase * 6.28f)).toInt().coerceIn(30, 230)
                paint.color = Color.argb(alpha, 255, 244, 200)
                canvas.drawCircle(sx * w, sy * h, 2.2f, paint)
            }

            // Sun / light disc.
            paint.color = 0xFFF5D67B.toInt()
            canvas.drawCircle(w / 2f, h * 0.34f, w * 0.11f, paint)
            paint.color = Color.argb(60, 245, 214, 123)
            canvas.drawCircle(w / 2f, h * 0.34f, w * 0.17f, paint)

            // Garden hills.
            paint.color = 0xFF0E5C46.toInt()
            canvas.drawPath(hill(w, h, 0.78f, 0.05f), paint)
            paint.color = 0xFF083D2E.toInt()
            canvas.drawPath(hill(w, h, 0.86f, 0.04f), paint)

            // River of light.
            paint.color = Color.argb(200, 120, 220, 205)
            val river = Path().apply {
                moveTo(w * 0.44f, h)
                quadTo(w * 0.52f, h * 0.86f, w * 0.485f, h * 0.72f)
                lineTo(w * 0.515f, h * 0.72f)
                quadTo(w * 0.56f, h * 0.86f, w * 0.60f, h)
                close()
            }
            canvas.drawPath(river, paint)

            // Arches silhouette.
            paint.color = 0xFF04150F.toInt()
            val archW = w / 5f
            for (i in 0 until 5) {
                val x = i * archW
                val top = h * 0.60f
                val path = Path().apply {
                    moveTo(x, h)
                    lineTo(x, top + archW * 0.5f)
                    quadTo(x + archW / 2f, top - archW * 0.35f, x + archW, top + archW * 0.5f)
                    lineTo(x + archW, h)
                    lineTo(x + archW * 0.82f, h)
                    lineTo(x + archW * 0.82f, top + archW * 0.55f)
                    quadTo(
                        x + archW / 2f, top + archW * 0.05f,
                        x + archW * 0.18f, top + archW * 0.55f
                    )
                    lineTo(x + archW * 0.18f, h)
                    close()
                }
                canvas.drawPath(path, paint)
            }

            // Continuous vsync-paced redraw for the twinkle; the display
            // refresh rate (60/90/120Hz+) governs the actual frame rate.
            postInvalidateOnAnimation()
        }

        private fun hill(w: Float, h: Float, base: Float, amp: Float): Path =
            Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * base)
                quadTo(w * 0.3f, h * (base - amp), w * 0.55f, h * base)
                quadTo(w * 0.8f, h * (base + amp), w, h * (base - amp * 0.5f))
                lineTo(w, h)
                close()
            }
    }

    companion object {
        const val EXTRA_REASON = "reason"
    }
}
