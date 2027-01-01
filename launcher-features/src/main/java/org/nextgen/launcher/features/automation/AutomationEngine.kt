package org.nextgen.launcher.features.automation

import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Decides which rules an event triggers. It is fed by system events and has no Android dependencies.
 */
class AutomationEngine(
    private val rules: () -> List<AutomationRule>,
    private val run: (AutomationAction) -> Unit
) {
    private var lastTime: LocalDateTime? = null
    private var lastBattery: Int? = null

    /**
     * Runs rules whose time has come since the previous call. Clock events pause while the phone sleeps,
     * so a rule may run late, on the next event. The first call only sets the starting point.
     */
    fun onTime(now: LocalDateTime) {
        val since = lastTime
        lastTime = now
        if (since == null || now <= since) return
        enabled<AutomationTrigger.Time>()
            .mapNotNull { (rule, trigger) ->
                val today = now.toLocalDate().atTime(LocalTime.of(trigger.hour, trigger.minute))
                val latest = if (today > now) today.minusDays(1) else today
                if (latest > since) latest to rule else null
            }
            .sortedBy { it.first }
            .forEach { run(it.second.action) }
    }

    fun onCharging(isCharging: Boolean) =
        enabled<AutomationTrigger.Charging>().filter { it.second.isCharging == isCharging }.forEach { run(it.first.action) }

    /** Runs once per drop, not on every battery update below the limit. */
    fun onBattery(percent: Int) {
        val before = lastBattery
        lastBattery = percent
        if (before == null) return
        enabled<AutomationTrigger.BatteryBelow>()
            .filter { before >= it.second.percent && percent < it.second.percent }
            .forEach { run(it.first.action) }
    }

    private inline fun <reified T : AutomationTrigger> enabled(): List<Pair<AutomationRule, T>> =
        rules().filter { it.isEnabled }.mapNotNull { rule -> (rule.trigger as? T)?.let { rule to it } }
}
