package org.nextgen.launcher.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.settings.LauncherUiState

/**
 * Open folder: an editable title above its apps. Apps can be dragged out.
 */
class FolderView(
    context: Context,
    private val icons: IconEngine,
    private val onAppClick: (WorkspaceItem.AppIcon) -> Unit,
    private val onAppLongClick: (WorkspaceItem.AppIcon, View) -> Unit,
    private val onRename: (folderId: String, title: String) -> Unit
) : OverlayView(context) {

    val titleField = EditText(context).apply {
        textSize = 20f
        gravity = Gravity.CENTER
        background = null
        setSingleLine()
        imeOptions = EditorInfo.IME_ACTION_DONE
        contentDescription = "Folder name"
    }
    private val adapter = ChildAdapter()
    private val grid = GridLayoutManager(context, 4)
    private val list = RecyclerView(context).apply {
        layoutManager = grid
        adapter = this@FolderView.adapter
        itemAnimator = null
    }
    private var home = HomeContent()
    var folderId: String? = null
        private set

    var onKeyboardWanted: (EditText, Boolean) -> Unit = { _, _ -> }

    init {
        setOnClickListener { close() }
        content.isClickable = true
        content.setPadding(dp(12), dp(12), dp(12), dp(16))
        content.layoutParams = LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER).apply {
            leftMargin = dp(24)
            rightMargin = dp(24)
        }
        content.addView(titleField, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        content.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        titleField.setOnEditorActionListener { _, _, _ ->
            titleField.clearFocus()
            onKeyboardWanted(titleField, false)
            true
        }
        titleField.setOnFocusChangeListener { _, focused -> if (!focused) saveTitle() }
    }

    fun bind(folder: WorkspaceItem.Folder, home: HomeContent) {
        this.home = home
        if (folderId != folder.id || !titleField.hasFocus()) titleField.setText(folder.title)
        folderId = folder.id
        titleField.isEnabled = !home.ui.settings.layoutLocked
        adapter.submit(folder.items)
    }

    private fun saveTitle() {
        val title = titleField.text.toString().trim()
        folderId?.let { if (title.isNotEmpty()) onRename(it, title) }
    }

    override fun applyState(state: LauncherUiState) {
        super.applyState(state)
        grid.spanCount = state.settings.folderColumns
        setBackgroundColor(Color.BLACK.withAlpha(0x8C))
        (content.layoutParams as LayoutParams).width = if (state.isLandscape) dp(420) else MATCH_PARENT
        content.background = rounded(state.theme.surface, dp(28), state.theme.cardBorder)
        titleField.setTextColor(state.theme.textPrimary)
    }

    override fun onClosed() {
        if (titleField.hasFocus()) {
            saveTitle()
            titleField.clearFocus()
            onKeyboardWanted(titleField, false)
        }
        folderId = null
    }

    private inner class ChildAdapter : RecyclerView.Adapter<ChildAdapter.Holder>() {
        inner class Holder(val icon: AppIconView) : RecyclerView.ViewHolder(icon)

        private var children: List<WorkspaceItem.AppIcon> = emptyList()

        @Suppress("NotifyDataSetChanged")
        fun submit(items: List<WorkspaceItem.AppIcon>) {
            children = items
            notifyDataSetChanged()
        }

        override fun getItemCount() = children.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(AppIconView(parent.context).apply {
            setPadding(0, dp(10), 0, dp(10))
            layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        })

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = children[position]
            holder.icon.bindApp(home.appFor(item), icons, home.ui, showLabel = true, onWallpaper = false)
            holder.icon.setOnClickListener { onAppClick(item) }
            holder.icon.setOnLongClickListener {
                onAppLongClick(item, holder.icon.dragVisual)
                true
            }
        }
    }
}
