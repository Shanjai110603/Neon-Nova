package org.nextgen.launcher

import android.app.Application
import android.os.Looper
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.nextgen.launcher.features.gestures.GestureRecognizer
import org.nextgen.launcher.features.gestures.GestureType
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class GestureRecognizerTest {

    private val seen = mutableListOf<GestureType>()
    private var tripleAssigned = false
    private val recognizer = GestureRecognizer(RuntimeEnvironment.getApplication(), { tripleAssigned }) { seen += it }
    private val secondFinger = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT

    private fun send(action: Int, time: Long, down: Long, vararg points: Pair<Float, Float>, emptySpace: Boolean = true) {
        val properties = Array(points.size) { PointerProperties().apply { id = it } }
        val coords = Array(points.size) { PointerCoords().apply { x = points[it].first; y = points[it].second; pressure = 1f } }
        val event = MotionEvent.obtain(down, time, action, points.size, properties, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
        recognizer.onTouchEvent(event, emptySpace)
        event.recycle()
    }

    private fun tap(at: Long, emptySpace: Boolean = true) {
        send(MotionEvent.ACTION_DOWN, at, at, 100f to 100f, emptySpace = emptySpace)
        send(MotionEvent.ACTION_UP, at + 20, at, 100f to 100f, emptySpace = emptySpace)
    }

    @Test
    fun twoFingerSwipeIsNotMistakenForOneFinger() {
        send(MotionEvent.ACTION_DOWN, 0, 0, 100f to 100f)
        send(MotionEvent.ACTION_POINTER_DOWN or secondFinger, 10, 0, 100f to 100f, 300f to 100f)
        send(MotionEvent.ACTION_MOVE, 60, 0, 100f to 600f, 300f to 600f)
        send(MotionEvent.ACTION_POINTER_UP or secondFinger, 80, 0, 100f to 600f, 300f to 600f)
        send(MotionEvent.ACTION_UP, 90, 0, 100f to 600f)
        assertEquals(listOf(GestureType.TWO_FINGER_SWIPE_DOWN), seen)
    }

    @Test
    fun doubleTapIsImmediateUnlessTripleTapIsUsed() {
        tap(1000)
        tap(1100)
        assertEquals(listOf(GestureType.DOUBLE_TAP), seen)

        seen.clear()
        tripleAssigned = true
        tap(5000)
        tap(5100)
        assertEquals(emptyList<GestureType>(), seen)
        tap(5200)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertEquals(listOf(GestureType.TRIPLE_TAP), seen)
    }

    @Test
    fun tapsOnIconsAreNotGestures() {
        tap(1000, emptySpace = false)
        tap(1100, emptySpace = false)
        assertEquals(emptyList<GestureType>(), seen)
    }
}
