package org.nextgen.launcher.ui

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import org.nextgen.launcher.R
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.settings.LauncherUiState
import org.nextgen.launcher.features.widgets.WidgetManager

/** What the home screen needs to draw its items. */
data class HomeContent(
    val apps: List<AppInfo> = emptyList(),
    val ui: LauncherUiState = LauncherUiState(),
    /** The item being dragged, which is left out of its old place. */
    val draggedItemId: String? = null
) {
    /** Falls back to a placeholder so an app that is temporarily unavailable keeps its place. */
    fun appFor(item: WorkspaceItem.AppIcon): AppInfo = item.resolve(apps) ?: AppInfo(
        id = "unavailable:${item.packageName}/${item.activityName}#${item.userSerial}",
        packageName = item.packageName,
        activityName = item.activityName,
        label = item.label,
        isWorkProfile = item.isWorkProfile,
        userSerial = item.userSerial
    )
}

/**
 * Builds views for home-screen and dock items. Widget views are kept between rebinds because recreating
 * them makes widgets flash and lose their scroll position.
 */
class HomeItemViews(
    private val context: Context,
    private val icons: IconEngine,
    private val widgets: WidgetManager,
    private val shortcutIcon: (WorkspaceItem.Shortcut) -> Drawable?,
    /** True after repeated crashes at start, which widgets from other apps can cause. */
    private val widgetsPaused: Boolean,
    private val onClick: (WorkspaceItem, View) -> Unit,
    private val onLongClick: (WorkspaceItem, View) -> Unit
) {
    private val widgetViews = mutableMapOf<Int, AppWidgetHostView>()

    fun create(item: WorkspaceItem, content: HomeContent, showLabel: Boolean): View {
        val view = when (item) {
            is WorkspaceItem.AppIcon -> AppIconView(context).apply {
                bindApp(content.appFor(item), icons, content.ui, showLabel, onWallpaper = true)
            }
            is WorkspaceItem.Folder -> AppIconView(context).apply {
                bindFolder(item, item.items.map(content::appFor), icons, content.ui, showLabel)
            }
            is WorkspaceItem.Shortcut -> AppIconView(context).apply {
                val app = content.apps.firstOrNull { it.packageName == item.packageName && it.userSerial == item.userSerial }
                val shown = AppInfo(
                    id = "shortcut:${item.packageName}/${item.shortcutId}#${item.userSerial}",
                    packageName = item.packageName,
                    activityName = "",
                    label = item.label,
                    icon = shortcutIcon(item) ?: app?.icon,
                    userSerial = item.userSerial
                )
                bindApp(shown, icons, content.ui, showLabel, onWallpaper = true)
            }
            is WorkspaceItem.Widget -> widgetView(item, content.ui)
        }
        if (item !is WorkspaceItem.Widget) view.setOnClickListener { onClick(item, view) }
        view.setOnLongClickListener {
            onLongClick(item, view)
            true
        }
        view.setTag(R.id.home_item, item)
        view.visibility = if (item.id == content.draggedItemId) View.INVISIBLE else View.VISIBLE
        return view
    }

    /** Icon with its name beside it, for the list home. */
    fun createRow(item: WorkspaceItem, content: HomeContent): View {
        val icon = create(item, content, showLabel = false).apply {
            // The whole row is the button.
            isClickable = false
            isLongClickable = false
            isFocusable = false
            visibility = View.VISIBLE
        }
        return LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = ripple(content.ui.theme, radiusPx = dp(24))
            addView(icon, LinearLayout.LayoutParams(dp(content.ui.settings.iconSizeDp + 8), ViewGroup.LayoutParams.MATCH_PARENT))
            addView(context.text(18f).apply {
                text = (icon as? AppIconView)?.labelTextView?.text
                setTextColor(Color.WHITE)
                setShadowLayer(6f, 0f, 1f, Color.BLACK)
                setPadding(dp(14), 0, 0, 0)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            contentDescription = icon.contentDescription
            setTag(R.id.home_item, item)
            setOnClickListener { onClick(item, icon) }
            setOnLongClickListener {
                onLongClick(item, icon)
                true
            }
            visibility = if (item.id == content.draggedItemId) View.INVISIBLE else View.VISIBLE
        }
    }

    private fun widgetView(item: WorkspaceItem.Widget, ui: LauncherUiState): View {
        widgetViews[item.appWidgetId]?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            return it
        }
        val info = if (widgetsPaused) null else widgets.getWidgetInfo(item.appWidgetId)
        if (info != null) {
            try {
                return widgets.appWidgetHost.createView(context, item.appWidgetId, info)
                    .also { widgetViews[item.appWidgetId] = it }
            } catch (e: RuntimeException) {
                Log.w("HomeItemViews", "Could not create a widget from ${item.providerPackage}", e)
            }
        }
        return context.text(13f).apply {
            text = if (widgetsPaused) "Widgets are paused after repeated crashes.\nSee Settings, About." else "Widget unavailable\nTouch and hold to remove"
            gravity = Gravity.CENTER
            setTextColor(ui.theme.textSecondary)
            background = rounded(ui.theme.surface.withAlpha(0xB3), dp(20))
        }
    }

    fun forgetWidgetsExcept(ids: Set<Int>) {
        widgetViews.keys.retainAll(ids)
    }
}
