package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.settings.LauncherUiState

/**
 * App or folder icon with a label. The icon shrinks when its grid cell is smaller than the chosen size.
 */
class AppIconView(context: Context) : LinearLayout(context) {

    private val iconSlot = SquareSlot(context)
    val labelTextView = context.text(12f)

    /** What to show under the finger while dragging. */
    val dragVisual: View get() = iconSlot

    private var wantedIconSize = dp(56)

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        isFocusable = true
        addView(iconSlot, LayoutParams(wantedIconSize, wantedIconSize))
        labelTextView.gravity = Gravity.CENTER
        labelTextView.maxLines = 1
        labelTextView.ellipsize = TextUtils.TruncateAt.END
        addView(labelTextView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(5)
            leftMargin = dp(2)
            rightMargin = dp(2)
        })
    }

    /** @param onWallpaper uses white shadowed labels that stay readable on any wallpaper. */
    fun bindApp(app: AppInfo, icons: IconEngine, ui: LauncherUiState, showLabel: Boolean, onWallpaper: Boolean) {
        setLabel(app.displayLabel, ui, showLabel, onWallpaper)
        contentDescription = if (app.isWorkProfile) "${app.displayLabel}, work" else app.displayLabel
        iconSlot.background = null
        iconSlot.setIcons(listOf(app), icons, ui, wantedIconSize)
    }

    fun bindFolder(
        folder: WorkspaceItem.Folder, children: List<AppInfo>, icons: IconEngine, ui: LauncherUiState, showLabel: Boolean
    ) {
        setLabel(folder.title, ui, showLabel, onWallpaper = true)
        contentDescription = "${folder.title}, folder, ${children.size} apps"
        iconSlot.background = rounded(ui.theme.surface.withAlpha(0xB3), (wantedIconSize * 0.28f).toInt(), ui.theme.cardBorder)
        iconSlot.setIcons(children.take(4), icons, ui, wantedIconSize, grid = true)
    }

    private fun setLabel(label: String, ui: LauncherUiState, show: Boolean, onWallpaper: Boolean) {
        wantedIconSize = dp(ui.settings.iconSizeDp)
        labelTextView.text = label
        labelTextView.visibility = if (show) VISIBLE else GONE
        labelTextView.setTextColor(if (onWallpaper) Color.WHITE else ui.theme.textPrimary)
        if (onWallpaper) labelTextView.setShadowLayer(6f, 0f, 1f, Color.BLACK) else labelTextView.setShadowLayer(0f, 0f, 0f, 0)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        var size = wantedIconSize
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            size = minOf(size, MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight - dp(4))
        }
        if (MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val label = if (labelTextView.visibility == GONE) 0 else labelTextView.lineHeight + dp(5)
            size = minOf(size, MeasureSpec.getSize(heightMeasureSpec) - paddingTop - paddingBottom - label - dp(2))
        }
        size = size.coerceAtLeast(dp(20))
        iconSlot.layoutParams.width = size
        iconSlot.layoutParams.height = size
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        iconSlot.alpha = if (isPressed) 0.6f else 1f
    }

    /** One icon filling the slot, or up to four in a 2×2 folder preview. */
    private class SquareSlot(context: Context) : ViewGroup(context) {
        private var grid = false

        fun setIcons(apps: List<AppInfo>, icons: IconEngine, ui: LauncherUiState, sizePx: Int, grid: Boolean = false) {
            this.grid = grid
            while (childCount > apps.size) removeViewAt(childCount - 1)
            while (childCount < apps.size) addView(ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER })
            apps.forEachIndexed { i, app -> icons.loadInto(getChildAt(i) as ImageView, app, ui.iconShape, sizePx) }
            requestLayout()
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val pad = if (grid) width / 7 else 0
            val gap = width / 14
            val size = if (grid) (width - 2 * pad - gap) / 2 else width
            for (i in 0 until childCount) {
                val x = pad + (i % 2) * (size + gap)
                val y = pad + (i / 2) * (size + gap)
                val exact = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
                getChildAt(i).measure(exact, exact)
                getChildAt(i).layout(x, y, x + size, y + size)
            }
        }
    }
}
