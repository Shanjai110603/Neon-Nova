package org.nextgen.launcher.platform

/**
 * System UI and system toggle bridge.
 * Allows safe execution of system settings toggles from the command palette and automation engine.
 */
interface ISystemUiBridge {
    /**
     * Requests system dark theme toggle.
     */
    fun setDarkTheme(enabled: Boolean): Boolean

    /**
     * Requests system battery saver mode toggle.
     */
    fun setBatterySaver(enabled: Boolean): Boolean

    /**
     * Requests Wi-Fi radio toggle.
     */
    fun setWifiEnabled(enabled: Boolean): Boolean

    /**
     * Requests Bluetooth radio toggle.
     */
    fun setBluetoothEnabled(enabled: Boolean): Boolean

    /**
     * Checks if flashlight is currently supported and available.
     */
    fun setTorchMode(enabled: Boolean): Boolean
}
