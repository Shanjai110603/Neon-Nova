package org.nextgen.launcher

import org.nextgen.launcher.features.settings.HomeStyle
import org.nextgen.launcher.features.backup.ImportedLayout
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
import org.nextgen.launcher.core.data.LauncherSettings
import org.nextgen.launcher.core.data.PreferencesManager
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.core.platform.StandalonePlatformBridge
import org.nextgen.launcher.features.accessibility.AccessibilityManager
import org.nextgen.launcher.features.automation.AutomationAction
import org.nextgen.launcher.features.automation.AutomationEngine
import org.nextgen.launcher.features.automation.AutomationRules
import org.nextgen.launcher.features.backup.LauncherBackup
import org.nextgen.launcher.features.diagnostics.DiagnosticRecorder
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.privacy.PrivacyManager
import org.nextgen.launcher.features.profiles.DefaultProfiles
import org.nextgen.launcher.features.profiles.ProfileManager
import org.nextgen.launcher.features.search.AppSearchProvider
import org.nextgen.launcher.features.search.AppShortcut
import org.nextgen.launcher.features.search.CalculatorSearchProvider
import org.nextgen.launcher.features.search.LauncherSettingsSearchProvider
import org.nextgen.launcher.features.search.SettingsSearchProvider
import org.nextgen.launcher.features.search.ShortcutSearchProvider
import org.nextgen.launcher.features.search.UnitSearchProvider
import org.nextgen.launcher.features.search.UniversalSearchEngine
import org.nextgen.launcher.features.search.WebSearchProvider
import org.nextgen.launcher.features.settings.LauncherUiState
import org.nextgen.launcher.features.settings.SettingsRepository
import org.nextgen.launcher.features.themes.ThemeEngine
import org.nextgen.launcher.features.widgets.WidgetManager
import org.nextgen.launcher.features.workspace.LayoutKey
import org.nextgen.launcher.features.workspace.LayoutState
import org.nextgen.launcher.features.workspace.LayoutStore
import org.nextgen.launcher.features.workspace.WorkspaceLayoutManager

/**
 * Owns the long-lived parts of the launcher and keeps the saved layout in step with installed apps.
 */
