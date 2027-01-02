package org.nextgen.launcher.features.profiles

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.nextgen.launcher.core.data.PreferencesManager

/**
 * Tracks the active profile. The choice is saved, except for Private: it only lasts until
 * [endPrivateSession] or a restart, so it always needs a fresh unlock.
 */
class ProfileManager(
    private val preferencesManager: PreferencesManager,
    private val scope: CoroutineScope
) {
    private val privateSession = MutableStateFlow(false)

    val activeProfile: StateFlow<ContextualProfile> =
        combine(preferencesManager.settings, privateSession) { settings, isPrivate ->
            if (isPrivate) DefaultProfiles.PRIVATE
            else getProfile(settings.activeProfileId)?.takeIf { it != DefaultProfiles.PRIVATE } ?: DefaultProfiles.PERSONAL
        }.stateIn(scope, SharingStarted.Eagerly, DefaultProfiles.PERSONAL)

    fun getAllProfiles(): List<ContextualProfile> = DefaultProfiles.ALL_DEFAULT_PROFILES

    fun getProfile(id: String): ContextualProfile? = getAllProfiles().firstOrNull { it.id == id }

    /** Callers must authenticate the user before activating [DefaultProfiles.PRIVATE]. */
    fun activate(id: String): Boolean {
        val profile = getProfile(id) ?: return false
        privateSession.value = profile == DefaultProfiles.PRIVATE
        if (profile != DefaultProfiles.PRIVATE) {
            scope.launch { preferencesManager.update { it.copy(activeProfileId = id) } }
        }
        return true
    }

    fun endPrivateSession() {
        privateSession.value = false
    }

    /** The profile after the active one, skipping Private because it needs an unlock. */
    fun nextProfile(): ContextualProfile {
        val cycle = getAllProfiles() - DefaultProfiles.PRIVATE
        return cycle[(cycle.indexOf(activeProfile.value) + 1) % cycle.size]
    }
}
