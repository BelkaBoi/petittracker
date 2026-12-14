# PetitTracker

[github.com/BelkaBoi/petittracker](https://github.com/BelkaBoi/petittracker)

Windows and Android tracker for Petit Planet Star Codes. Polls the EU trading API every 5 seconds, shows code cards over other apps, and keeps a daily list of kept and banned codes.

## GitHub repository description

> Windows + Android tracker for Petit Planet Star Codes: 5s EU polling, overlay alerts with amount and price/item, Keep/Sold out daily lists, custom accent colors, and OTA updates.

## Artifacts

- Windows: `dist\PetitTracker.exe`
- Android: `PetitTracker-Android\dist\PetitTracker.apk`

Both are sideload/debug-signed builds for personal use.

## Features

- Accent color: Windows color picker; Android presets plus custom hex.
- Code cards show item name, planet, amount on the rack, price per item (`20/item`), and total.
- **Copy** copies the bare Star Code and shows **Keep** / **Sold out**.
- **Close & Keep** closes the card and starts the normal 10-minute cooldown.
- **Sold out** bans the code until the next midnight reset.
- Daily code list: **Kept** and **Banned** tabs, newest first, item filters, amount/price/times, restore and ban actions.
- Android menu slides off to the left and is reopened with the top-left `☰` button.
- Windows menu has a **Codes list** button and accent picker.

## Windows

Run `dist\PetitTracker.exe`, or from source:

```powershell
python petittracker.py
```

The first run starts with no modes selected. State is stored next to the exe (`seen-planets.json`), settings in `settings.json`, and the log in `petittracker.log`. The bundled sound is used first; otherwise the app falls back to `%USERPROFILE%\Downloads\sound.mp3`.

Build the exe:

```powershell
.\build-exe.ps1
```

Requires Python 3 and PyInstaller (the script uses `python -m PyInstaller`). The result is `dist\PetitTracker.exe`.

## Android

Install `PetitTracker-Android\dist\PetitTracker.apk`, or:

```powershell
adb install -r PetitTracker-Android\dist\PetitTracker.apk
```

First run:

1. Allow **Display over other apps** for code cards.
2. Allow **Notifications**.
3. Optionally allow **Ignore battery optimizations** so 5-second polling is not throttled.
4. Select modes. The app starts with none selected.

The Android build targets **API 37 / Android 17**, minSdk 26. The top-left `☰` button reopens the menu after it is hidden with `‹`. The `‹` button slides the menu out to the left.

## OTA updates

OTA uses GitHub Releases from `BelkaBoi/petittracker`. The repository is already configured in:

- Windows: `update_config.json` next to the exe
- Android: `PetitTracker-Android\app\src\main\res\values\strings.xml`

### Publish a release

Create a public GitHub release with a tag higher than the current version, for example `v2.0.1`, and attach:

- `PetitTracker.exe`
- `PetitTracker.apk`

The app checks `https://api.github.com/repos/BelkaBoi/petittracker/releases/latest`, compares the tag with the local version, downloads the matching asset, and asks to install it. Android uses `DownloadManager` and opens the system installer; the user must allow installs from this app. Windows starts a small PowerShell updater that waits for the tracker to exit, replaces the exe, and restarts it. Put the exe in a writable folder for this to work.

### Versioning and signing

- Windows version: `APP_VERSION` in `petittracker.py`.
- Android version: `versionName`/`versionCode` in the manifest, `app/build.gradle`, and `build-apk.ps1`.
- Android updates must be signed with the same key. The build reuses `PetitTracker-Android\keystore\petittracker.jks`. Keep that file private and backed up; do not publish it.
- Public repositories only; private GitHub releases are not supported.

## Build

Android:

```powershell
cd PetitTracker-Android
.\build-apk.ps1
```

The script uses SDK 37 if installed and falls back to SDK 34; it writes `dist\PetitTracker.apk`.

## Notes

- Polling runs in an Android foreground service; Android may still throttle networking, so the battery exemption is recommended.
- Without overlay permission, Android alerts fall back to notifications with Copy, Keep, and Sold out actions.
- The Android APK has not been tested on a physical Android 17 device here; build, manifest, signature, and desktop smoke checks passed.
- The daily list resets at local midnight. Banned codes and history are cleared with the same reset.
