package org.nextgen.launcher.features.ai

enum class AiCapability {
    APP_SUGGESTIONS,
    COMMAND_INTERPRETATION,
    SEMANTIC_SEARCH,
    SMART_FOLDERS
}

data class AppSuggestion(
    val packageName: String,
    val confidence: Float,
    val reason: String
)

interface AiProvider {
    val id: String
    val displayName: String
    val isLocalOnly: Boolean
    val supportedCapabilities: Set<AiCapability>

    suspend fun getSuggestedApps(limit: Int = 4): List<AppSuggestion>
    suspend fun interpretNaturalLanguage(prompt: String): String?
}
