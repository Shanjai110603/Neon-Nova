package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.themes.IconShape

/**
 * High-performance composite view representing a launcher icon item with
 * masked adaptive icon, text label, and accessibility description.
 */
class AppIconView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    val iconImageView = ImageView(context)
    val labelTextView = TextView(context)

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isClickable = true
        isFocusable = true

        val iconSizePx = (56 * resources.displayMetrics.density).toInt()
        val iconParams = LayoutParams(iconSizePx, iconSizePx)
        iconImageView.layoutParams = iconParams
        iconImageView.scaleType = ImageView.ScaleType.FIT_CENTER
        addView(iconImageView)

        val textParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = (4 * resources.displayMetrics.density).toInt()
        }
        labelTextView.layoutParams = textParams
        labelTextView.textSize = 12f
        labelTextView.setTextColor(Color.WHITE)
        labelTextView.maxLines = 1
        labelTextView.ellipsize = android.text.TextUtils.TruncateAt.END
        labelTextView.setShadowLayer(4f, 1f, 1f, Color.BLACK)
        addView(labelTextView)
    }

    fun bind(
        app: AppInfo,
        iconEngine: IconEngine,
        shape: IconShape = IconShape.ROUNDED_SQUARE,
        showLabel: Boolean = true,
        textColor: Int = Color.WHITE
    ) {
        val sizePx = (56 * resources.displayMetrics.density).toInt()
        val processedIcon = iconEngine.getProcessedIcon(app, shape, sizePx)
        iconImageView.setImageDrawable(processedIcon)

        labelTextView.text = app.displayLabel
        labelTextView.setTextColor(textColor)
        labelTextView.visibility = if (showLabel) View.VISIBLE else View.GONE
        contentDescription = "${app.displayLabel}, application"
    }
}
