package org.nextgen.launcher.features.settings

import org.nextgen.launcher.features.gestures.SwipeAction
import org.nextgen.launcher.features.appdrawer.CustomTabs
import org.nextgen.launcher.features.appdrawer.CustomTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.nextgen.launcher.core.data.LauncherSettings
import org.nextgen.launcher.core.data.PreferencesManager
import org.nextgen.launcher.features.automation.AutomationAction
import org.nextgen.launcher.features.automation.AutomationRule
import org.nextgen.launcher.features.automation.AutomationRules
import org.nextgen.launcher.features.appdrawer.DrawerSort
import org.nextgen.launcher.features.appdrawer.DrawerViewMode
import org.nextgen.launcher.features.gestures.GestureAction
import org.nextgen.launcher.features.gestures.GestureType
import org.nextgen.launcher.features.profiles.DefaultProfiles
import org.nextgen.launcher.features.themes.IconShape
import org.nextgen.launcher.features.themes.ThemeMode
import org.nextgen.launcher.features.workspace.PageEffect

/** Settings that need an activity, a system screen or the user's fingerprint. */
interface SettingsActions {
    val versionName: String
    val isDefaultLauncher: Boolean
    val isScreenLockAllowed: Boolean
    val areNotificationDotsAllowed: Boolean
    val areWidgetsPaused: Boolean
    fun resumeWidgets()

    /** False on tablets, which always rotate. */
    val canLockRotation: Boolean

