# Feature status

"Works" means the feature is connected to the interface. "Tested" means automated tests cover it; those run in a
simulated Android environment, not on a phone.

## Works

| Feature | Tested | Notes |
|---|---|---|
| Home pages, dock, drag and drop, undo | Yes | |
| Folders and folder suggestions | Yes | Drag one icon onto another, or group apps by category |
| List home with favourites and A–Z strip | Yes | Its own arrangement; no widgets |
| Landscape layout | Yes | Off by default on phones; starts as a copy of portrait |
| Taskbar on large screens | Partly | Position is tested; needs a real tablet to confirm |
| Icon packs | Partly | Index reading is tested; needs real packs to confirm. Apps missing from a pack keep their own icon |
| Swipe-up action per icon | Yes | Not for apps inside folders |
| Notification dots | Partly | Display is tested; reading notifications needs a real device |
| Automation rules | Yes | Run only while the launcher is in memory, and can be late after sleep |
| Encrypted backup and restore | Yes | AES-256-GCM. Widgets are not carried to another phone |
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
| App suggestions ("AI") | Simple usage heuristic, not shown |
| Plugins | Manifest model only; plugins cannot be loaded |
| Privileged system integration | Specification only |

## Not built

- Pinned shortcuts
- Import of other launchers' backups (needs a sample file to work from)
