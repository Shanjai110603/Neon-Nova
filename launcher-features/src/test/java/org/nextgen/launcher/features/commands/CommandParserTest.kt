package org.nextgen.launcher.features.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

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

    private fun id(text: String) = parser.parse(text)?.command?.id
    private fun parameters(text: String) = parser.parse(text)!!.parameters

    @Test
    fun wordsInsideOtherWordsDoNotMatch() {
        assertEquals("open_app", id("open clock"))
        assertEquals("clock", parameters("open clock")["target"])
        assertEquals("wifi", id("turn off wifi"))
        assertEquals("wifi", id("Wi-Fi"))
        assertEquals("theme", id("light mode"))
        assertNull(id("photo mode"))
        assertNull(id("clock"))
    }

    @Test
    fun parametersReachTheCommand() {
        assertEquals("off", parameters("turn off flashlight")["state"])
        assertEquals("on", parameters("torch on")["state"])
        assertTrue(parameters("torch").isEmpty())
        assertEquals("gaming", parameters("switch to game mode")["target"])
        assertTrue("An unknown profile is not guessed", parameters("custom profile").isEmpty())

        var switchedTo: String? = null
        val actions = object : CommandActions {
            override fun switchProfile(profileId: String) { switchedTo = profileId }
            override fun setThemeMode(mode: String) = Unit
            override fun resetLayout() = Unit
            override fun openApp(query: String): String? = null
            override fun openLauncherSettings() = Unit
        }
        val parsed = CommandParser(CommandRegistry(actions = actions)).parse("switch profile to work")!!
        parsed.command.execute(android.content.ContextWrapper(null), parsed.parameters)
        assertEquals("work", switchedTo)
    }

    @Test
    fun suggestionsAppearWhileTyping() {
        val ids = parser.suggest("s").map { it.command.id }
        assertTrue(ids.containsAll(listOf("battery_saver", "lock_screen", "open_app")))
        assertEquals("lock_screen", parser.suggest("loc").first().command.id)
        assertEquals("switch_profile", parser.suggest("work").first().command.id)
        assertEquals(registry.getAllCommands().size, parser.suggest("").size)
    }
}
