package org.nextgen.launcher

import android.app.Application
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nextgen.launcher.core.data.AppRepository
import org.nextgen.launcher.core.data.DefaultAppRepository
import org.nextgen.launcher.core.data.PreferencesManager
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.core.platform.StandalonePlatformBridge
import org.nextgen.launcher.features.accessibility.AccessibilityManager
import org.nextgen.launcher.features.automation.AutomationEngine
import org.nextgen.launcher.features.desktop.DesktopModeManager
import org.nextgen.launcher.features.diagnostics.DiagnosticRecorder
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.privacy.PrivacyManager
import org.nextgen.launcher.features.profiles.DefaultProfiles
import org.nextgen.launcher.features.profiles.ProfileManager
import org.nextgen.launcher.features.search.AppSearchProvider
import org.nextgen.launcher.features.search.CalculatorSearchProvider
import org.nextgen.launcher.features.search.SettingsSearchProvider
import org.nextgen.launcher.features.search.UniversalSearchEngine
import org.nextgen.launcher.features.settings.LauncherUiState
import org.nextgen.launcher.features.settings.SettingsRepository
import org.nextgen.launcher.features.themes.ThemeEngine
import org.nextgen.launcher.features.widgets.WidgetManager
import org.nextgen.launcher.features.workspace.LayoutStore
import org.nextgen.launcher.features.workspace.WorkspaceLayoutManager

/**
 * Owns the long-lived parts of the launcher and keeps the saved layout in step with installed apps.
 */
