package org.nextgen.launcher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import org.nextgen.launcher.R
import org.nextgen.launcher.features.settings.LauncherUiState
import org.nextgen.launcher.features.settings.SettingItem
import org.nextgen.launcher.features.settings.SettingsCategory

/**
 * Launcher settings: a list of sections, each opening a page of controls.
 */
class SettingsSheetView(
    context: Context,
    private val itemsFor: (SettingsCategory, LauncherUiState) -> List<SettingItem>
) : OverlayView(context) {

    private val backButton = context.iconButton(R.drawable.ic_back, "Back") { onBack() }
    private val titleText = context.text(22f, bold = true)
    private val list = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), 0, dp(8), dp(24))
    }
    private val scroller = ScrollView(context).apply { addView(list) }

    var category: SettingsCategory? = null
        private set

    init {
        content.addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(8), dp(16), dp(8))
            addView(backButton)
            addView(titleText)
        })
        content.addView(scroller, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
    }

    override fun applyState(state: LauncherUiState) {
        super.applyState(state)
        setBackgroundColor(state.theme.background)
        backButton.setColorFilter(state.theme.textPrimary)
        titleText.setTextColor(state.theme.textPrimary)
        if (isOpen) render()
    }

    override fun onOpened() = show(null)

    override fun onBack() = if (category != null) show(null) else close()

    fun show(category: SettingsCategory?) {
        this.category = category
        render()
        scroller.scrollTo(0, 0)
    }

    /** Redraws the current page, e.g. after returning from a system settings screen. */
    fun render() {
        val page = category
        titleText.text = page?.title ?: "Settings"
        list.removeAllViews()
        if (page == null) {
            for (c in SettingsCategory.entries) list.addView(row(c.title, c.summary, iconRes = c.icon) { show(c) })
        } else {
            for (item in itemsFor(page, ui)) list.addView(viewFor(item))
        }
    }

    private fun row(title: String, description: String, trailing: String = "", iconRes: Int? = null, onClick: () -> Unit) = RowView(context).apply {
        bind(ui.theme, title, description, trailing)
        setSymbol(iconRes, ui.theme.primary, onPlate = true)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        setOnClickListener { onClick() }
    }

    private fun viewFor(item: SettingItem): View = when (item) {
        is SettingItem.Action -> row(item.title, item.description, item.status, item.icon) { item.onClick() }
        is SettingItem.Toggle -> toggle(item)
        is SettingItem.Slider -> slider(item)
        is SettingItem.Choice -> {
            val current = item.options.firstOrNull { it.first == item.selected }?.second.orEmpty()
            row(item.title, item.description, current) { choose(item) }
        }
    }

    private fun toggle(item: SettingItem.Toggle): View {
        val switch = SwitchCompat(context).apply {
            isChecked = item.isOn
            // The row is the control; the switch only shows its state.
            isClickable = false
            isFocusable = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(ui.theme.primary, ui.theme.textSecondary))
            trackTintList = ColorStateList(states, intArrayOf(ui.theme.primary.withAlpha(0x66), ui.theme.surfaceVariant))
        }
        return row(item.title, item.description) { item.onToggle(!item.isOn) }.apply {
            addView(switch)
            contentDescription = "${item.title}, ${if (item.isOn) "on" else "off"}. ${item.description}"
        }
    }

    private fun slider(item: SettingItem.Slider): View {
        val header = row(item.title, item.description, item.value.toString()) {}.apply { isClickable = false }
        val bar = SeekBar(context).apply {
            max = item.range.last - item.range.first
            progress = item.value - item.range.first
            contentDescription = item.title
            progressTintList = ColorStateList.valueOf(ui.theme.primary)
            thumbTintList = ColorStateList.valueOf(ui.theme.primary)
            progressBackgroundTintList = ColorStateList.valueOf(ui.theme.textSecondary)
            minimumHeight = dp(40)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                private var dragging = false
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    header.trailing.text = (item.range.first + progress).toString()
                    // Keyboard and screen-reader steps have no "release" event.
                    if (fromUser && !dragging) item.onChange(item.range.first + progress)
                }
                override fun onStartTrackingTouch(bar: SeekBar) {
                    dragging = true
                }
                override fun onStopTrackingTouch(bar: SeekBar) {
                    dragging = false
                    // Applied on release: rebuilding the grid for every step would stutter.
                    item.onChange(item.range.first + bar.progress)
                }
            })
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(header)
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }

    private fun choose(item: SettingItem.Choice) {
        AlertDialog.Builder(context)
            .setTitle(item.title)
            .setSingleChoiceItems(
                item.options.map { it.second }.toTypedArray(),
                item.options.indexOfFirst { it.first == item.selected }
            ) { dialog, which ->
                dialog.dismiss()
                item.onSelect(item.options[which].first)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
