package org.nextgen.launcher.features.commands

import android.content.Context

enum class RiskLevel {
    SAFE,                       // Runs immediately
    MEDIUM,                     // Runs immediately and reports what changed
    HIGH_CONFIRMATION_REQUIRED  // The palette asks for confirmation first
}

sealed class CommandExecutionResult {
    /** A null message means the effect is visible by itself. */
    data class Success(val message: String? = null) : CommandExecutionResult()
    data class Failure(val reason: String) : CommandExecutionResult()
}

data class LauncherCommand(
    val id: String,
    val name: String,
    val description: String,
    /** Phrases whose words must all appear, as whole words, for the command to match. */
    val keywords: List<String>,
    val riskLevel: RiskLevel = RiskLevel.SAFE,
    /** Pulls parameters out of the typed words. */
    val extractParameters: (words: List<String>) -> Map<String, String> = { emptyMap() },
    val execute: (Context, Map<String, String>) -> CommandExecutionResult
)
