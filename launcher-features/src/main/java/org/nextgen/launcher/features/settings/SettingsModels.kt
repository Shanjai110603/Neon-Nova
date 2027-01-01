package org.nextgen.launcher.features.settings

/** Settings sections. A section exists only when everything in it works. */
enum class SettingsCategory(val title: String, val summary: String, val iconEmoji: String) {
    HOME_SCREEN("Home screen", "Grid, dock and layout lock", "📱"),
    APP_DRAWER("App drawer", "Grid or list, columns", "📂"),
    ICONS("Icons", "Shape, size and labels", "🎨"),
    APPEARANCE("Appearance", "Theme, wallpaper and motion", "✨"),
    GESTURES("Gestures", "Swipes, taps, pinches and screen lock", "👆"),
    PROFILES("Profiles", "Work, Study, Gaming and more", "🎭"),
    PRIVACY("Privacy", "Hidden apps and app lock", "🛡️"),
    AUTOMATION("Automation", "Change profile or theme by time, charging or battery", "⏰"),
    BACKUP("Backup", "Save or restore your setup in an encrypted file", "💾"),
    ABOUT("About", "Version, default launcher, diagnostics, reset", "ℹ️")
}

sealed class SettingItem {
    abstract val title: String
    abstract val description: String

    data class Toggle(
        override val title: String,
        override val description: String,
        val isOn: Boolean,
        val onToggle: (Boolean) -> Unit
    ) : SettingItem()

    data class Slider(
        override val title: String,
        override val description: String,
        val range: IntRange,
        val value: Int,
        val onChange: (Int) -> Unit
    ) : SettingItem()

    data class Choice(
        override val title: String,
        override val description: String,
        /** Saved value to label. */
        val options: List<Pair<String, String>>,
        val selected: String,
        val onSelect: (String) -> Unit
    ) : SettingItem()

    data class Action(
        override val title: String,
        override val description: String,
        val onClick: () -> Unit
    ) : SettingItem()
}
