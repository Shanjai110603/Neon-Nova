package org.nextgen.launcher

import org.nextgen.launcher.features.backup.NovaImport
import org.nextgen.launcher.features.backup.ImportedLayout
import org.nextgen.launcher.core.model.WorkspaceItem
import java.io.File
import android.net.Uri
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nextgen.launcher.features.backup.LauncherBackup
import org.nextgen.launcher.ui.dp

/** Passphrase and file dialogs for creating and restoring backups. Create it with the activity. */
class BackupFlow(private val activity: LauncherActivity, private val toast: (String) -> Unit) {

    private val app get() = activity.application as LauncherApplication
    private var passphrase: CharArray? = null

    private val createFile = activity.registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> if (uri != null) write(uri) else passphrase = null }

    private val openFile = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) askPassphrase("Restore backup", "Restore", confirm = false) { read(uri, it) }
    }

    private val openNova = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readNova(uri)
    }

    fun importNova() = try {
        openNova.launch(arrayOf("*/*"))
    } catch (_: android.content.ActivityNotFoundException) {
        toast("This device has no file picker")
    }

    fun readNova(uri: Uri) {
        activity.lifecycleScope.launch {
            val imported = withContext(Dispatchers.IO) {
                try {
                    activity.contentResolver.openInputStream(uri)?.use { NovaImport.read(it, File(activity.cacheDir, "import.db")) }
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }
            if (imported == null) toast("No Nova home screen was found in this file") else confirmImport(imported)
        }
    }

    private fun confirmImport(imported: ImportedLayout) {
        val layout = imported.layout
        val everything = layout.items + layout.dock
        val folders = everything.count { it is WorkspaceItem.Folder }
        val missing = app.countMissing(layout)
        val message = buildString {
            appendLine("${layout.pageCount} pages, ${everything.size - folders} icons, $folders folders, ${layout.dock.size} in the dock.")
            if (missing > 0) appendLine("$missing apps are not installed and will be left out.")
            if (imported.skippedWidgets > 0) appendLine("${imported.skippedWidgets} widgets have to be added again.")
            if (imported.skippedOther > 0) appendLine("${imported.skippedOther} other items can't be brought over.")
            append("\nThis replaces your current home screen.")
        }
        AlertDialog.Builder(activity)
            .setTitle("Import this home screen?")
            .setMessage(message)
            .setPositiveButton("Import") { _, _ ->
                activity.lifecycleScope.launch {
                    app.importLayout(imported)
                    toast("Home screen imported")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    fun create() = askPassphrase("Protect your backup", "Choose file", confirm = true) {
        passphrase = it
        try {
            createFile.launch("neon-nova.backup")
        } catch (_: android.content.ActivityNotFoundException) {
            toast("This device has no file picker")
        }
    }

    fun restore() = try {
        openFile.launch(arrayOf("*/*"))
    } catch (_: android.content.ActivityNotFoundException) {
        toast("This device has no file picker")
    }

    fun write(uri: Uri, secret: CharArray? = passphrase) {
        passphrase = null
        // The activity may have been recreated behind the file picker, and the passphrase is never saved.
        if (secret == null) return toast("Please start the backup again")
        activity.lifecycleScope.launch {
            val backup = app.createBackup()
            val saved = withContext(Dispatchers.IO) {
                try {
                    val text = backup.encrypt(secret)
                    activity.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null
                } catch (_: IOException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
            }
            toast(if (saved) "Backup saved" else "The backup could not be saved")
        }
    }

    fun read(uri: Uri, secret: CharArray) {
        activity.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val text = activity.contentResolver.openInputStream(uri)?.use { String(it.readBytes()) }
                    text?.let { LauncherBackup.decrypt(it, secret) }
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }
            when (result) {
                is LauncherBackup.ReadResult.Success -> confirmRestore(result.backup)
                LauncherBackup.ReadResult.WrongPassphrase -> toast("Wrong passphrase, or the file is damaged")
                LauncherBackup.ReadResult.NotABackup -> toast("This is not a launcher backup")
                null -> toast("The file could not be read")
            }
        }
    }

    private fun confirmRestore(backup: LauncherBackup) {
        AlertDialog.Builder(activity)
            .setTitle("Replace your current setup?")
            .setMessage("Layouts, settings, hidden apps and custom names are replaced. This can't be undone.")
            .setPositiveButton("Replace") { _, _ ->
                activity.lifecycleScope.launch {
                    toast(if (app.restoreBackup(backup)) "Backup restored" else "The backup is damaged. Nothing was changed.")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun askPassphrase(title: String, button: String, confirm: Boolean, onDone: (CharArray) -> Unit) {
        fun field(hintText: String) = EditText(activity).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val first = field("Passphrase")
        val second = field("Repeat passphrase")
        val form = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(first)
            if (confirm) addView(second)
        }
        val dialog = AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(if (confirm) "Without this passphrase the backup can't be opened. It can't be recovered." else null)
            .setView(form)
            .setPositiveButton(button, null)
            .setNegativeButton("Cancel", null)
            .show()
        // Set here so that a rejected passphrase keeps the dialog open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val text = first.text.toString()
            when {
                confirm && text.length < LauncherBackup.MIN_PASSPHRASE ->
                    first.error = "Use at least ${LauncherBackup.MIN_PASSPHRASE} characters"
                confirm && text != second.text.toString() -> second.error = "The passphrases don't match"
                text.isEmpty() -> first.error = "Enter the passphrase"
                else -> {
                    dialog.dismiss()
                    onDone(text.toCharArray())
                }
            }
        }
    }
}
