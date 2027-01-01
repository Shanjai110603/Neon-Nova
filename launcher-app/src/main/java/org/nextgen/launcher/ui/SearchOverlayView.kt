package org.nextgen.launcher.ui

import android.content.Context
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.nextgen.launcher.R
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.features.commands.CommandParser
import org.nextgen.launcher.features.commands.RiskLevel
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.search.SearchResult
import org.nextgen.launcher.features.search.SearchResultType
import org.nextgen.launcher.features.settings.LauncherUiState

/** Text field above a result list; opening it shows the keyboard. */
abstract class FieldOverlayView<T>(context: Context, hint: String) : OverlayView(context) {

    val field: EditText = context.pillField(hint).apply { imeOptions = EditorInfo.IME_ACTION_GO }
    private val closeButton = context.iconButton(R.drawable.ic_close, "Close") { close() }
    private val adapter = RowAdapter(::bindRow, ::onChosen)
    protected val rows: RowAdapter<T> get() = adapter

    /** Shows or hides the keyboard for [field]. */
    var onKeyboardWanted: (EditText, Boolean) -> Unit = { _, _ -> }

    init {
        content.setPadding(dp(12), dp(12), dp(12), 0)
        content.addView(LinearLayout(context).apply {
            addView(field)
            addView(closeButton)
        })
        content.addView(
            RecyclerView(context).apply {
                layoutManager = LinearLayoutManager(context)
                adapter = this@FieldOverlayView.adapter
                itemAnimator = null
                setPadding(0, dp(8), 0, dp(8))
                clipToPadding = false
            },
            LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
        )
        field.setOnEditorActionListener { _, _, _ ->
            onSubmit()
            true
        }
    }

    protected abstract fun bindRow(row: RowView, item: T)
    protected abstract fun onChosen(item: T)
    protected abstract fun onSubmit()

    override fun applyState(state: LauncherUiState) {
        super.applyState(state)
        field.applyTheme(state.theme)
        closeButton.setColorFilter(state.theme.textPrimary)
        adapter.items = adapter.items
    }

    override fun onOpened() {
        field.requestFocus()
        onKeyboardWanted(field, true)
    }

    override fun onClosed() {
        onKeyboardWanted(field, false)
        field.text.clear()
        field.clearFocus()
    }
}

/**
 * Search across apps, their shortcuts, settings, calculations, unit conversions and the web.
 */
class SearchOverlayView(
    context: Context,
    private val icons: IconEngine,
    private val suggestions: () -> List<AppInfo>,
    private val onLaunch: (AppInfo) -> Unit
) : FieldOverlayView<SearchResult>(context, "Search apps, web, 10 km to miles") {

    var onQueryChanged: (String) -> Unit = {}

    val results: List<SearchResult> get() = rows.items

    init {
        field.onTextChanged {
            if (it.isBlank()) showSuggestions()
            onQueryChanged(it)
        }
    }

    fun submitResults(query: String, results: List<SearchResult>) {
        // Results for older text may arrive late.
        if (query == field.text.toString() && query.isNotBlank()) rows.items = results
    }

    private fun showSuggestions() {
        rows.items = suggestions().map {
            SearchResult(id = "app:${it.id}", title = it.displayLabel, app = it, type = SearchResultType.APPLICATION, onClick = {})
        }
    }

    override fun onOpened() {
        super.onOpened()
        showSuggestions()
    }

    override fun bindRow(row: RowView, item: SearchResult) {
        row.bind(ui.theme, item.title, item.subtitle.orEmpty(), item.type.label)
        val app = item.app
        if (app != null) {
            row.icon.visibility = VISIBLE
            row.icon.scaleType = ImageView.ScaleType.FIT_CENTER
            icons.loadInto(row.icon, app, ui.iconStyle, dp(40))
        } else {
            row.setSymbol(if (item.type == SearchResultType.CALCULATION) R.drawable.ic_calc else item.icon ?: R.drawable.ic_settings, ui.theme.primary)
        }
    }

    override fun onChosen(item: SearchResult) {
        val app = item.app
        if (app != null && item.type == SearchResultType.APPLICATION) onLaunch(app) else item.onClick(context)
        close()
    }

    override fun onSubmit() {
        if (field.text.isNotBlank()) rows.items.firstOrNull()?.let(::onChosen)
    }
}

/**
 * Typed commands such as "torch on" or "work profile".
 */
class CommandPaletteView(
    context: Context,
    private val parser: CommandParser,
    private val run: (CommandParser.ParsedCommand) -> Unit
) : FieldOverlayView<CommandParser.ParsedCommand>(context, "Type a command") {

    val suggestions: List<CommandParser.ParsedCommand> get() = rows.items

    init {
        field.onTextChanged { rows.items = parser.suggest(it) }
    }

    override fun onOpened() {
        super.onOpened()
        rows.items = parser.suggest("")
    }

    override fun bindRow(row: RowView, item: CommandParser.ParsedCommand) {
        val detail = item.parameters.values.joinToString()
        val asksFirst = item.command.riskLevel == RiskLevel.HIGH_CONFIRMATION_REQUIRED
        row.bind(ui.theme, item.command.name, item.command.description, if (asksFirst) "Asks first" else detail)
        row.setSymbol(R.drawable.ic_command, ui.theme.primary)
    }

    override fun onChosen(item: CommandParser.ParsedCommand) = run(item)

    override fun onSubmit() {
        parser.parse(field.text.toString())?.let(run)
    }
}
