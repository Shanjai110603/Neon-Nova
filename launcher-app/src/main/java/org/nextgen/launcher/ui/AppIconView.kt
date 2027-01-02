package org.nextgen.launcher.ui

import org.nextgen.launcher.features.settings.LabelColor
import org.nextgen.launcher.features.settings.FolderStyle
import android.graphics.Typeface
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
    private var notifications = 0
    private var showsCount = false
    private val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        isFocusable = true
        addView(iconSlot, LayoutParams(wantedIconSize, wantedIconSize))
        labelTextView.gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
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
        setNotifications(ui.notificationsFor(app.packageName, app.userSerial), ui)
    }

    fun bindFolder(
        folder: WorkspaceItem.Folder, children: List<AppInfo>, icons: IconEngine, ui: LauncherUiState, showLabel: Boolean
    ) {
        setLabel(folder.title, ui, showLabel, onWallpaper = true)
        contentDescription = "${folder.title}, folder, ${children.size} apps"
        iconSlot.background = rounded(ui.theme.surface.withAlpha(0xB3), (wantedIconSize * 0.28f).toInt(), ui.theme.cardBorder)
        iconSlot.setIcons(children, icons, ui, wantedIconSize, FolderStyle.of(ui.settings.folderStyle))
        setNotifications(children.sumOf { ui.notificationsFor(it.packageName, it.userSerial) }, ui)
    }

    private fun setNotifications(count: Int, ui: LauncherUiState) {
        notifications = count
        showsCount = ui.settings.notificationCounts
        dotPaint.color = ui.theme.primary
        countPaint.color = ui.theme.onPrimary
        if (count > 0) contentDescription = if (showsCount) "$contentDescription, $count notifications" else "$contentDescription, has notifications"
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (notifications == 0) return
        val radius = iconSlot.width / (if (showsCount) 5f else 9f)
        val x = iconSlot.right - radius
        val y = iconSlot.top + radius
        canvas.drawCircle(x, y, radius, dotEdge) // keeps the dot visible on an icon of the same colour
        canvas.drawCircle(x, y, radius * (if (showsCount) 0.88f else 0.78f), dotPaint)
        if (!showsCount) return
        val text = if (notifications > 99) "99+" else notifications.toString()
        countPaint.textSize = radius * (if (text.length > 2) 0.8f else 1.15f)
        canvas.drawText(text, x, y - (countPaint.ascent() + countPaint.descent()) / 2, countPaint)
    }

    private fun setLabel(label: String, ui: LauncherUiState, show: Boolean, onWallpaper: Boolean) {
        wantedIconSize = dp(if (onWallpaper) ui.settings.iconSizeDp else ui.settings.drawerIconSizeDp)
        labelTextView.textSize = ui.settings.labelSizeSp.toFloat()
        labelTextView.setLines(ui.settings.labelLines) // short names take the same room, so icons line up
        labelTextView.text = label
        labelTextView.visibility = if (show) VISIBLE else GONE
        val onWallpaperColor = when (ui.settings.labelColor) {
            LabelColor.BLACK.name -> Color.BLACK
            LabelColor.THEME.name -> ui.theme.primary
            else -> Color.WHITE
        }
        labelTextView.setTextColor(if (onWallpaper) onWallpaperColor else ui.theme.textPrimary)
        if (onWallpaper) labelTextView.setShadowLayer(6f, 0f, 1f, if (onWallpaperColor == Color.BLACK) Color.WHITE else Color.BLACK) else labelTextView.setShadowLayer(0f, 0f, 0f, 0)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        var size = wantedIconSize
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            size = minOf(size, MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight - dp(4))
        }
        if (MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val label = if (labelTextView.visibility == GONE) 0 else labelTextView.lineHeight * labelTextView.maxLines + dp(5)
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

    /** One icon filling the slot, or a preview of a folder's first apps. */
    private class SquareSlot(context: Context) : ViewGroup(context) {
        private var folder: FolderStyle? = null

        fun setIcons(apps: List<AppInfo>, icons: IconEngine, ui: LauncherUiState, sizePx: Int, folder: FolderStyle? = null) {
            this.folder = folder
            val shown = apps.take(
                when (folder) {
                    null -> 1
                    FolderStyle.GRID -> 4
                    FolderStyle.LARGE_GRID -> 9
                    FolderStyle.STACK, FolderStyle.LINE -> 3
                }
            )
            while (childCount > shown.size) removeViewAt(childCount - 1)
            while (childCount < shown.size) addView(ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER })
            shown.forEachIndexed { i, app ->
                val view = getChildAt(i) as ImageView
                icons.loadInto(view, app, ui.iconStyle, sizePx)
                view.translationZ = if (folder == FolderStyle.STACK) (shown.size - i).toFloat() else 0f // first app on top
            }
            requestLayout()
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            for (i in 0 until childCount) {
                val (x, y, size) = place(i)
                val exact = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
                getChildAt(i).measure(exact, exact)
                getChildAt(i).layout(x, y, x + size, y + size)
            }
        }

        private fun place(i: Int): Triple<Int, Int, Int> = when (folder) {
            null -> Triple(0, 0, width)
            FolderStyle.GRID -> gridPlace(i, 2, width / 7)
            FolderStyle.LARGE_GRID -> gridPlace(i, 3, width / 9)
            FolderStyle.STACK -> {
                val size = width * 11 / 20
                val step = width / 8
                Triple(width / 10 + i * step, width / 10 + i * step, size)
            }
            FolderStyle.LINE -> {
                val size = width / 4
                Triple(width / 16 + i * (size + width / 16), (height - size) / 2, size)
            }
        }

        private fun gridPlace(i: Int, columns: Int, pad: Int): Triple<Int, Int, Int> {
            val gap = width / 16
            val size = (width - 2 * pad - gap * (columns - 1)) / columns
            return Triple(pad + (i % columns) * (size + gap), pad + (i / columns) * (size + gap), size)
        }
    }
}
