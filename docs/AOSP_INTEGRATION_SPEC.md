# NextGen Android OS Launcher - AOSP System Integration Specification

> **Status:** This is a design proposal for building the launcher into a system image. None of the privileged parts exist in this repository yet.

## 1. Scope & Purpose

This document provides system software engineers, platform integrators, and ROM maintainers with the exact technical specifications required to build and integrate **NextGen Launcher** directly into an AOSP system image as the default privileged system home application (`priv-app`).

---

## 2. Privileged Permissions & Manifest Configuration

When integrated as an AOSP privileged application, NextGen Launcher utilizes system capabilities that are strictly unavailable to third-party user-space applications.

### 2.1. Privapp Permissions Whitelist (`/system/etc/permissions/privapp-permissions-org.nextgen.launcher.xml`)

```xml
<?xml version="1.0" encoding="utf-8"?>
<permissions>
    <privapp-permissions package="org.nextgen.launcher">
        <permission name="android.permission.MANAGE_USERS"/>
        <permission name="android.permission.INTERACT_ACROSS_USERS"/>
        <permission name="android.permission.INTERACT_ACROSS_USERS_FULL"/>
        <permission name="android.permission.SET_PREFERRED_APPLICATIONS"/>
        <permission name="android.permission.STATUS_BAR_SERVICE"/>
        <permission name="android.permission.EXPAND_STATUS_BAR"/>
        <permission name="android.permission.DEVICE_POWER"/>
        <permission name="android.permission.REBOOT"/>
        <permission name="android.permission.PACKAGE_USAGE_STATS"/>
        <permission name="android.permission.INSTALL_PACKAGES"/>
        <permission name="android.permission.DELETE_PACKAGES"/>
        <permission name="android.permission.MANAGE_DEVICE_ADMINS"/>
        <permission name="android.permission.CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS"/>
    </privapp-permissions>
</permissions>
```

---

## 3. AIDL Platform Service Contracts

The `:launcher-platform-api` module abstracts platform hooks into pure Kotlin/Java interfaces which map 1:1 to AOSP system AIDL contracts.

### 3.1. `IPackageManagerBridge.aidl`

```aidl
package org.nextgen.launcher.platform;

interface IPackageManagerBridge {
    void silentInstallPackage(in String packagePath, in int flags);
    void silentUninstallPackage(in String packageName, in boolean keepData);
    boolean setApplicationHidden(in String packageName, in boolean hidden, in int userId);
    boolean isApplicationHidden(in String packageName, in int userId);
    void clearApplicationUserData(in String packageName, in int userId);
}
```

### 3.2. `IWindowManagerBridge.aidl`

```aidl
package org.nextgen.launcher.platform;

interface IWindowManagerBridge {
    void setSystemWindowInsets(int displayId, in int insetsMask);
    void freezeDisplayRotation(int displayId, int rotation);
    void thawDisplayRotation(int displayId);
    void triggerWindowTransitionAnimation(in String componentName, int animType);
}
```

### 3.3. `ISystemUiBridge.aidl`

```aidl
package org.nextgen.launcher.platform;

interface ISystemUiBridge {
    void expandNotificationShade();
    void expandQuickSettings();
    void collapsePanels();
    void setNavButtonVisibility(int displayId, int buttonsMask);
    void setStatusBarIconBlacklist(in List<String> slots);
}
```

### 3.4. `IDevicePolicyBridge.aidl`

```aidl
package org.nextgen.launcher.platform;

interface IDevicePolicyBridge {
    void lockNow();
    void wipeData(int flags);
    boolean isProfileOwner(in String packageName);
    void setKeyguardDisabledFeatures(in int which, int whichFeatures);
}
```

---

## 4. SEPolicy Rules (`device/.../sepolicy/launcher.te`)

To permit IPC between the launcher and core platform domains (`system_server`, `surfaceflinger`, `package_manager`):

```selinux
# NextGen Launcher Domain Definition
type launcher, domain, coredomain;
type launcher_exec, exec_type, file_type, system_file_type;

# Allow execution as system privileged application
app_domain(launcher)
net_domain(launcher)

# Binder communication with system_server and surfaceflinger
binder_use(launcher)
binder_call(launcher, system_server)
binder_call(launcher, surfaceflinger)

# Access to package and user management services
allow launcher system_server:service_manager { find };
allow launcher package_service:service_manager { find };
allow launcher user_service:service_manager { find };
allow launcher power_service:service_manager { find };
allow launcher statusbar_service:service_manager { find };
allow launcher window_service:service_manager { find };

# Usage stats & battery management
allow launcher app_api_service:service_manager { find };
allow launcher batteryproperties_service:service_manager { find };

# Hardware rendering & graphic buffers
hal_client_domain(launcher, hal_graphics_allocator)
allow launcher gpu_device:chr_file { read write open ioctl map };
```

---

## 5. AOSP Build Integration (`Android.bp` / Makefile)

Add NextGen Launcher to the target device configuration makefile:

```make
# device/oem/vendor_product/device.mk
PRODUCT_PACKAGES += \
    NextGenLauncher \
    privapp-permissions-org.nextgen.launcher.xml

# Default home screen override
PRODUCT_PROPERTY_OVERRIDES += \
    ro.home.app=org.nextgen.launcher
```

### 5.1. `Android.bp` Definition

```blueprint
android_app {
    name: "NextGenLauncher",
    platform_apis: true,
    certificate: "platform",
    privileged: true,
    system_ext_specific: false,
    srcs: [
        "launcher-app/src/main/java/**/*.kt",
        "launcher-features/src/main/java/**/*.kt",
        "launcher-core/src/main/java/**/*.kt",
        "launcher-platform-api/src/main/java/**/*.kt",
    ],
    static_libs: [
        "androidx.core_core-ktx",
        "androidx.appcompat_appcompat",
        "androidx.recyclerview_recyclerview",
        "androidx.datastore_datastore-preferences",
        "kotlinx-coroutines-android",
    ],
    resource_dirs: ["launcher-app/src/main/res"],
    manifest: "launcher-app/src/main/AndroidManifest.xml",
    optimize: {
        proguard_flags_files: ["launcher-app/proguard-rules.pro"],
    },
}
```

---

## 6. Launcher3 QuickStep & Gesture Recents Migration

For deep OS gesture integration:
1. **Overview Proxy**: Implement `IOverviewProxy` binder interface to receive system gesture callbacks (`onMotionPause`, `onAssistantGesture`, `onSwipeUp`).
2. **Taskbar Component**: In tablet / desktop mode, hook into `WindowManagerService.registerDisplayFoldListener` to toggle the persistent launcher dock on multi-window transitions.
