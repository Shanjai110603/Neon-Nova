# NextGen Android OS Launcher - System Architecture Specification

## 1. Executive Summary & Design Philosophy

The **NextGen Launcher** is a native, modular, production-grade Android operating system launcher engineered to serve as the primary interaction surface for a next-generation Android-based operating system. Guided by the sovereign principle:

> **"Your device. Your interface. Your control."**

It bridges the user and the platform across two OS editions:
- **Consumer Edition**: Polished, mainstream compatibility with optional intelligent assistance and familiar Material 3 styling.
- **Open Edition**: 100% Google-free, local-first operation, fully customizable privacy controls, replaceable AI backends, and decoupled federated search providers.

---

## 2. Multi-Module System Decomposition

The project utilizes a strict 4-module tiered architecture designed to isolate concerns, enforce unidirectionality of data flow, eliminate circular dependencies, and facilitate zero-downtime evolution into an AOSP system service.

```
                           ┌───────────────────────────┐
                           │      :launcher-app        │
                           │ (Activity, Views, UI/UX)  │
                           └─────────────┬─────────────┘
                                         │ depends on
                                         ▼
                           ┌───────────────────────────┐
                           │    :launcher-features     │
                           │  (Workspace, Search, NLP, │
                           │   Themes, Widgets, etc.)  │
                           └─────────────┬─────────────┘
                                         │ depends on
                                         ▼
                           ┌───────────────────────────┐
                           │      :launcher-core       │
                           │ (Models, Prefs, Discovery,│
                           │     Bridge Fallbacks)     │
                           └─────────────┬─────────────┘
                                         │ depends on
                                         ▼
                           ┌───────────────────────────┐
                           │   :launcher-platform-api  │
                           │  (Pure AOSP AIDL Bridges) │
                           └───────────────────────────┘
```

### Module Responsibilities

| Module | Core Purpose | Key Components |
| :--- | :--- | :--- |
| `:launcher-platform-api` | Defines pure, unencumbered interfaces for future AOSP system services. Zero dependencies on application frameworks. | `IPackageManagerBridge`, `IWindowManagerBridge`, `ISystemUiBridge`, `IDevicePolicyBridge`, `PlatformCapabilities` |
| `:launcher-core` | Shared domain entities, low-overhead reactive state management, asynchronous application catalog discovery, and unprivileged fallback bridge. | `AppInfo`, `WorkspaceItem`, `GridConfig`, `PreferencesManager` (DataStore), `AppRepository`, `StandalonePlatformBridge` |
| `:launcher-features` | High-level subsystem logic, search ranking, NLP intent parsing, layout coordinate matrix, theme synthesis, and backup cryptography. | `CellOccupancyMatrix`, `UniversalSearchEngine`, `CommandParser`, `FolderManager`, `ThemeEngine`, `BackupRestoreManager`, `ProfileManager` |
| `:launcher-app` | Entry points, Android lifecycle orchestrators, high-performance hardware-accelerated custom views, drag-and-drop coordinator, and broadcast listeners. | `LauncherActivity`, `LauncherApplication`, `WorkspaceView`, `DockView`, `AppDrawerView`, `SearchOverlayView`, `CommandPaletteView` |

---

## 3. Data Flow & Reactive State Architecture

The application is architected around **Unidirectional Data Flow (UDF)** with **Kotlin Coroutines** and **StateFlow**:

```
[System Events / Package Changes / User Gestures]
                       │
                       ▼
            [AppRepository / Managers]
                       │  (Mutates DataStore / Memory State)
                       ▼
           [StateFlow<T> Reactive Streams]
                       │  (Dispatched on Dispatchers.Main.immediate)
                       ▼
            [Hardware-Accelerated Views]
     (WorkspaceView, AppDrawerView, SearchOverlayView)
                       │
                       ▼
             [60/120 FPS Frame Rendering]
```

1. **State Persistence**: All user preferences, grid layouts, dock configurations, gesture mappings, and profile triggers are persisted reactively via Jetpack DataStore (`PreferencesManager`).
2. **App Discovery**: `AppRepository` queries `LauncherApps` and `PackageManager` on background threads (`Dispatchers.IO`), caching icons and sorting metrics without blocking the main render loop.
3. **Workspace Coordinates**: `CellOccupancyMatrix` tracks cell reservations across $N$ pages. Placements are validated mathematically before persistence to guarantee zero item collisions.

---

## 4. Subsystem Deep-Dive

### 4.1. Workspace & Drag-and-Drop
- **Grid Layout**: Fully customizable $M \times N$ matrix (defaults to $4 \times 6$, supports $3 \times 3$ up to $8 \times 8$).
- **Multi-Page Horizontal Paging**: Paged horizontal scroller with spring physics overscroll indicators.
- **Collision Avoidance**: Real-time bounding-box intersection calculations during drag-and-drop.
- **Persistence & Undo/Redo**: Full state snapshotting using JSON serializable `WorkspaceLayout` trees.

### 4.2. Universal Search Engine
- **Fuzzy Matcher**: Levenshtein distance typo tolerance combined with prefix weighting, word-boundary scoring, and camelCase/word initialism matching.
- **Multilingual Support**: Real-time phonetic transliteration for Tamil script and Latin transliterated inputs.
- **Search Providers**: Apps, Contacts, Math/Unit Evaluation, Settings Shortcuts, and Web fallbacks.

### 4.3. Universal Command Palette
- **NLP Intent Extraction**: Rule-based similarity parser extracting actions, target entities, and parameters.
- **Risk Classification**:
  - `SAFE`: Direct execution (e.g. toggle flashlight, battery saver).
  - `MEDIUM`: Contextual feedback/toast notification (e.g. switch profile).
  - `HIGH_CONFIRMATION_REQUIRED`: Explicit modal safety prompt (e.g. reset workspace layout, uninstall package).

### 4.4. Theme Engine
- **Dynamic Monet Token Synthesis**: Samples wallpaper bitmaps to extract dominant hues and synthetically builds full Material 3 tonal palettes.
- **AMOLED Pure Black**: Forces `#000000` surface and window backgrounds for OLED panel power savings.
- **Presets**: Built-in curated themes (`AMOLED_STEALTH`, `NEON_CYBER`, `NORDIC_LIGHT`, `PIXEL_CLEAN`).

### 4.5. Backup & Security
- **AES-256-GCM Encryption**: Passphrase-derived symmetric encryption using PBKDF2 with HMAC-SHA256 (65,536 iterations) and 12-byte random IV.
- **Biometric Guard**: Standard `androidx.biometric.BiometricPrompt` protects hidden applications, private spaces, and sensitive launcher configurations.
