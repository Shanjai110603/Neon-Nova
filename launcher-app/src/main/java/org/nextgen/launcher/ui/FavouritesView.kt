package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextClock
import org.nextgen.launcher.core.model.WorkspaceItem

/** A row of items that accepts drops: the dock, or the favourites of the list home. */
interface DropRow {
    /** Fractional slot at a point in this view, where 1.5 is the middle of the second item. */
    fun slotAt(x: Float, y: Float): Float
    fun itemViewAt(x: Float, y: Float): View?
    fun viewFor(itemId: String): View?

    /** Tints the row while an item hovers over it. */
    fun showHighlight(color: Int?)
}

/**
 * One-handed home: a clock above a short list of favourites at the bottom, and an A–Z strip for everything else.
 */
class FavouritesView(context: Context, onLetter: (Char) -> Unit) : ViewGroup(context), DropRow {

    private val clock = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(clockText(56f, "HH:mm", "h:mm"))
        addView(clockText(16f, "EEEE, d MMMM", "EEEE, d MMMM"))
    }
    private val strip = AlphabetStripView(context, onLetter).apply { setTextColor(Color.WHITE) }
    private val hint = context.text(15f).apply {
        text = "Touch and hold an app in the drawer to add it here"
        setTextColor(Color.WHITE)
        setShadowLayer(6f, 0f, 1f, Color.BLACK)
    }
    private val highlight = View(context)
    private var rows: List<View> = emptyList()
    private var items: List<WorkspaceItem> = emptyList()

    var onEmptySpaceLongClick: () -> Unit = {}

    init {
        for (view in listOf(highlight, clock, hint, strip)) addView(view)
        setOnLongClickListener {
            onEmptySpaceLongClick()
            true
        }
    }

    private fun clockText(size: Float, format24: String, format12: String) = TextClock(context).apply {
        textSize = size
        format24Hour = format24
        format12Hour = format12
        setTextColor(Color.WHITE)
        setShadowLayer(8f, 0f, 1f, Color.BLACK)
    }

    fun bind(favourites: List<WorkspaceItem>, letters: List<Char>, content: HomeContent, views: HomeItemViews) {
        items = favourites
        rows.forEach(::removeView)
        rows = favourites.map { views.createRow(it, content) }
        rows.forEach(::addView)
        hint.visibility = if (rows.isEmpty()) VISIBLE else GONE
        strip.letters = letters
    }

    private val rowHeight: Int get() = (height / rows.size.coerceAtLeast(1)).coerceAtMost(dp(68))
    private val firstRowTop: Int get() = height - rowHeight * rows.size

    override fun slotAt(x: Float, y: Float): Float =
        if (rows.isEmpty()) 0f else ((y - firstRowTop) / rowHeight).coerceIn(0f, rows.size.toFloat())

    override fun itemViewAt(x: Float, y: Float): View? =
        rows.firstOrNull { it.visibility == VISIBLE && x >= it.left && x < it.right && y >= it.top && y < it.bottom }

    override fun viewFor(itemId: String): View? = items.indexOfFirst { it.id == itemId }.takeIf { it >= 0 }?.let(rows::get)

    override fun showHighlight(color: Int?) {
        highlight.background = color?.let { rounded(it, dp(24)) }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val free = MeasureSpec.makeMeasureSpec(measuredWidth - dp(STRIP_DP) - dp(24), MeasureSpec.AT_MOST)
        clock.measure(free, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        hint.measure(free, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        fun place(view: View, left: Int, top: Int, width: Int, height: Int) {
            view.measure(
                MeasureSpec.makeMeasureSpec(width.coerceAtLeast(0), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height.coerceAtLeast(0), MeasureSpec.EXACTLY)
            )
            view.layout(left, top, left + width, top + height)
        }
        val listWidth = width - dp(STRIP_DP)
        place(strip, listWidth, 0, dp(STRIP_DP), height)
        rows.forEachIndexed { i, row -> place(row, dp(12), firstRowTop + i * rowHeight, listWidth - dp(12), rowHeight) }
        val bottom = if (rows.isEmpty()) height - dp(60) else firstRowTop
        place(highlight, dp(8), bottom, listWidth - dp(8), height - bottom)
        hint.layout(dp(24), height - dp(40), dp(24) + hint.measuredWidth, height - dp(40) + hint.measuredHeight)
        // A short screen has no room for the clock.
        clock.visibility = if (bottom >= clock.measuredHeight + dp(40)) VISIBLE else INVISIBLE
        clock.layout(dp(24), dp(24), dp(24) + clock.measuredWidth, dp(24) + clock.measuredHeight)
    }

    private companion object {
        const val STRIP_DP = 36
    }
}
