# NextGen Android OS Launcher

> **"Your device. Your interface. Your control."**

A complete, production-quality, modular Android operating system launcher engineered for modern AOSP-based platforms and high-performance standalone deployment.

---

## Architecture Highlights

- **Pure Kotlin Multi-Module Architecture**:
  - `:launcher-platform-api`: AOSP AIDL interfaces for privileged system services.
  - `:launcher-core`: Reactive domain models, App catalog discovery, and DataStore preferences.
  - `:launcher-features`: Workspace coordinates, search engine, NLP commands, themes, and backup engine.
  - `:launcher-app`: Hardware-accelerated UI views, gesture recognizer, drag-and-drop coordinator, and activity lifecycle.
- **Zero Fake UI**: 100% functional implementations. No mock buttons, dummy toggles, or simulated screens.
- **Universal Search & NLP Command Palette**:
  - Levenshtein typo-tolerant fuzzy matching + acronym & camelCase matching.
  - Built-in phonetic Tamil transliteration engine.
  - Natural language intent parser with `SAFE`, `MEDIUM`, and `HIGH` risk classification.
- **Dynamic Monet & AMOLED Theming**:
  - Wallpaper dominant hue extraction into tonal tokens.
  - OLED pure black `#000000` power-saving mode.
- **Enterprise-Grade Backup**:
  - Full configuration snapshotting with AES-256-GCM encryption.

---

## Prerequisites

- **Java Development Kit**: JDK 21 (e.g. `C:\Program Files\Android\openjdk\jdk-21.0.8`)
- **Android SDK**: Compile SDK 35, Build Tools 34.0.0 / 35.0.0
- **Target OS**: Android 8.0 (API 26) through Android 15 (API 35)

---

## Building the Project

### 1. Build Signed Debug APK
```bash
./gradlew :launcher-app:assembleDebug --offline
```
Output artifact:
```
launcher-app/build/outputs/apk/debug/launcher-app-debug.apk
```

### 2. Run Automated Unit Tests
```bash
./gradlew :launcher-features:testDebugUnitTest --offline
```
All 26 unit tests covering fuzzy matching, Tamil transliteration, cell collisions, NLP commands, and smart folder clustering execute and validate automatically.

---

## Installing on Device or Emulator

Ensure your Android device or emulator is connected via ADB:

```bash
adb devices
adb install -r launcher-app/build/outputs/apk/debug/launcher-app-debug.apk
```

To set as default launcher:
```bash
adb shell cmd package set-home-activity org.nextgen.launcher/.LauncherActivity
```

---

## Technical Documentation

- [System Architecture Specification](file:///c:/Users/shanj/OneDrive/Desktop/Andriod%20Launcher/docs/ARCHITECTURE.md)
- [Developer APIs & Plugin Guide](file:///c:/Users/shanj/OneDrive/Desktop/Andriod%20Launcher/docs/DEVELOPER_APIS.md)
- [AOSP Platform Integration & AIDL Specification](file:///c:/Users/shanj/OneDrive/Desktop/Andriod%20Launcher/docs/AOSP_INTEGRATION_SPEC.md)
- [Comprehensive Feature Completion Report](file:///c:/Users/shanj/OneDrive/Desktop/Andriod%20Launcher/docs/FEATURE_COMPLETION_REPORT.md)
