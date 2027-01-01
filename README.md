# NextGen OS Launcher (Neon-Nova)

An Android home-screen launcher written in Kotlin with Android Views. Runs on Android 8.0 (API 26) and later.

## What works

- **Home screen:** pages, a dock, folders and widgets. Touch and hold to open a menu, keep moving to drag. Removing something can be undone, and the layout can be locked.
- **List home:** an alternative one-handed home with up to 8 favourites and an A–Z strip.
- **Landscape and tablets:** a separate landscape layout, and a taskbar on large screens.
- **App drawer:** grid or list, category tabs, filtering and an A–Z strip.
- **Search:** apps, device settings and a calculator, with typo tolerance and Tamil/Latin matching.
- **Command palette:** typed commands such as `torch on`, `work profile`, `dark theme` or `open maps`.
- **Appearance:** wallpaper colours, light, dark, black and neon themes; icon packs, icon shape, size and labels, and optional notification dots.
- **Gestures:** swipes, double and triple tap, and pinches, each assignable in Settings. Single icons can have their own swipe-up action.
- **Privacy:** hidden apps, optionally behind your fingerprint, face or PIN.
- **Profiles:** Work, Study, Gaming and others, each with a theme and hidden app categories.
- **Automation:** switch profile or theme by time, charging or battery level.
- **Backup:** save and restore everything in a passphrase-encrypted file.

[docs/FEATURE_COMPLETION_REPORT.md](docs/FEATURE_COMPLETION_REPORT.md) lists what is partly built or missing.

## Build

You need JDK 17 or later and the Android SDK (platform 35). Set `ANDROID_HOME`, or create `local.properties` with `sdk.dir`.

```bash
./gradlew :launcher-app:assembleDebug
```

The APK is written to `launcher-app/build/outputs/apk/debug/launcher-app-debug.apk`.

Tests and lint:

```bash
./gradlew testDebugUnitTest :launcher-app:lintDebug
```

Add `-Pscreenshots=<absolute folder>` to the test command to save pictures of the main screens.

## Install

```bash
adb install -r launcher-app/build/outputs/apk/debug/launcher-app-debug.apk
```

Then open the app and choose Settings, About, Default launcher.

## Modules

| Module | Contents |
|---|---|
| `launcher-platform-api` | Interfaces for system services |
| `launcher-core` | App catalog, settings storage, models |
| `launcher-features` | Layout rules, search, commands, themes, gestures, profiles |
| `launcher-app` | Activity and views |

More in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
