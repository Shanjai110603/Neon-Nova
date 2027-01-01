package org.nextgen.launcher.features.settings

import org.nextgen.launcher.core.data.LauncherSettings
import org.nextgen.launcher.features.profiles.ContextualProfile
import org.nextgen.launcher.features.profiles.DefaultProfiles
import org.nextgen.launcher.features.themes.IconShape
import org.nextgen.launcher.features.themes.ThemePresets
import org.nextgen.launcher.features.themes.ThemeTokens

/** Everything the UI needs to draw itself. Every view renders from this one value. */
data class LauncherUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val theme: ThemeTokens = ThemePresets.MIDNIGHT,
    val profile: ContextualProfile = DefaultProfiles.PERSONAL,
    val reducedMotion: Boolean = false
) {
    val iconShape: IconShape
        get() = IconShape.entries.firstOrNull { it.name == settings.iconShape } ?: IconShape.ROUNDED_SQUARE
}
