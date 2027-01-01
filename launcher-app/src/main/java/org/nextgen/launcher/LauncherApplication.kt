package org.nextgen.launcher

import android.app.Application
import org.nextgen.launcher.core.data.AppRepository
import org.nextgen.launcher.core.data.DefaultAppRepository
import org.nextgen.launcher.core.data.PreferencesManager
import org.nextgen.launcher.core.platform.StandalonePlatformBridge
import org.nextgen.launcher.features.accessibility.AccessibilityManager
import org.nextgen.launcher.features.ai.LocalHeuristicAiProvider
import org.nextgen.launcher.features.appdrawer.DrawerController
import org.nextgen.launcher.features.automation.AutomationEngine
import org.nextgen.launcher.features.backup.BackupRestoreManager
import org.nextgen.launcher.features.commands.CommandParser
import org.nextgen.launcher.features.commands.CommandRegistry
import org.nextgen.launcher.features.desktop.DesktopModeManager
import org.nextgen.launcher.features.diagnostics.DiagnosticRecorder
import org.nextgen.launcher.features.folders.FolderManager
import org.nextgen.launcher.features.gestures.GestureDispatcher
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.plugins.PluginManager
import org.nextgen.launcher.features.privacy.PrivacyManager
import org.nextgen.launcher.features.profiles.ProfileManager
import org.nextgen.launcher.features.search.AppSearchProvider
import org.nextgen.launcher.features.search.CalculatorSearchProvider
import org.nextgen.launcher.features.search.SettingsSearchProvider
import org.nextgen.launcher.features.search.UniversalSearchEngine
import org.nextgen.launcher.features.settings.SettingsRepository
import org.nextgen.launcher.features.themes.ThemeEngine
import org.nextgen.launcher.features.widgets.WidgetManager
import org.nextgen.launcher.features.workspace.WorkspaceLayoutManager

/**
 * Main application class maintaining singleton subsystems and lifecycle components.
 */
class LauncherApplication : Application() {

    companion object {
        lateinit var instance: LauncherApplication
            private set
    }

    val diagnosticRecorder by lazy { DiagnosticRecorder() }
    val platformBridge by lazy { StandalonePlatformBridge(this) }
    val preferencesManager by lazy { PreferencesManager(this) }
    val appRepository: AppRepository by lazy { DefaultAppRepository(this) }
    val themeEngine by lazy { ThemeEngine(this, preferencesManager) }
    val iconEngine by lazy { IconEngine(this) }
    val profileManager by lazy { ProfileManager(preferencesManager) }
    val folderManager by lazy { FolderManager() }
    val widgetManager by lazy { WidgetManager(this) }
    val workspaceLayoutManager by lazy { WorkspaceLayoutManager() }
    val drawerController by lazy { DrawerController(appRepository) }
    val desktopModeManager by lazy { DesktopModeManager(this) }
    val privacyManager by lazy { PrivacyManager(this, preferencesManager) }
    val accessibilityManager by lazy { AccessibilityManager(this) }
    val backupRestoreManager by lazy { BackupRestoreManager(this) }
    val pluginManager by lazy { PluginManager(this) }

    val searchEngine by lazy {
        UniversalSearchEngine(
            listOf(
                AppSearchProvider(appRepository),
                CalculatorSearchProvider(),
                SettingsSearchProvider()
            )
        )
    }

    val commandRegistry by lazy {
        CommandRegistry(
            platformBridge = platformBridge,
            onProfileSwitch = { profileId -> profileManager.switchProfile(profileId) },
            onResetLayout = { initializeDefaultWorkspace() }
        )
    }

    val commandParser by lazy { CommandParser(commandRegistry) }

    val localAiProvider by lazy { LocalHeuristicAiProvider(appRepository) }

    val automationEngine by lazy {
        AutomationEngine(this, profileManager, themeEngine)
    }

    val settingsRepository by lazy {
        SettingsRepository(
            context = this,
            preferencesManager = preferencesManager,
            themeEngine = themeEngine,
            diagnosticRecorder = diagnosticRecorder,
            onResetToDefaults = { initializeDefaultWorkspace() }
        )
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        val startTime = System.currentTimeMillis()

        diagnosticRecorder.log("INFO", "Application", "NextGen OS Launcher Initializing...")
        initializeDefaultWorkspace()

        val duration = System.currentTimeMillis() - startTime
        diagnosticRecorder.setStartupDuration(duration)
    }

    fun initializeDefaultWorkspace() {
        val apps = appRepository.appsFlow.value
        val defaultItems = mutableListOf<org.nextgen.launcher.core.model.WorkspaceItem>()

        // Take first 4-8 apps and place on page 0
        var col = 0
        var row = 0
        for (app in apps.take(8)) {
            defaultItems.add(
                org.nextgen.launcher.core.model.WorkspaceItem.AppIcon(
                    id = "default_${app.id}",
                    position = org.nextgen.launcher.core.model.ItemPosition(0, col, row),
                    packageName = app.packageName,
                    activityName = app.activityName,
                    label = app.displayLabel
                )
            )
            col++
            if (col >= 4) {
                col = 0
                row++
            }
        }
        workspaceLayoutManager.setItems(defaultItems)

        // Setup default dock
        val dockIcons = apps.take(5).mapIndexed { index, app ->
            org.nextgen.launcher.core.model.WorkspaceItem.AppIcon(
                id = "dock_${app.id}",
                position = org.nextgen.launcher.core.model.ItemPosition(0, index, 0),
                packageName = app.packageName,
                activityName = app.activityName,
                label = app.displayLabel
            )
        }
        workspaceLayoutManager.setDockItems(dockIcons)
    }
}
