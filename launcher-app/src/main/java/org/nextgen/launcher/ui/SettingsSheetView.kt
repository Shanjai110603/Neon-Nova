package org.nextgen.launcher.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.nextgen.launcher.features.settings.SettingItem
import org.nextgen.launcher.features.settings.SettingsCategory
import org.nextgen.launcher.features.settings.SettingsRepository

/**
 * Complete 20-category launcher settings sheet with interactive preference controls.
 */
class SettingsSheetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val categoriesRecyclerView: RecyclerView
    private val detailsContainer: LinearLayout
    private val categoriesAdapter = CategoriesAdapter()

    var settingsRepository: SettingsRepository? = null
    var onCloseRequested: (() -> Unit)? = null

    private val scope = CoroutineScope(Dispatchers.Main)

    init {
        orientation = VERTICAL
        val bgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#F50D0F14"))
        }
        background = bgDrawable

        val pad = (16 * resources.displayMetrics.density).toInt()
        setPadding(pad, (44 * resources.displayMetrics.density).toInt(), pad, pad)

        // Settings Header
        val headerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (12 * resources.displayMetrics.density).toInt()
            }
            layoutParams = lp
        }

        val title = TextView(context).apply {
            text = "Launcher Settings"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        headerRow.addView(title)

        val closeBtn = ImageView(context).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(Color.WHITE)
            val s = (28 * resources.displayMetrics.density).toInt()
            layoutParams = LayoutParams(s, s)
            setOnClickListener { onCloseRequested?.invoke() }
        }
        headerRow.addView(closeBtn)
        addView(headerRow)

        // Body: Categories List
        categoriesRecyclerView = RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = categoriesAdapter
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
        }
        addView(categoriesRecyclerView)

        // Details Container (when a category is selected)
        detailsContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            visibility = View.GONE
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
        }
        addView(detailsContainer)

        categoriesAdapter.setCategories(SettingsCategory.values().toList())
        categoriesAdapter.onCategoryClick = { cat ->
            openCategoryDetails(cat)
        }
    }

    private fun openCategoryDetails(category: SettingsCategory) {
        val repo = settingsRepository ?: return
        categoriesRecyclerView.visibility = View.GONE
        detailsContainer.visibility = View.VISIBLE
        detailsContainer.removeAllViews()

        // Back button + Category title
        val backRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pad = (8 * resources.displayMetrics.density).toInt()
            setPadding(0, pad, 0, (16 * resources.displayMetrics.density).toInt())
            isClickable = true
            setOnClickListener {
                detailsContainer.visibility = View.GONE
                categoriesRecyclerView.visibility = View.VISIBLE
            }
        }
        val backIcon = ImageView(context).apply {
            setImageResource(android.R.drawable.ic_menu_revert)
            setColorFilter(Color.parseColor("#4D88FF"))
            val s = (24 * resources.displayMetrics.density).toInt()
            layoutParams = LayoutParams(s, s)
        }
        backRow.addView(backIcon)

        val catTitle = TextView(context).apply {
            text = "  ${category.iconEmoji} ${category.title}"
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        backRow.addView(catTitle)
        detailsContainer.addView(backRow)

        scope.launch {
            val items = repo.getSettingsForCategory(category)
            for (item in items) {
                renderSettingItem(item)
            }
        }
    }

    private fun renderSettingItem(item: SettingItem) {
        val row = LinearLayout(context).apply {
            orientation = VERTICAL
            val pad = (12 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14 * resources.displayMetrics.density
                setColor(Color.parseColor("#181B22"))
            }
            background = bg
            val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (10 * resources.displayMetrics.density).toInt()
            }
            layoutParams = lp
        }

        val title = TextView(context).apply {
            text = item.title
            textSize = 15f
            setTextColor(Color.WHITE)
        }
        row.addView(title)

        val desc = TextView(context).apply {
            text = item.description
            textSize = 12f
            setTextColor(Color.parseColor("#9DA3AE"))
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = (2 * resources.displayMetrics.density).toInt()
            }
            layoutParams = lp
        }
        row.addView(desc)

        when (item) {
            is SettingItem.Toggle -> {
                val switch = Switch(context).apply {
                    isChecked = item.currentValue
                    setOnCheckedChangeListener { _, isChecked -> item.onToggle(isChecked) }
                }
                row.addView(switch)
            }
            is SettingItem.Slider -> {
                val valueText = TextView(context).apply {
                    text = "Current: ${item.currentValue}"
                    textSize = 13f
                    setTextColor(Color.parseColor("#4D88FF"))
                }
                row.addView(valueText)

                val seekBar = SeekBar(context).apply {
                    max = item.maxValue - item.minValue
                    progress = item.currentValue - item.minValue
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                            val v = item.minValue + progress
                            valueText.text = "Current: $v"
                            if (fromUser) item.onValueChange(v)
                        }
                        override fun onStartTrackingTouch(sb: SeekBar?) {}
                        override fun onStopTrackingTouch(sb: SeekBar?) {}
                    })
                }
                row.addView(seekBar)
            }
            is SettingItem.SingleChoice -> {
                val currentText = TextView(context).apply {
                    text = "Selected: ${item.selectedOption}"
                    textSize = 13f
                    setTextColor(Color.parseColor("#00E5FF"))
                }
                row.addView(currentText)
                row.isClickable = true
                row.setOnClickListener {
                    AlertDialog.Builder(context)
                        .setTitle(item.title)
                        .setItems(item.options.toTypedArray()) { _, which ->
                            val chosen = item.options[which]
                            currentText.text = "Selected: $chosen"
                            item.onSelect(chosen)
                        }
                        .show()
                }
            }
            is SettingItem.Action -> {
                row.isClickable = true
                row.setOnClickListener { item.onClick() }
            }
        }
        detailsContainer.addView(row)
    }

    private class CategoriesAdapter : RecyclerView.Adapter<CategoriesAdapter.ViewHolder>() {
        private val items = mutableListOf<SettingsCategory>()
        var onCategoryClick: ((SettingsCategory) -> Unit)? = null

        fun setCategories(newItems: List<SettingsCategory>) {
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
                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14 * ctx.resources.displayMetrics.density
                    setColor(Color.parseColor("#14161E"))
                }
                background = bg
                val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = (8 * ctx.resources.displayMetrics.density).toInt()
                }
                layoutParams = lp
                isClickable = true
                isFocusable = true
            }

            val icon = TextView(ctx).apply {
                textSize = 20f
                val s = (36 * ctx.resources.displayMetrics.density).toInt()
                layoutParams = LayoutParams(s, s)
                gravity = Gravity.CENTER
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

            val desc = TextView(ctx).apply {
                textSize = 12f
                setTextColor(Color.parseColor("#9DA3AE"))
            }
            textLayout.addView(desc)
            row.addView(textLayout)

            return ViewHolder(row, icon, title, desc)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.icon.text = item.iconEmoji
            holder.title.text = item.title
            holder.desc.text = item.summary

            holder.itemView.setOnClickListener {
                onCategoryClick?.invoke(item)
            }
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(
            view: View,
            val icon: TextView,
            val title: TextView,
            val desc: TextView
        ) : RecyclerView.ViewHolder(view)
    }
}
