package org.nextgen.launcher.features.gestures

import org.nextgen.launcher.core.platform.StandalonePlatformBridge

/**
 * Runs the action assigned to a gesture.
 */
class GestureDispatcher(
    private val platformBridge: StandalonePlatformBridge,
    private val callbacks: GestureCallbacks
) {
    interface GestureCallbacks {
        fun onOpenAppDrawer()
        fun onOpenSearch()
        fun onOpenCommandPalette()
        fun onOpenSettings()
        fun onSwitchProfile()
        fun onLauncherAction(action: GestureAction)
        fun onActionUnavailable(message: String)
    }

    fun dispatchAction(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_APP_DRAWER -> callbacks.onOpenAppDrawer()
            GestureAction.OPEN_SEARCH -> callbacks.onOpenSearch()
            GestureAction.OPEN_COMMAND_PALETTE -> callbacks.onOpenCommandPalette()
            GestureAction.OPEN_SETTINGS -> callbacks.onOpenSettings()
            GestureAction.ACTIVATE_NEXT_PROFILE -> callbacks.onSwitchProfile()
            GestureAction.DEFAULT_PAGE, GestureAction.ADD_WIDGET, GestureAction.CHANGE_WALLPAPER, GestureAction.TOGGLE_DARK_THEME,
            GestureAction.OPEN_VOLUME, GestureAction.OPEN_ASSISTANT, GestureAction.OPEN_HIDDEN_APPS -> callbacks.onLauncherAction(action)
            GestureAction.OPEN_NOTIFICATIONS ->
                require(platformBridge.expandNotificationShade(), "Notifications are not available")
            GestureAction.OPEN_QUICK_SETTINGS ->
                require(platformBridge.expandQuickSettings(), "Quick settings are not available")
            GestureAction.LOCK_DEVICE ->
                require(platformBridge.lockScreen(), "Turn on \"Allow screen lock\" in Gestures settings first")
            GestureAction.TOGGLE_FLASHLIGHT ->
                require(platformBridge.toggleTorch(), "No flashlight available")
        }
    }

    private fun require(success: Boolean, message: String) {
        if (!success) callbacks.onActionUnavailable(message)
    }
}
