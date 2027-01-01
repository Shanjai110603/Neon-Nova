package org.nextgen.launcher.features.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.MotionEvent
import android.view.View

/**
 * Custom AppWidgetHostView preventing native widgets from swallowing launcher drag gestures.
 */
class LauncherAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    private var downX = 0f
    private var downY = 0f
    private var longClickDispatched = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                longClickDispatched = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = Math.abs(ev.x - downX)
                val dy = Math.abs(ev.y - downY)
                if (dx > 40 || dy > 40) {
                    // Let parent handle horizontal/vertical paging
                    return false
                }
            }
        }
        return super.onInterceptTouchEvent(ev)
    }
}

/**
 * Dedicated AppWidgetHost managing native Android widget lifecycles.
 */
class LauncherAppWidgetHost(
    context: Context,
    hostId: Int = HOST_ID
) : AppWidgetHost(context, hostId) {

    companion object {
        const val HOST_ID = 2048
    }

    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?
    ): AppWidgetHostView {
        return LauncherAppWidgetHostView(context)
    }
}
