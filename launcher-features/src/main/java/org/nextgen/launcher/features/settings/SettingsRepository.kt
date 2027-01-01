package org.nextgen.launcher.features.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.nextgen.launcher.core.data.LauncherSettings
import org.nextgen.launcher.core.data.PreferencesManager
import org.nextgen.launcher.features.appdrawer.DrawerViewMode
import org.nextgen.launcher.features.gestures.GestureAction
import org.nextgen.launcher.features.gestures.GestureType
import org.nextgen.launcher.features.profiles.DefaultProfiles
import org.nextgen.launcher.features.themes.IconShape
import org.nextgen.launcher.features.themes.ThemeMode

/** Settings that need an activity, a system screen or the user's fingerprint. */
interface SettingsActions {
    val versionName: String
    val isDefaultLauncher: Boolean
    val isScreenLockAllowed: Boolean
    fun openHiddenApps()
    fun setHiddenAppsLock(enabled: Boolean)
    fun setScreenLockAllowed(allowed: Boolean)
    fun switchProfile(id: String)
    fun chooseWallpaper()
    fun chooseDefaultLauncher()
    fun shareDiagnostics()
    fun confirmResetAll()
}

/**
 * Describes the settings in each section and applies changes to them.
 */
class SettingsRepository(
    private val preferencesManager: PreferencesManager,
    private val scope: CoroutineScope
) {
    private fun save(change: (LauncherSettings) -> LauncherSettings) {
        scope.launch { preferencesManager.update(change) }
    }

    fun itemsFor(category: SettingsCategory, state: LauncherUiState, actions: SettingsActions): List<SettingItem> {
        val s = state.settings
        return when (category) {
            SettingsCategory.HOME_SCREEN -> listOf(
                SettingItem.Slider("Columns", "Icons across each page", 4..7, s.gridColumns) { v -> save { it.copy(gridColumns = v) } },
                SettingItem.Slider("Rows", "Icons down each page", 4..8, s.gridRows) { v -> save { it.copy(gridRows = v) } },
                SettingItem.Slider("Dock icons", "Most icons the dock can hold", 3..7, s.dockColumns) { v -> save { it.copy(dockColumns = v) } },
                SettingItem.Toggle("Lock layout", "Prevents moving, adding or removing items", s.layoutLocked) { v -> save { it.copy(layoutLocked = v) } }
            )

            SettingsCategory.APP_DRAWER -> listOf(
                SettingItem.Choice("Layout", "How apps are arranged", DrawerViewMode.entries.map { it.name to it.title }, s.drawerViewMode) { v ->
                    save { it.copy(drawerViewMode = v) }
                },
                SettingItem.Slider("Columns", "Used by the grid layout", 3..6, s.drawerColumns) { v -> save { it.copy(drawerColumns = v) } }
            )

            SettingsCategory.ICONS -> listOf(
                SettingItem.Choice("Shape", "Applied to every app icon", IconShape.entries.map { it.name to it.title }, s.iconShape) { v ->
                    save { it.copy(iconShape = v) }
                },
                SettingItem.Slider("Size", "In dp", 40..68, s.iconSizeDp) { v -> save { it.copy(iconSizeDp = v) } },
                SettingItem.Toggle("Labels on home screen", "Shows app names under icons", s.showLabels) { v -> save { it.copy(showLabels = v) } }
            )

            SettingsCategory.APPEARANCE -> listOf(
                SettingItem.Choice(
                    "Theme",
                    if (state.profile == DefaultProfiles.PERSONAL) "Colours for the dock, drawer and menus"
                    else "The ${state.profile.name} profile uses its own theme. Your choice applies in Personal.",
                    ThemeMode.entries.map { it.name to it.title },
                    s.themeMode
                ) { v -> save { it.copy(themeMode = v) } },
                SettingItem.Action("Wallpaper", "Choose a new wallpaper", actions::chooseWallpaper),
                SettingItem.Toggle("Reduce motion", "Turns off launcher animations", s.reducedMotion) { v -> save { it.copy(reducedMotion = v) } }
            )

            SettingsCategory.GESTURES -> GestureType.entries.map { type ->
                SettingItem.Choice(
                    type.displayName,
                    if (type == GestureType.DOUBLE_TAP || type == GestureType.TRIPLE_TAP) "On an empty part of the home screen"
                    else "Anywhere on the home screen",
                    GestureAction.entries.map { it.name to it.displayName }, type.actionIn(s.gestures).name
                ) { v -> save { it.copy(gestures = it.gestures + (type.name to v)) } }
            } + SettingItem.Toggle(
                "Allow screen lock",
                "Lets the Lock action turn the screen off. Android may then ask for your PIN instead of your fingerprint.",
                actions.isScreenLockAllowed,
                actions::setScreenLockAllowed
            )

            SettingsCategory.PROFILES -> DefaultProfiles.ALL_DEFAULT_PROFILES.map { profile ->
                val marker = if (profile == state.profile) "  ✓" else ""
                SettingItem.Action("${profile.iconEmoji}  ${profile.name}$marker", profile.description) { actions.switchProfile(profile.id) }
            }

            SettingsCategory.PRIVACY -> listOf(
                SettingItem.Action("Hidden apps", "View and restore apps you have hidden", actions::openHiddenApps),
                SettingItem.Toggle(
                    "Lock hidden apps", "Asks for your fingerprint, face or PIN before showing them",
                    s.lockHiddenApps, actions::setHiddenAppsLock
                )
            )

            SettingsCategory.ABOUT -> listOf(
                SettingItem.Action(
                    "Default launcher",
                    if (actions.isDefaultLauncher) "This is your default launcher" else "Tap to make this your default launcher",
                    actions::chooseDefaultLauncher
                ),
                SettingItem.Action("Share diagnostics", "Recent events and memory use. Nothing is sent automatically.", actions::shareDiagnostics),
                SettingItem.Action("Reset launcher", "Restores default settings and home screen", actions::confirmResetAll),
                SettingItem.Action("Version", actions.versionName) {}
            )
        }
    }
}
