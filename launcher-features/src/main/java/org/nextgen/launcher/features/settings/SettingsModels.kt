package org.nextgen.launcher.features.settings

enum class SettingsCategory(val id: String, val title: String, val summary: String, val iconEmoji: String) {
    HOME_SCREEN("home_screen", "Home Screen & Grid", "Grid dimensions, spacing, margins, layout lock", "📱"),
    APP_DRAWER("app_drawer", "App Drawer", "Grid/list mode, alphabetical indexing, category tabs", "📂"),
    ICONS("icons", "Icons & Icon Packs", "Icon pack selection, custom shapes, monochrome tints", "🎨"),
    WIDGETS("widgets", "Widgets & Stacks", "Native Android widgets, resize spans, widget groups", "🧩"),
    FOLDERS("folders", "Folders & Smart Groups", "Folder styles, smart auto-clustering, folder locks", "📁"),
    GESTURES("gestures", "Gestures & Shortcuts", "Swipe actions, double taps, pinch in/out, 2-finger gestures", "👆"),
    SEARCH("search", "Universal Search", "Multi-provider indexing, fuzzy matching, Tamil transliteration", "🔍"),
    COMMANDS("commands", "Command Palette", "Natural language command registry, risk levels, aliases", "⚡"),
    PROFILES("profiles", "Contextual Profiles", "Personal, Work, Study, Gaming, Driving, Travel, Sleep", "🎭"),
    AI("ai", "AI & Intelligence", "On-device predictive suggestions, local heuristics, privacy guard", "🤖"),
    AUTOMATION("automation", "Automation & Triggers", "Time, battery, charging, and connectivity rules", "⚙️"),
    APPEARANCE("appearance", "Appearance & Themes", "Monet dynamic wallpaper colors, AMOLED black, accents", "✨"),
    ANIMATIONS("animations", "Animations & Motion", "Transition speeds, page transitions, reduced motion", "🎬"),
    PRIVACY("privacy", "Privacy & Security", "Hidden apps, biometric app lock, search exclusions", "🛡️"),
    ACCESSIBILITY("accessibility", "Accessibility & Fonts", "TalkBack descriptions, high contrast, large icons", "♿"),
    DESKTOP("desktop", "Desktop & Tablet Mode", "Taskbar, start menu popover, keyboard shortcuts", "💻"),
    BACKUP("backup", "Backup & Restoration", "Encrypted snapshot export, JSON import, USB backup", "💾"),
    PLUGINS("plugins", "Plugins & Developer APIs", "Sandboxed extensions, capability manifests", "🔌"),
    DIAGNOSTICS("diagnostics", "Diagnostics & Telemetry", "Local memory stats, frame drop monitor, event logs", "📊"),
    ABOUT("about", "About & System Information", "Version 1.0.0-PROD, AOSP integration status, open source", "ℹ️")
}

sealed class SettingItem {
    abstract val key: String
    abstract val title: String
    abstract val description: String

    data class Toggle(
        override val key: String,
        override val title: String,
        override val description: String,
        val currentValue: Boolean,
        val onToggle: (Boolean) -> Unit
    ) : SettingItem()

    data class Slider(
        override val key: String,
        override val title: String,
        override val description: String,
        val minValue: Int,
        val maxValue: Int,
        val currentValue: Int,
        val onValueChange: (Int) -> Unit
    ) : SettingItem()

    data class SingleChoice(
        override val key: String,
        override val title: String,
        override val description: String,
        val options: List<String>,
        val selectedOption: String,
        val onSelect: (String) -> Unit
    ) : SettingItem()

    data class Action(
        override val key: String,
        override val title: String,
        override val description: String,
        val onClick: () -> Unit
    ) : SettingItem()
}
