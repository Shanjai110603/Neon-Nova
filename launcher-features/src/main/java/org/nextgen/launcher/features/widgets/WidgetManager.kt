package org.nextgen.launcher.features.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem
import kotlin.math.ceil

/**
 * Android native AppWidgetHost coordinator managing widget discovery, sizing,
 * allocation, and cell span calculation.
 */
class WidgetManager(
    private val context: Context,
    val appWidgetHost: LauncherAppWidgetHost = LauncherAppWidgetHost(context)
) {
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)

    fun startListening() {
        try {
            appWidgetHost.startListening()
        } catch (_: Exception) {}
    }

    fun stopListening() {
        try {
            appWidgetHost.stopListening()
        } catch (_: Exception) {}
    }

    fun allocateAppWidgetId(): Int {
        return appWidgetHost.allocateAppWidgetId()
    }

    fun deleteWidget(appWidgetId: Int) {
        try {
            appWidgetHost.deleteAppWidgetId(appWidgetId)
        } catch (_: Exception) {}
    }

    fun getAllInstalledWidgetProviders(): List<AppWidgetProviderInfo> {
        return appWidgetManager.installedProviders ?: emptyList()
    }

    /**
     * Converts raw widget minWidth/minHeight (in dp) into workspace grid cell span (spanX, spanY).
     */
    fun calculateCellSpan(
        minWidthDp: Int,
        minHeightDp: Int,
        cellWidthDp: Int = 72,
        cellHeightDp: Int = 88
    ): Pair<Int, Int> {
        val spanX = ceil(minWidthDp.toFloat() / cellWidthDp).toInt().coerceIn(1, 5)
        val spanY = ceil(minHeightDp.toFloat() / cellHeightDp).toInt().coerceIn(1, 6)
        return Pair(spanX, spanY)
    }

    fun createWidgetModel(
        pageIndex: Int,
        cellX: Int,
        cellY: Int,
        appWidgetId: Int,
        info: AppWidgetProviderInfo
    ): WorkspaceItem.Widget {
        val (spanX, spanY) = calculateCellSpan(info.minWidth, info.minHeight)
        return WorkspaceItem.Widget(
            id = "widget_$appWidgetId",
            position = ItemPosition(pageIndex, cellX, cellY, spanX, spanY),
            appWidgetId = appWidgetId,
            providerPackage = info.provider.packageName,
            providerClass = info.provider.className,
            minWidth = info.minWidth,
            minHeight = info.minHeight
        )
    }
}
