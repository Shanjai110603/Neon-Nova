package org.nextgen.launcher.features.profiles

import org.nextgen.launcher.core.model.AppCategory

enum class ProfileTriggerType {
    MANUAL,
    TIME_RANGE,
    WIFI_SSID,
    BLUETOOTH_DEVICE,
    CHARGING
}

data class ProfileTrigger(
    val type: ProfileTriggerType,
    val value: String
)

data class ContextualProfile(
    val id: String,
    val name: String,
    val description: String,
    val iconEmoji: String,
    val themePresetId: String = "amoled_stealth",
    val hiddenCategories: Set<AppCategory> = emptySet(),
    val isWorkMode: Boolean = false,
    val triggers: List<ProfileTrigger> = emptyList()
)

object DefaultProfiles {
    val PERSONAL = ContextualProfile(
        id = "personal",
        name = "Personal",
        description = "Standard personal environment with complete app access",
        iconEmoji = "🏠",
        themePresetId = "amoled_stealth"
    )

    val WORK = ContextualProfile(
        id = "work",
        name = "Work",
        description = "Focused productivity mode with social & games hidden",
        iconEmoji = "💼",
        themePresetId = "nordic_light",
        hiddenCategories = setOf(AppCategory.GAMES, AppCategory.SOCIAL, AppCategory.ENTERTAINMENT),
        isWorkMode = true
    )

    val STUDY = ContextualProfile(
        id = "study",
        name = "Study & Focus",
        description = "Distraction-free environment with news & social filtered",
        iconEmoji = "📚",
        themePresetId = "minimal_monochrome",
        hiddenCategories = setOf(AppCategory.SOCIAL, AppCategory.ENTERTAINMENT, AppCategory.GAMES, AppCategory.NEWS)
    )

    val GAMING = ContextualProfile(
        id = "gaming",
        name = "Gaming",
        description = "High-performance gaming launcher surface",
        iconEmoji = "🎮",
        themePresetId = "neon_cyber",
        hiddenCategories = setOf(AppCategory.PRODUCTIVITY, AppCategory.FINANCE)
    )

    val DRIVING = ContextualProfile(
        id = "driving",
        name = "Driving",
        description = "Large touch targets and navigation / media priority",
        iconEmoji = "🚗",
        themePresetId = "high_contrast"
    )

    val TRAVEL = ContextualProfile(
        id = "travel",
        name = "Travel",
        description = "Offline utilities, maps, and travel tickets priority",
        iconEmoji = "✈️",
        themePresetId = "nordic_light"
    )

    val SLEEP = ContextualProfile(
        id = "sleep",
        name = "Sleep & Wind Down",
        description = "Zero notifications, monochrome display, relaxed tone",
        iconEmoji = "🌙",
        themePresetId = "minimal_monochrome"
    )

    val PRIVATE = ContextualProfile(
        id = "private",
        name = "Private Space",
        description = "Biometrically protected environment",
        iconEmoji = "🔒",
        themePresetId = "amoled_stealth"
    )

    val GUEST = ContextualProfile(
        id = "guest",
        name = "Guest",
        description = "Restricted public mode with banking, personal notes hidden",
        iconEmoji = "👤",
        themePresetId = "nordic_light",
        hiddenCategories = setOf(AppCategory.FINANCE, AppCategory.COMMUNICATION, AppCategory.SOCIAL)
    )

    val DEVELOPER = ContextualProfile(
        id = "developer",
        name = "Developer",
        description = "ADB tools, system metrics, terminal shortcuts",
        iconEmoji = "🛠️",
        themePresetId = "neon_cyber"
    )

    val ALL_DEFAULT_PROFILES = listOf(
        PERSONAL, WORK, STUDY, GAMING, DRIVING, TRAVEL, SLEEP, PRIVATE, GUEST, DEVELOPER
    )
}
