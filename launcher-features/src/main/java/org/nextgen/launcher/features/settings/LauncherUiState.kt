package org.nextgen.launcher.features.settings

import androidx.core.graphics.ColorUtils
import org.nextgen.launcher.core.data.LauncherSettings
import org.nextgen.launcher.features.icons.IconStyle
import org.nextgen.launcher.features.icons.IconTint
import org.nextgen.launcher.features.profiles.ContextualProfile
import org.nextgen.launcher.features.profiles.DefaultProfiles
import org.nextgen.launcher.features.themes.IconShape
import org.nextgen.launcher.features.themes.ThemePresets
import org.nextgen.launcher.features.themes.ThemeTokens

enum class FolderStyle(val title: String) {
    GRID("Grid of 4"),
    LARGE_GRID("Grid of 9"),
    STACK("Stack"),
    LINE("Line");

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: GRID
    }
}

enum class LabelColor(val title: String) {
    WHITE("White"),
    BLACK("Black"),
    THEME("Theme colour")
}

enum class HomeStyle(val title: String) {
    GRID("Grid with pages"),
    LIST("One-handed list")
}

const val MAX_FAVOURITES = 8

/** Everything the UI needs to draw itself. Every view renders from this one value. */
data class LauncherUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val theme: ThemeTokens = ThemePresets.MIDNIGHT,
    val profile: ContextualProfile = DefaultProfiles.PERSONAL,
    val reducedMotion: Boolean = false,
    val isLandscape: Boolean = false,
    /** Number of notifications per app, keyed by [dotKey]. */
    val notificationDots: Map<String, Int> = emptyMap()
) {
    val columns: Int get() = if (isLandscape) settings.landscapeColumns else settings.gridColumns
    val rows: Int get() = if (isLandscape) settings.landscapeRows else settings.gridRows
    val isListHome: Boolean get() = settings.homeStyle == HomeStyle.LIST.name

    /** How many items the dock, or the favourites list, can hold. */
    val dockCapacity: Int get() = if (isListHome) MAX_FAVOURITES else settings.dockColumns

    val iconStyle: IconStyle
        get() = IconStyle(iconShape, if (settings.themedIcons) IconTint(theme.primary, ColorUtils.blendARGB(theme.surfaceVariant, theme.primary, 0.14f)) else null)

    fun notificationsFor(packageName: String, userSerial: Long): Int = notificationDots[dotKey(packageName, userSerial)] ?: 0

    val iconShape: IconShape
        get() = IconShape.entries.firstOrNull { it.name == settings.iconShape } ?: IconShape.ROUNDED_SQUARE

    companion object {
        fun dotKey(packageName: String, userSerial: Long) = "$packageName#$userSerial"
    }
}
