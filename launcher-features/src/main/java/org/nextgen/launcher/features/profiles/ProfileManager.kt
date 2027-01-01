package org.nextgen.launcher.features.profiles

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.nextgen.launcher.core.data.PreferencesManager

/**
 * Contextual Profile Engine managing active profiles and profile-driven filters.
 */
class ProfileManager(
    private val preferencesManager: PreferencesManager
) {
    private val profilesMap = DefaultProfiles.ALL_DEFAULT_PROFILES.associateBy { it.id }.toMutableMap()

    private val _activeProfile = MutableStateFlow(DefaultProfiles.PERSONAL)
    val activeProfile: StateFlow<ContextualProfile> = _activeProfile.asStateFlow()

    fun getProfile(id: String): ContextualProfile? = profilesMap[id]

    fun getAllProfiles(): List<ContextualProfile> = profilesMap.values.toList()

    fun switchProfile(id: String): Boolean {
        val target = profilesMap[id] ?: return false
        _activeProfile.value = target
        return true
    }

    fun addCustomProfile(profile: ContextualProfile) {
        profilesMap[profile.id] = profile
    }

    fun cycleNextProfile() {
        val all = getAllProfiles()
        val currentIndex = all.indexOfFirst { it.id == _activeProfile.value.id }
        val nextIndex = (currentIndex + 1) % all.size
        _activeProfile.value = all[nextIndex]
    }
}
