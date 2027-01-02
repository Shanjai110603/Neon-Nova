package org.nextgen.launcher.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "launcher_settings")

/**
 * Emits defaults when reading fails, then tries again. Ending the flow instead would make the launcher
 * ignore every later settings change until it restarts.
 */
internal fun Flow<Preferences>.withDefaultsWhileUnreadable(retryMs: Long = 1000): Flow<Preferences> = retryWhen { cause, _ ->
    if (cause !is IOException) return@retryWhen false
    emit(emptyPreferences())
    delay(retryMs)
    true
}

/** Snapshot of every user-facing launcher setting. */
data class LauncherSettings(
    val gridColumns: Int = 5,
    val gridRows: Int = 6,
    val dockColumns: Int = 5,
    val iconSizeDp: Int = 56,
    val showLabels: Boolean = true,
    val iconShape: String = "ROUNDED_SQUARE",
    val themeMode: String = "WALLPAPER",
    val activeProfileId: String = "personal",
    val layoutLocked: Boolean = false,
    val drawerViewMode: String = "GRID",
    val drawerColumns: Int = 4,
    val lockHiddenApps: Boolean = false,
    val reducedMotion: Boolean = false,
    /** Gesture type name to action name; gestures that are absent use their default. */
    val gestures: Map<String, String> = emptyMap(),
    /** GRID or LIST. */
    val homeStyle: String = "GRID",
    val allowRotation: Boolean = false,
    val landscapeColumns: Int = 7,
    val landscapeRows: Int = 3,
    /** Package name of the chosen icon pack; empty for none. */
    val iconPack: String = "",
    /** JSON list, see AutomationRules. */
    val automationRules: String = "[]",
    val themedIcons: Boolean = false,
    val pageEffect: String = "SLIDE",
    val drawerSort: String = "NAME",
    val showSearchBar: Boolean = true,
    val hideStatusBar: Boolean = false,
    val labelSizeSp: Int = 12,
    val labelLines: Int = 1,
    val labelColor: String = "WHITE",
    val drawerIconSizeDp: Int = 56,
    val pageMarginDp: Int = 12,
    val infinitePages: Boolean = false,
    val showPageDots: Boolean = true,
    val defaultPage: Int = 0,
    val showDock: Boolean = true,
    val dockBackground: Boolean = true,
    val dockLabels: Boolean = false,
    val folderStyle: String = "GRID",
    val folderColumns: Int = 4,
    val drawerOpacity: Int = 96,
    val drawerCategories: Boolean = true,
    /** JSON list, see CustomTabs. */
    val drawerTabs: String = "[]",
    val notificationCounts: Boolean = false,
    val addNewApps: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject()
        .put("gridColumns", gridColumns).put("gridRows", gridRows).put("dockColumns", dockColumns)
        .put("iconSizeDp", iconSizeDp).put("showLabels", showLabels).put("iconShape", iconShape)
        .put("themeMode", themeMode).put("activeProfileId", activeProfileId).put("layoutLocked", layoutLocked)
        .put("drawerViewMode", drawerViewMode).put("drawerColumns", drawerColumns)
        .put("lockHiddenApps", lockHiddenApps).put("reducedMotion", reducedMotion)
        .put("gestures", JSONObject(gestures)).put("homeStyle", homeStyle).put("allowRotation", allowRotation)
        .put("landscapeColumns", landscapeColumns).put("landscapeRows", landscapeRows)
        .put("iconPack", iconPack).put("automationRules", automationRules)
        .put("themedIcons", themedIcons).put("pageEffect", pageEffect).put("drawerSort", drawerSort).put("showSearchBar", showSearchBar).put("hideStatusBar", hideStatusBar)
        .put("labelSizeSp", labelSizeSp)
        .put("labelLines", labelLines)
        .put("labelColor", labelColor)
        .put("drawerIconSizeDp", drawerIconSizeDp)
        .put("pageMarginDp", pageMarginDp)
        .put("infinitePages", infinitePages)
        .put("showPageDots", showPageDots)
        .put("defaultPage", defaultPage)
        .put("showDock", showDock)
        .put("dockBackground", dockBackground)
        .put("dockLabels", dockLabels)
        .put("folderStyle", folderStyle)
        .put("folderColumns", folderColumns)
        .put("drawerOpacity", drawerOpacity)
        .put("drawerCategories", drawerCategories)
        .put("drawerTabs", drawerTabs)
        .put("notificationCounts", notificationCounts)
        .put("addNewApps", addNewApps)

    companion object {
        /** Values missing from [json] keep their defaults, so older backups stay readable. */
        fun fromJson(json: JSONObject): LauncherSettings {
            val d = LauncherSettings()
            val gestures = json.optJSONObject("gestures") ?: JSONObject()
            return LauncherSettings(
                gridColumns = json.optInt("gridColumns", d.gridColumns),
                gridRows = json.optInt("gridRows", d.gridRows),
                dockColumns = json.optInt("dockColumns", d.dockColumns),
                iconSizeDp = json.optInt("iconSizeDp", d.iconSizeDp),
                showLabels = json.optBoolean("showLabels", d.showLabels),
                iconShape = json.optString("iconShape", d.iconShape),
                themeMode = json.optString("themeMode", d.themeMode),
                activeProfileId = json.optString("activeProfileId", d.activeProfileId),
                layoutLocked = json.optBoolean("layoutLocked", d.layoutLocked),
                drawerViewMode = json.optString("drawerViewMode", d.drawerViewMode),
                drawerColumns = json.optInt("drawerColumns", d.drawerColumns),
                lockHiddenApps = json.optBoolean("lockHiddenApps", d.lockHiddenApps),
                reducedMotion = json.optBoolean("reducedMotion", d.reducedMotion),
                gestures = gestures.keys().asSequence().associateWith { gestures.getString(it) },
                homeStyle = json.optString("homeStyle", d.homeStyle),
                allowRotation = json.optBoolean("allowRotation", d.allowRotation),
                landscapeColumns = json.optInt("landscapeColumns", d.landscapeColumns),
                landscapeRows = json.optInt("landscapeRows", d.landscapeRows),
                iconPack = json.optString("iconPack", d.iconPack),
                automationRules = json.optString("automationRules", d.automationRules),
                themedIcons = json.optBoolean("themedIcons", d.themedIcons),
                pageEffect = json.optString("pageEffect", d.pageEffect),
                drawerSort = json.optString("drawerSort", d.drawerSort),
                showSearchBar = json.optBoolean("showSearchBar", d.showSearchBar),
                hideStatusBar = json.optBoolean("hideStatusBar", d.hideStatusBar),
                labelSizeSp = json.optInt("labelSizeSp", d.labelSizeSp),
                labelLines = json.optInt("labelLines", d.labelLines),
                labelColor = json.optString("labelColor", d.labelColor),
                drawerIconSizeDp = json.optInt("drawerIconSizeDp", d.drawerIconSizeDp),
                pageMarginDp = json.optInt("pageMarginDp", d.pageMarginDp),
                infinitePages = json.optBoolean("infinitePages", d.infinitePages),
                showPageDots = json.optBoolean("showPageDots", d.showPageDots),
                defaultPage = json.optInt("defaultPage", d.defaultPage),
                showDock = json.optBoolean("showDock", d.showDock),
                dockBackground = json.optBoolean("dockBackground", d.dockBackground),
                dockLabels = json.optBoolean("dockLabels", d.dockLabels),
                folderStyle = json.optString("folderStyle", d.folderStyle),
                folderColumns = json.optInt("folderColumns", d.folderColumns),
                drawerOpacity = json.optInt("drawerOpacity", d.drawerOpacity),
                drawerCategories = json.optBoolean("drawerCategories", d.drawerCategories),
                drawerTabs = json.optString("drawerTabs", d.drawerTabs),
                notificationCounts = json.optBoolean("notificationCounts", d.notificationCounts),
                addNewApps = json.optBoolean("addNewApps", d.addNewApps)
            )
        }
    }
}

