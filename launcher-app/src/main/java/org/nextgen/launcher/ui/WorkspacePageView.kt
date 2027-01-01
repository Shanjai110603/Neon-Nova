package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.themes.IconShape
import org.nextgen.launcher.features.widgets.WidgetManager

/**
 * Single grid page layout mathematically arranging icons, folders, and widgets.
 */
class WorkspacePageView(
    context: Context,
    val pageIndex: Int,
    val columns: Int = 5,
    val rows: Int = 6
) : ViewGroup(context) {

    private val marginHorizontalPx = 16 * resources.displayMetrics.density
    private val marginVerticalPx = 24 * resources.displayMetrics.density

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)

        val usableWidth = width - (marginHorizontalPx * 2)
        val usableHeight = height - (marginVerticalPx * 2)

        val cellWidth = usableWidth / columns
        val cellHeight = usableHeight / rows

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val lp = child.layoutParams as? LayoutParams ?: continue
            val childWidth = (cellWidth * lp.spanX).toInt()
            val childHeight = (cellHeight * lp.spanY).toInt()

            child.measure(
                MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(childHeight, MeasureSpec.EXACTLY)
            )
        }
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val usableWidth = (r - l) - (marginHorizontalPx * 2)
        val usableHeight = (b - t) - (marginVerticalPx * 2)

        val cellWidth = usableWidth / columns
        val cellHeight = usableHeight / rows

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val lp = child.layoutParams as? LayoutParams ?: continue

            val left = (marginHorizontalPx + lp.cellX * cellWidth).toInt()
            val top = (marginVerticalPx + lp.cellY * cellHeight).toInt()
            val right = left + (cellWidth * lp.spanX).toInt()
            val bottom = top + (cellHeight * lp.spanY).toInt()

            child.layout(left, top, right, bottom)
        }
    }

    class LayoutParams(
        val cellX: Int,
        val cellY: Int,
        val spanX: Int = 1,
        val spanY: Int = 1
    ) : ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)

    fun bindItems(
        items: List<WorkspaceItem>,
        allApps: List<AppInfo>,
        iconEngine: IconEngine,
        widgetManager: WidgetManager,
        onAppClick: (AppInfo) -> Unit,
        onAppLongClick: (AppInfo, View) -> Unit,
        onFolderClick: (WorkspaceItem.Folder) -> Unit
    ) {
        removeAllViews()

        for (item in items) {
            when (item) {
                is WorkspaceItem.AppIcon -> {
                    val app = allApps.firstOrNull { it.packageName == item.packageName } ?: continue
                    val iconView = AppIconView(context).apply {
                        bind(app, iconEngine, IconShape.ROUNDED_SQUARE, showLabel = true)
                        setOnClickListener { onAppClick(app) }
                        setOnLongClickListener {
                            onAppLongClick(app, this)
                            true
                        }
                    }
                    val lp = LayoutParams(item.position.cellX, item.position.cellY, 1, 1)
                    addView(iconView, lp)
                }

                is WorkspaceItem.Folder -> {
                    val folderView = AppIconView(context).apply {
                        labelTextView.text = item.title
                        labelTextView.setTextColor(Color.WHITE)
                        iconImageView.setImageResource(android.R.drawable.ic_menu_agenda)
                        iconImageView.setColorFilter(Color.parseColor("#4D88FF"))
                        setOnClickListener { onFolderClick(item) }
                    }
                    val lp = LayoutParams(item.position.cellX, item.position.cellY, 1, 1)
                    addView(folderView, lp)
                }

                is WorkspaceItem.Widget -> {
                    try {
                        val hostView = widgetManager.appWidgetHost.createView(
                            context,
                            item.appWidgetId,
                            null
                        )
                        val lp = LayoutParams(
                            item.position.cellX,
                            item.position.cellY,
                            item.position.spanX,
                            item.position.spanY
                        )
                        addView(hostView, lp)
                    } catch (_: Exception) {
                        // Widget host error isolation
                    }
                }
                is WorkspaceItem.Shortcut -> Unit
            }
        }
    }
}
