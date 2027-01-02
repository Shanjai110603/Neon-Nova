package org.nextgen.launcher.ui

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.appdrawer.CustomTabs
import org.nextgen.launcher.features.appdrawer.DrawerController
import org.nextgen.launcher.features.appdrawer.DrawerSort
import org.nextgen.launcher.features.appdrawer.DrawerTab
import org.nextgen.launcher.features.appdrawer.DrawerViewMode
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.settings.LauncherUiState

/**
 * All apps, as a grid or a list, with category tabs, filtering and an A–Z strip.
 */
class AppDrawerView(
    context: Context,
    private val icons: IconEngine,
    private val onAppClick: (AppInfo) -> Unit,
    private val onAppLongClick: (AppInfo, View) -> Unit
) : OverlayView(context) {

    val searchField = context.pillField("Search apps")
    private val tabs = LinearLayout(context)
    private val tabScroller = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        addView(tabs)
    }
    private val adapter = AppsAdapter()
    private val grid = GridLayoutManager(context, 4)
    private val list = RecyclerView(context).apply {
        layoutManager = grid
        adapter = this@AppDrawerView.adapter
        itemAnimator = null
        clipToPadding = false
    }
    private val alphabet = AlphabetStripView(context, ::showLetter)
    private val emptyText = context.text(15f).apply {
        gravity = Gravity.CENTER
        text = "No apps found"
    }

    private var allApps: List<AppInfo> = emptyList()
    private var selected: DrawerTab = DrawerTab.ALL
    private var tabList: List<DrawerTab> = listOf(DrawerTab.ALL)
    /** Set by choosing a letter, which only makes sense in name order. */
    private var isByLetter = false
    private var downY = 0f
    private var downX = 0f

    val shownApps: List<AppInfo> get() = adapter.apps

    init {
        val header = LinearLayout(context).apply {
            setPadding(dp(16), dp(12), dp(16), dp(4))
            addView(searchField)
        }
        content.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        tabs.setPadding(dp(12), 0, dp(12), 0)
        content.addView(tabScroller, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val body = FrameLayout(context).apply {
            addView(list, LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { rightMargin = dp(20) })
            addView(alphabet, LayoutParams(dp(28), MATCH_PARENT, Gravity.END))
            addView(emptyText, LayoutParams(MATCH_PARENT, dp(160)))
        }
        content.addView(body, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        searchField.onTextChanged { refresh(scrollToTop = true) }
    }

    fun showLetter(letter: Char) {
        if (!isByLetter) {
            isByLetter = true
            refresh()
        }
        DrawerController.alphabetIndex(adapter.apps)[letter]?.let { grid.scrollToPositionWithOffset(it, 0) }
    }

    fun submitApps(apps: List<AppInfo>) {
        allApps = apps
        buildTabs()
        refresh()
    }

    override fun applyState(state: LauncherUiState) {
        super.applyState(state)
        setBackgroundColor(state.theme.background.withAlpha(state.settings.drawerOpacity * 255 / 100))
        searchField.applyTheme(state.theme)
        emptyText.setTextColor(state.theme.textSecondary)
        alphabet.setTextColor(state.theme.textSecondary)
        adapter.isList = state.settings.drawerViewMode == DrawerViewMode.LIST.name
        grid.spanCount = if (adapter.isList) 1 else if (state.isLandscape) state.settings.drawerColumns * 2 else state.settings.drawerColumns
        // View sizes depend on the mode, so recycled views from the other one cannot be reused.
        list.recycledViewPool.clear()
        buildTabs()
        refresh()
    }

    private fun buildTabs() {
        val theme = ui.theme
        tabList = DrawerController.tabsFor(allApps, CustomTabs.decode(ui.settings.drawerTabs), ui.settings.drawerCategories)
        if (selected !in tabList) selected = DrawerTab.ALL
        tabs.removeAllViews()
        tabScroller.visibility = if (tabList.size > 1) VISIBLE else GONE
        for (tab in tabList) {
            val isCurrent = tab == selected
            tabs.addView(context.text(14f, bold = isCurrent).apply {
                text = tab.title
                gravity = Gravity.CENTER
                minHeight = dp(48)
                setPadding(dp(16), 0, dp(16), 0)
                setTextColor(if (isCurrent) theme.primary else theme.textSecondary)
                background = ripple(theme, radiusPx = dp(24))
                isSelected = isCurrent
                setOnClickListener { select(tab) }
            })
        }
    }

    fun select(tab: DrawerTab) {
        selected = tab
        buildTabs()
        refresh(scrollToTop = true)
        val index = tabList.indexOf(tab)
        tabScroller.post { tabs.getChildAt(index)?.let { tabScroller.smoothScrollTo(it.left - dp(48), 0) } }
    }

    val selectedTitle: String get() = selected.title

    private fun refresh(scrollToTop: Boolean = false) {
        val sort = if (isByLetter) DrawerSort.NAME else DrawerSort.of(ui.settings.drawerSort)
        adapter.submit(DrawerController.sort(DrawerController.filter(allApps, selected, searchField.text.toString()), sort))
        emptyText.visibility = if (adapter.apps.isEmpty()) VISIBLE else GONE
        alphabet.letters = DrawerController.alphabetIndex(adapter.apps).keys.sorted()
        if (scrollToTop) list.scrollToPosition(0)
    }

    override fun onClosed() {
        searchField.text.clear()
        searchField.clearFocus()
        selected = DrawerTab.ALL
        isByLetter = false
        buildTabs()
        refresh(scrollToTop = true)
    }

    override fun onBack() = if (searchField.text.isNotEmpty()) searchField.text.clear() else close()

    /** Swiping sideways changes tab. Pulling down while already at the top closes the drawer. */
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = ev.x
            downY = ev.y
        } else if (ev.actionMasked == MotionEvent.ACTION_MOVE) {
            val dx = ev.x - downX
            val dy = ev.y - downY
            val onStrip = downX > width - paddingRight - alphabet.width
            val step = 4 * ViewConfiguration.get(context).scaledTouchSlop
            val onList = downY > paddingTop + tabScroller.bottom
            if (!onStrip && onList && abs(dx) > step && abs(dx) > 2 * abs(dy)) {
                tabList.getOrNull(tabList.indexOf(selected) + if (dx < 0) 1 else -1)?.let(::select)
                return true
            }
            if (!list.canScrollVertically(-1) && !onStrip && dy > 4 * ViewConfiguration.get(context).scaledTouchSlop && dy > 2 * abs(ev.x - downX)) {
                close()
                return true
            }
        }
        return false
    }

    private fun notificationText(app: AppInfo): String {
        val count = ui.notificationsFor(app.packageName, app.userSerial)
        return if (count == 0) "" else if (ui.settings.notificationCounts) count.toString() else "New"
    }

    private inner class AppsAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var apps: List<AppInfo> = emptyList()
            private set
        var isList = false

        @Suppress("NotifyDataSetChanged")
        fun submit(newApps: List<AppInfo>) {
            apps = newApps
            notifyDataSetChanged()
        }

        override fun getItemCount() = apps.size
        override fun getItemViewType(position: Int) = if (isList) 1 else 0

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val view = if (viewType == 1) RowView(parent.context) else AppIconView(parent.context).apply {
                setPadding(0, dp(10), 0, dp(10))
                layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            }
            return object : RecyclerView.ViewHolder(view) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val app = apps[position]
            val visual = when (val view = holder.itemView) {
                is RowView -> {
                    view.bind(ui.theme, app.displayLabel, trailingText = if (app.isHidden) "Hidden" else notificationText(app))
                    view.icon.visibility = VISIBLE
                    view.icon.scaleType = ImageView.ScaleType.FIT_CENTER
                    icons.loadInto(view.icon, app, ui.iconStyle, dp(40))
                    view.icon
                }
                is AppIconView -> {
                    view.bindApp(app, icons, ui, showLabel = true, onWallpaper = false)
                    view.dragVisual
                }
                else -> view
            }
            holder.itemView.setOnClickListener { onAppClick(app) }
            holder.itemView.setOnLongClickListener {
                onAppLongClick(app, visual)
                true
            }
        }
    }
}
