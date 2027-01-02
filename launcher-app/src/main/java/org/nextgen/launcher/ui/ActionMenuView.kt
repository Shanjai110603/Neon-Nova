package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.view.ViewCompat
import org.nextgen.launcher.features.themes.ThemeTokens

class MenuEntry(val iconRes: Int, val label: String, val action: () -> Unit)

/**
 * Themed popup menu drawn inside the launcher window, so a long press can keep moving into a drag.
 */
class ActionMenuView(context: Context) : FrameLayout(context) {

    private val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val card = ScrollView(context).apply {
        addView(list)
        elevation = dp(8).toFloat()
        clipToOutline = true
    }
    private val safeArea = Rect()

    val isShowing: Boolean get() = visibility == VISIBLE
    var onVisibilityChanged: () -> Unit = {}

    init {
        visibility = GONE
        setOnClickListener { dismiss() }
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = "Close menu"
        addView(card, LayoutParams(dp(232), LayoutParams.WRAP_CONTENT))
        ViewCompat.setAccessibilityPaneTitle(card, "Menu")
    }

    fun setSafeArea(left: Int, top: Int, right: Int, bottom: Int) = safeArea.set(left, top, right, bottom)

    fun show(anchor: Rect, entries: List<MenuEntry>, theme: ThemeTokens) {
        card.background = rounded(theme.surface, dp(20), theme.cardBorder)
        list.removeAllViews()
        list.setPadding(0, dp(6), 0, dp(6))
        for (entry in entries) {
            list.addView(RowView(context).apply {
                minimumHeight = dp(48)
                setPadding(dp(8), dp(2), dp(12), dp(2))
                bind(theme, entry.label)
                title.textSize = 15f
                (icon.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
                setSymbol(entry.iconRes, theme.primary)
                setOnClickListener {
                    dismiss()
                    entry.action()
                }
            })
        }
        visibility = VISIBLE
        place(anchor)
        onVisibilityChanged()
    }

    private fun place(anchor: Rect) {
        val parent = parent as View
        val gap = dp(8)
        val maxHeight = parent.height - safeArea.top - safeArea.bottom - 2 * gap
        card.measure(
            MeasureSpec.makeMeasureSpec(dp(232), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(maxHeight.coerceAtLeast(0), MeasureSpec.AT_MOST)
        )
        val lp = card.layoutParams as LayoutParams
        lp.height = card.measuredHeight
        val minLeft = safeArea.left + gap
        lp.leftMargin = (anchor.centerX() - lp.width / 2)
            .coerceAtMost(parent.width - safeArea.right - gap - lp.width).coerceAtLeast(minLeft)
        val above = anchor.top - gap - lp.height
        lp.topMargin = (if (above >= safeArea.top + gap) above else anchor.bottom + gap)
            .coerceAtMost(parent.height - safeArea.bottom - gap - lp.height).coerceAtLeast(safeArea.top + gap)
        card.layoutParams = lp
    }

    fun dismiss() {
        if (!isShowing) return
        visibility = GONE
        onVisibilityChanged()
    }
}
