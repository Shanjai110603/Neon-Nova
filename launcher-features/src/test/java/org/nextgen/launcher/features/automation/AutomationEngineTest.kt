package org.nextgen.launcher.features.automation

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class AutomationEngineTest {
    private val ran = mutableListOf<AutomationAction>()
    private val sleep = AutomationAction.SwitchProfile("sleep")
    private val dark = AutomationAction.SetTheme("DARK")
    private fun engine(vararg rules: AutomationRule) = AutomationEngine({ rules.toList() }) { ran += it }
    private fun at(day: Int, hour: Int, minute: Int) = LocalDateTime.of(2030, 1, day, hour, minute)

    @Test
    fun timeRulesRunOnceEvenWhenTheClockWasPaused() {
        val engine = engine(AutomationRule(AutomationTrigger.Time(22, 0), sleep))
        engine.onTime(at(1, 22, 30))
        assertEquals("The past is not replayed at start", 0, ran.size)
        engine.onTime(at(2, 21, 59))
        assertEquals(0, ran.size)
        engine.onTime(at(2, 23, 10))
        engine.onTime(at(2, 23, 11))
        assertEquals(listOf(sleep), ran)
        engine.onTime(at(4, 1, 0))
        assertEquals("Crossing midnight still counts", 2, ran.size)
    }

    @Test
    fun lateRulesRunInOrder() {
        val engine = engine(
            AutomationRule(AutomationTrigger.Time(7, 0), dark),
            AutomationRule(AutomationTrigger.Time(23, 0), sleep)
        )
        engine.onTime(at(1, 22, 0))
        engine.onTime(at(2, 8, 0))
        assertEquals(listOf(sleep, dark), ran)
    }

    @Test
    fun batteryRulesRunOnTheWayDownOnly() {
        val engine = engine(AutomationRule(AutomationTrigger.BatteryBelow(20), dark))
        for (level in listOf(25, 20, 19, 18, 50, 21, 15)) engine.onBattery(level)
        assertEquals(2, ran.size)
    }

    @Test
    fun disabledRulesDoNothing() {
        engine(AutomationRule(AutomationTrigger.Charging(true), dark, isEnabled = false)).onCharging(true)
        assertEquals(0, ran.size)
    }

    @Test
    fun rulesSurviveSavingAndBadEntriesAreSkipped() {
        val rules = listOf(
            AutomationRule(AutomationTrigger.Time(6, 5), dark),
            AutomationRule(AutomationTrigger.Charging(false), sleep, isEnabled = false),
            AutomationRule(AutomationTrigger.BatteryBelow(15), sleep)
        )
        val text = AutomationRules.encode(rules)
        assertEquals(rules, AutomationRules.decode(text))
        assertEquals(rules, AutomationRules.decode(text.dropLast(1) + ",{\"trigger\":\"MOON\"}]"))
        assertEquals(emptyList<AutomationRule>(), AutomationRules.decode("nonsense"))
    }
}
