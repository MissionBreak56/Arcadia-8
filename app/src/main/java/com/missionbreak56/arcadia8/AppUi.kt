package com.missionbreak56.arcadia8

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Shared styling for secondary screens and remote-friendly actions. */
object AppUi {
    val TEXT = 0xffffffff.toInt()
    val MUTED = 0xffc4cbd5.toInt()
    val ACCENT = 0xffbfb3f2.toInt()

    fun dp(context: Context, value: Int) = (value * context.resources.displayMetrics.density + 0.5f).toInt()

    fun font(context: Context): Typeface = context.resources.getFont(R.font.outfit)

    fun typography(view: TextView, weight: Int) {
        view.typeface = font(view.context)
        view.fontVariationSettings = "'wght' " + weight
    }

    fun text(context: Context, value: String, size: Int, color: Int = TEXT): TextView =
        TextView(context).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            typography(this, if (size >= 24) 600 else 400)
        }

    fun button(button: Button) {
        button.isAllCaps = false
        typography(button, 500)
        button.textSize = 16f
        button.backgroundTintList = null
        button.setBackgroundResource(R.drawable.ui_action_bg)
        button.setTextColor(button.context.getColorStateList(R.color.ui_action_text))
        button.stateListAnimator = null
        button.minHeight = dp(button.context, 46)
        button.setPadding(dp(button.context, 16), 0, dp(button.context, 16), 0)
        button.isFocusable = true
    }

    fun header(context: Context, title: String, back: () -> Unit): LinearLayout =
        LinearLayout(context).apply {
            tag = "page-header"
            gravity = Gravity.CENTER_VERTICAL
            addView(text(context, title, 28), LinearLayout.LayoutParams(0, -2, 1f))
            addView(Button(context).apply {
                text = "Voltar"
                button(this)
                setOnClickListener { back() }
            })
        }

    fun page(context: Context, horizontal: Int = 32, vertical: Int = 16): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.screen_bg)
            setPadding(dp(context, horizontal), dp(context, vertical), dp(context, horizontal), dp(context, vertical))
        }
}
