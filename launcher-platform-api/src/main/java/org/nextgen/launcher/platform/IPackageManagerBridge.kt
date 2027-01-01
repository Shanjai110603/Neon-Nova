package org.nextgen.launcher.platform

import android.graphics.drawable.Drawable
import android.net.Uri

/**
 * Platform bridge for package management operations.
 * Cleanly separates standard unprivileged application behavior from
 * future privileged AOSP system-service operations.
 */
interface IPackageManagerBridge {
    /**
     * Checks if privileged system-level package management is available.
     * Always returns false on standalone APK builds; returns true when running
     * as an integrated system app in our custom AOSP build.
     */
    fun isPrivilegedAvailable(): Boolean

    /**
     * Installs an APK silently without user prompt.
     * @return true if installation succeeded or was handed off to system daemon.
     */
    fun installPackageSilently(packageUri: Uri): Boolean

    /**
     * Uninstalls an application silently.
     * @return true if uninstallation succeeded.
     */
    fun uninstallPackageSilently(packageName: String): Boolean

    /**
     * Enables or disables a package component.
     */
    fun setApplicationEnabledSetting(packageName: String, newState: Int): Boolean

    /**
     * Retrieves application label.
     */
    fun getApplicationLabel(packageName: String): String?

    /**
     * Retrieves application icon drawable.
     */
    fun getApplicationIcon(packageName: String): Drawable?

    /**
     * Checks if a package is a system app pre-installed in /system or /product.
     */
    fun isSystemApp(packageName: String): Boolean
}
