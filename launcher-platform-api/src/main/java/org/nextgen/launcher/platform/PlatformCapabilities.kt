package org.nextgen.launcher.platform

/**
 * Declarative capability descriptor that reports the exact privilege status
 * of the running launcher instance.
 */
data class PlatformCapabilities(
    val isAospPlatformIntegrated: Boolean = false,
    val canSilentInstall: Boolean = false,
    val canLockScreenPrivileged: Boolean = false,
    val canToggleSystemRadios: Boolean = false,
    val hasUsageStatsAccess: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasDeviceAdmin: Boolean = false
) {
    fun summary(): String = buildString {
        append("Platform Capabilities [")
        append(if (isAospPlatformIntegrated) "AOSP Integrated Mode" else "Standalone App Mode")
        append("]: ")
        append("silentInstall=").append(canSilentInstall).append(", ")
        append("privilegedLock=").append(canLockScreenPrivileged).append(", ")
        append("systemRadios=").append(canToggleSystemRadios).append(", ")
        append("usageStats=").append(hasUsageStatsAccess)
    }
}
