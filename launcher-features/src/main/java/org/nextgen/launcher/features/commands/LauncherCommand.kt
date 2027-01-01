package org.nextgen.launcher.features.commands

import android.content.Context

enum class RiskLevel {
    SAFE,                       // Immediate silent execution (e.g. toggle flashlight, switch theme)
    MEDIUM,                     // Visual toast confirmation (e.g. switch profile)
    HIGH_CONFIRMATION_REQUIRED  // Explicit modal confirmation dialog (e.g. reset layout, uninstall app)
}

sealed class CommandExecutionResult {
    data class Success(val message: String) : CommandExecutionResult()
    data class Failure(val reason: String) : CommandExecutionResult()
    data class NeedsConfirmation(val warning: String, val onConfirm: () -> Unit) : CommandExecutionResult()
}

data class LauncherCommand(
    val id: String,
    val name: String,
    val description: String,
    val keywords: List<String>,
    val riskLevel: RiskLevel = RiskLevel.SAFE,
    val execute: (Context, Map<String, String>) -> CommandExecutionResult
)
