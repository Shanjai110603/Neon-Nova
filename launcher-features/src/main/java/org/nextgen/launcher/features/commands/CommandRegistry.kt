package org.nextgen.launcher.features.commands

import org.nextgen.launcher.core.platform.StandalonePlatformBridge
import org.nextgen.launcher.features.profiles.DefaultProfiles

/** Launcher operations that commands can trigger. */
interface CommandActions {
    fun switchProfile(profileId: String)
    fun setThemeMode(mode: String)
    fun resetLayout()

    /** Opens the best matching visible app and returns its name, or null if nothing matches. */
    fun openApp(query: String): String?
    fun openLauncherSettings()
}

/**
 * Registry of every command available in the palette.
 */
class CommandRegistry(
    private val platformBridge: StandalonePlatformBridge? = null,
    private val actions: CommandActions? = null
) {
    private val registry = linkedMapOf<String, LauncherCommand>()

    init {
        register(
            LauncherCommand(
                id = "torch_toggle",
                name = "Flashlight",
                description = "Turns the flashlight on or off",
                keywords = listOf("flashlight", "torch"),
                extractParameters = ::onOff
            ) { _, params ->
                val bridge = platformBridge
                val ok = when (params["state"]) {
                    "on" -> bridge?.setTorchMode(true)
                    "off" -> bridge?.setTorchMode(false)
                    else -> bridge?.toggleTorch()
                } ?: false
                if (ok) CommandExecutionResult.Success() else CommandExecutionResult.Failure("No flashlight available")
            }
        )
        register(
            LauncherCommand(
                id = "open_app",
                name = "Open App",
                description = "Type \"open\" and an app name",
                keywords = listOf("open", "launch", "start"),
                extractParameters = { words ->
                    val target = words.dropWhile { it !in OPEN_WORDS }.drop(1).joinToString(" ")
                    if (target.isBlank()) emptyMap() else mapOf("target" to target)
                }
            ) { _, params ->
                val target = params["target"]
                when {
                    target == null -> CommandExecutionResult.Failure("Type \"open\" followed by an app name")
                    actions?.openApp(target) != null -> CommandExecutionResult.Success()
                    else -> CommandExecutionResult.Failure("No app matches \"$target\"")
                }
            }
        )
        register(
            LauncherCommand(
                id = "switch_profile",
                name = "Switch Profile",
                description = "Profiles: " + DefaultProfiles.ALL_DEFAULT_PROFILES.joinToString { it.id },
                keywords = listOf("profile") + PROFILE_WORDS.keys.map { "$it mode" },
                riskLevel = RiskLevel.MEDIUM,
                extractParameters = { words ->
                    words.firstNotNullOfOrNull { PROFILE_WORDS[it] }?.let { mapOf("target" to it) }.orEmpty()
                }
            ) { _, params ->
                val target = params["target"]
                if (target == null) {
                    CommandExecutionResult.Failure("Add a profile name, for example \"work profile\"")
                } else {
                    actions?.switchProfile(target)
                    CommandExecutionResult.Success()
                }
            }
        )
        register(
            LauncherCommand(
                id = "theme",
                name = "Change Theme",
                description = "Dark, light, black, neon, wallpaper or auto",
                keywords = listOf("theme") + THEME_WORDS.keys.map { "$it mode" },
                extractParameters = { words ->
                    words.firstNotNullOfOrNull { THEME_WORDS[it] }?.let { mapOf("target" to it) }.orEmpty()
                }
            ) { _, params ->
                val target = params["target"]
                if (target == null) {
                    CommandExecutionResult.Failure("Add a theme name, for example \"dark theme\"")
                } else {
                    actions?.setThemeMode(target)
                    CommandExecutionResult.Success()
                }
            }
        )
        register(
            LauncherCommand(
                id = "expand_notifications",
                name = "Show Notifications",
                description = "Opens the notification shade",
                keywords = listOf("notifications", "notification shade", "notification panel")
            ) { _, _ -> openedOr("Notifications are not available", platformBridge?.expandNotificationShade()) }
        )
        register(
            LauncherCommand(
                id = "lock_screen",
                name = "Lock Screen",
                description = "Needs the screen-lock permission in Gestures settings",
                keywords = listOf("lock screen", "lock device", "lock phone", "lock", "turn off screen")
            ) { _, _ ->
                openedOr("Turn on \"Allow screen lock\" in Gestures settings first", platformBridge?.lockScreen())
            }
        )
        register(
            LauncherCommand(
                id = "wifi",
                name = "Wi-Fi",
                description = "Opens the system Wi-Fi controls",
                keywords = listOf("wifi", "internet")
            ) { _, _ -> openedOr("Wi-Fi settings are not available", platformBridge?.setWifiEnabled(true)) }
        )
        register(
            LauncherCommand(
                id = "bluetooth",
                name = "Bluetooth",
                description = "Opens the system Bluetooth settings",
                keywords = listOf("bluetooth")
            ) { _, _ -> openedOr("Bluetooth settings are not available", platformBridge?.setBluetoothEnabled(true)) }
        )
        register(
            LauncherCommand(
                id = "battery_saver",
                name = "Battery Saver",
                description = "Opens the system battery saver settings",
                keywords = listOf("battery saver", "low power", "save battery", "power saver", "battery")
            ) { _, _ -> openedOr("Battery settings are not available", platformBridge?.setBatterySaver(true)) }
        )
        register(
            LauncherCommand(
                id = "launcher_settings",
                name = "Launcher Settings",
                description = "Grid, icons, themes, gestures and privacy",
                keywords = listOf("launcher settings", "home settings")
            ) { _, _ ->
                actions?.openLauncherSettings()
                CommandExecutionResult.Success()
            }
        )
        register(
            LauncherCommand(
                id = "reset_workspace",
                name = "Reset Home Screen",
                description = "Replaces your icons, folders and dock with the default layout",
                keywords = listOf("reset layout", "reset home", "reset workspace", "default workspace", "clean home screen"),
                riskLevel = RiskLevel.HIGH_CONFIRMATION_REQUIRED
            ) { _, _ ->
                actions?.resetLayout()
                CommandExecutionResult.Success("Home screen reset")
            }
        )
    }

    fun register(command: LauncherCommand) {
        registry[command.id] = command
    }

    fun getCommand(id: String): LauncherCommand? = registry[id]

    fun getAllCommands(): List<LauncherCommand> = registry.values.toList()

    private companion object {
        val OPEN_WORDS = setOf("open", "launch", "start")
        val PROFILE_WORDS = DefaultProfiles.ALL_DEFAULT_PROFILES.associate { it.id to it.id } + ("game" to "gaming")
        val THEME_WORDS = mapOf(
            "dark" to "DARK", "light" to "LIGHT", "black" to "AMOLED_BLACK", "amoled" to "AMOLED_BLACK",
            "neon" to "NEON", "wallpaper" to "WALLPAPER", "auto" to "AUTO"
        )

        fun onOff(words: List<String>): Map<String, String> = when {
            "off" in words || "disable" in words -> mapOf("state" to "off")
            "on" in words || "enable" in words -> mapOf("state" to "on")
            else -> emptyMap()
        }

        fun openedOr(failure: String, opened: Boolean?): CommandExecutionResult =
            if (opened == true) CommandExecutionResult.Success() else CommandExecutionResult.Failure(failure)
    }
}
