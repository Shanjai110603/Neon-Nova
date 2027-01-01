package org.nextgen.launcher.core.platform

import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import org.nextgen.launcher.platform.IDevicePolicyBridge
import org.nextgen.launcher.platform.IPackageManagerBridge
import org.nextgen.launcher.platform.ISystemUiBridge
import org.nextgen.launcher.platform.IWindowManagerBridge
import org.nextgen.launcher.platform.PlatformCapabilities

/**
 * Production implementation of the platform bridge for standalone Android deployment.
 * Accurately reports unprivileged status, gracefully falls back to supported system intents,
 * and maintains strict fidelity to Android security policies.
 */
class StandalonePlatformBridge(private val context: Context) :
    IPackageManagerBridge,
    IWindowManagerBridge,
    ISystemUiBridge,
    IDevicePolicyBridge {

    private val packageManager: PackageManager = context.packageManager
    private val devicePolicyManager: DevicePolicyManager? = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
    private val userManager: UserManager? = context.getSystemService(Context.USER_SERVICE) as? UserManager
    private val cameraManager: CameraManager? = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val powerManager: PowerManager? = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    /** Opt-in admin used only for [lockScreen]. */
    val deviceAdminComponent = ComponentName(context.packageName, "org.nextgen.launcher.admin.LauncherDeviceAdminReceiver")

    fun getCapabilities(): PlatformCapabilities {
        return PlatformCapabilities(
            isAospPlatformIntegrated = false,
            canSilentInstall = false,
            canLockScreenPrivileged = false,
            canToggleSystemRadios = false,
            hasUsageStatsAccess = checkUsageStatsPermission(),
            hasNotificationAccess = checkNotificationListenerPermission(),
            hasOverlayPermission = Settings.canDrawOverlays(context),
            hasDeviceAdmin = devicePolicyManager?.isAdminActive(deviceAdminComponent) ?: false
        )
    }

    // IPackageManagerBridge Implementation
    override fun isPrivilegedAvailable(): Boolean = false

    override fun installPackageSilently(packageUri: Uri): Boolean {
        // In standalone mode, silent install is blocked by Android security sandbox.
        // Fall back to standard package installer intent.
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(packageUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun uninstallPackageSilently(packageName: String): Boolean {
        // Fall back to standard user-confirmed uninstaller
        return try {
            val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE).apply {
                data = Uri.parse("package:$packageName")
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun setApplicationEnabledSetting(packageName: String, newState: Int): Boolean {
        return try {
            packageManager.setApplicationEnabledSetting(packageName, newState, 0)
            true
        } catch (_: SecurityException) {
            false // Requires system signature or root
        }
    }

    override fun getApplicationLabel(packageName: String): String? {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            null
        }
    }

    override fun getApplicationIcon(packageName: String): Drawable? {
        return try {
            packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            null
        }
    }

    override fun isSystemApp(packageName: String): Boolean {
        return try {
            val info = packageManager.getApplicationInfo(packageName, 0)
            (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        } catch (_: Exception) {
            false
        }
    }

    // IWindowManagerBridge Implementation
    override fun lockScreen(): Boolean {
        // Needs the opt-in device admin; callers explain how to enable it when this returns false.
        return try {
            if (devicePolicyManager?.isAdminActive(deviceAdminComponent) != true) return false
            devicePolicyManager.lockNow()
            true
        } catch (_: SecurityException) {
            false
        }
    }

    @SuppressLint("WrongConstant")
    override fun expandNotificationShade(): Boolean {
        return try {
            val statusBarService = context.getSystemService("statusbar")
            val statusBarManagerClass = Class.forName("android.app.StatusBarManager")
            val method = statusBarManagerClass.getMethod("expandNotificationsPanel")
            method.invoke(statusBarService)
            true
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("WrongConstant")
    override fun expandQuickSettings(): Boolean {
        return try {
            val statusBarService = context.getSystemService("statusbar")
            val statusBarManagerClass = Class.forName("android.app.StatusBarManager")
            val method = statusBarManagerClass.getMethod("expandSettingsPanel")
            method.invoke(statusBarService)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun setWallpaperBlur(radius: Float): Boolean {
        // OS compositor feature: only supported in platform integration
        return false
    }

    override fun supportsDesktopWindowing(): Boolean {
        // Detected via Freeform window management display feature
        return packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
    }

    // ISystemUiBridge Implementation
    override fun setDarkTheme(enabled: Boolean): Boolean {
        // Direct global toggle requires WRITE_SECURE_SETTINGS.
        // Opens display settings as fallback.
        return try {
            val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun setBatterySaver(enabled: Boolean): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    // Ordinary apps cannot switch radios on current Android, so these open the system controls.
    override fun setWifiEnabled(enabled: Boolean): Boolean = openSettings(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
    )

    override fun setBluetoothEnabled(enabled: Boolean): Boolean = openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)

    private fun openSettings(action: String): Boolean = try {
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }

    private val torchCameraId: String? by lazy {
        try {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Last torch state reported by the system, including changes made outside the launcher. */
    @Volatile
    var isTorchOn: Boolean = false
        private set

    init {
        cameraManager?.registerTorchCallback(object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torchCameraId) isTorchOn = enabled
            }
        }, Handler(Looper.getMainLooper()))
    }

    fun toggleTorch(): Boolean = setTorchMode(!isTorchOn)

    override fun setTorchMode(enabled: Boolean): Boolean {
        return try {
            val cameraId = torchCameraId ?: return false
            cameraManager?.setTorchMode(cameraId, enabled) ?: return false
            isTorchOn = enabled
            true
        } catch (_: Exception) {
            false
        }
    }

    // IDevicePolicyBridge Implementation
    override fun isWorkProfileActive(): Boolean {
        return try {
            val profiles = userManager?.userProfiles ?: emptyList()
            profiles.size > 1
        } catch (_: Exception) {
            false
        }
    }

    override fun setWorkProfileQuietMode(paused: Boolean): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val profiles = userManager?.userProfiles ?: emptyList()
                for (profile in profiles) {
                    if (profile != android.os.Process.myUserHandle()) {
                        userManager?.requestQuietModeEnabled(paused, profile)
                        return true
                    }
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    override fun isDeviceSecured(): Boolean {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        return keyguardManager?.isDeviceSecure ?: false
    }

    private fun checkUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? android.app.AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        }
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }

    private fun checkNotificationListenerPermission(): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(context.packageName)
    }
}
