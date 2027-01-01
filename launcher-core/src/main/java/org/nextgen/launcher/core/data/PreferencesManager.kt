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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "launcher_settings")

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
    val gestures: Map<String, String> = emptyMap()
)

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
        private const val GESTURE_PREFIX = "gesture_"
    }

    val settings: Flow<LauncherSettings> = context.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::read)
        .distinctUntilChanged()

    private fun read(p: Preferences): LauncherSettings {
        val d = LauncherSettings()
        return LauncherSettings(
            gridColumns = (p[GRID_COLUMNS] ?: d.gridColumns).coerceIn(3, 8),
            gridRows = (p[GRID_ROWS] ?: d.gridRows).coerceIn(3, 9),
            dockColumns = (p[DOCK_COLUMNS] ?: d.dockColumns).coerceIn(3, 7),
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
                .associate { it.key.name.removePrefix(GESTURE_PREFIX) to it.value.toString() }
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
