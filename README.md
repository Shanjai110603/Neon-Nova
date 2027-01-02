# NextGen OS Launcher (Neon-Nova)

An Android home-screen launcher written in Kotlin with Android Views. Runs on Android 8.0 (API 26) and later.

## What works

- **Home screen:** up to 9 pages with grids up to 12 by 16, a dock, folders and widgets, including clock and date widgets of its own. Pages can be endless, and any page can be the default. Touch and hold to open a menu, keep moving to drag. Removing something can be undone, and the layout can be locked. Browsers and other apps can add shortcuts.
- **List home:** an alternative one-handed home with up to 8 favourites and an A–Z strip.
- **Landscape and tablets:** a separate landscape layout, and a taskbar on large screens.
- **App drawer:** grid or list, sorted by name, use or install date, with automatic tabs, your own tabs, filtering and an A–Z strip.
- **Search:** apps, actions inside apps, device and launcher settings, a calculator, unit conversion, and web or app store search. Tolerates typos and matches Tamil with Latin spelling.
- **Command palette:** typed commands such as `torch on`, `work profile`, `dark theme` or `open maps`.
- **Appearance:** wallpaper colours, light, dark, black and neon themes; icon packs, icons recoloured to match the theme, icon shape and size, a different icon for any app, label size and colour, folder and dock styles, page effects, and optional notification dots or counts.
- **Gestures:** swipes, double and triple tap, pinches and the Home button can each run an action or open an app. Single icons can have their own swipe-up action, and launcher actions can be placed on the home screen as icons.
- **Privacy:** hidden apps, optionally behind your fingerprint, face or PIN.
- **Profiles:** Work, Study, Gaming and others, each with a theme and hidden app categories.
- **Automation:** switch profile or theme by time, charging or battery level.
- **Crash protection:** if the launcher keeps crashing at start, widgets are paused so the home screen still opens.
- **Backup:** save and restore everything in a passphrase-encrypted file, or bring your home screen over from a Nova Launcher backup.

[docs/FEATURE_COMPLETION_REPORT.md](docs/FEATURE_COMPLETION_REPORT.md) lists what is partly built or missing.

## Build

You need JDK 17 or later and the Android SDK (platform 36). Set `ANDROID_HOME`, or create `local.properties` with `sdk.dir`.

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

## Release

[docs/RELEASE.md](docs/RELEASE.md) covers signing, building and publishing. [docs/PRIVACY.md](docs/PRIVACY.md) is the privacy policy.

## Modules

| Module | Contents |
|---|---|
| `launcher-platform-api` | Interfaces for system services |
| `launcher-core` | App catalog, settings storage, models |
| `launcher-features` | Layout rules, search, commands, themes, gestures, profiles |
| `launcher-app` | Activity and views |

More in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
