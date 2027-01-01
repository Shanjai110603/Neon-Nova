package org.nextgen.launcher.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import org.nextgen.launcher.LauncherApplication

/**
 * Listens for system battery, power, and connectivity state changes to trigger automations.
 */
class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? LauncherApplication ?: return

        when (intent?.action) {
            Intent.ACTION_POWER_CONNECTED -> {
                app.automationEngine.evaluateChargingTrigger(true)
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                app.automationEngine.evaluateChargingTrigger(false)
            }
            Intent.ACTION_BATTERY_CHANGED -> {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) {
                    val batteryPct = (level * 100) / scale
                    app.automationEngine.evaluateBatteryTrigger(batteryPct)
                }
            }
        }
    }
}
