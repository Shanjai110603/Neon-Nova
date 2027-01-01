package org.nextgen.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.nextgen.launcher.R
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.settings.LauncherUiState

/** Page with a back button, a title and a list. */
abstract class ListPageView<T>(context: Context, title: String, emptyMessage: String) : OverlayView(context) {

    private val backButton = context.iconButton(R.drawable.ic_back, "Back") { onBack() }
    private val titleText = context.text(22f, bold = true).apply { text = title }
    private val emptyText = context.text(15f).apply {
        text = emptyMessage
        gravity = Gravity.CENTER
        setPadding(dp(32), dp(48), dp(32), dp(48))
    }
    private val adapter = RowAdapter(::bindRow, ::onChosen)

    val items: List<T> get() = adapter.items

    init {
        content.addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(8), dp(16), dp(8))
            addView(backButton)
            addView(titleText)
        })
        content.addView(emptyText, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        content.addView(
            RecyclerView(context).apply {
                layoutManager = LinearLayoutManager(context)
                adapter = this@ListPageView.adapter
                itemAnimator = null
            },
            LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
        )
    }

    fun submit(items: List<T>) {
        adapter.items = items
        emptyText.visibility = if (items.isEmpty()) VISIBLE else GONE
    }

    protected abstract fun bindRow(row: RowView, item: T)
    protected abstract fun onChosen(item: T)

    override fun applyState(state: LauncherUiState) {
        super.applyState(state)
        setBackgroundColor(state.theme.background)
        backButton.setColorFilter(state.theme.textPrimary)
        titleText.setTextColor(state.theme.textPrimary)
        emptyText.setTextColor(state.theme.textSecondary)
        submit(items)
    }
}

/** Hidden apps; tapping one offers to open or unhide it. */
class HiddenAppsView(
    context: Context,
    private val icons: IconEngine,
    private val onAppClick: (AppInfo, RowView) -> Unit
) : ListPageView<AppInfo>(context, "Hidden apps", "Nothing is hidden. Touch and hold an app, then choose Hide.") {

    private val boundRows = mutableMapOf<String, RowView>()

    override fun bindRow(row: RowView, item: AppInfo) {
        boundRows[item.id] = row
        row.bind(ui.theme, item.displayLabel, item.category.displayName)
        row.icon.visibility = VISIBLE
        row.icon.scaleType = ImageView.ScaleType.FIT_CENTER
        icons.loadInto(row.icon, item, ui.iconStyle, dp(40))
    }

    override fun onChosen(item: AppInfo) {
        boundRows[item.id]?.let { onAppClick(item, it) }
    }

    /** Leaves nothing behind once the page is closed. */
    override fun onClosed() {
        submit(emptyList())
        boundRows.clear()
    }
}

/** A widget that can be added, with its label and grid size already worked out. */
class WidgetChoice(val info: AppWidgetProviderInfo, val label: String, val appLabel: String, val size: String)

/** Lists every widget installed on the device. */
class WidgetPickerView(
    context: Context,
    private val loadPreview: (AppWidgetProviderInfo, ImageView) -> Unit,
    private val onPicked: (AppWidgetProviderInfo) -> Unit
) : ListPageView<WidgetChoice>(context, "Add a widget", "No installed app offers widgets.") {

    override fun bindRow(row: RowView, item: WidgetChoice) {
        row.bind(ui.theme, item.label, item.appLabel, item.size)
        row.icon.visibility = VISIBLE
        row.icon.clearColorFilter()
        row.icon.scaleType = ImageView.ScaleType.FIT_CENTER
        row.icon.layoutParams.width = dp(72)
        row.icon.layoutParams.height = dp(56)
        loadPreview(item.info, row.icon)
    }

    override fun onChosen(item: WidgetChoice) {
        close()
        onPicked(item.info)
    }
}
