package org.nextgen.launcher.ui

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.workspace.DragAndDropCoordinator

/**
 * One home-screen page: a grid of icons, folders and widgets.
 */
class WorkspacePageView(context: Context, private val columns: Int, private val rows: Int, marginDp: Int) : ViewGroup(context) {

    private val margin = dp(marginDp)
    private val widgetInset = dp(4)
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var highlight: ItemPosition? = null

    val cellWidth: Int get() = ((width - 2 * margin) / columns).coerceAtLeast(1)
    val cellHeight: Int get() = (height / rows).coerceAtLeast(1)

    init {
        setWillNotDraw(false)
    }

    private class CellParams(val item: WorkspaceItem) : LayoutParams(WRAP_CONTENT, WRAP_CONTENT)

    fun bind(items: List<WorkspaceItem>, content: HomeContent, views: HomeItemViews) {
        removeAllViews()
        for (item in items) addView(views.create(item, content, content.ui.settings.showLabels), CellParams(item))
    }

    fun viewFor(itemId: String): View? =
        (0 until childCount).map(::getChildAt).firstOrNull { (it.layoutParams as CellParams).item.id == itemId }

    fun itemViewAt(x: Float, y: Float): View? = (0 until childCount).map(::getChildAt)
        .firstOrNull { it.visibility == VISIBLE && x >= it.left && x < it.right && y >= it.top && y < it.bottom }

    fun cellBounds(p: ItemPosition): RectF = RectF(
        (margin + p.cellX * cellWidth).toFloat(),
        (p.cellY * cellHeight).toFloat(),
        (margin + (p.cellX + p.spanX) * cellWidth).toFloat(),
        ((p.cellY + p.spanY) * cellHeight).toFloat()
    )

    fun coordinator() = DragAndDropCoordinator(
        columns, rows, cellWidth.toFloat(), cellHeight.toFloat(), margin.toFloat(), 0f
    )

    /** Outlines where a dragged item would land, or clears the outline when null. */
    fun showHighlight(position: ItemPosition?, color: Int) {
        highlight = position
        highlightPaint.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val bounds = cellBounds(highlight ?: return)
        bounds.inset(dp(3).toFloat(), dp(3).toFloat())
        canvas.drawRoundRect(bounds, dp(18).toFloat(), dp(18).toFloat(), highlightPaint)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val cellW = ((measuredWidth - 2 * margin) / columns).coerceAtLeast(1)
        val cellH = (measuredHeight / rows).coerceAtLeast(1)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val p = (child.layoutParams as CellParams).item.position
            val inset = if (child is AppIconView) 0 else 2 * widgetInset
            child.measure(
                MeasureSpec.makeMeasureSpec((cellW * p.spanX - inset).coerceAtLeast(1), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((cellH * p.spanY - inset).coerceAtLeast(1), MeasureSpec.EXACTLY)
            )
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val bounds = cellBounds((child.layoutParams as CellParams).item.position)
            val inset = if (child is AppIconView) 0 else widgetInset
            val left = bounds.left.toInt() + inset
            val top = bounds.top.toInt() + inset
            val resized = child.width != child.measuredWidth || child.height != child.measuredHeight
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
            if (resized && child is AppWidgetHostView) reportSize(child)
        }
    }

    /** Lets a resized widget pick a layout that fits. */
    private fun reportSize(widget: AppWidgetHostView) {
        val density = resources.displayMetrics.density
        val w = (widget.width / density).toInt()
        val h = (widget.height / density).toInt()
        @Suppress("DEPRECATION") // the replacement needs API 31
        widget.updateAppWidgetSize(null, w, h, w, h)
    }
}