    /** Package name to label. */
    val iconPacks: List<Pair<String, String>>
    fun openNotificationAccess()
    fun appLabel(appId: String): String
    fun chooseGestureApp(type: GestureType)
    fun addDrawerTab()
    fun editDrawerTab(tab: CustomTab)
    fun importNovaBackup()
    fun addAutomationRule()
    fun editAutomationRule(rule: AutomationRule)
    fun createBackup()
    fun restoreBackup()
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
                SettingItem.Choice(
                    "Style", "The list keeps up to $MAX_FAVOURITES favourites within reach of your thumb",
                    HomeStyle.entries.map { it.name to it.title }, s.homeStyle
                ) { v -> save { it.copy(homeStyle = v) } }
            ) + (if (state.isListHome) emptyList() else gridItems(s, actions)) +
                SettingItem.Toggle("Search bar", "Also holds the All apps button. Gestures still open both.", s.showSearchBar) { v -> save { it.copy(showSearchBar = v) } } +
                SettingItem.Toggle("Lock layout", "Prevents moving, adding or removing items", s.layoutLocked) { v -> save { it.copy(layoutLocked = v) } } +
                SettingItem.Toggle(
                    "Notification dots", "Needs notification access. Only which apps have notifications is used, never their text.",
                    actions.areNotificationDotsAllowed
                ) { actions.openNotificationAccess() } +
                SettingItem.Toggle("Count notifications", "Shows a number instead of a dot", s.notificationCounts) { v -> save { it.copy(notificationCounts = v) } } +
                rotationItems(s, actions)

            SettingsCategory.DOCK_FOLDERS -> listOf(
                SettingItem.Toggle("Show dock", "Hiding it keeps its icons for later", s.showDock) { v -> save { it.copy(showDock = v) } },
                SettingItem.Slider("Dock icons", "Most icons the dock can hold", 3..9, s.dockColumns) { v -> save { it.copy(dockColumns = v) } },
                SettingItem.Toggle("Dock background", "A translucent bar behind the dock", s.dockBackground) { v -> save { it.copy(dockBackground = v) } },
                SettingItem.Toggle("Dock labels", "Shows app names in the dock", s.dockLabels) { v -> save { it.copy(dockLabels = v) } },
                SettingItem.Choice(
                    "Folder preview", "How a closed folder shows its apps", FolderStyle.entries.map { it.name to it.title }, s.folderStyle
                ) { v -> save { it.copy(folderStyle = v) } },
                SettingItem.Slider("Folder columns", "Apps across in an open folder", 3..6, s.folderColumns) { v -> save { it.copy(folderColumns = v) } }
            )

            SettingsCategory.APP_DRAWER -> listOf(
                SettingItem.Choice("Layout", "How apps are arranged", DrawerViewMode.entries.map { it.name to it.title }, s.drawerViewMode) { v ->
                    save { it.copy(drawerViewMode = v) }
                },
                SettingItem.Choice(
                    "Sort by", "Choosing a letter on the side strip always uses name order",
                    DrawerSort.entries.map { it.name to it.title }, s.drawerSort
                ) { v -> save { it.copy(drawerSort = v) } },
                SettingItem.Slider("Columns", "Used by the grid layout", 3..7, s.drawerColumns) { v -> save { it.copy(drawerColumns = v) } },
                SettingItem.Slider("Icon size", "In dp", 40..68, s.drawerIconSizeDp) { v -> save { it.copy(drawerIconSizeDp = v) } },
                SettingItem.Slider("Background", "Percent; lower shows more of the wallpaper", 40..100, s.drawerOpacity) { v -> save { it.copy(drawerOpacity = v) } },
                SettingItem.Toggle("Automatic tabs", "Groups apps by type. Swipe sideways to change tab.", s.drawerCategories) { v -> save { it.copy(drawerCategories = v) } }
            ) + CustomTabs.decode(s.drawerTabs).map { tab ->
                SettingItem.Action(tab.title, if (tab.appIds.size == 1) "Your tab, 1 app" else "Your tab, ${tab.appIds.size} apps") { actions.editDrawerTab(tab) }
            } + SettingItem.Action("Add a tab", "Choose a name and the apps in it", onClick = actions::addDrawerTab)

            SettingsCategory.ICONS -> listOf(
                SettingItem.Choice(
                    "Icon pack", if (actions.iconPacks.isEmpty()) "No icon packs are installed" else "Apps missing from the pack keep their own icon",
                    listOf("" to "None") + actions.iconPacks, s.iconPack
                ) { v -> save { it.copy(iconPack = v) } },
                SettingItem.Toggle(
                    "Themed icons", "Recolours app icons to match the launcher theme", s.themedIcons
                ) { v -> save { it.copy(themedIcons = v) } },
                SettingItem.Choice("Shape", "Not used for icons from a pack", IconShape.entries.map { it.name to it.title }, s.iconShape) { v ->
                    save { it.copy(iconShape = v) }
                },
                SettingItem.Slider("Size", "In dp", 40..68, s.iconSizeDp) { v -> save { it.copy(iconSizeDp = v) } },
                SettingItem.Toggle("Labels on home screen", "Shows app names under icons", s.showLabels) { v -> save { it.copy(showLabels = v) } },
                SettingItem.Slider("Label size", "Home screen, folders and drawer", 9..18, s.labelSizeSp) { v -> save { it.copy(labelSizeSp = v) } },
                SettingItem.Slider("Label lines", "Two lines fit longer names", 1..2, s.labelLines) { v -> save { it.copy(labelLines = v) } },
                SettingItem.Choice("Label colour", "On the home screen", LabelColor.entries.map { it.name to it.title }, s.labelColor) { v ->
                    save { it.copy(labelColor = v) }
                }
            )

            SettingsCategory.APPEARANCE -> listOf(
                SettingItem.Choice(
                    "Theme",
                    if (state.profile == DefaultProfiles.PERSONAL) "Colours for the dock, drawer and menus"
                    else "The ${state.profile.name} profile uses its own theme. Your choice applies in Personal.",
                    ThemeMode.entries.map { it.name to it.title },
                    s.themeMode
                ) { v -> save { it.copy(themeMode = v) } },
                SettingItem.Action("Wallpaper", "Choose a new wallpaper", onClick = actions::chooseWallpaper),
                SettingItem.Choice(
                    "Page effect", "How home pages move when you swipe", PageEffect.entries.map { it.name to it.title }, s.pageEffect
                ) { v -> save { it.copy(pageEffect = v) } },
                SettingItem.Toggle("Hide status bar", "Swipe down from the top edge to see it", s.hideStatusBar) { v -> save { it.copy(hideStatusBar = v) } },
                SettingItem.Toggle("Reduce motion", "Turns off launcher animations", s.reducedMotion) { v -> save { it.copy(reducedMotion = v) } }
            )

            SettingsCategory.GESTURES -> GestureType.entries.map { type ->
                val target = type.targetIn(s.gestures)
                val app = (target as? SwipeAction.OpenApp)?.let { it.encode() to "Open ${actions.appLabel(it.appId)}" }
                SettingItem.Choice(
                    type.displayName,
                    when (type) {
                        GestureType.DOUBLE_TAP, GestureType.TRIPLE_TAP -> "On an empty part of the home screen"
                        GestureType.HOME_BUTTON -> "When you are already on the default page"
                        else -> "Anywhere on the home screen"
                    },
                    listOfNotNull(app) + (CHOOSE_APP to "Open an app…") + GestureAction.entries.map { it.name to it.displayName },
                    app?.first ?: (target as SwipeAction.Run).action.name
                ) { v ->
                    if (v == CHOOSE_APP) actions.chooseGestureApp(type) else save { it.copy(gestures = it.gestures + (type.name to v)) }
                }
            } + SettingItem.Toggle(
                "Allow screen lock",
                "Lets the Lock action turn the screen off. Android may then ask for your PIN instead of your fingerprint.",
                actions.isScreenLockAllowed,
                actions::setScreenLockAllowed
            )

            SettingsCategory.PROFILES -> DefaultProfiles.ALL_DEFAULT_PROFILES.map { profile ->
                SettingItem.Action(
                    profile.name, profile.description, profile.icon, if (profile == state.profile) "Active" else ""
                ) { actions.switchProfile(profile.id) }
            }

            SettingsCategory.PRIVACY -> listOf(
                SettingItem.Action("Hidden apps", "View and restore apps you have hidden", onClick = actions::openHiddenApps),
                SettingItem.Toggle(
                    "Lock hidden apps", "Asks for your fingerprint, face or PIN before showing them",
                    s.lockHiddenApps, actions::setHiddenAppsLock
                )
            )

            SettingsCategory.AUTOMATION -> AutomationRules.decode(s.automationRules).map { rule ->
                SettingItem.Action(rule.trigger.title, describe(rule)) { actions.editAutomationRule(rule) }
            } + SettingItem.Action(
                "Add a rule", "Rules run while the launcher is in memory, and can be a little late if the phone was asleep",
                onClick = actions::addAutomationRule
            )

            SettingsCategory.BACKUP -> listOf(
                SettingItem.Action("Create backup", "Saves layouts, settings, hidden apps and custom names with a passphrase", onClick = actions::createBackup),
                SettingItem.Action("Restore backup", "Replaces your current setup. Widgets from another phone have to be added again.", onClick = actions::restoreBackup),
                SettingItem.Action("Import from Nova Launcher", "Brings in pages, folders and the dock. Widgets have to be added again.", onClick = actions::importNovaBackup)
            )

            SettingsCategory.ABOUT -> listOf(
                SettingItem.Action(
                    "Default launcher",
                    if (actions.isDefaultLauncher) "This is your default launcher" else "Tap to make this your default launcher",
                    onClick = actions::chooseDefaultLauncher
                ),
                SettingItem.Action("Share diagnostics", "Phone model, recent events and the last crash. Nothing is sent automatically.", onClick = actions::shareDiagnostics),
                SettingItem.Action("Reset launcher", "Restores default settings and home screen", onClick = actions::confirmResetAll),
                SettingItem.Action("Version", actions.versionName) {}
            ) + if (!actions.areWidgetsPaused) emptyList() else listOf(
                SettingItem.Action(
                    "Turn widgets back on", "They were paused because the launcher kept crashing at start", onClick = actions::resumeWidgets
                )
            )
        }
    }

    private companion object {
        const val CHOOSE_APP = "choose_app"
    }

    private fun describe(rule: AutomationRule): String {
        val action = when (val a = rule.action) {
            is AutomationAction.SwitchProfile ->
                "Switch to ${DefaultProfiles.ALL_DEFAULT_PROFILES.firstOrNull { it.id == a.profileId }?.name ?: a.profileId}"
            is AutomationAction.SetTheme -> "Theme: ${ThemeMode.entries.firstOrNull { it.name == a.mode }?.title ?: a.mode}"
        }
        return if (rule.isEnabled) action else "$action (off)"
    }

    private fun gridItems(s: LauncherSettings, actions: SettingsActions): List<SettingItem> = buildList {
        add(SettingItem.Slider("Columns", "Icons across each page", 3..12, s.gridColumns) { v -> save { it.copy(gridColumns = v) } })
        add(SettingItem.Slider("Rows", "Icons down each page", 3..16, s.gridRows) { v -> save { it.copy(gridRows = v) } })
        add(SettingItem.Slider("Side margin", "In dp", 0..40, s.pageMarginDp) { v -> save { it.copy(pageMarginDp = v) } })
        add(SettingItem.Toggle("Endless pages", "The first page follows the last", s.infinitePages) { v -> save { it.copy(infinitePages = v) } })
        add(SettingItem.Toggle("Page dots", "Shows which page you are on", s.showPageDots) { v -> save { it.copy(showPageDots = v) } })
        add(SettingItem.Toggle("Add new apps", "Puts newly installed apps on the home screen", s.addNewApps) { v -> save { it.copy(addNewApps = v) } })
        if (s.allowRotation || !actions.canLockRotation) {
            add(SettingItem.Slider("Landscape columns", "Icons across when turned sideways", 5..10, s.landscapeColumns) { v -> save { it.copy(landscapeColumns = v) } })
            add(SettingItem.Slider("Landscape rows", "Icons down when turned sideways", 2..6, s.landscapeRows) { v -> save { it.copy(landscapeRows = v) } })
        }
    }

    private fun rotationItems(s: LauncherSettings, actions: SettingsActions): List<SettingItem> =
        if (!actions.canLockRotation) emptyList() else listOf(
            SettingItem.Toggle("Rotate with the phone", "Landscape has its own arrangement, copied from portrait the first time", s.allowRotation) { v ->
                save { it.copy(allowRotation = v) }
            }
        )
}