/**
 * DataStore-backed settings. [settings] is the single source of truth observed by the UI.
 */
class PreferencesManager(private val context: Context) {

    companion object {
        private val GRID_COLUMNS = intPreferencesKey("grid_columns")
        private val GRID_ROWS = intPreferencesKey("grid_rows")
        private val DOCK_COLUMNS = intPreferencesKey("dock_columns")
        private val ICON_SIZE_DP = intPreferencesKey("icon_size_dp")
        private val SHOW_LABELS = booleanPreferencesKey("show_labels")
        private val ICON_SHAPE = stringPreferencesKey("icon_shape")
        private val THEME_MODE = stringPreferencesKey("theme_mode")
        private val ACTIVE_PROFILE = stringPreferencesKey("active_profile_id")
        private val LAYOUT_LOCKED = booleanPreferencesKey("layout_locked")
        private val DRAWER_VIEW_MODE = stringPreferencesKey("drawer_view_mode")
        private val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        private val LOCK_HIDDEN = booleanPreferencesKey("biometric_enabled")
        private val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        private val HOME_STYLE = stringPreferencesKey("home_style")
        private val ALLOW_ROTATION = booleanPreferencesKey("allow_rotation")
        private val LANDSCAPE_COLUMNS = intPreferencesKey("landscape_columns")
        private val LANDSCAPE_ROWS = intPreferencesKey("landscape_rows")
        private val ICON_PACK = stringPreferencesKey("icon_pack")
        private val AUTOMATION_RULES = stringPreferencesKey("automation_rules")
        private val THEMED_ICONS = booleanPreferencesKey("themed_icons")
        private val PAGE_EFFECT = stringPreferencesKey("page_effect")
        private val DRAWER_SORT = stringPreferencesKey("drawer_sort")
        private val SHOW_SEARCH_BAR = booleanPreferencesKey("show_search_bar")
        private val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        private val LABEL_SIZE_SP = intPreferencesKey("label_size_sp")
        private val LABEL_LINES = intPreferencesKey("label_lines")
        private val LABEL_COLOR = stringPreferencesKey("label_color")
        private val DRAWER_ICON_SIZE_DP = intPreferencesKey("drawer_icon_size_dp")
        private val PAGE_MARGIN_DP = intPreferencesKey("page_margin_dp")
        private val INFINITE_PAGES = booleanPreferencesKey("infinite_pages")
        private val SHOW_PAGE_DOTS = booleanPreferencesKey("show_page_dots")
        private val DEFAULT_PAGE = intPreferencesKey("default_page")
        private val SHOW_DOCK = booleanPreferencesKey("show_dock")
        private val DOCK_BACKGROUND = booleanPreferencesKey("dock_background")
        private val DOCK_LABELS = booleanPreferencesKey("dock_labels")
        private val FOLDER_STYLE = stringPreferencesKey("folder_style")
        private val FOLDER_COLUMNS = intPreferencesKey("folder_columns")
        private val DRAWER_OPACITY = intPreferencesKey("drawer_opacity")
        private val DRAWER_CATEGORIES = booleanPreferencesKey("drawer_categories")
        private val DRAWER_TABS = stringPreferencesKey("drawer_tabs")
        private val NOTIFICATION_COUNTS = booleanPreferencesKey("notification_counts")
        private val ADD_NEW_APPS = booleanPreferencesKey("add_new_apps")
        private const val GESTURE_PREFIX = "gesture_"
    }

