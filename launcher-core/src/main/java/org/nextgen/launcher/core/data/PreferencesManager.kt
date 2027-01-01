package org.nextgen.launcher.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "launcher_settings")

/**
 * DataStore-backed preference manager supporting reactive settings updates across all components.
 */
class PreferencesManager(private val context: Context) {

    companion object {
        val KEY_GRID_COLUMNS = intPreferencesKey("grid_columns")
        val KEY_GRID_ROWS = intPreferencesKey("grid_rows")
        val KEY_DOCK_COLUMNS = intPreferencesKey("dock_columns")
        val KEY_ICON_SIZE_DP = intPreferencesKey("icon_size_dp")
        val KEY_SHOW_LABELS = booleanPreferencesKey("show_labels")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_ACCENT_COLOR = intPreferencesKey("accent_color")
        val KEY_ICON_PACK_PACKAGE = stringPreferencesKey("icon_pack_package")
        val KEY_ICON_SHAPE = stringPreferencesKey("icon_shape")
        val KEY_ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val KEY_LAYOUT_LOCKED = booleanPreferencesKey("layout_locked")
        val KEY_DRAWER_VIEW_MODE = stringPreferencesKey("drawer_view_mode")
        val KEY_DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val KEY_DESKTOP_MODE = booleanPreferencesKey("desktop_mode_enabled")
        val KEY_AI_PROVIDER = stringPreferencesKey("ai_provider_type")
        val KEY_AUTOMATION_ENABLED = booleanPreferencesKey("automation_enabled")
    }

    val gridColumns: Flow<Int> = context.dataStore.data.map { it[KEY_GRID_COLUMNS] ?: 5 }
    val gridRows: Flow<Int> = context.dataStore.data.map { it[KEY_GRID_ROWS] ?: 6 }
    val dockColumns: Flow<Int> = context.dataStore.data.map { it[KEY_DOCK_COLUMNS] ?: 5 }
    val iconSizeDp: Flow<Int> = context.dataStore.data.map { it[KEY_ICON_SIZE_DP] ?: 56 }
    val showLabels: Flow<Boolean> = context.dataStore.data.map { it[KEY_SHOW_LABELS] ?: true }
    val themeMode: Flow<String> = context.dataStore.data.map { it[KEY_THEME_MODE] ?: "AMOLED_BLACK" }
    val accentColor: Flow<Int> = context.dataStore.data.map { it[KEY_ACCENT_COLOR] ?: 0xFF4D88FF.toInt() }
    val iconPackPackage: Flow<String> = context.dataStore.data.map { it[KEY_ICON_PACK_PACKAGE] ?: "" }
    val iconShape: Flow<String> = context.dataStore.data.map { it[KEY_ICON_SHAPE] ?: "ROUNDED_SQUARE" }
    val activeProfileId: Flow<String> = context.dataStore.data.map { it[KEY_ACTIVE_PROFILE_ID] ?: "personal" }
    val isLayoutLocked: Flow<Boolean> = context.dataStore.data.map { it[KEY_LAYOUT_LOCKED] ?: false }
    val drawerViewMode: Flow<String> = context.dataStore.data.map { it[KEY_DRAWER_VIEW_MODE] ?: "GRID" }
    val drawerColumns: Flow<Int> = context.dataStore.data.map { it[KEY_DRAWER_COLUMNS] ?: 5 }
    val isBiometricEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_BIOMETRIC_ENABLED] ?: false }
    val isReducedMotion: Flow<Boolean> = context.dataStore.data.map { it[KEY_REDUCED_MOTION] ?: false }
    val isDesktopMode: Flow<Boolean> = context.dataStore.data.map { it[KEY_DESKTOP_MODE] ?: false }
    val aiProviderType: Flow<String> = context.dataStore.data.map { it[KEY_AI_PROVIDER] ?: "LOCAL_HEURISTIC" }
    val isAutomationEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_AUTOMATION_ENABLED] ?: true }

    suspend fun setGridColumns(cols: Int) = context.dataStore.edit { it[KEY_GRID_COLUMNS] = cols }
    suspend fun setGridRows(rows: Int) = context.dataStore.edit { it[KEY_GRID_ROWS] = rows }
    suspend fun setDockColumns(cols: Int) = context.dataStore.edit { it[KEY_DOCK_COLUMNS] = cols }
    suspend fun setIconSizeDp(size: Int) = context.dataStore.edit { it[KEY_ICON_SIZE_DP] = size }
    suspend fun setShowLabels(show: Boolean) = context.dataStore.edit { it[KEY_SHOW_LABELS] = show }
    suspend fun setThemeMode(mode: String) = context.dataStore.edit { it[KEY_THEME_MODE] = mode }
    suspend fun setAccentColor(color: Int) = context.dataStore.edit { it[KEY_ACCENT_COLOR] = color }
    suspend fun setIconPackPackage(pkg: String) = context.dataStore.edit { it[KEY_ICON_PACK_PACKAGE] = pkg }
    suspend fun setIconShape(shape: String) = context.dataStore.edit { it[KEY_ICON_SHAPE] = shape }
    suspend fun setActiveProfileId(id: String) = context.dataStore.edit { it[KEY_ACTIVE_PROFILE_ID] = id }
    suspend fun setLayoutLocked(locked: Boolean) = context.dataStore.edit { it[KEY_LAYOUT_LOCKED] = locked }
    suspend fun setDrawerViewMode(mode: String) = context.dataStore.edit { it[KEY_DRAWER_VIEW_MODE] = mode }
    suspend fun setDrawerColumns(cols: Int) = context.dataStore.edit { it[KEY_DRAWER_COLUMNS] = cols }
    suspend fun setBiometricEnabled(enabled: Boolean) = context.dataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
    suspend fun setReducedMotion(reduced: Boolean) = context.dataStore.edit { it[KEY_REDUCED_MOTION] = reduced }
    suspend fun setDesktopMode(enabled: Boolean) = context.dataStore.edit { it[KEY_DESKTOP_MODE] = enabled }
    suspend fun setAiProviderType(type: String) = context.dataStore.edit { it[KEY_AI_PROVIDER] = type }
    suspend fun setAutomationEnabled(enabled: Boolean) = context.dataStore.edit { it[KEY_AUTOMATION_ENABLED] = enabled }

    suspend fun resetToDefaults() {
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
