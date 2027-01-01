package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Frame with a right and a bottom handle for resizing a widget. Touching elsewhere finishes.
 */
class WidgetResizeView(context: Context) : View(context) {

    private enum class Handle { NONE, RIGHT, BOTTOM }

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2).toFloat()
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frame = RectF()
    private var cellW = 1
    private var cellH = 1
    private var spanX = 1
    private var spanY = 1
    private var active = Handle.NONE
    private var commit: (Int, Int) -> Boolean = { _, _ -> false }

    val isShowing: Boolean get() = visibility == VISIBLE

    init {
        visibility = GONE
        contentDescription = "Drag a handle to resize the widget. Touch elsewhere to finish."
    }

    /** @param onCommit applies new spans and returns false when they do not fit. */
    fun show(bounds: RectF, spanX: Int, spanY: Int, cellW: Int, cellH: Int, color: Int, onCommit: (Int, Int) -> Boolean) {
        frame.set(bounds)
        this.spanX = spanX
        this.spanY = spanY
        this.cellW = cellW
        this.cellH = cellH
        commit = onCommit
        stroke.color = color
        fill.color = color
        visibility = VISIBLE
        invalidate()
    }

    fun dismiss() {
        visibility = GONE
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRoundRect(frame, dp(16).toFloat(), dp(16).toFloat(), stroke)
        canvas.drawCircle(frame.right, frame.centerY(), dp(8).toFloat(), fill)
        canvas.drawCircle(frame.centerX(), frame.bottom, dp(8).toFloat(), fill)
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val reach = dp(32)
                active = when {
                    abs(event.x - frame.right) < reach && event.y in frame.top..frame.bottom -> Handle.RIGHT
                    abs(event.y - frame.bottom) < reach && event.x in frame.left..frame.right -> Handle.BOTTOM
                    else -> Handle.NONE
                }
                if (active == Handle.NONE) dismiss()
            }
            MotionEvent.ACTION_MOVE -> {
                if (active == Handle.RIGHT) frame.right = event.x.coerceAtLeast(frame.left + cellW)
                if (active == Handle.BOTTOM) frame.bottom = event.y.coerceAtLeast(frame.top + cellH)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val w = (frame.width() / cellW).roundToInt().coerceAtLeast(1)
                val h = (frame.height() / cellH).roundToInt().coerceAtLeast(1)
                if (event.actionMasked == MotionEvent.ACTION_UP && (w != spanX || h != spanY) && commit(w, h)) {
                    spanX = w
                    spanY = h
                }
                frame.right = frame.left + spanX * cellW
                frame.bottom = frame.top + spanY * cellH
                active = Handle.NONE
                invalidate()
            }
        }
        return true
    }
}
