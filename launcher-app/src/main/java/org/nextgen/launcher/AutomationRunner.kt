package org.nextgen.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.time.LocalDateTime
import org.nextgen.launcher.features.automation.AutomationEngine

/** Feeds clock, charger and battery events to the rules while the launcher process is alive. */
class AutomationRunner(private val engine: AutomationEngine) : BroadcastReceiver() {

    fun start(context: Context) {
        engine.onTime(LocalDateTime.now())
        // All of these can only be sent by the system.
        context.registerReceiver(this, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_SCREEN_ON) // ticks stop while the screen is off
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        })
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_TIME_TICK, Intent.ACTION_SCREEN_ON -> engine.onTime(LocalDateTime.now())
            Intent.ACTION_POWER_CONNECTED -> engine.onCharging(true)
            Intent.ACTION_POWER_DISCONNECTED -> engine.onCharging(false)
            Intent.ACTION_BATTERY_CHANGED -> {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) engine.onBattery(level * 100 / scale)
            }
        }
    }
}
