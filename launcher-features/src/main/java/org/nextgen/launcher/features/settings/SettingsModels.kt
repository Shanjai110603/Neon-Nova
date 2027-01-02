package org.nextgen.launcher.features.settings

import androidx.annotation.DrawableRes
import org.nextgen.launcher.features.R

/** Settings sections. A section exists only when everything in it works. */
enum class SettingsCategory(val title: String, val summary: String, @DrawableRes val icon: Int) {
    HOME_SCREEN("Home screen", "Grid, dock and layout lock", R.drawable.glyph_screen),
    DOCK_FOLDERS("Dock and folders", "Dock size and style, folder look", R.drawable.glyph_folder),
    APP_DRAWER("App drawer", "Grid or list, tabs and sorting", R.drawable.glyph_grid),
    ICONS("Icons", "Icon packs, themed icons, shape and labels", R.drawable.glyph_shapes),
    APPEARANCE("Appearance", "Theme, wallpaper and motion", R.drawable.glyph_contrast),
    GESTURES("Gestures", "Swipes, taps, pinches and screen lock", R.drawable.glyph_touch),
    PROFILES("Profiles", "Work, Study, Gaming and more", R.drawable.glyph_people),
    PRIVACY("Privacy", "Hidden apps and app lock", R.drawable.glyph_shield),
    AUTOMATION("Automation", "Change profile or theme by time, charging or battery", R.drawable.glyph_clock),
    BACKUP("Backup", "Save or restore your setup in an encrypted file", R.drawable.glyph_archive),
    ABOUT("About", "Version, default launcher, diagnostics, reset", R.drawable.glyph_info)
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
        @DrawableRes val icon: Int? = null,
        /** Short status shown at the end of the row. */
        val status: String = "",
        val onClick: () -> Unit
    ) : SettingItem()
}