    val settings: Flow<LauncherSettings> = context.dataStore.data
        .withDefaultsWhileUnreadable()
        .map(::read)
        .distinctUntilChanged()

    private fun read(p: Preferences): LauncherSettings {
        val d = LauncherSettings()
        return LauncherSettings(
            gridColumns = (p[GRID_COLUMNS] ?: d.gridColumns).coerceIn(3, 12),
            gridRows = (p[GRID_ROWS] ?: d.gridRows).coerceIn(3, 16),
            dockColumns = (p[DOCK_COLUMNS] ?: d.dockColumns).coerceIn(3, 9),
            iconSizeDp = (p[ICON_SIZE_DP] ?: d.iconSizeDp).coerceIn(36, 72),
            showLabels = p[SHOW_LABELS] ?: d.showLabels,
            iconShape = p[ICON_SHAPE] ?: d.iconShape,
            themeMode = p[THEME_MODE] ?: d.themeMode,
            activeProfileId = p[ACTIVE_PROFILE] ?: d.activeProfileId,
            layoutLocked = p[LAYOUT_LOCKED] ?: d.layoutLocked,
            drawerViewMode = p[DRAWER_VIEW_MODE] ?: d.drawerViewMode,
            drawerColumns = (p[DRAWER_COLUMNS] ?: d.drawerColumns).coerceIn(3, 7),
            lockHiddenApps = p[LOCK_HIDDEN] ?: d.lockHiddenApps,
            reducedMotion = p[REDUCED_MOTION] ?: d.reducedMotion,
            gestures = p.asMap().entries
                .filter { it.key.name.startsWith(GESTURE_PREFIX) }
                .associate { it.key.name.removePrefix(GESTURE_PREFIX) to it.value.toString() },
            homeStyle = p[HOME_STYLE] ?: d.homeStyle,
            allowRotation = p[ALLOW_ROTATION] ?: d.allowRotation,
            landscapeColumns = (p[LANDSCAPE_COLUMNS] ?: d.landscapeColumns).coerceIn(4, 12),
            landscapeRows = (p[LANDSCAPE_ROWS] ?: d.landscapeRows).coerceIn(2, 7),
            iconPack = p[ICON_PACK] ?: d.iconPack,
            automationRules = p[AUTOMATION_RULES] ?: d.automationRules,
            themedIcons = p[THEMED_ICONS] ?: d.themedIcons,
            pageEffect = p[PAGE_EFFECT] ?: d.pageEffect,
            drawerSort = p[DRAWER_SORT] ?: d.drawerSort,
            showSearchBar = p[SHOW_SEARCH_BAR] ?: d.showSearchBar,
            hideStatusBar = p[HIDE_STATUS_BAR] ?: d.hideStatusBar,
            labelSizeSp = (p[LABEL_SIZE_SP] ?: d.labelSizeSp).coerceIn(9, 18),
            labelLines = (p[LABEL_LINES] ?: d.labelLines).coerceIn(1, 2),
            labelColor = p[LABEL_COLOR] ?: d.labelColor,
            drawerIconSizeDp = (p[DRAWER_ICON_SIZE_DP] ?: d.drawerIconSizeDp).coerceIn(36, 72),
            pageMarginDp = (p[PAGE_MARGIN_DP] ?: d.pageMarginDp).coerceIn(0, 40),
            infinitePages = p[INFINITE_PAGES] ?: d.infinitePages,
            showPageDots = p[SHOW_PAGE_DOTS] ?: d.showPageDots,
            defaultPage = (p[DEFAULT_PAGE] ?: d.defaultPage).coerceIn(0, 8),
            showDock = p[SHOW_DOCK] ?: d.showDock,
            dockBackground = p[DOCK_BACKGROUND] ?: d.dockBackground,
            dockLabels = p[DOCK_LABELS] ?: d.dockLabels,
            folderStyle = p[FOLDER_STYLE] ?: d.folderStyle,
            folderColumns = (p[FOLDER_COLUMNS] ?: d.folderColumns).coerceIn(3, 6),
            drawerOpacity = (p[DRAWER_OPACITY] ?: d.drawerOpacity).coerceIn(40, 100),
            drawerCategories = p[DRAWER_CATEGORIES] ?: d.drawerCategories,
            drawerTabs = p[DRAWER_TABS] ?: d.drawerTabs,
            notificationCounts = p[NOTIFICATION_COUNTS] ?: d.notificationCounts,
            addNewApps = p[ADD_NEW_APPS] ?: d.addNewApps
        )
    }

