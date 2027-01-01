package org.nextgen.launcher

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
