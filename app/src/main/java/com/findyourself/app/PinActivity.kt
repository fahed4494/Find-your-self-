package com.findyourself.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Optional PIN gate shown before MainActivity when a PIN is set. */
class PinActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RefreshRate.requestHighest(this)
        val store = Store(this)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(40), dp(40), dp(40), dp(40))
            setBackgroundColor(0xFF111111.toInt())
        }
        column.addView(TextView(this).apply {
            text = "🔒"
            textSize = 44f
            gravity = Gravity.CENTER
        })
        column.addView(TextView(this).apply {
            text = L10n.tr(this@PinActivity, "أدخل الرمز")
            textSize = 20f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(20))
        })
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            gravity = Gravity.CENTER
            hint = "••••"
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF888888.toInt())
        }
        column.addView(input)
        column.addView(Button(this).apply {
            text = L10n.tr(this@PinActivity, "فتح")
            setOnClickListener {
                if (store.verifyPin(input.text.toString())) {
                    startActivity(
                        Intent(this@PinActivity, MainActivity::class.java)
                            .putExtra(MainActivity.EXTRA_UNLOCKED, true)
                    )
                    finish()
                } else {
                    input.text.clear()
                    L10n.toast(this@PinActivity, "رمز غير صحيح", Toast.LENGTH_SHORT)
                }
            }
        })
        column.layoutDirection = if (L10n.isRtl(this)) android.view.View.LAYOUT_DIRECTION_RTL else android.view.View.LAYOUT_DIRECTION_LTR
        setContentView(column)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
