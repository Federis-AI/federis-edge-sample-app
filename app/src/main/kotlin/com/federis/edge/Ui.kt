package com.federis.edge.sample

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Shared visual style for every screen: cards, labels, buttons and status pills. */
class Ui(private val context: Context) {
    val ink = Color.rgb(23, 60, 103)
    val muted = Color.rgb(83, 101, 119)
    val accent = Color.rgb(0, 119, 103)
    val paper = Color.rgb(244, 247, 250)
    val soft = Color.rgb(231, 240, 246)

    fun dp(value: Int) = (value * context.resources.displayMetrics.density).toInt()
    fun shape(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius.toInt()).toFloat() }

    fun card(parent: LinearLayout): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(18)); background = shape(Color.WHITE, 16f)
        elevation = dp(1).toFloat(); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        parent.addView(this)
    }

    fun label(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = value; textSize = size; setTextColor(color); setLineSpacing(dp(3).toFloat(), 1f)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(3), 0, dp(7))
    }

    fun button(title: String, enabled: Boolean, secondary: Boolean = false, operation: () -> Unit): Button = Button(context).apply {
        text = title; isAllCaps = false; textSize = 13f; minHeight = dp(46); setPadding(dp(12), 0, dp(12), 0)
        background = shape(if (secondary) soft else ink, 10f)
        setTextColor(if (secondary) ink else Color.WHITE); isEnabled = enabled; alpha = if (enabled) 1f else 0.5f
        layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) }
        setOnClickListener { operation() }
    }

    /** Places views side by side with equal width. */
    fun row(parent: LinearLayout, vararg views: View) {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        views.forEachIndexed { index, view ->
            row.addView(view, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                topMargin = dp(10); if (index > 0) marginStart = dp(8)
            })
        }
        parent.addView(row)
    }

    /** Segmented choice: options in one light row, the selected one highlighted. */
    fun segmented(parent: LinearLayout, options: List<String>, selected: Int, enabled: Boolean, select: (Int) -> Unit) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; background = shape(soft, 12f); setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        options.forEachIndexed { index, title ->
            val active = index == selected
            row.addView(Button(context).apply {
                text = title; isAllCaps = false; textSize = 13f; minHeight = 0; minimumHeight = 0; stateListAnimator = null
                background = shape(if (active) ink else Color.TRANSPARENT, 9f)
                setTextColor(if (active) Color.WHITE else ink); setTypeface(typeface, if (active) Typeface.BOLD else Typeface.NORMAL)
                isSelected = active; isEnabled = enabled; alpha = if (enabled || active) 1f else 0.5f
                setOnClickListener { if (!active) select(index) }
            }, LinearLayout.LayoutParams(0, dp(40), 1f))
        }
        parent.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
    }

    /** Small coloured status label, such as a recommendation tier. */
    fun pill(value: String, background: Int, foreground: Int) = TextView(context).apply {
        text = value; textSize = 12f; setTextColor(foreground); setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(10), dp(4), dp(10), dp(4)); this.background = shape(background, 12f)
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4); bottomMargin = dp(6) }
    }

    fun divider(parent: LinearLayout) = parent.addView(View(context).apply { setBackgroundColor(soft) },
        LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(14); bottomMargin = dp(10) })
}
