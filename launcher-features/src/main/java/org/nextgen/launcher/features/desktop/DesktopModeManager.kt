package org.nextgen.launcher.features.desktop

import android.content.res.Configuration
import android.view.KeyEvent

/** Large-screen layout and hardware-keyboard shortcuts. */
object DesktopModeManager {

    /** Wide and tall enough for a taskbar; a phone on its side is wide but too short. */
    fun usesTaskbar(config: Configuration): Boolean = config.screenWidthDp >= 840 && config.screenHeightDp >= 480

    /** Returns true if the key was used. */
    fun handleKeyEvent(
        event: KeyEvent,
        onOpenSearch: () -> Unit,
        onOpenCommandPalette: () -> Unit,
        onCloseOverlay: () -> Unit
    ): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        when {
            event.keyCode == KeyEvent.KEYCODE_META_LEFT || event.keyCode == KeyEvent.KEYCODE_META_RIGHT -> onOpenSearch()
            event.keyCode == KeyEvent.KEYCODE_SPACE && event.isAltPressed -> onOpenCommandPalette()
            event.keyCode == KeyEvent.KEYCODE_ESCAPE -> onCloseOverlay()
            else -> return false
        }
        return true
    }
}
