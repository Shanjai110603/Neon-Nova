package org.nextgen.launcher.features.gestures

import android.content.Context
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import kotlin.math.abs

/**
 * High-precision gesture recognizer detecting single, double, triple taps,
 * directional swipes, two-finger gestures, and pinch in/out.
 */
class GestureRecognizer(
    context: Context,
    private val onGestureDetected: (GestureType) -> Unit
) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val doubleTapTimeout = ViewConfiguration.getDoubleTapTimeout().toLong()

    private var startX = 0f
    private var startY = 0f
    private var isTracking = false
    private var pointerCount = 1

    private var tapCount = 0
    private var lastTapTime = 0L

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val factor = detector.scaleFactor
            if (factor > 1.25f) {
                onGestureDetected(GestureType.PINCH_OUT)
                return true
            } else if (factor < 0.75f) {
                onGestureDetected(GestureType.PINCH_IN)
                return true
            }
            return false
        }
    })

    fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        pointerCount = event.pointerCount

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                isTracking = true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount == 2) {
                    startX = (event.getX(0) + event.getX(1)) / 2f
                    startY = (event.getY(0) + event.getY(1)) / 2f
                }
            }

            MotionEvent.ACTION_UP -> {
                if (isTracking) {
                    val deltaX = event.x - startX
                    val deltaY = event.y - startY
                    val distance = Math.hypot(deltaX.toDouble(), deltaY.toDouble()).toFloat()

                    if (distance > touchSlop * 2) {
                        // Swipe recognized
                        if (abs(deltaY) > abs(deltaX)) {
                            if (deltaY < 0) {
                                if (pointerCount >= 2) onGestureDetected(GestureType.TWO_FINGER_SWIPE_UP)
                                else onGestureDetected(GestureType.SWIPE_UP)
                            } else {
                                if (pointerCount >= 2) onGestureDetected(GestureType.TWO_FINGER_SWIPE_DOWN)
                                else onGestureDetected(GestureType.SWIPE_DOWN)
                            }
                        } else {
                            if (deltaX < 0) onGestureDetected(GestureType.SWIPE_LEFT)
                            else onGestureDetected(GestureType.SWIPE_RIGHT)
                        }
                        tapCount = 0
                    } else {
                        // Tap evaluation
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < doubleTapTimeout) {
                            tapCount++
                        } else {
                            tapCount = 1
                        }
                        lastTapTime = now

                        when (tapCount) {
                            2 -> onGestureDetected(GestureType.DOUBLE_TAP)
                            3 -> {
                                onGestureDetected(GestureType.TRIPLE_TAP)
                                tapCount = 0
                            }
                        }
                    }
                    isTracking = false
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                isTracking = false
                tapCount = 0
            }
        }
        return true
    }
}
