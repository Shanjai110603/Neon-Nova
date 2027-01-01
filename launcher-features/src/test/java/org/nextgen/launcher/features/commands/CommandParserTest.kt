package org.nextgen.launcher.features.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.nextgen.launcher.core.platform.StandalonePlatformBridge

class CommandParserTest {

    private lateinit var registry: CommandRegistry
    private lateinit var parser: CommandParser

    @Before
    fun setUp() {
        registry = CommandRegistry(platformBridge = null)
        parser = CommandParser(commandRegistry = registry)
    }

    @Test
    fun testEmptyInputReturnsNull() {
        assertNull(parser.parse(""))
        assertNull(parser.parse("   "))
    }

    @Test
    fun testFlashlightCommandParsing() {
        val result = parser.parse("turn on flashlight")
        assertNotNull("Should parse flashlight command", result)
        assertEquals("torch_toggle", result!!.command.id)
        assertEquals(RiskLevel.SAFE, result.command.riskLevel)
    }

    @Test
    fun testBatterySaverCommandParsing() {
        val result = parser.parse("save battery")
        assertNotNull("Should parse battery saver", result)
        assertEquals("battery_saver", result!!.command.id)
        assertEquals(RiskLevel.SAFE, result.command.riskLevel)
    }

    @Test
    fun testProfileSwitchCommandWithParameter() {
        val result = parser.parse("switch profile to work")
        assertNotNull("Should parse switch profile", result)
        assertEquals("switch_profile", result!!.command.id)
        assertEquals(RiskLevel.MEDIUM, result.command.riskLevel)
        assertEquals("work", result.parameters["target"])
    }

    @Test
    fun testHighRiskResetWorkspaceConfirmationRequired() {
        val result = parser.parse("reset layout")
        assertNotNull("Should parse reset workspace command", result)
        assertEquals("reset_workspace", result!!.command.id)
        assertEquals(RiskLevel.HIGH_CONFIRMATION_REQUIRED, result.command.riskLevel)
    }

    @Test
    fun testCompletelyUnknownCommandReturnsNull() {
        val result = parser.parse("sing an opera song")
        assertNull("Unknown query should not match any registered command", result)
    }
}
