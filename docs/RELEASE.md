# Releasing

## 1. Create your signing key, once

Every update must be signed with the same key. Keep a copy somewhere safe and never commit it.

```bash
keytool -genkeypair -v -keystore release.jks -alias neon-nova -keyalg RSA -keysize 4096 -validity 10000
```

Put `keystore.properties` in the project folder. Git ignores it, and `release.jks` too.

```properties
storeFile=release.jks
storePassword=...
keyAlias=neon-nova
keyPassword=...
```

On a build server, set `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` instead.

## 2. Build

Raise `versionCode` and `versionName` in `launcher-app/build.gradle.kts` first.

```bash
./gradlew testDebugUnitTest :launcher-app:lintRelease :launcher-app:bundleRelease :launcher-app:assembleRelease
```

| File under `launcher-app/build/outputs` | Use |
|---|---|
| `bundle/release/launcher-app-release.aab` | Upload to Google Play |
| `apk/release/launcher-app-release.apk` | Install directly |
| `mapping/release/mapping.txt` | Keep for each version; it decodes crash reports |

Without a key the files are built unsigned and cannot be installed.

## 3. Check the release build on a phone

The release build is shrunk, so check it separately from the debug build.

- [ ] Set as default launcher, restart the phone, home appears with your layout
- [ ] Drag icons, make a folder, add a widget that has its own setup screen, remove and undo
- [ ] Install and uninstall an app
- [ ] Hide an app, lock hidden apps, open them with fingerprint and with PIN
- [ ] Lock screen gesture, notification dots, a real icon pack, themed icons
- [ ] Import a real Nova Launcher backup; change an icon to a photo and to one from a pack
- [ ] Endless pages, Home button action, the clock and date widgets
- [ ] Add a web page to the home screen from a browser
- [ ] Create and restore a backup
- [ ] Rotation, and a work profile if you have one

## 4. Google Play

- **Package visibility:** declare `QUERY_ALL_PACKAGES`. Core purpose: launcher, which has to list and open every app.
- **Device admin:** used only for the optional screen lock action.
- **Notification access:** optional, used only to know which apps have notifications and how many.
- **Data safety:** no data is collected or shared. The app has no internet permission.
- **Privacy policy:** publish [PRIVACY.md](PRIVACY.md) at a public address, with your contact details added.
- **Artwork:** `docs/store/icon-512.png` is the store icon.
