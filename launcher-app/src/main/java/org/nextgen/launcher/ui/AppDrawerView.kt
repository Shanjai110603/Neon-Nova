package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.appdrawer.DrawerController
import org.nextgen.launcher.features.appdrawer.DrawerViewMode
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.themes.IconShape

/**
 * Advanced Application Drawer featuring category tabs, grid/list view toggle,
 * and high-speed alphabetical scrub index.
 */
class AppDrawerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val tabsContainer: LinearLayout
    private val appsRecyclerView: RecyclerView
    private val alphabetScroller: LinearLayout
    private val appsAdapter = DrawerAppsAdapter()

    var drawerController: DrawerController? = null
    var iconEngine: IconEngine? = null
    var onAppClick: ((AppInfo) -> Unit)? = null
    var onAppLongClick: ((AppInfo, View) -> Unit)? = null

    init {
        orientation = VERTICAL
        val bgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#F50D0F14"))
        }
        background = bgDrawable

        val pad = (16 * resources.displayMetrics.density).toInt()
        setPadding(pad, (44 * resources.displayMetrics.density).toInt(), pad, (16 * resources.displayMetrics.density).toInt())

        // Header with Title & Mode Toggle
        val headerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (12 * resources.displayMetrics.density).toInt()
            }
            layoutParams = lp
        }

        val title = TextView(context).apply {
            text = "Applications"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        headerRow.addView(title)

        val modeToggle = TextView(context).apply {
            text = "Mode: Grid"
            textSize = 13f
            setTextColor(Color.parseColor("#4D88FF"))
            isClickable = true
            setOnClickListener {
                val current = drawerController?.viewMode?.value ?: DrawerViewMode.GRID
                val next = if (current == DrawerViewMode.GRID) DrawerViewMode.LIST else DrawerViewMode.GRID
                drawerController?.setViewMode(next)
                text = "Mode: ${next.name}"
                updateLayoutManager(next)
            }
        }
        headerRow.addView(modeToggle)
        addView(headerRow)

        // Category Tabs Row
        val tabsScrollView = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (12 * resources.displayMetrics.density).toInt()
            }
        }
        tabsContainer = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }
        tabsScrollView.addView(tabsContainer)
        addView(tabsScrollView)

        // Main Body: Apps RecyclerView + Alphabet Scrub Column
        val bodyRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        appsRecyclerView = RecyclerView(context).apply {
            layoutManager = GridLayoutManager(context, 4)
            adapter = appsAdapter
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
        }
        bodyRow.addView(appsRecyclerView)

        alphabetScroller = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams((24 * resources.displayMetrics.density).toInt(), LayoutParams.MATCH_PARENT)
        }
        bodyRow.addView(alphabetScroller)
        addView(bodyRow)

        setupCategoryTabs()
        setupAlphabetScroller()

        appsAdapter.onAppClick = { onAppClick?.invoke(it) }
        appsAdapter.onAppLongClick = { app, v -> onAppLongClick?.invoke(app, v) }
    }

    fun setup(controller: DrawerController, engine: IconEngine) {
        this.drawerController = controller
        this.iconEngine = engine
        appsAdapter.iconEngine = engine
        refreshAppsList()
    }

    private fun updateLayoutManager(mode: DrawerViewMode) {
        if (mode == DrawerViewMode.GRID) {
            appsRecyclerView.layoutManager = GridLayoutManager(context, 4)
        } else {
            appsRecyclerView.layoutManager = LinearLayoutManager(context)
        }
        appsAdapter.setViewMode(mode)
    }

    private fun setupCategoryTabs() {
        val categories = listOf(
            AppCategory.ALL,
            AppCategory.COMMUNICATION,
            AppCategory.PRODUCTIVITY,
            AppCategory.MEDIA,
            AppCategory.GAMES,
            AppCategory.TOOLS
        )

        for (cat in categories) {
            val tab = TextView(context).apply {
                text = cat.displayName
                textSize = 13f
                setTextColor(Color.parseColor("#9DA3AE"))
                val padH = (14 * resources.displayMetrics.density).toInt()
                val padV = (6 * resources.displayMetrics.density).toInt()
                setPadding(padH, padV, padH, padV)
                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 16 * resources.displayMetrics.density
                    setColor(Color.parseColor("#1C1E26"))
                }
                background = bg
                val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = (8 * resources.displayMetrics.density).toInt()
                }
                layoutParams = lp
                setOnClickListener {
                    drawerController?.setSelectedCategory(cat)
                    refreshAppsList()
                }
            }
            tabsContainer.addView(tab)
        }
    }

    private fun setupAlphabetScroller() {
        val letters = ('A'..'Z').toList()
        for (char in letters) {
            val tv = TextView(context).apply {
                text = char.toString()
                textSize = 9f
                setTextColor(Color.parseColor("#646B7B"))
                gravity = Gravity.CENTER
                setOnClickListener {
                    val map = drawerController?.getAlphabeticalIndexMap()
                    val targetPos = map?.get(char)
                    if (targetPos != null) {
                        appsRecyclerView.scrollToPosition(targetPos)
                    }
                }
            }
            alphabetScroller.addView(tv)
        }
    }

    fun refreshAppsList() {
        val controller = drawerController ?: return
        val visibleApps = controller.getVisibleApps()
        appsAdapter.setApps(visibleApps)
    }

    private class DrawerAppsAdapter : RecyclerView.Adapter<DrawerAppsAdapter.ViewHolder>() {
        private val items = mutableListOf<AppInfo>()
        var iconEngine: IconEngine? = null
        var onAppClick: ((AppInfo) -> Unit)? = null
        var onAppLongClick: ((AppInfo, View) -> Unit)? = null
        private var isGrid = true

        fun setApps(newItems: List<AppInfo>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        fun setViewMode(mode: DrawerViewMode) {
            isGrid = mode == DrawerViewMode.GRID
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val iconView = AppIconView(parent.context)
            return ViewHolder(iconView)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val app = items[position]
            val engine = iconEngine ?: return
            val iconView = holder.itemView as AppIconView
            iconView.bind(app, engine, IconShape.ROUNDED_SQUARE, showLabel = true)

            iconView.setOnClickListener { onAppClick?.invoke(app) }
            iconView.setOnLongClickListener {
                onAppLongClick?.invoke(app, it)
                true
            }
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view)
    }
}
