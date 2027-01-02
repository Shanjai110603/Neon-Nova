package org.nextgen.launcher

import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import java.util.UUID
import kotlinx.coroutines.launch
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem

/** Asks before another app, such as a browser, puts a shortcut on the home screen. */
class PinShortcutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = pinRequest(intent)
        val shortcut = request?.takeIf { it.isValid && it.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT }?.shortcutInfo
        if (shortcut == null) return finish()
        val app = application as LauncherApplication
        val label = (shortcut.shortLabel ?: shortcut.longLabel ?: shortcut.id).toString()
        AlertDialog.Builder(this)
            .setTitle("Add to home screen?")
            .setMessage(label)
            .setPositiveButton("Add") { _, _ ->
                lifecycleScope.launch {
                    val item = WorkspaceItem.Shortcut(
                        id = UUID.randomUUID().toString(),
                        position = ItemPosition(0, 0, 0),
                        packageName = shortcut.`package`,
                        shortcutId = shortcut.id,
                        label = label,
                        userSerial = serialOf(shortcut.userHandle)
                    )
                    // Accepting first makes the picture available when the icon is drawn.
                    val message = when {
                        !app.hasRoomForShortcut() -> "The layout is locked or full"
                        !request.accept() -> "The shortcut is no longer available"
                        else -> {
                            app.addShortcut(item)
                            "Added to home"
                        }
                    }
                    Toast.makeText(this@PinShortcutActivity, message, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun pinRequest(intent: Intent) = getSystemService(LauncherApps::class.java).getPinItemRequest(intent)

    private fun serialOf(user: UserHandle): Long =
        if (user == android.os.Process.myUserHandle()) AppInfo.OWNER
        else getSystemService(UserManager::class.java).getSerialNumberForUser(user)
}
