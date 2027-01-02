package org.nextgen.launcher.features.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.UserManager
import android.util.Log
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

    /** Widgets from the personal and work profiles. */
    fun getAllInstalledWidgetProviders(): List<AppWidgetProviderInfo> =
        context.getSystemService(UserManager::class.java).userProfiles
            .flatMap { appWidgetManager.getInstalledProvidersForProfile(it) }

    fun getWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? = appWidgetManager.getAppWidgetInfo(appWidgetId)

    fun bindIfAllowed(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean =
        appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, info.profile, info.provider, null)

    /** Releases host ids that no longer appear in the layout (removed widgets stay until next start so undo works). */
    fun releaseUnused(usedIds: Set<Int>) {
        val ids: IntArray? = try {
            appWidgetHost.appWidgetIds
        } catch (e: RuntimeException) {
            // Only housekeeping: a failing widget service must not stop the home screen from loading.
            Log.w("WidgetManager", "Could not list widgets", e)
            null
        }
        ids?.filter { it !in usedIds }?.forEach(::deleteWidget)
    }

    fun createWidgetModel(
        appWidgetId: Int,
        info: AppWidgetProviderInfo,
        cellWidthPx: Int,
        cellHeightPx: Int,
        columns: Int,
        rows: Int
    ): WorkspaceItem.Widget {
        val (spanX, spanY) = calculateCellSpan(info.minWidth, info.minHeight, cellWidthPx, cellHeightPx, columns, rows)
        return WorkspaceItem.Widget(
            id = "widget_$appWidgetId",
            position = ItemPosition(0, 0, 0, spanX, spanY),
            appWidgetId = appWidgetId,
            providerPackage = info.provider.packageName,
            providerClass = info.provider.className,
            minWidth = info.minWidth,
            minHeight = info.minHeight
        )
    }

    companion object {
        /** All sizes are in pixels, which is what [AppWidgetProviderInfo.minWidth] reports at runtime. */
        fun calculateCellSpan(
            minWidthPx: Int,
            minHeightPx: Int,
            cellWidthPx: Int,
            cellHeightPx: Int,
            columns: Int,
            rows: Int
        ): Pair<Int, Int> = Pair(
            ceil(minWidthPx.toFloat() / cellWidthPx).toInt().coerceIn(1, columns),
            ceil(minHeightPx.toFloat() / cellHeightPx).toInt().coerceIn(1, rows)
        )
    }
}
