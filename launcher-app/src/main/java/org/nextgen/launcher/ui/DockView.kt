package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import org.nextgen.launcher.R
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.themes.IconShape

/**
 * Pinned application dock sitting at the bottom of the workspace.
 */
class DockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val container = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
    }

    init {
        // Semi-translucent blurred dock background
        val backgroundDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 24 * resources.displayMetrics.density
            setColor(Color.parseColor("#441A1C24"))
            setStroke((1 * resources.displayMetrics.density).toInt(), Color.parseColor("#33FFFFFF"))
        }
        background = backgroundDrawable

        val padH = (16 * resources.displayMetrics.density).toInt()
        val padV = (8 * resources.displayMetrics.density).toInt()
        setPadding(padH, padV, padH, padV)

        val params = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        addView(container, params)
    }

    fun setDockApps(
        dockItems: List<WorkspaceItem.AppIcon>,
        allApps: List<AppInfo>,
        iconEngine: IconEngine,
        onAppClick: (AppInfo) -> Unit,
        onDrawerClick: () -> Unit
    ) {
        container.removeAllViews()

        for (item in dockItems) {
            val appInfo = allApps.firstOrNull { it.packageName == item.packageName } ?: continue
            val iconView = AppIconView(context).apply {
                bind(appInfo, iconEngine, IconShape.ROUNDED_SQUARE, showLabel = false)
                setOnClickListener { onAppClick(appInfo) }
            }
            val lp = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f).apply {
                gravity = Gravity.CENTER
            }
            container.addView(iconView, lp)
        }

        // Dedicated App Drawer Toggle Icon in the center or right
        val drawerIcon = ImageView(context).apply {
            setImageResource(android.R.drawable.ic_dialog_dialer)
            setColorFilter(Color.WHITE)
            val size = (48 * resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                gravity = Gravity.CENTER
            }
            setOnClickListener { onDrawerClick() }
            contentDescription = "Open Application Drawer"
        }
        container.addView(drawerIcon)
    }
}
