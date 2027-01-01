package org.nextgen.launcher.features.gestures

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Recognises taps, vertical swipes (one or two fingers) and pinches on the home screen.
 *
 * @param waitForTripleTap when false, a double tap is reported immediately instead of waiting to see
 * whether a third tap follows.
 */
class GestureRecognizer(
    context: Context,
    private val waitForTripleTap: () -> Boolean = { false },
    private val onGestureDetected: (GestureType) -> Unit
) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val minSwipe = 48 * context.resources.displayMetrics.density
    private val tapTimeout = ViewConfiguration.getDoubleTapTimeout().toLong()
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout()
    private val handler = Handler(Looper.getMainLooper())

    private var startX = 0f
    private var startY = 0f
    private var isTracking = false
    private var tapsAllowed = true
    private var moved = false
    private var maxPointers = 1
    private var pinchRatio = 1f

    private var tapCount = 0
    private var lastTapTime = 0L

    private val reportDoubleTap = Runnable {
        tapCount = 0
        onGestureDetected(GestureType.DOUBLE_TAP)
    }

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            pinchRatio *= detector.scaleFactor
            return true
        }
    })

    /** @param onEmptySpace whether this gesture began on empty space; taps on icons are not gestures. */
    fun onTouchEvent(event: MotionEvent, onEmptySpace: Boolean = true) {
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                isTracking = true
                tapsAllowed = onEmptySpace
                moved = false
                maxPointers = 1
                pinchRatio = 1f
            }

            MotionEvent.ACTION_POINTER_DOWN -> maxPointers = maxOf(maxPointers, event.pointerCount)

            MotionEvent.ACTION_MOVE ->
                if (hypot(event.x - startX, event.y - startY) > touchSlop) moved = true

            MotionEvent.ACTION_UP -> if (isTracking) {
                isTracking = false
                finish(event)
            }

            MotionEvent.ACTION_CANCEL -> cancel()
        }
    }

    fun cancel() {
        isTracking = false
        tapCount = 0
        handler.removeCallbacks(reportDoubleTap)
    }

    private fun finish(event: MotionEvent) {
        val dx = event.x - startX
        val dy = event.y - startY
        when {
            maxPointers >= 2 && pinchRatio < 0.75f -> report(GestureType.PINCH_IN)
            maxPointers >= 2 && pinchRatio > 1.35f -> report(GestureType.PINCH_OUT)
            abs(dy) > minSwipe && abs(dy) > abs(dx) * 1.2f -> report(
                when {
                    maxPointers >= 2 && dy < 0 -> GestureType.TWO_FINGER_SWIPE_UP
                    maxPointers >= 2 -> GestureType.TWO_FINGER_SWIPE_DOWN
                    dy < 0 -> GestureType.SWIPE_UP
                    else -> GestureType.SWIPE_DOWN
                }
            )
            !moved && maxPointers == 1 && tapsAllowed && event.eventTime - event.downTime < longPressTimeout -> onTap(event.eventTime)
            else -> tapCount = 0
        }
    }

    private fun report(type: GestureType) {
        tapCount = 0
        onGestureDetected(type)
    }

    private fun onTap(time: Long) {
        tapCount = if (time - lastTapTime < tapTimeout) tapCount + 1 else 1
        lastTapTime = time
        when (tapCount) {
            2 -> if (waitForTripleTap()) handler.postDelayed(reportDoubleTap, tapTimeout) else report(GestureType.DOUBLE_TAP)
            3 -> {
                handler.removeCallbacks(reportDoubleTap)
                report(GestureType.TRIPLE_TAP)
            }
        }
    }
}
