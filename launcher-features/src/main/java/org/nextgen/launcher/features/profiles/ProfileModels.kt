package org.nextgen.launcher.features.profiles

import org.nextgen.launcher.core.model.AppCategory

data class ContextualProfile(
    val id: String,
    val name: String,
    val description: String,
    val iconEmoji: String,
    val themePresetId: String = "amoled_stealth",
    /** Left out of the app drawer and search while the profile is active. */
    val hiddenCategories: Set<AppCategory> = emptySet()
)

object DefaultProfiles {
    val PERSONAL = ContextualProfile(
        id = "personal",
        name = "Personal",
        description = "All apps, with the theme you choose in Appearance",
        iconEmoji = "🏠",
        themePresetId = "amoled_stealth"
    )

    val WORK = ContextualProfile(
        id = "work",
        name = "Work",
        description = "Hides social apps and games",
        iconEmoji = "💼",
        themePresetId = "nordic_light",
        hiddenCategories = setOf(AppCategory.GAMES, AppCategory.SOCIAL, AppCategory.ENTERTAINMENT)
    )

    val STUDY = ContextualProfile(
        id = "study",
        name = "Study & Focus",
        description = "Hides social apps, games and news",
        iconEmoji = "📚",
        themePresetId = "minimal_monochrome",
        hiddenCategories = setOf(AppCategory.SOCIAL, AppCategory.ENTERTAINMENT, AppCategory.GAMES, AppCategory.NEWS)
    )

    val GAMING = ContextualProfile(
        id = "gaming",
        name = "Gaming",
        description = "Neon theme; hides productivity and finance apps",
        iconEmoji = "🎮",
        themePresetId = "neon_cyber",
        hiddenCategories = setOf(AppCategory.PRODUCTIVITY, AppCategory.FINANCE)
    )

    val DRIVING = ContextualProfile(
        id = "driving",
        name = "Driving",
        description = "High-contrast theme for quick glances",
        iconEmoji = "🚗",
        themePresetId = "high_contrast"
    )

    val TRAVEL = ContextualProfile(
        id = "travel",
        name = "Travel",
        description = "Light theme with all apps",
        iconEmoji = "✈️",
        themePresetId = "nordic_light"
    )

    val SLEEP = ContextualProfile(
        id = "sleep",
        name = "Sleep & Wind Down",
        description = "Monochrome theme for winding down",
        iconEmoji = "🌙",
        themePresetId = "minimal_monochrome"
    )

    val PRIVATE = ContextualProfile(
        id = "private",
        name = "Private Space",
        description = "Shows your hidden apps in the drawer after you unlock it",
        iconEmoji = "🔒",
        themePresetId = "amoled_stealth"
    )

    val GUEST = ContextualProfile(
        id = "guest",
        name = "Guest",
        description = "Hides finance, messaging and social apps",
        iconEmoji = "👤",
        themePresetId = "nordic_light",
        hiddenCategories = setOf(AppCategory.FINANCE, AppCategory.COMMUNICATION, AppCategory.SOCIAL)
    )

    val DEVELOPER = ContextualProfile(
        id = "developer",
        name = "Developer",
        description = "Neon theme with all apps",
        iconEmoji = "🛠️",
        themePresetId = "neon_cyber"
    )

    val ALL_DEFAULT_PROFILES = listOf(
        PERSONAL, WORK, STUDY, GAMING, DRIVING, TRAVEL, SLEEP, PRIVATE, GUEST, DEVELOPER
    )
}
