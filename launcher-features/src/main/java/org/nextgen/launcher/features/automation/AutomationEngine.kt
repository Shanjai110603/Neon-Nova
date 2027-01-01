package org.nextgen.launcher.features.automation

import org.nextgen.launcher.features.profiles.ProfileManager

/**
 * Automation evaluation engine matching active conditions and executing configured actions.
 */
class AutomationEngine(
    private val profileManager: ProfileManager,
    private val onThemePreset: (presetId: String) -> Unit
) {
    private val rules = mutableListOf<AutomationRule>()

    init {
        loadDefaultRules()
    }

    private fun loadDefaultRules() {
        // Rule: At 22:00, activate Sleep profile
        rules.add(
            AutomationRule(
                id = "auto_sleep",
                name = "Night Wind Down",
                isEnabled = true,
                trigger = AutomationTrigger.TimeTrigger(hour = 22, minute = 0),
                actions = listOf(
                    AutomationAction.SwitchProfile("sleep"),
                    AutomationAction.SetThemePreset("minimal_monochrome")
                )
            )
        )

        // Rule: When charging, activate AMOLED Stealth theme
        rules.add(
            AutomationRule(
                id = "auto_charging_theme",
                name = "Charging AMOLED Mode",
                isEnabled = true,
                trigger = AutomationTrigger.ChargingStateTrigger(isCharging = true),
                actions = listOf(
                    AutomationAction.SetThemePreset("amoled_stealth")
                )
            )
        )
    }

    fun addRule(rule: AutomationRule) {
        rules.add(rule)
    }

    fun getRules(): List<AutomationRule> = rules.toList()

    fun evaluateChargingTrigger(isCharging: Boolean) {
        for (rule in rules) {
            if (!rule.isEnabled) continue
            val trigger = rule.trigger as? AutomationTrigger.ChargingStateTrigger ?: continue
            if (trigger.isCharging == isCharging) {
                executeActions(rule.actions)
            }
        }
    }

    fun evaluateBatteryTrigger(level: Int) {
        for (rule in rules) {
            if (!rule.isEnabled) continue
            val trigger = rule.trigger as? AutomationTrigger.BatteryLevelTrigger ?: continue
            if ((trigger.isBelow && level <= trigger.thresholdPercent) ||
                (!trigger.isBelow && level >= trigger.thresholdPercent)
            ) {
                executeActions(rule.actions)
            }
        }
    }

    private fun executeActions(actions: List<AutomationAction>) {
        for (action in actions) {
            when (action) {
                is AutomationAction.SwitchProfile -> profileManager.activate(action.profileId)
                is AutomationAction.SetThemePreset -> onThemePreset(action.presetId)
                is AutomationAction.ToggleFlashlight -> Unit
                is AutomationAction.LaunchApplication -> Unit
            }
        }
    }
}
