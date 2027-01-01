package org.nextgen.launcher.ui

import android.app.AlertDialog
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
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.nextgen.launcher.features.commands.CommandExecutionResult
import org.nextgen.launcher.features.commands.CommandParser
import org.nextgen.launcher.features.commands.CommandRegistry
import org.nextgen.launcher.features.commands.LauncherCommand
import org.nextgen.launcher.features.commands.RiskLevel

/**
 * Universal Command Palette (Raycast / Spotlight style).
 * Allows users to type natural language commands with risk evaluation and confirmation.
 */
class CommandPaletteView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    val commandEditText: EditText
    private val commandsRecyclerView: RecyclerView
    private val commandsAdapter = CommandsAdapter()

    var commandRegistry: CommandRegistry? = null
    var commandParser: CommandParser? = null
    var onCloseRequested: (() -> Unit)? = null

    init {
        orientation = VERTICAL
        val bgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#F50D0F14"))
        }
        background = bgDrawable

        val pad = (16 * resources.displayMetrics.density).toInt()
        setPadding(pad, (48 * resources.displayMetrics.density).toInt(), pad, pad)

        // Palette Header
        val header = TextView(context).apply {
            text = "⚡ Command Palette"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (12 * resources.displayMetrics.density).toInt()
            }
            layoutParams = lp
        }
        addView(header)

        // Command Input Field
        val inputBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 20 * resources.displayMetrics.density
            setColor(Color.parseColor("#1F222B"))
            setStroke((1 * resources.displayMetrics.density).toInt(), Color.parseColor("#383C4A"))
        }
        commandEditText = EditText(context).apply {
            hint = "Type a command e.g. 'lock screen', 'torch', 'profile work'…"
            setHintTextColor(Color.parseColor("#646B7B"))
            setTextColor(Color.WHITE)
            textSize = 15f
            background = inputBg
            setSingleLine()
            setPadding(pad, (12 * resources.displayMetrics.density).toInt(), pad, (12 * resources.displayMetrics.density).toInt())
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }
        addView(commandEditText)

        // Command Suggestions List
        commandsRecyclerView = RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = commandsAdapter
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
                topMargin = (16 * resources.displayMetrics.density).toInt()
            }
        }
        addView(commandsRecyclerView)

        commandEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterCommands(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        commandsAdapter.onItemClick = { cmd ->
            executeCommand(cmd)
        }
    }

    fun setup(registry: CommandRegistry, parser: CommandParser) {
        this.commandRegistry = registry
        this.commandParser = parser
        commandsAdapter.setCommands(registry.getAllCommands())
    }

    private fun filterCommands(query: String) {
        val registry = commandRegistry ?: return
        if (query.isBlank()) {
            commandsAdapter.setCommands(registry.getAllCommands())
            return
        }

        val parsed = commandParser?.parse(query)
        if (parsed != null) {
            commandsAdapter.setCommands(listOf(parsed.command))
        } else {
            val filtered = registry.getAllCommands().filter { cmd ->
                cmd.name.lowercase().contains(query.lowercase()) ||
                        cmd.keywords.any { it.contains(query.lowercase()) }
            }
            commandsAdapter.setCommands(filtered)
        }
    }

    private fun executeCommand(command: LauncherCommand) {
        when (command.riskLevel) {
            RiskLevel.SAFE -> {
                val res = command.execute(context, emptyMap())
                handleResult(res)
            }
            RiskLevel.MEDIUM -> {
                val res = command.execute(context, emptyMap())
                handleResult(res)
            }
            RiskLevel.HIGH_CONFIRMATION_REQUIRED -> {
                AlertDialog.Builder(context)
                    .setTitle("Confirmation Required")
                    .setMessage("Are you sure you want to execute '${command.name}'?")
                    .setPositiveButton("Confirm") { _, _ ->
                        val res = command.execute(context, emptyMap())
                        handleResult(res)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
    }

    private fun handleResult(res: CommandExecutionResult) {
        when (res) {
            is CommandExecutionResult.Success -> {
                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                onCloseRequested?.invoke()
            }
            is CommandExecutionResult.Failure -> {
                Toast.makeText(context, "Failed: ${res.reason}", Toast.LENGTH_LONG).show()
            }
            is CommandExecutionResult.NeedsConfirmation -> {
                AlertDialog.Builder(context)
                    .setTitle("Warning")
                    .setMessage(res.warning)
                    .setPositiveButton("Proceed") { _, _ ->
                        res.onConfirm()
                        onCloseRequested?.invoke()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
    }

    private class CommandsAdapter : RecyclerView.Adapter<CommandsAdapter.ViewHolder>() {
        private val items = mutableListOf<LauncherCommand>()
        var onItemClick: ((LauncherCommand) -> Unit)? = null

        fun setCommands(newItems: List<LauncherCommand>) {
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
                setImageResource(android.R.drawable.ic_media_play)
                setColorFilter(Color.parseColor("#00E5FF"))
                val s = (24 * ctx.resources.displayMetrics.density).toInt()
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

            val desc = TextView(ctx).apply {
                textSize = 12f
                setTextColor(Color.parseColor("#9DA3AE"))
            }
            textLayout.addView(desc)
            row.addView(textLayout)

            val badge = TextView(ctx).apply {
                textSize = 11f
                setTextColor(Color.parseColor("#4D88FF"))
            }
            row.addView(badge)

            return ViewHolder(row, title, desc, badge)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.title.text = item.name
            holder.desc.text = item.description
            holder.badge.text = item.riskLevel.name

            holder.itemView.setOnClickListener {
                onItemClick?.invoke(item)
            }
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(
            view: View,
            val title: TextView,
            val desc: TextView,
            val badge: TextView
        ) : RecyclerView.ViewHolder(view)
    }
}
