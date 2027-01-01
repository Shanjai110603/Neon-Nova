# Feature status

"Works" means the feature is connected to the interface. "Tested" means automated tests cover it; those run in a
simulated Android environment, not on a phone.

## Works

| Feature | Tested | Notes |
|---|---|---|
| Home pages, dock, drag and drop, undo | Yes | Portrait layout on phones |
| Folders | Yes | Drag one icon onto another |
| Widgets: add, set up, resize, remove | Partly | A widget's own setup screen is untested |
| Saved layout and first-run layout | Yes | |
| App list, install and uninstall updates | Yes | |
| Work-profile apps | Partly | Layout logic is tested; needs a real work profile to confirm |
| App drawer | Yes | |
| Search, calculator, Tamil matching | Yes | |
| Command palette | Yes | |
| Themes and icon shapes | Partly | Wallpaper colours need a real device to confirm |
| Gestures | Yes | |
| Hidden apps and unlock gate | Partly | The gate is tested; the fingerprint prompt needs a real device |
| Profiles | Yes | Theme and hidden categories only |
| Screen lock action | No | Opt-in; Android may ask for a PIN afterwards |
| App shortcuts in the long-press menu | No | Android only provides them to the default launcher |

Wi-Fi, Bluetooth and battery-saver commands open the system controls. Android does not let ordinary apps switch them.

## Code exists, not connected

| Feature | State |
|---|---|
| Encrypted backup | Encryption code only, no screen |
| Icon packs | Loader only, no picker |
| Automation | Rules engine only, nothing triggers it |
| App suggestions ("AI") | Simple usage heuristic, not shown |
| Smart folder suggestions | Grouping code only |
| Desktop mode | Keyboard shortcuts work; there is no taskbar |
| Plugins | Manifest model only; plugins cannot be loaded |
| Privileged system integration | Specification only |

## Not built

- List-style home screen with one-handed favourites
- Separate landscape layout (the saved file already has room for it)
- Per-icon swipe actions, notification dots, pinned shortcuts
- Import of other launchers' backups
