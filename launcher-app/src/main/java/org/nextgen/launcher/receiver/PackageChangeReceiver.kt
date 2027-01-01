package org.nextgen.launcher.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.nextgen.launcher.LauncherApplication

/**
 * Listens for package additions, removals, and updates to immediately
 * refresh the internal application catalog.
 */
class PackageChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? LauncherApplication ?: return
        val action = intent?.action ?: return
        val pkgName = intent.data?.schemeSpecificPart ?: "unknown"

        app.diagnosticRecorder.log("PACKAGE", action, "Package altered: $pkgName")

        CoroutineScope(Dispatchers.IO).launch {
            app.appRepository.refreshApps()
        }
    }
}
