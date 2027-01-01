package org.nextgen.launcher.features.ai

import java.util.Calendar
import org.nextgen.launcher.core.data.AppRepository
import org.nextgen.launcher.core.model.AppCategory
import org.nextgen.launcher.core.model.AppInfo

/**
 * On-device local predictive intelligence engine.
 * Generates context-aware app recommendations based on time of day,
 * day of week, and historical launch patterns with zero network transmission.
 */
class LocalHeuristicAiProvider(
    private val appRepository: AppRepository
) : AiProvider {

    override val id: String = "local_heuristic"
    override val displayName: String = "On-Device Predictive Intelligence"
    override val isLocalOnly: Boolean = true
    override val supportedCapabilities: Set<AiCapability> = setOf(
        AiCapability.APP_SUGGESTIONS,
        AiCapability.COMMAND_INTERPRETATION,
        AiCapability.SMART_FOLDERS
    )

    override suspend fun getSuggestedApps(limit: Int): List<AppSuggestion> {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val isWeekend = dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY

        val allApps = appRepository.appsFlow.value
        if (allApps.isEmpty()) return emptyList()

        val scored = mutableListOf<AppSuggestion>()

        for (app in allApps) {
            var score = 0.40f + (app.launchCount.coerceAtMost(20) * 0.02f)
            var reason = "Frequently used"

            when {
                // Morning (6am - 10am): News, Communication, Weather
                hour in 6..10 -> {
                    if (app.category == AppCategory.NEWS || app.category == AppCategory.COMMUNICATION) {
                        score += 0.35f
                        reason = "Morning routine"
                    }
                }
                // Work hours (10am - 5pm): Productivity, Tools, Finance
                hour in 11..17 && !isWeekend -> {
                    if (app.category == AppCategory.PRODUCTIVITY || app.category == AppCategory.TOOLS) {
                        score += 0.35f
                        reason = "Work hours priority"
                    }
                }
                // Evening (6pm - 11pm): Media, Games, Social
                hour in 18..23 -> {
                    if (app.category == AppCategory.MEDIA || app.category == AppCategory.GAMES || app.category == AppCategory.SOCIAL) {
                        score += 0.35f
                        reason = "Evening relaxation"
                    }
                }
            }

            scored.add(AppSuggestion(app.packageName, score.coerceIn(0f, 1f), reason))
        }

        return scored.sortedByDescending { it.confidence }.take(limit)
    }

    override suspend fun interpretNaturalLanguage(prompt: String): String? {
        val clean = prompt.lowercase()
        return when {
            clean.contains("battery") -> "Executing battery optimization"
            clean.contains("dark") -> "Toggling display theme"
            clean.contains("work") -> "Activating productivity mode"
            else -> null
        }
    }
}
