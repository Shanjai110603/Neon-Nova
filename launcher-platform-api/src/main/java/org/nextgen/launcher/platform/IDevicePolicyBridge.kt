package org.nextgen.launcher.platform

/**
 * Device policy and enterprise / work profile bridge.
 */
interface IDevicePolicyBridge {
    /**
     * Checks if managed work profile is currently provisioned on the device.
     */
    fun isWorkProfileActive(): Boolean

    /**
     * Requests locking/pausing the work profile applications.
     */
    fun setWorkProfileQuietMode(paused: Boolean): Boolean

    /**
     * Checks if device has a secure lock screen (PIN, Pattern, Password, or Biometric).
     */
    fun isDeviceSecured(): Boolean
}
