package org.nextgen.launcher.features.automation

import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Only triggers that need no extra permission. */
sealed class AutomationTrigger {
    data class Time(val hour: Int, val minute: Int) : AutomationTrigger()
    data class Charging(val isCharging: Boolean) : AutomationTrigger()
    data class BatteryBelow(val percent: Int) : AutomationTrigger()

    val title: String
        get() = when (this) {
            is Time -> String.format(Locale.US, "Every day at %02d:%02d", hour, minute)
            is Charging -> if (isCharging) "When charging starts" else "When charging stops"
            is BatteryBelow -> "When the battery drops below $percent%"
        }
}

sealed class AutomationAction {
    data class SwitchProfile(val profileId: String) : AutomationAction()
    data class SetTheme(val mode: String) : AutomationAction()
}

data class AutomationRule(
    val trigger: AutomationTrigger,
    val action: AutomationAction,
    val isEnabled: Boolean = true,
    val id: String = UUID.randomUUID().toString()
)

/** Converts rules to and from the text kept in settings. */
object AutomationRules {
    fun encode(rules: List<AutomationRule>): String = JSONArray(rules.map { rule ->
        val json = JSONObject().put("id", rule.id).put("enabled", rule.isEnabled)
        when (val t = rule.trigger) {
            is AutomationTrigger.Time -> json.put("trigger", "TIME").put("hour", t.hour).put("minute", t.minute)
            is AutomationTrigger.Charging -> json.put("trigger", "CHARGING").put("charging", t.isCharging)
            is AutomationTrigger.BatteryBelow -> json.put("trigger", "BATTERY_BELOW").put("percent", t.percent)
        }
        when (val a = rule.action) {
            is AutomationAction.SwitchProfile -> json.put("profile", a.profileId)
            is AutomationAction.SetTheme -> json.put("theme", a.mode)
        }
    }).toString()

    /** Skips rules it cannot read instead of losing all of them. */
    fun decode(text: String): List<AutomationRule> {
        val array = try { JSONArray(text) } catch (_: JSONException) { return emptyList() }
        return (0 until array.length()).mapNotNull { i ->
            try { decode(array.getJSONObject(i)) } catch (_: JSONException) { null }
        }
    }

    private fun decode(json: JSONObject): AutomationRule? {
        val trigger = when (json.getString("trigger")) {
            "TIME" -> AutomationTrigger.Time(json.getInt("hour").coerceIn(0, 23), json.getInt("minute").coerceIn(0, 59))
            "CHARGING" -> AutomationTrigger.Charging(json.getBoolean("charging"))
            "BATTERY_BELOW" -> AutomationTrigger.BatteryBelow(json.getInt("percent"))
            else -> return null
        }
        val action = if (json.has("profile")) AutomationAction.SwitchProfile(json.getString("profile"))
        else AutomationAction.SetTheme(json.getString("theme"))
        return AutomationRule(trigger, action, json.getBoolean("enabled"), json.getString("id"))
    }
}
