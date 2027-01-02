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
| Themed icons | Yes | Uses an app's own themed symbol on Android 13+, then our symbols for built-in phone apps, and otherwise recolours the icon |
| Shortcuts added by other apps | Partly | Placement is tested; the request from another app needs a real phone |
| Page effects, search bar and status bar options | Partly | Settled positions are tested; the motion needs a real phone |
| Crash protection | Yes | Pauses widgets after three crashes within 30 seconds of starting |
| Notification dots and counts | Partly | Display is tested; reading notifications needs a real device |
| Automation rules | Yes | Run only while the launcher is in memory, and can be late after sleep |
| Encrypted backup and restore | Yes | AES-256-GCM. Widgets and photos used as icons are not carried to another phone |
| Import from Nova Launcher | Partly | Tested with files made from public descriptions of the format, not with a real backup. Brings in pages, folders and the dock. Leaves out widgets, drawer groups, settings and shortcuts to something inside an app |
| Changing an app's icon | Partly | Symbols are tested; choosing from an icon pack or a photo needs a real phone |
| Your own drawer tabs, swiping between tabs | Yes | |
| Launcher actions as home icons | Yes | |
| Folder that opens its first app | Yes | Swipe up on it to open the folder |
| Endless pages, default page, hidden dock and page dots | Yes | Endless pages pause while an item is dragged |
| Folder, dock and label styles | Partly | Checked in screenshots |
| New apps added to the home screen | Yes | Off by default; only while the launcher is in memory |
| Clock and date widgets | Partly | Their look is checked; adding them needs a real phone |
| Widgets: add, set up, resize, remove | Partly | A widget's own setup screen is untested |
| Saved layout and first-run layout | Yes | |
| App list, install and uninstall updates | Yes | |
| Work-profile apps | Partly | Layout logic is tested; needs a real work profile to confirm |
| App drawer | Yes | |
| Search, calculator, units, Tamil matching | Yes | |
| Actions inside apps in search | Partly | Needs to be the default launcher |
| Web and app store search | Partly | Opens your browser or store when tapped |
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

- Placing icons between grid cells
- Several dock pages or rows
- Room, tile and minimal home layouts
- Weather, calendar, music and battery widgets
- Contact and file search, which need sensitive permissions
