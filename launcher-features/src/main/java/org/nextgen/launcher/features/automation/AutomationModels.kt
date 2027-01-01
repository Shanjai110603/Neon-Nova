package org.nextgen.launcher.features.automation

sealed class AutomationTrigger {
    data class TimeTrigger(val hour: Int, val minute: Int, val daysOfWeek: Set<Int> = emptySet()) : AutomationTrigger()
    data class BatteryLevelTrigger(val thresholdPercent: Int, val isBelow: Boolean) : AutomationTrigger()
    data class ChargingStateTrigger(val isCharging: Boolean) : AutomationTrigger()
    data class WifiConnectedTrigger(val targetSsid: String) : AutomationTrigger()
    data class BluetoothConnectedTrigger(val targetDeviceName: String) : AutomationTrigger()
}

sealed class AutomationAction {
    data class SwitchProfile(val profileId: String) : AutomationAction()
    data class SetThemePreset(val presetId: String) : AutomationAction()
    data class ToggleFlashlight(val enable: Boolean) : AutomationAction()
    data class LaunchApplication(val packageName: String) : AutomationAction()
}

data class AutomationRule(
    val id: String,
    val name: String,
    val isEnabled: Boolean = true,
    val trigger: AutomationTrigger,
    val actions: List<AutomationAction>
)
