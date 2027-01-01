package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** Dots showing the current page. */
class PageIndicatorView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { setShadowLayer(4f, 0f, 1f, 0x66000000) }
    private var count = 1
    private var current = 0

    fun show(count: Int, current: Int) {
        this.count = count
        this.current = current
        contentDescription = "Page ${current + 1} of $count"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (count <= 1) return
        val gap = dp(14).toFloat()
        var x = width / 2f - gap * (count - 1) / 2f
        for (i in 0 until count) {
            paint.color = if (i == current) Color.WHITE else 0x80FFFFFF.toInt()
            canvas.drawCircle(x, height / 2f, dp(if (i == current) 4 else 3).toFloat(), paint)
            x += gap
        }
    }
}