    /** Atomically applies [change] to the current settings and persists the result. */
    suspend fun update(change: (LauncherSettings) -> LauncherSettings) {
        context.dataStore.edit { p ->
            val s = change(read(p))
            p[GRID_COLUMNS] = s.gridColumns
            p[GRID_ROWS] = s.gridRows
            p[DOCK_COLUMNS] = s.dockColumns
            p[ICON_SIZE_DP] = s.iconSizeDp
            p[SHOW_LABELS] = s.showLabels
            p[ICON_SHAPE] = s.iconShape
            p[THEME_MODE] = s.themeMode
            p[ACTIVE_PROFILE] = s.activeProfileId
            p[LAYOUT_LOCKED] = s.layoutLocked
            p[DRAWER_VIEW_MODE] = s.drawerViewMode
            p[DRAWER_COLUMNS] = s.drawerColumns
            p[LOCK_HIDDEN] = s.lockHiddenApps
            p[REDUCED_MOTION] = s.reducedMotion
            p[HOME_STYLE] = s.homeStyle
            p[ALLOW_ROTATION] = s.allowRotation
            p[LANDSCAPE_COLUMNS] = s.landscapeColumns
            p[LANDSCAPE_ROWS] = s.landscapeRows
            p[ICON_PACK] = s.iconPack
            p[AUTOMATION_RULES] = s.automationRules
            p[THEMED_ICONS] = s.themedIcons
            p[PAGE_EFFECT] = s.pageEffect
            p[DRAWER_SORT] = s.drawerSort
            p[SHOW_SEARCH_BAR] = s.showSearchBar
            p[HIDE_STATUS_BAR] = s.hideStatusBar
            p[LABEL_SIZE_SP] = s.labelSizeSp
            p[LABEL_LINES] = s.labelLines
            p[LABEL_COLOR] = s.labelColor
            p[DRAWER_ICON_SIZE_DP] = s.drawerIconSizeDp
            p[PAGE_MARGIN_DP] = s.pageMarginDp
            p[INFINITE_PAGES] = s.infinitePages
            p[SHOW_PAGE_DOTS] = s.showPageDots
            p[DEFAULT_PAGE] = s.defaultPage
            p[SHOW_DOCK] = s.showDock
            p[DOCK_BACKGROUND] = s.dockBackground
            p[DOCK_LABELS] = s.dockLabels
            p[FOLDER_STYLE] = s.folderStyle
            p[FOLDER_COLUMNS] = s.folderColumns
            p[DRAWER_OPACITY] = s.drawerOpacity
            p[DRAWER_CATEGORIES] = s.drawerCategories
            p[DRAWER_TABS] = s.drawerTabs
            p[NOTIFICATION_COUNTS] = s.notificationCounts
            p[ADD_NEW_APPS] = s.addNewApps
            p.asMap().keys.filter { it.name.startsWith(GESTURE_PREFIX) }.forEach { p -= it }
            for ((gesture, action) in s.gestures) p[stringPreferencesKey(GESTURE_PREFIX + gesture)] = action
        }
    }

    /** Restores every setting except the hidden-app lock, which must not be removable by a reset. */
    suspend fun resetToDefaults() {
        context.dataStore.edit { p ->
            val lock = p[LOCK_HIDDEN]
            p.clear()
            if (lock != null) p[LOCK_HIDDEN] = lock
        }
    }
}
