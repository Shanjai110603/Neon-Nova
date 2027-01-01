package org.nextgen.launcher.platform

/**
 * Window manager and display surface bridge.
 * Supports screen locking, status bar controls, and desktop windowing abstractions.
 */
interface IWindowManagerBridge {
    /**
     * Requests immediate screen lock.
     * In standalone mode, uses DevicePolicyManager or AccessibilityService.
     * In AOSP mode, calls IWindowManager.lockNow().
     */
    fun lockScreen(): Boolean

    /**
     * Expands status bar notification shade.
     */
    fun expandNotificationShade(): Boolean

    /**
     * Expands quick settings panel.
     */
    fun expandQuickSettings(): Boolean

    /**
     * Applies system wallpaper blur where supported by the OS compositor.
     */
    fun setWallpaperBlur(radius: Float): Boolean

    /**
     * Checks whether multi-window desktop freeform mode is enabled by the OS.
     */
    fun supportsDesktopWindowing(): Boolean
}
