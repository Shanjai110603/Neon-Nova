package org.nextgen.launcher.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews
import org.nextgen.launcher.R

/** Android keeps the time up to date itself, so these widgets never wake the phone. Tapping opens the alarms. */
abstract class TextClockWidget(private val layout: Int) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, layout)
        val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, alarms, PendingIntent.FLAG_IMMUTABLE))
        for (id in ids) manager.updateAppWidget(id, views)
    }
}

class ClockWidget : TextClockWidget(R.layout.widget_clock)
class ClockDateWidget : TextClockWidget(R.layout.widget_clock_date)
class DateWidget : TextClockWidget(R.layout.widget_date)
