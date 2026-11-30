package dev.elay.liveisland

import android.app.Activity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

/** Tiny helpers for code-built screens (no XML layouts, no AppCompat). */

fun Activity.dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

fun Activity.button(text: String, onClick: (View) -> Unit): Button = Button(this).apply {
    this.text = text
    isAllCaps = false
    setOnClickListener(onClick)
}

fun Activity.text(value: CharSequence, sizeSp: Float? = null): TextView = TextView(this).apply {
    text = value
    sizeSp?.let { textSize = it }
}

/** A padded vertical column inside a scroll view that keeps clear of the system bars (edge-to-edge). */
fun Activity.setScrollingColumn(build: LinearLayout.() -> Unit): LinearLayout {
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = dp(20)
        setPadding(pad, pad, pad, pad)
        build()
    }
    val scroll = ScrollView(this).apply {
        addView(col)
        setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
    }
    setContentView(scroll)
    return col
}