open class LauncherApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val crashGuard by lazy { CrashGuard.create(this) }
    val diagnosticRecorder by lazy { DiagnosticRecorder() }
    val platformBridge by lazy { StandalonePlatformBridge(this) }
    val preferencesManager by lazy { PreferencesManager(this) }
    val appRepository: AppRepository by lazy { createAppRepository() }
    val iconEngine by lazy { IconEngine(this, appScope) }
    val profileManager by lazy { ProfileManager(preferencesManager, appScope) }
    val widgetManager by lazy { WidgetManager(this) }
    val workspaceLayoutManager by lazy { WorkspaceLayoutManager() }
    val privacyManager by lazy { PrivacyManager(this) }
    val settingsRepository by lazy { SettingsRepository(preferencesManager, appScope) }
    val automationEngine by lazy {
        AutomationEngine({ AutomationRules.decode(uiState.value.settings.automationRules) }, ::runAutomation)
    }

    val searchEngine by lazy {
        UniversalSearchEngine(
            listOf(
                AppSearchProvider(::visibleApps) { context, app -> appRepository.launchApp(context, app) },
                ShortcutSearchProvider(::loadShortcuts, { app -> visibleApps().any { it.id == app.id } }, {
                    appRepository.launchShortcut(it.app.packageName, it.id, it.app.userSerial)
                }),
                CalculatorSearchProvider(),
                UnitSearchProvider(),
                SettingsSearchProvider(),
                LauncherSettingsSearchProvider { context, section -> (context as? LauncherActivity)?.openSettings(section) },
                WebSearchProvider()
            )
        )
    }

    private val themeEngine by lazy { ThemeEngine(this) }
    private val accessibilityManager by lazy { AccessibilityManager(this) }
    private val layoutStore by lazy { LayoutStore(File(filesDir, "layout.json")) }

    /** One writer at a time, in the order the saves were requested. */
    private val layoutIo = Dispatchers.IO.limitedParallelism(1)

    /** Layouts other than the active one, which lives in [workspaceLayoutManager]. */
    private val inactiveLayouts = mutableMapOf<LayoutKey, LayoutState>()
    private var activeLayout = LayoutKey.PORTRAIT

    private val isLandscape = MutableStateFlow(false)

    /** Filled by the notification listener when the user allows it. */
    val notificationDots = MutableStateFlow(emptyMap<String, Int>())

    /** Bumped when wallpaper colours or system dark mode change. */
    private val themeInputs = MutableStateFlow(0)

    val uiState: StateFlow<LauncherUiState> by lazy {
        combine(
            preferencesManager.settings, profileManager.activeProfile, themeInputs, isLandscape, notificationDots
        ) { settings, profile, _, landscape, dots ->
            val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            LauncherUiState(
                settings = settings,
                theme = themeEngine.resolve(settings.themeMode, profile, dark),
                profile = profile,
                reducedMotion = settings.reducedMotion || accessibilityManager.isReducedMotionPreferred(),
                isLandscape = landscape,
                notificationDots = dots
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
        watchForCrashes()
        val start = System.currentTimeMillis()
        uiState // starts loading settings
        appScope.launch {
            prepareLayout()
            diagnosticRecorder.setStartupDuration(System.currentTimeMillis() - start)
        }
        listenForThemeChanges()
        endPrivateSessionOnScreenOff()
        AutomationRunner(automationEngine).start(this)
    }

    /** Replaced in tests, where the handler would outlive the test. */
    protected open fun watchForCrashes() {
        crashGuard.install()
        appScope.launch {
            delay(CrashGuard.STABLE_MS)
            crashGuard.onStable()
        }
    }

    suspend fun hasRoomForShortcut(): Boolean {
        _isLayoutReady.first { it }
        val ui = uiState.value
        selectLayout(ui) // the activity may not have run yet
        val layout = workspaceLayoutManager.state.value
        val hasRoom = if (ui.isListHome) layout.dock.size < ui.dockCapacity
        else workspaceLayoutManager.hasRoom(ui.columns, ui.rows)
        return !ui.settings.layoutLocked && hasRoom
    }

    /** Check [hasRoomForShortcut] first. */
    fun addShortcut(item: WorkspaceItem.Shortcut) {
        val ui = uiState.value
        if (ui.isListHome) workspaceLayoutManager.addToDock(item, ui.dockCapacity)
        else workspaceLayoutManager.addToFirstVacant(item, 0, ui.columns, ui.rows)
        saveLayoutNow()
    }

    /** Called by the activity, because this process can also be told about other apps' rotation. */
    fun setLandscape(landscape: Boolean) {
        isLandscape.value = landscape
    }

    private fun runAutomation(action: AutomationAction) {
        when (action) {
            // Private always needs an unlock, so a rule may not open it.
            is AutomationAction.SwitchProfile ->
                if (action.profileId != DefaultProfiles.PRIVATE.id) profileManager.activate(action.profileId)
            is AutomationAction.SetTheme -> appScope.launch { preferencesManager.update { it.copy(themeMode = action.mode) } }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        themeInputs.value++
    }

    private fun loadShortcuts(): List<AppShortcut> = visibleApps().flatMap { app ->
        appRepository.getShortcuts(app).map { AppShortcut(it.id, (it.shortLabel ?: it.longLabel ?: it.id).toString(), app) }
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

    /** Rebuilds the visible layout from defaults and leaves the other ones alone. */
    suspend fun resetLayout() {
        appRepository.isLoaded.first { it }
        inactiveLayouts.remove(activeLayout)
        workspaceLayoutManager.restore(buildLayout(activeLayout, uiState.value.settings))
    }

    fun resetEverything() {
        appScope.launch {
            preferencesManager.resetToDefaults()
            profileManager.endPrivateSession()
            replaceLayouts(emptyMap())
        }
    }

    private fun keyFor(ui: LauncherUiState): LayoutKey = when {
        ui.isListHome -> LayoutKey.LIST
        ui.isLandscape -> LayoutKey.LANDSCAPE
        else -> LayoutKey.PORTRAIT
    }

    /** Swaps in the layout for the current home style and orientation. */
    fun selectLayout(ui: LauncherUiState) {
        val key = keyFor(ui)
        if (!_isLayoutReady.value || key == activeLayout) return
        saveLayoutNow()
        inactiveLayouts[activeLayout] = workspaceLayoutManager.state.value
        activeLayout = key
        workspaceLayoutManager.restore(layoutFor(key, ui.settings))
        pruneLayout()
    }

    private fun layoutFor(key: LayoutKey, settings: LauncherSettings): LayoutState =
        inactiveLayouts[key] ?: buildLayout(key, settings)

    /** Landscape and list start as a copy of the portrait home, so nothing has to be set up twice. */
    private fun buildLayout(key: LayoutKey, settings: LauncherSettings): LayoutState = when (key) {
        LayoutKey.PORTRAIT -> WorkspaceLayoutManager.defaultLayout(
            appRepository.appsFlow.value, settings.gridColumns, settings.gridRows, settings.dockColumns
        )
        LayoutKey.LANDSCAPE -> WorkspaceLayoutManager.reflow(
            layoutFor(LayoutKey.PORTRAIT, settings), settings.landscapeColumns, settings.landscapeRows
        )
        LayoutKey.LIST -> WorkspaceLayoutManager.favouritesFrom(layoutFor(LayoutKey.PORTRAIT, settings))
    }

    private fun allLayouts(): Map<LayoutKey, LayoutState> =
        inactiveLayouts + (activeLayout to workspaceLayoutManager.state.value)

    private suspend fun prepareLayout() {
        val saved = withContext(layoutIo) {
            try {
                LayoutKey.entries.mapNotNull { key -> layoutStore.load(key)?.let { key to it } }.toMap()
            } catch (e: IOException) {
                Log.e(TAG, "Could not read the saved layouts", e)
                emptyMap()
            }
        }
        // Default icons need the app list.
        appRepository.isLoaded.first { it }
        // Until saved settings arrive the UI state holds the default grid, which could displace saved items.
        val settings = preferencesManager.settings.first()
        val ui = uiState.first { it.settings == settings }

        inactiveLayouts += saved
        activeLayout = keyFor(ui)
        workspaceLayoutManager.restore(layoutFor(activeLayout, settings))
        releaseUnusedWidgets()

        appScope.launch {
            combine(appRepository.appsFlow, appRepository.hiddenAppsFlow) { _, _ -> }.collect { pruneLayout() }
        }
        _isLayoutReady.value = true
        appScope.launch { addNewApps() }
        appScope.launch {
            workspaceLayoutManager.state.collectLatest {
                delay(SAVE_DELAY_MS)
                saveLayout(activeLayout, it)
            }
        }
    }

    private fun releaseUnusedWidgets() = widgetManager.releaseUnused(
        allLayouts().values.flatMap { it.items }.filterIsInstance<WorkspaceItem.Widget>().map { it.appWidgetId }.toSet()
    )

    private fun keepsApp(packageName: String, activityName: String?, serial: Long): Boolean =
        packageName == this.packageName || // the launcher's own actions
            appRepository.isInstalled(packageName, serial) && appRepository.hiddenAppsFlow.value.none {
            it.packageName == packageName && it.userSerial == serial && (activityName == null || it.activityName == activityName)
        }

    /** Other layouts are cleaned when they are next shown. */
    private fun pruneLayout() = workspaceLayoutManager.pruneMissing(::keepsApp)

    fun createBackup() = LauncherBackup(
        uiState.value.settings,
        allLayouts().mapValues { (_, layout) -> WorkspaceLayoutManager.prune(layout, ::keepsApp) },
        appRepository.exportState()
    )

    /** Returns false, having changed nothing, when the app data in [backup] is malformed. */
    suspend fun restoreBackup(backup: LauncherBackup): Boolean {
        try {
            appRepository.importState(backup.appState)
        } catch (e: org.json.JSONException) {
            Log.w(TAG, "Unusable backup", e)
            return false
        }
        profileManager.endPrivateSession()
        preferencesManager.update { backup.settings }
        replaceLayouts(backup.layouts.mapValues { (_, layout) -> layout.copy(items = layout.items.filter(::isUsableWidget)) })
        return true
    }

    /** Widget ids are only meaningful on the phone that created them. */
    private fun isUsableWidget(item: WorkspaceItem): Boolean {
        if (item !is WorkspaceItem.Widget) return true
        val provider = widgetManager.getWidgetInfo(item.appWidgetId)?.provider ?: return false
        return provider.packageName == item.providerPackage && provider.className == item.providerClass
    }

    /** Number of icons in [layout] whose app is not on this phone. */
    fun countMissing(layout: LayoutState): Int = layout.iconCount() - WorkspaceLayoutManager.prune(layout, ::keepsApp).iconCount()

    private fun LayoutState.iconCount() = (items + dock).sumOf { if (it is WorkspaceItem.Folder) it.items.size else 1 }

    /** Replaces the upright home screen and leaves the others, hidden apps and other settings alone. */
    suspend fun importLayout(imported: ImportedLayout) {
        val layouts = allLayouts() + (LayoutKey.PORTRAIT to imported.layout)
        preferencesManager.update {
            it.copy(
                homeStyle = HomeStyle.GRID.name,
                gridColumns = maxOf(it.gridColumns, imported.columns).coerceAtMost(12),
                gridRows = maxOf(it.gridRows, imported.rows).coerceAtMost(16),
                dockColumns = maxOf(it.dockColumns, imported.layout.dock.size)
            )
        }
        replaceLayouts(layouts)
    }

    /** Puts apps that were installed while the launcher runs on the home screen, when the user wants that. */
    private suspend fun addNewApps() {
        fun key(app: AppInfo) = "${app.id}@${app.firstInstallTime}" // an update keeps the time, a new install does not
        val known = (appRepository.appsFlow.value + appRepository.hiddenAppsFlow.value).map(::key).toMutableSet()
        appRepository.appsFlow.collect { apps ->
            val added = apps.filter { known.add(key(it)) && it.userSerial == AppInfo.OWNER }
            val ui = uiState.value
            if (!ui.settings.addNewApps || ui.settings.layoutLocked || ui.isListHome) return@collect
            for (app in added) {
                val layout = workspaceLayoutManager.state.value
                val isPlaced = (layout.items + layout.dock).any { it is WorkspaceItem.AppIcon && it.packageName == app.packageName }
                if (!isPlaced && workspaceLayoutManager.hasRoom(ui.columns, ui.rows)) {
                    workspaceLayoutManager.addToFirstVacant(WorkspaceLayoutManager.iconFor(app), 0, ui.columns, ui.rows)
                }
            }
        }
    }

    private suspend fun replaceLayouts(layouts: Map<LayoutKey, LayoutState>) {
        val settings = preferencesManager.settings.first()
        val ui = uiState.first { it.settings == settings }
        inactiveLayouts.clear()
        inactiveLayouts += layouts
        activeLayout = keyFor(ui)
        workspaceLayoutManager.restore(layoutFor(activeLayout, settings))
        pruneLayout()
        val all = allLayouts()
        writeLayouts { layoutStore.replaceAll(all) }
    }

    /** Writes the layout now, e.g. because the launcher is going to the background. */
    fun saveLayoutNow() {
        if (!_isLayoutReady.value) return
        val key = activeLayout
        val layout = workspaceLayoutManager.state.value
        appScope.launch { saveLayout(key, layout) }
    }

    private suspend fun saveLayout(key: LayoutKey, layout: LayoutState) = writeLayouts { layoutStore.save(layout, key) }

    private suspend fun writeLayouts(write: () -> Unit) = withContext(layoutIo + NonCancellable) {
        try {
            write()
        } catch (e: IOException) {
            Log.e(TAG, "Could not save the layout", e)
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
        // Only the system can send this broadcast, so no exported flag is needed.
        registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    private companion object {
        const val TAG = "Launcher"
        const val SAVE_DELAY_MS = 300L
    }
}
