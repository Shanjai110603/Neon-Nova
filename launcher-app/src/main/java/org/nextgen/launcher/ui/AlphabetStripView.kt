package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/** Vertical strip of initial letters; touching or dragging along it jumps to that letter. */
class AlphabetStripView(context: Context, private val onLetter: (Char) -> Unit) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var current: Char? = null

    var letters: List<Char> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    init {
        // Screen readers scroll the list itself, which is easier than hitting single letters.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setTextColor(color: Int) {
        paint.color = color
        invalidate()
    }

    private val step: Float get() = minOf(height.toFloat() / letters.size.coerceAtLeast(1), dp(22).toFloat())
    private val start: Float get() = (height - step * letters.size) / 2f

    override fun onDraw(canvas: Canvas) {
        paint.textSize = (step * 0.7f).coerceAtMost(dp(12).toFloat())
        letters.forEachIndexed { i, letter ->
            canvas.drawText(letter.toString(), width / 2f, start + step * (i + 0.5f) + paint.textSize * 0.35f, paint)
        }
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (letters.isEmpty()) return false
                parent.requestDisallowInterceptTouchEvent(true)
                val letter = letters[((event.y - start) / step).toInt().coerceIn(letters.indices)]
                if (letter != current) {
                    current = letter
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onLetter(letter)
                }
            }
            else -> current = null
        }
        return true
    }
}