open class LauncherApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val diagnosticRecorder by lazy { DiagnosticRecorder() }
    val platformBridge by lazy { StandalonePlatformBridge(this) }
    val preferencesManager by lazy { PreferencesManager(this) }
    val appRepository: AppRepository by lazy { createAppRepository() }
    val iconEngine by lazy { IconEngine(this, appScope) }
    val profileManager by lazy { ProfileManager(preferencesManager, appScope) }
    val widgetManager by lazy { WidgetManager(this) }
    val workspaceLayoutManager by lazy { WorkspaceLayoutManager() }
    val desktopModeManager by lazy { DesktopModeManager(this) }
    val privacyManager by lazy { PrivacyManager(this) }
    val settingsRepository by lazy { SettingsRepository(preferencesManager, appScope) }
    val automationEngine by lazy { AutomationEngine(profileManager, onThemePreset = {}) }

    val searchEngine by lazy {
        UniversalSearchEngine(
            listOf(
                AppSearchProvider(::visibleApps) { context, app -> appRepository.launchApp(context, app) },
                CalculatorSearchProvider(),
                SettingsSearchProvider()
            )
        )
    }

    private val themeEngine by lazy { ThemeEngine(this) }
    private val accessibilityManager by lazy { AccessibilityManager(this) }
    private val layoutStore by lazy { LayoutStore(File(filesDir, "layout.json")) }

    /** Bumped when wallpaper colours or system dark mode change. */
    private val themeInputs = MutableStateFlow(0)

    val uiState: StateFlow<LauncherUiState> by lazy {
        combine(preferencesManager.settings, profileManager.activeProfile, themeInputs) { settings, profile, _ ->
            val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            LauncherUiState(
                settings = settings,
                theme = themeEngine.resolve(settings.themeMode, profile, dark),
                profile = profile,
                reducedMotion = settings.reducedMotion || accessibilityManager.isReducedMotionPreferred()
            )
        }.stateIn(appScope, SharingStarted.Eagerly, LauncherUiState())
    }

    private val _isLayoutReady = MutableStateFlow(false)

    /** True once the saved or default layout is in place and the app catalog has loaded. */
    val isLayoutReady: StateFlow<Boolean> = _isLayoutReady.asStateFlow()

    /** Replaceable in tests. */
    protected open fun createAppRepository(): AppRepository = DefaultAppRepository(this)

    override fun onCreate() {
        super.onCreate()
        val start = System.currentTimeMillis()
        uiState // starts loading settings
        appScope.launch {
            prepareLayout()
            diagnosticRecorder.setStartupDuration(System.currentTimeMillis() - start)
        }
        listenForThemeChanges()
        endPrivateSessionOnScreenOff()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        themeInputs.value++
    }

    /** Apps offered by the drawer and search: never hidden ones, and filtered by the active profile. */
    fun visibleApps(): List<AppInfo> {
        val excluded = profileManager.activeProfile.value.hiddenCategories
        return appRepository.appsFlow.value.filter { it.category !in excluded }
    }

    /** Like [visibleApps], plus hidden apps while the Private profile is unlocked. */
    fun drawerApps(): List<AppInfo> {
        val visible = visibleApps()
        if (profileManager.activeProfile.value != DefaultProfiles.PRIVATE) return visible
        return (visible + appRepository.hiddenAppsFlow.value).sortedBy { it.displayLabel.lowercase() }
    }

    suspend fun resetLayout() {
        appRepository.isLoaded.first { it }
        val settings = preferencesManager.settings.first()
        workspaceLayoutManager.restore(
            WorkspaceLayoutManager.defaultLayout(
                appRepository.appsFlow.value, settings.gridColumns, settings.gridRows, settings.dockColumns
            )
        )
    }

    fun resetEverything() {
        appScope.launch {
            preferencesManager.resetToDefaults()
            profileManager.endPrivateSession()
            resetLayout()
        }
    }

    private suspend fun prepareLayout() {
        val saved = withContext(Dispatchers.IO) {
            try {
                layoutStore.load()
            } catch (e: IOException) {
                Log.e(TAG, "Could not read the saved layout", e)
                null
            }
        }
        // Default icons need the app list, which is still loading at this point.
        if (saved != null) workspaceLayoutManager.restore(saved) else resetLayout()
        appRepository.isLoaded.first { it }
        // Until saved settings arrive the UI state holds the default grid, which could displace saved items.
        val settings = preferencesManager.settings.first()
        uiState.first { it.settings == settings }

        val widgets = workspaceLayoutManager.state.value.items.filterIsInstance<WorkspaceItem.Widget>()
        widgetManager.releaseUnused(widgets.map { it.appWidgetId }.toSet())

        appScope.launch {
            combine(appRepository.appsFlow, appRepository.hiddenAppsFlow) { _, hidden -> hidden }.collect { hidden ->
                workspaceLayoutManager.pruneMissing { packageName, activityName, serial ->
                    appRepository.isInstalled(packageName, serial) && hidden.none {
                        it.packageName == packageName && it.userSerial == serial &&
                            (activityName == null || it.activityName == activityName)
                    }
                }
            }
        }
        _isLayoutReady.value = true
        appScope.launch {
            workspaceLayoutManager.state.collectLatest {
                delay(SAVE_DELAY_MS)
                saveLayout()
            }
        }
    }

    /** Writes the layout now, e.g. because the launcher is going to the background. */
    fun saveLayoutNow() {
        if (_isLayoutReady.value) appScope.launch { saveLayout() }
    }

    private suspend fun saveLayout() {
        val layout = workspaceLayoutManager.state.value
        withContext(Dispatchers.IO + NonCancellable) {
            try {
                layoutStore.save(layout)
            } catch (e: IOException) {
                Log.e(TAG, "Could not save the layout", e)
            }
        }
    }

    private fun listenForThemeChanges() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
        try {
            WallpaperManager.getInstance(this).addOnColorsChangedListener(
                { _, _ -> themeInputs.value++ }, Handler(Looper.getMainLooper())
            )
        } catch (e: Exception) {
            Log.w(TAG, "Wallpaper colour changes are not available", e)
        }
    }

    private fun endPrivateSessionOnScreenOff() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = profileManager.endPrivateSession()
        }
        ContextCompat.registerReceiver(
            this, receiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private companion object {
        const val TAG = "Launcher"
        const val SAVE_DELAY_MS = 300L
    }
}
