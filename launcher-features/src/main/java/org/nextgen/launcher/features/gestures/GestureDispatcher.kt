package org.nextgen.launcher.features.gestures

import android.content.Context
import org.nextgen.launcher.core.platform.StandalonePlatformBridge

/**
 * Dispatches gesture actions to corresponding subsystems with fallback when
 * system privileges are unavailable.
 */
class GestureDispatcher(
    private val context: Context,
    private val platformBridge: StandalonePlatformBridge,
    private val callbacks: GestureCallbacks
) {
    interface GestureCallbacks {
        fun onOpenAppDrawer()
        fun onOpenSearch()
        fun onOpenCommandPalette()
        fun onOpenSettings()
        fun onSwitchProfile()
    }

    fun dispatchAction(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_APP_DRAWER -> callbacks.onOpenAppDrawer()
            GestureAction.OPEN_SEARCH -> callbacks.onOpenSearch()
            GestureAction.OPEN_COMMAND_PALETTE -> callbacks.onOpenCommandPalette()
            GestureAction.OPEN_NOTIFICATIONS -> platformBridge.expandNotificationShade()
            GestureAction.OPEN_QUICK_SETTINGS -> platformBridge.expandQuickSettings()
            GestureAction.LOCK_DEVICE -> platformBridge.lockScreen()
            GestureAction.ACTIVATE_NEXT_PROFILE -> callbacks.onSwitchProfile()
            GestureAction.TOGGLE_FLASHLIGHT -> {
                // Toggle torch
                platformBridge.setTorchMode(true)
            }
            GestureAction.OPEN_SETTINGS -> callbacks.onOpenSettings()
            GestureAction.OPEN_RECENT_APPS -> Unit
        }
    }
}
