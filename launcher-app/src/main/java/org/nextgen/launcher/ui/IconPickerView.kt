package org.nextgen.launcher.ui

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.nextgen.launcher.R
import org.nextgen.launcher.features.icons.CustomIcon
import org.nextgen.launcher.features.settings.LauncherUiState

/** Searchable grid of pictures for replacing an app's icon. */
class IconPickerView(
    context: Context,
    private val load: (CustomIcon, ImageView) -> Unit
) : OverlayView(context) {

    class Choice(val name: String, val icon: CustomIcon)

    private val backButton = context.iconButton(R.drawable.ic_back, "Back") { close() }
    private val field = context.pillField("Search icons")
    private val grid = GridLayoutManager(context, 5)
    private val adapter = PictureAdapter()
    private var all: List<Choice> = emptyList()
    private var onPicked: (CustomIcon) -> Unit = {}

    val shown: List<Choice> get() = adapter.items

    init {
        content.addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(12), dp(16), dp(8))
            addView(backButton)
            addView(field)
        })
        content.addView(
            RecyclerView(context).apply {
                layoutManager = grid
                adapter = this@IconPickerView.adapter
                itemAnimator = null
            },
            LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
        )
        field.onTextChanged(::filter)
    }

    fun show(choices: List<Choice>, onPicked: (CustomIcon) -> Unit) {
        all = choices
        this.onPicked = onPicked
        filter("")
        open()
    }

    private fun filter(text: String) {
        val wanted = text.trim().replace(' ', '_')
        adapter.items = all.filter { it.name.contains(wanted, ignoreCase = true) }
    }

    fun pick(choice: Choice) {
        val done = onPicked
        close()
        done(choice.icon)
    }

    override fun applyState(state: LauncherUiState) {
        super.applyState(state)
        setBackgroundColor(state.theme.background)
        backButton.setColorFilter(state.theme.textPrimary)
        field.applyTheme(state.theme)
        grid.spanCount = if (state.isLandscape) 10 else 5
    }

    override fun onClosed() {
        field.text.clear()
        field.clearFocus()
        all = emptyList()
        adapter.items = emptyList()
        onPicked = {}
    }

    private inner class PictureAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var items: List<Choice> = emptyList()
            @Suppress("NotifyDataSetChanged")
            set(value) {
                field = value
                notifyDataSetChanged()
            }

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val view = ImageView(parent.context).apply {
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, dp(72))
            }
            return object : RecyclerView.ViewHolder(view) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val choice = items[position]
            val view = holder.itemView as ImageView
            view.contentDescription = choice.name.replace('_', ' ')
            view.background = ripple(ui.theme, radiusPx = dp(16))
            if (choice.icon is CustomIcon.Symbol) view.setColorFilter(ui.theme.textPrimary) else view.clearColorFilter()
            view.setOnClickListener { pick(choice) }
            load(choice.icon, view)
        }
    }
}
