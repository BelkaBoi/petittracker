# PetitTracker

[github.com/BelkaBoi/petittracker](https://github.com/BelkaBoi/petittracker) · [Releases](https://github.com/BelkaBoi/petittracker/releases/latest)

Windows and Android tracker for Petit Planet Star Codes. Polls the EU trading API every 5 seconds, shows code cards over other apps, and keeps a daily list of kept and banned codes.

## Download

- Windows: [PetitTracker.exe](https://github.com/BelkaBoi/petittracker/releases/latest/download/PetitTracker.exe)
- Android: [PetitTracker.apk](https://github.com/BelkaBoi/petittracker/releases/latest/download/PetitTracker.apk)

Both are sideload/debug-signed builds for personal use.

Local builds write their outputs to `dist/`, which is intentionally ignored by git. A clean clone has no `dist/` binaries until you build them or download a release.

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

Run the downloaded `PetitTracker.exe`, or a local `dist\PetitTracker.exe` after building. From source:

```powershell
python petittracker.py
```

The first run starts with no modes selected. State is stored next to the exe (`seen-planets.json`), settings in `settings.json`, and the log in `petittracker.log`. The bundled sound is used first; otherwise the app falls back to `%USERPROFILE%\Downloads\sound.mp3`.

Build the exe:

```powershell
.\build-exe.ps1
```

Requires Python 3 and PyInstaller. The output is `dist\PetitTracker.exe` (not committed).

## Android

Install the downloaded `PetitTracker.apk` or a local `PetitTracker-Android\dist\PetitTracker.apk` after building, or:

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

OTA uses GitHub Releases from `BelkaBoi/petittracker`.

- Windows: `BelkaBoi/petittracker` is embedded as the default update repository. An optional `update_config.json` next to the exe can override the repository or asset name.
- Android: the repository is compiled into `PetitTracker-Android\app\src\main\res\values\strings.xml`.

### Publish a release

Create a public GitHub release with a tag higher than the current version, for example `v2.0.2`, and attach:

- `PetitTracker.exe`
- `PetitTracker.apk`

The Windows exe checks `https://api.github.com/repos/BelkaBoi/petittracker/releases/latest` even when downloaded without `update_config.json`. The Android app performs the same check. Each app compares the latest tag with its local version, downloads the matching asset, and asks to install it. Android uses `DownloadManager` and opens the system installer; the user must allow installs from this app.

Windows OTA details:

- `update_config.json` is optional; `github_repo` accepts `owner/repo` or a GitHub URL. Invalid values fall back to the embedded default. `PETIT_UPDATE_REPO` and `PETIT_UPDATE_ASSET` environment variables override the config.
- The downloaded file is checked against the release asset size and the `MZ` header before install.
- A PowerShell updater waits for the old process (including the PyInstaller bootloader) to exit, retries replacing the exe for up to 60 s, restarts it, and removes temp files. If replacement fails, the old exe is restarted so the app is not lost.
- Progress and failures are written to `petittracker.log` and `%TEMP%\petittracker-update.log`.
- Put the exe in a writable folder for this to work. Updates from `Program Files` need elevation and will fail (the app restarts the old version).

### Versioning and signing

- Windows version: `APP_VERSION` in `petittracker.py`.
- Android version: `versionName`/`versionCode` in the manifest, `app/build.gradle`, and `build-apk.ps1`.
- Android updates must be signed with the same key. The build uses `PetitTracker-Android\keystore\petittracker.jks`, which is intentionally ignored by git and must be kept in a private backup.
- `build-apk.ps1` fails if that keystore is missing. On a fresh clone, use `.\build-apk.ps1 -CreateDebugKey` only if you accept a new install-only key that cannot update over the published APK.
- Public repositories only; private GitHub releases are not supported.

## Build

Android:

```powershell
cd PetitTracker-Android
.\build-apk.ps1
```

The script uses SDK 37 if installed and falls back to SDK 34; it writes `dist\PetitTracker.apk` (ignored by git). If the private keystore is absent, the build stops with an explanation; pass `-CreateDebugKey` to generate a new one for a fresh installation.

## Notes

- Polling runs in an Android foreground service; Android may still throttle networking, so the battery exemption is recommended.
- Without overlay permission, Android alerts fall back to notifications with Copy, Keep, and Sold out actions.
- The Android APK has not been tested on a physical Android 17 device here; build, manifest, signature, and desktop smoke checks passed.
- The daily list resets at local midnight. Banned codes and history are cleared with the same reset.
