package org.nextgen.launcher.features.commands

import android.content.Context
import org.nextgen.launcher.core.platform.StandalonePlatformBridge

/**
 * Central action registry containing all system toggles, profiles, and launcher operations.
 */
class CommandRegistry(
    private val platformBridge: StandalonePlatformBridge? = null,
    private val onProfileSwitch: ((String) -> Unit)? = null,
    private val onResetLayout: (() -> Unit)? = null
) {
    private val registry = mutableMapOf<String, LauncherCommand>()

    init {
        registerDefaultCommands()
    }

    private fun registerDefaultCommands() {
        register(
            LauncherCommand(
                id = "torch_toggle",
                name = "Toggle Flashlight",
                description = "Turns device camera LED flashlight on/off",
                keywords = listOf("flashlight", "torch", "turn on flashlight", "turn off flashlight", "light"),
                riskLevel = RiskLevel.SAFE
            ) { _, _ ->
                val ok = platformBridge?.setTorchMode(true) ?: false
                if (ok) CommandExecutionResult.Success("Flashlight toggled")
                else CommandExecutionResult.Failure("Camera torch unavailable")
            }
        )

        register(
            LauncherCommand(
                id = "battery_saver",
                name = "Battery Saver",
                description = "Opens battery saver settings",
                keywords = listOf("battery saver", "low power", "save battery", "power saver"),
                riskLevel = RiskLevel.SAFE
            ) { _, _ ->
                platformBridge?.setBatterySaver(true)
                CommandExecutionResult.Success("Opened Battery Saver Settings")
            }
        )

        register(
            LauncherCommand(
                id = "lock_screen",
                name = "Lock Device",
                description = "Locks the device screen",
                keywords = listOf("lock", "lock screen", "lock device", "turn off screen"),
                riskLevel = RiskLevel.SAFE
            ) { _, _ ->
                val locked = platformBridge?.lockScreen() ?: false
                if (locked) CommandExecutionResult.Success("Device locked")
                else CommandExecutionResult.Failure("Device lock requires Device Admin permission")
            }
        )

        register(
            LauncherCommand(
                id = "expand_notifications",
                name = "Show Notifications",
                description = "Expands status bar notifications",
                keywords = listOf("notifications", "show notifications", "expand shade", "notification panel"),
                riskLevel = RiskLevel.SAFE
            ) { _, _ ->
                platformBridge?.expandNotificationShade()
                CommandExecutionResult.Success("Notifications expanded")
            }
        )

        register(
            LauncherCommand(
                id = "switch_profile",
                name = "Switch Profile",
                description = "Activates a contextual profile (work, gaming, personal)",
                keywords = listOf("profile", "switch profile", "work mode", "gaming mode", "study mode"),
                riskLevel = RiskLevel.MEDIUM
            ) { _, params ->
                val target = params["target"] ?: "personal"
                onProfileSwitch?.invoke(target)
                CommandExecutionResult.Success("Switched profile to $target")
            }
        )

        register(
            LauncherCommand(
                id = "reset_workspace",
                name = "Reset Workspace Layout",
                description = "Resets home screen icons to default layout",
                keywords = listOf("reset layout", "default workspace", "clean home screen"),
                riskLevel = RiskLevel.HIGH_CONFIRMATION_REQUIRED
            ) { _, _ ->
                CommandExecutionResult.NeedsConfirmation(
                    warning = "Are you sure you want to reset your home screen icons and dock to defaults?"
                ) {
                    onResetLayout?.invoke()
                }
            }
        )
    }

    fun register(command: LauncherCommand) {
        registry[command.id] = command
    }

    fun getCommand(id: String): LauncherCommand? = registry[id]

    fun getAllCommands(): List<LauncherCommand> = registry.values.toList()
}
