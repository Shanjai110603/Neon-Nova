package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.nextgen.launcher.features.search.SearchResult
import org.nextgen.launcher.features.search.UniversalSearchEngine

/**
 * Universal search overlay providing instant typing search, multi-provider results,
 * and category filtering.
 */
class SearchOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    val searchEditText: EditText
    private val resultsRecyclerView: RecyclerView
    private val resultsAdapter = SearchResultsAdapter()

    var onResultClicked: ((SearchResult) -> Unit)? = null
    var onCloseRequested: (() -> Unit)? = null

    init {
        orientation = VERTICAL
        val bgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#F00D0F14")) // Dark translucent scrim
        }
        background = bgDrawable

        val pad = (16 * resources.displayMetrics.density).toInt()
        setPadding(pad, (48 * resources.displayMetrics.density).toInt(), pad, pad)

        // Search Bar Row
        val barRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val barBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 28 * resources.displayMetrics.density
                setColor(Color.parseColor("#262933"))
                setStroke((1 * resources.displayMetrics.density).toInt(), Color.parseColor("#383C4A"))
            }
            background = barBg
            setPadding(pad, 0, pad, 0)
        }

        val searchIcon = ImageView(context).apply {
            setImageResource(android.R.drawable.ic_menu_search)
            setColorFilter(Color.parseColor("#9DA3AE"))
            val iconSize = (24 * resources.displayMetrics.density).toInt()
            layoutParams = LayoutParams(iconSize, iconSize)
        }
        barRow.addView(searchIcon)

        searchEditText = EditText(context).apply {
            hint = "Search apps, calculations, settings…"
            setHintTextColor(Color.parseColor("#646B7B"))
            setTextColor(Color.WHITE)
            textSize = 16f
            background = null
            setSingleLine()
            layoutParams = LayoutParams(0, (52 * resources.displayMetrics.density).toInt(), 1f).apply {
                marginStart = (12 * resources.displayMetrics.density).toInt()
            }
        }
        barRow.addView(searchEditText)

        val closeBtn = ImageView(context).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(Color.parseColor("#9DA3AE"))
            val btnSize = (24 * resources.displayMetrics.density).toInt()
            layoutParams = LayoutParams(btnSize, btnSize)
            setOnClickListener {
                if (searchEditText.text.isNotEmpty()) {
                    searchEditText.text.clear()
                } else {
                    onCloseRequested?.invoke()
                }
            }
        }
        barRow.addView(closeBtn)
        addView(barRow)

        // Results RecyclerView
        resultsRecyclerView = RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = resultsAdapter
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
                topMargin = (16 * resources.displayMetrics.density).toInt()
            }
        }
        addView(resultsRecyclerView)

        resultsAdapter.onItemClick = { result ->
            onResultClicked?.invoke(result)
        }
    }

    fun submitResults(results: List<SearchResult>) {
        resultsAdapter.setResults(results)
    }

    private class SearchResultsAdapter : RecyclerView.Adapter<SearchResultsAdapter.ViewHolder>() {
        private val items = mutableListOf<SearchResult>()
        var onItemClick: ((SearchResult) -> Unit)? = null

        fun setResults(newItems: List<SearchResult>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val ctx = parent.context
            val row = LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val pad = (12 * ctx.resources.displayMetrics.density).toInt()
                setPadding(pad, pad, pad, pad)
                isClickable = true
                isFocusable = true
            }

            val icon = ImageView(ctx).apply {
                val s = (40 * ctx.resources.displayMetrics.density).toInt()
                layoutParams = LayoutParams(s, s)
            }
            row.addView(icon)

            val textLayout = LinearLayout(ctx).apply {
                orientation = VERTICAL
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (12 * ctx.resources.displayMetrics.density).toInt()
                }
            }
            val title = TextView(ctx).apply {
                textSize = 15f
                setTextColor(Color.WHITE)
            }
            textLayout.addView(title)

            val subtitle = TextView(ctx).apply {
                textSize = 12f
                setTextColor(Color.parseColor("#9DA3AE"))
            }
            textLayout.addView(subtitle)
            row.addView(textLayout)

            return ViewHolder(row, icon, title, subtitle)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.title.text = item.title
            holder.subtitle.text = item.subtitle ?: item.type.label
            if (item.icon != null) {
                holder.icon.setImageDrawable(item.icon)
                holder.icon.visibility = View.VISIBLE
            } else {
                holder.icon.setImageResource(android.R.drawable.ic_menu_info_details)
                holder.icon.setColorFilter(Color.parseColor("#4D88FF"))
            }

            holder.itemView.setOnClickListener {
                onItemClick?.invoke(item)
            }
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(
            view: View,
            val icon: ImageView,
            val title: TextView,
            val subtitle: TextView
        ) : RecyclerView.ViewHolder(view)
    }
}
