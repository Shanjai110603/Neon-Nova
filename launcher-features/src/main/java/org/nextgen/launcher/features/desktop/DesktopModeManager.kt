package org.nextgen.launcher.features.desktop

import android.content.Context
import android.content.res.Configuration
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ScreenType {
    PHONE_COMPACT,   // < 600dp width
    TABLET_MEDIUM,   // 600..840dp width
    DESKTOP_EXPANDED // > 840dp width (DeX, Freeform, External Monitor)
}

/**
 * Desktop & tablet adaptive layout coordinator managing taskbar,
 * external display multi-windowing, and hardware keyboard/mouse shortcuts.
 */
class DesktopModeManager(private val context: Context) {

    private val _isDesktopModeActive = MutableStateFlow(false)
    val isDesktopModeActive: StateFlow<Boolean> = _isDesktopModeActive.asStateFlow()

    private val _isStartMenuOpen = MutableStateFlow(false)
    val isStartMenuOpen: StateFlow<Boolean> = _isStartMenuOpen.asStateFlow()

    private val pinnedTaskbarPackages = mutableListOf<String>()

    init {
        detectScreenType()
    }

    fun detectScreenType(): ScreenType {
        val config = context.resources.configuration
        val widthDp = config.screenWidthDp

        return when {
            widthDp >= 840 -> {
                _isDesktopModeActive.value = true
                ScreenType.DESKTOP_EXPANDED
            }
            widthDp >= 600 -> {
                ScreenType.TABLET_MEDIUM
            }
            else -> {
                ScreenType.PHONE_COMPACT
            }
        }
    }

    fun toggleStartMenu() {
        _isStartMenuOpen.value = !_isStartMenuOpen.value
    }

    fun closeStartMenu() {
        _isStartMenuOpen.value = false
    }

    fun pinToTaskbar(packageName: String) {
        if (!pinnedTaskbarPackages.contains(packageName)) {
            pinnedTaskbarPackages.add(packageName)
        }
    }

    fun unpinFromTaskbar(packageName: String) {
        pinnedTaskbarPackages.remove(packageName)
    }

    fun getPinnedApps(): List<String> = pinnedTaskbarPackages.toList()

    /**
     * Dispatches hardware keyboard shortcut events.
     * Returns true if handled.
     */
    fun handleKeyEvent(
        event: KeyEvent,
        onOpenSearch: () -> Unit,
        onOpenCommandPalette: () -> Unit,
        onCloseOverlay: () -> Unit
    ): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false

        when (event.keyCode) {
            // Windows / Command / Super key -> Open Universal Search
            KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> {
                onOpenSearch()
                return true
            }

            // Alt + Space -> Open Command Palette (Raycast / Spotlight style)
            KeyEvent.KEYCODE_SPACE -> {
                if (event.isAltPressed) {
                    onOpenCommandPalette()
                    return true
                }
            }

            // Escape key -> Close active overlay / start menu
            KeyEvent.KEYCODE_ESCAPE -> {
                onCloseOverlay()
                closeStartMenu()
                return true
            }
        }
        return false
    }
}
