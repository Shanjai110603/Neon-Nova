package org.nextgen.launcher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.RecyclerView
import org.nextgen.launcher.features.settings.LauncherUiState
import org.nextgen.launcher.features.themes.ThemeTokens

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
internal fun View.dp(value: Int): Int = context.dp(value)
internal fun Int.withAlpha(alpha: Int): Int = ColorUtils.setAlphaComponent(this, alpha)

internal fun rounded(color: Int, radiusPx: Int, strokeColor: Int? = null, strokePx: Int = 1): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusPx.toFloat()
        if (strokeColor != null) setStroke(strokePx, strokeColor)
    }

internal fun ripple(theme: ThemeTokens, content: Drawable? = null, radiusPx: Int = 0): RippleDrawable =
    RippleDrawable(ColorStateList.valueOf(theme.textPrimary.withAlpha(0x33)), content, rounded(-1, radiusPx))

internal fun Context.text(sizeSp: Float, bold: Boolean = false): TextView = TextView(this).apply {
    textSize = sizeSp
    if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
}

internal fun Context.iconButton(iconRes: Int, description: String, onClick: () -> Unit): ImageView = ImageView(this).apply {
    setImageResource(iconRes)
    scaleType = ImageView.ScaleType.CENTER
    contentDescription = description
    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
    setOnClickListener { onClick() }
}

internal fun EditText.onTextChanged(action: (String) -> Unit) = addTextChangedListener(object : TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
    override fun afterTextChanged(s: Editable) = action(s.toString())
})

/** This view's bounds in the coordinates of [ancestor]. */
internal fun View.boundsIn(ancestor: ViewGroup): Rect =
    Rect(0, 0, width, height).also { ancestor.offsetDescendantRectToMyCoords(this, it) }

/** Rounded single-line text field used by the drawer, search and command palette. */
internal fun Context.pillField(hintText: String): EditText = EditText(this).apply {
    hint = hintText
    textSize = 16f
    setSingleLine()
    setPadding(dp(20), 0, dp(20), 0)
    minHeight = dp(52)
    layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
}

internal fun EditText.applyTheme(theme: ThemeTokens) {
    setTextColor(theme.textPrimary)
    setHintTextColor(theme.textSecondary)
    background = rounded(theme.surfaceVariant, dp(26))
}

/**
 * Full-screen layer above the home screen with a shared open/close animation.
 */
abstract class OverlayView(context: Context) : FrameLayout(context) {

    protected val content = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    protected var ui = LauncherUiState()
        private set

    var isOpen = false
        private set
    var onOpenChanged: () -> Unit = {}

    init {
        visibility = View.GONE
        isClickable = true // touches must not fall through to the home screen
        addView(content, LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    open fun applyState(state: LauncherUiState) {
        ui = state
        setBackgroundColor(state.theme.background.withAlpha(0xF5))
    }

    /** @param bottom already covers the keyboard when it is open. */
    open fun applyInsets(left: Int, top: Int, right: Int, bottom: Int) = setPadding(left, top, right, bottom)

    fun open() {
        if (isOpen) return
        isOpen = true
        animate().cancel()
        visibility = View.VISIBLE
        if (ui.reducedMotion) {
            alpha = 1f
            content.translationY = 0f
        } else {
            alpha = 0f
            content.translationY = dp(32).toFloat()
            animate().alpha(1f).setDuration(200).start()
            content.animate().translationY(0f).setDuration(200).start()
        }
        onOpened()
        onOpenChanged()
    }

    fun close(animate: Boolean = true) {
        if (!isOpen) return
        isOpen = false
        animate().cancel()
        if (animate && !ui.reducedMotion) {
            animate().alpha(0f).setDuration(140).withEndAction { visibility = View.GONE }.start()
        } else {
            visibility = View.GONE
        }
        onClosed()
        onOpenChanged()
    }

    /** Handles Back while open. */
    open fun onBack() = close()

    protected open fun onOpened() = Unit
    protected open fun onClosed() = Unit
}

/** Icon, title, subtitle and optional trailing text. The one row style used by every list. */
class RowView(context: Context) : LinearLayout(context) {
    val icon = ImageView(context)
    val title = context.text(16f)
    val subtitle = context.text(13f)
    val trailing = context.text(13f)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(60)
        setPadding(dp(16), dp(10), dp(16), dp(10))
        layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        addView(icon, LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(16) })
        title.maxLines = 1
        title.ellipsize = TextUtils.TruncateAt.END
        val texts = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(title)
            addView(subtitle)
        }
        addView(texts, LayoutParams(0, WRAP_CONTENT, 1f))
        addView(trailing, LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(12) })
    }

    fun bind(theme: ThemeTokens, titleText: String, subtitleText: String = "", trailingText: String = "") {
        background = ripple(theme, radiusPx = dp(16))
        title.text = titleText
        title.setTextColor(theme.textPrimary)
        subtitle.text = subtitleText
        subtitle.setTextColor(theme.textSecondary)
        subtitle.visibility = if (subtitleText.isEmpty()) GONE else VISIBLE
        trailing.text = trailingText
        trailing.setTextColor(theme.primary)
        trailing.visibility = if (trailingText.isEmpty()) GONE else VISIBLE
    }

    /** Shows a tinted symbol, or nothing when [iconRes] is null. */
    fun setSymbol(iconRes: Int?, color: Int, onPlate: Boolean = false) {
        icon.tag = null // stops a pending app icon from arriving in a recycled row
        icon.visibility = if (iconRes == null) GONE else VISIBLE
        if (iconRes != null) {
            icon.scaleType = ImageView.ScaleType.CENTER
            icon.setImageResource(iconRes)
            icon.setColorFilter(color)
            icon.background = if (onPlate) rounded(color.withAlpha(0x24), dp(13)) else null
        }
    }
}

/** Simple list adapter for [RowView] rows. */
class RowAdapter<T>(
    private val bind: (RowView, T) -> Unit,
    private val onClick: (T) -> Unit
) : RecyclerView.Adapter<RowAdapter.Holder>() {
    class Holder(val row: RowView) : RecyclerView.ViewHolder(row)

    var items: List<T> = emptyList()
        set(value) {
            field = value
            @Suppress("NotifyDataSetChanged")
            notifyDataSetChanged()
        }

    override fun getItemCount() = items.size
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(RowView(parent.context))
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        bind(holder.row, item)
        holder.row.setOnClickListener { onClick(item) }
    }
}
