# Architecture

`launcher-app` → `launcher-features` → `launcher-core` → `launcher-platform-api`. Each module only depends on those to its right.

## State

| State | Owner | Stored in |
|---|---|---|
| Installed apps | `DefaultAppRepository`, from `LauncherApps` callbacks | Memory |
| Hidden apps, custom names, launch counts | `AppStateStore` | SharedPreferences `app_state` |
| Settings | `PreferencesManager` | DataStore `launcher_settings` |
| Home layout | `WorkspaceLayoutManager` | `layout.json`, through `LayoutStore` |

`LauncherApplication.uiState` combines settings, the active profile and system colours into one `LauncherUiState`.
Every view draws from it, so a changed setting reaches the screen without special handling.

Apps are identified by component and user (`AppInfo.id`), so personal and work copies stay separate.

## Layout

`LayoutState` is immutable: items, dock and page count. `WorkspaceLayoutManager` is the only thing that changes it, which
also gives undo. Dock items use the page index `DOCK_PAGE`.

`layout.json` is written atomically, a moment after each change and when the launcher leaves the screen. It has a version
number and one entry each for portrait, landscape and the list home (`LayoutKey`). `LauncherApplication.selectLayout`
swaps them; landscape and list start as a copy of portrait. An unreadable file is kept as `layout.json.corrupt`.

At start, the saved layout is loaded. The default layout is built only when nothing is saved, and only after the app list
has loaded.

## Touch

`DragLayer` is the root view and decides what a touch means:

1. A long press opens a menu. Moving the finger further closes the menu and starts a drag.
2. Vertical swipes and two-finger gestures are taken from the icon underneath, so they never also open an app.
3. Scrollable widgets keep their own vertical scrolling, and `WorkspaceView` keeps horizontal swipes.

`DragAndDropCoordinator` turns a drop position into an action (move, create folder, add to folder, invalid). It has no
Android dependencies, so it is unit tested directly.

## Background events

- `AutomationRunner` passes clock, charger and battery broadcasts to `AutomationEngine`, which decides what runs. Rules cannot open the Private profile.
- `NotificationDotsService` publishes only package and profile of active notifications. It reads no text and stores nothing.

## Privacy

- Creating or restoring a backup needs an unlock when hidden apps are locked, because it contains and replaces them.

- Hidden apps are never given to search or to the home screen.
- When the lock is on, opening hidden apps and turning the lock off both need an unlock. Any outcome except success is a refusal.
- The Private profile always needs an unlock. It ends when the screen turns off or the launcher restarts.
- Resetting the launcher keeps hidden apps hidden and the lock on.
