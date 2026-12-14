# PetitTracker

[github.com/BelkaBoi/petittracker](https://github.com/BelkaBoi/petittracker) · [Releases](https://github.com/BelkaBoi/petittracker/releases/latest)

**gameta.gg offers tracker for Petit Planet on Windows, Android and Linux.** It polls the public EU trading offers feed every five seconds, turns new racks into Star Code alerts, and keeps a daily list of kept and banned codes.

## What it is

PetitTracker is a read-only client for the public **gameta.gg Petit Planet trading offers API**. It does not sign in, does not use a game account, does not read the game client, and does not inject into the game. It only sends GET requests to the public offers endpoints and to GitHub for update checks.

PetitTracker is not affiliated with gameta.gg or Petit Planet. The API is unofficial and can change at any time.

## Where the codes come from

Base URL: `https://gameta.gg/petit-planet`

For each selected item, the tracker makes two requests:

1. **Offers list**

   ```text
   GET /api/trading/offers?server=eu
   ```

   The response contains `checked` (when gameta.gg last rescanned offers) and an `items` array. Each entry has the item `id`, a `price`, and `n` (the amount currently listed).

2. **Item detail**

   ```text
   GET /api/trading/offers/item?server=eu&id=<itemId>
   ```

   This is requested only when the item appears in the offers list. The response contains a `racks` array. Each rack is one player's offer:

   ```json
   {
     "code": "EUR-PWVM8PWE",
     "planet": "tranqulity",
     "price": 20,
     "n": 5,
     "at": "2026-12-14T16:40:02+00:00"
   }
   ```

   - `code` is the Star Code. The tracker removes the 2–4 letter server prefix (for example `EUR-`) and stores/copies the bare code, such as `PWVM8PWE`.
   - `planet` is the planet/seller name.
   - `price` is the **price per item**.
   - `n` is the **amount of items on the rack**.
   - The card shows amount, `price/item`, and the total (`n × price`).

Requests use an 8-second timeout, `no-cache` headers, and a cache-busting `_=<milliseconds>` parameter. The apps send a browser-style `User-Agent` to gameta.gg.

### Tracked items

| Item ID | Item |
|---|---|
| `30136` | Meteorite Ore |
| `30113` | Dracaena Wood |
| `30031` | Tree Sap |
| `30115` | Frostpine Wood |

Only selected items are polled. The apps start with no modes selected. Polling runs every **5 seconds**; if a poll takes longer, the next one waits at least one second.

## How a code becomes an alert

Every rack is identified by `itemId:code` (for example `30136:PWVM8PWE`). The local state has three parts:

- `shown` — timestamp of the last alert for that code. A code is in the normal **10-minute cooldown** while `now - shown < 10 minutes`.
- `banned` — codes marked **Sold out** today. Banned codes are hidden until the next local midnight.
- `history` — every rack seen today for the selected items, with item, planet, code, amount, price, first/last seen, and status time.

For every poll:

1. Fetch the offers list and, for each listed selected item, its rack detail.
2. Update the daily history for every rack returned.
3. Skip banned codes and codes still inside the 10-minute cooldown.
4. Record `shown[key] = now` and send new codes to the alert queue.
5. Prune `shown` entries older than 10 minutes.

At local midnight, `shown`, `banned`, and `history` are cleared. The daily code list is the history for the current day.

## Alerts and actions

- **Copy** copies the bare Star Code and shows **Keep** / **Sold out**.
- **Close & Keep** closes the card and keeps the code in the normal 10-minute cooldown.
- **Keep** removes a ban and resets the cooldown to now.
- **Sold out** bans the code until the next midnight reset.
- Alerts are queued and shown one card at a time. Cards appear along the right edge of the screen (vertically centered), and the queue advances as each card is dismissed. Status cards with **Keep** / **Sold out** sit at the bottom right. The layout is the same on Windows and Android.
- The bundled sound plays once per new batch.
- **Codes list** opens the daily history split into **Kept** (every code seen today that is not banned) and **Banned** tabs, newest first by when the code last changed status, with per-item filters, amount/price/total, and Added/Last seen/Status timestamps. **Restore** moves a banned code back to kept and starts its 10-minute cooldown; **Ban for today** blocks a non-banned code until midnight.
- Accent color is configurable: Windows uses a color picker; Android has presets plus custom hex.

## Download

- Windows: [PetitTracker.exe](https://github.com/BelkaBoi/petittracker/releases/latest/download/PetitTracker.exe)
- Android: [PetitTracker.apk](https://github.com/BelkaBoi/petittracker/releases/latest/download/PetitTracker.apk)
- Linux: [petittracker-linux.tar.gz](https://github.com/BelkaBoi/petittracker/releases/latest/download/petittracker-linux.tar.gz) — extract and run `python3 petittracker.py`; source in [`petittracker-linux/`](petittracker-linux/README.md).

Current release: **v2.0.6**. The Windows EXE is an unsigned PyInstaller build; the Android APK is debug-signed for sideloading. Both are personal-use builds. The Linux port is a Python/Tkinter script.

`dist/` is build output and is ignored by git. A clean clone has no binaries in `dist/` until you build them or download a release.

## Windows

Run the downloaded `PetitTracker.exe`, or from source:

```powershell
python petittracker.py
```

On first run no modes are selected. Local files next to the exe/script:

- `seen-planets.json` — today's `shown`, `banned`, and `history` state.
- `settings.json` — accent color.
- `petittracker.log` — startup, polling, alerts, and update logs.
- Update failures are also logged to `%TEMP%\petittracker-update.log`.

The Windows UI is Tkinter. It starts the tracked items as soon as you select one; deselecting every item returns it to idle. It does not require a gameta.gg account.

Build the EXE:

```powershell
.\build-exe.ps1
```

Requires Python 3 and PyInstaller. Output: `dist\PetitTracker.exe` (ignored by git). The bundled sound is included; the source run can also fall back to `%USERPROFILE%\Downloads\sound.mp3`.

## Android

Install the downloaded APK, or:

```powershell
adb install -r PetitTracker-Android\dist\PetitTracker.apk
```

First run:

1. Allow **Display over other apps** for code cards over the game.
2. Allow **Notifications**.
3. Optionally allow **Ignore battery optimizations** so Android does not throttle the 5-second polling.
4. Select modes. The app starts with none selected.

The Android build targets **API 37 / Android 17**, minSdk 26. Polling runs in a foreground service with a **Stop** notification action. The **main menu is a floating, movable overlay** that starts in the top-left corner over other apps, not inside the app window. Drag the grip or title to move it, drag the `◢` corner to resize it, or tap outside to collapse it; tap `‹` to hide it to the small `☰` handle and tap `☰` to reopen it. Alert and status cards are draggable and resizable the same way. Opening **Codes list** hides the menu overlay completely until the Codes page is closed. The launcher label is **PetitTracker** and the icon is built from `petittrackericon.svg`. The launcher activity is a short intro explaining each permission (with Android restricted-settings steps) and a **Start tracker** button. Without overlay permission, new codes fall back to notifications with **Copy**, **Keep**, and **Sold out**.

State is stored in Android `SharedPreferences` (`tracker_state` and `settings`); there is no cloud sync.

## Linux

The Linux port lives in [`petittracker-linux/`](petittracker-linux/README.md). It is a Python/Tkinter desktop app with the same gameta.gg offers feed, 5-second polling, alert cards, daily Kept/Banned history, accent color, sound, and OTA checks.

Requirements: Python 3 with Tkinter (`python3-tk` on Debian/Ubuntu; `python3-tkinter` on Fedora) and a Tk-capable display (X11 or XWayland). Sound uses the bundled `sound.mp3` through `ffmpeg` + `aplay`, or falls back to `paplay` / `mpg123` / `ffplay`.

```bash
cd petittracker-linux
python3 petittracker.py
```

State (`seen-planets.json`, `settings.json`, `petittracker.log`) and optional `update_config.json` live next to the script. The single-instance lock is `$TMPDIR/petittracker.lock`; update checks look for `petittracker-linux.tar.gz` and save it to `~/Downloads` for manual extraction. See [`petittracker-linux/README.md`](petittracker-linux/README.md) for details.

## OTA updates

All three apps check the public GitHub Releases feed for `BelkaBoi/petittracker` and compare the latest tag with their local version.

- **Windows**: `BelkaBoi/petittracker` is embedded as the default. An optional `update_config.json` next to the EXE can override `github_repo` or `asset_name`; `PETIT_UPDATE_REPO` and `PETIT_UPDATE_ASSET` override the config. Downloads are checked for the expected size and an `MZ` header. A PowerShell updater clears inherited PyInstaller variables, waits for the old process and mutex, retries replacing the EXE, and restarts the new version. Put the EXE in a writable folder.
- **Android**: the repository is compiled into `PetitTracker-Android\app\src\main\res\values\strings.xml`. The app downloads the APK through `DownloadManager`, handles the download-complete receiver, and opens the system installer. The user must allow installs from PetitTracker.
- **Linux**: the repository defaults to `BelkaBoi/petittracker` and the asset `petittracker-linux.tar.gz`; `update_config.json` / `PETIT_UPDATE_REPO` / `PETIT_UPDATE_ASSET` override them. A newer archive is downloaded to `~/Downloads` after size and gzip-header checks, and the app shows the path for manual extraction.

Publish a release with a higher tag, for example `v2.0.7`, and attach `PetitTracker.exe`, `PetitTracker.apk`, and (for Linux) `petittracker-linux.tar.gz` containing the `petittracker-linux/` folder. Android updates must use the same signing key. The private keystore is `PetitTracker-Android\keystore\petittracker.jks`; it is intentionally ignored by git and must be kept in a private backup. `build-apk.ps1` stops if it is missing. `.\build-apk.ps1 -CreateDebugKey` creates a new install-only key (it cannot update over an APK signed with the old key).

## Build Android

```powershell
cd PetitTracker-Android
.\build-apk.ps1
```

The script uses SDK 37 if installed and falls back to SDK 34; it writes `dist\PetitTracker.apk` (ignored by git). The private keystore is required for update-compatible builds. Android Studio/Gradle sync also works; the project uses AGP 8.13.0, compileSdk 37, targetSdk 37, and no AndroidX dependencies. `local.properties` is machine-specific and ignored.

The internal Android package ID remains `com.belka.petitplanettracker` so releases signed with the same key install over previous versions.

## Repository layout

```text
petittracker.py                  Windows Tkinter app + OTA + tracker logic
petittracker-linux/              Linux Tkinter port (Python script + sound + README)
petittrackericon.svg             Android launcher icon source
build-exe.ps1                    PyInstaller build
sound.mp3                        bundled alert tone
PetitTracker-Android/            Android app (Java, API 37)
  app/src/main/java/...          service, menu overlay, alert overlay, store, update manager
  app/src/main/res/               strings, launcher icons, sound
  build-apk.ps1                  SDK-tool APK build
  keystore/                      private signing key (ignored by git)
```

## Limitations

- Relies on gameta.gg's public endpoints and response fields (`racks`, `code`, `planet`, `price`, `n`); a site change can break polling until the parsers are updated.
- No gameta.gg login, trading, or automated in-game actions are implemented.
- Android may throttle background networking; keep the foreground notification and battery exemption.
- The Android APK was verified end-to-end on an Android 15 VM; the desktop build and OTA flow were verified on Windows. A physical Android 17 device was not tested here.
- Linux topmost/positioning depends on X11/XWayland and the compositor; Linux OTA is manual extract-and-restart and relies on a player such as `aplay` or `paplay` for sound.
- Public GitHub releases only; private repository authentication is not implemented.
