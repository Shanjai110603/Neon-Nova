package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import org.nextgen.launcher.core.model.WorkspaceItem

/**
 * Row of favourite apps and folders that stays visible on every page.
 */
class DockView(context: Context) : LinearLayout(context), DropRow {

    private var items: List<WorkspaceItem> = emptyList()
    private var normalColor = 0
    private var hasBackground = true

    init {
        orientation = HORIZONTAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }

    fun bind(dock: List<WorkspaceItem>, content: HomeContent, views: HomeItemViews) {
        items = dock
        hasBackground = content.ui.settings.dockBackground
        normalColor = if (hasBackground) content.ui.theme.dockBackground else Color.TRANSPARENT
        background = if (hasBackground) rounded(normalColor, dp(28), content.ui.theme.cardBorder.withAlpha(0x40)) else null
        removeAllViews()
        for (item in dock) addView(views.create(item, content, showLabel = content.ui.settings.dockLabels), LayoutParams(0, MATCH_PARENT, 1f))
    }

    override fun viewFor(itemId: String): View? = items.indexOfFirst { it.id == itemId }.takeIf { it >= 0 }?.let(::getChildAt)

    override fun itemViewAt(x: Float, y: Float): View? = (0 until childCount).map(::getChildAt)
        .firstOrNull { it.visibility == VISIBLE && x >= it.left && x < it.right && y >= 0 && y < height }

    override fun slotAt(x: Float, y: Float): Float {
        val slotWidth = (width - paddingLeft - paddingRight).toFloat() / items.size.coerceAtLeast(1)
        return ((x - paddingLeft) / slotWidth).coerceIn(0f, items.size.toFloat())
    }

    override fun showHighlight(color: Int?) {
        background = rounded(color ?: normalColor, dp(28))
    }
}
