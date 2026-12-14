# PetitTracker — Android

[github.com/BelkaBoi/petittracker](https://github.com/BelkaBoi/petittracker)

Android 17 port of PetitTracker. Polls the EU trading API every 5 seconds and shows Star Codes in overlays over other apps.

## APK

`dist/PetitTracker.apk` — version 2.0.1, versionCode 3, target SDK 37.

Debug-signed for sideloading. Install with:

```powershell
adb install -r dist\PetitTracker.apk
```

or copy the APK to the phone and allow installs from unknown sources.

## First run

1. Open the app.
2. Allow **Display over other apps** (overlay) for code cards over the game.
3. Allow **Notifications**.
4. Optionally allow **Ignore battery optimizations** so 5-second polling is not throttled.
5. Select one or more modes. The app starts with no modes selected.

## UI

- The tracker menu starts visible at the top left; the author link opens [belka.eu.org](https://belka.eu.org).
- Tap `‹` to slide it left out of the screen.
- Tap the small `☰` button at the top left to slide it back in.
- **Accent color** opens presets plus a custom hex field.
- **Codes list** opens the daily Kept/Banned list.
- **Codes list** has item filters, newest-first ordering, amount, price/item, total, and timestamps.
- **Restore** puts a banned code back into rotation; **Ban for today** blocks it until midnight.
- Code cards show the item name larger, amount, price/item, and total.
- **Close & Keep** closes the card and starts the normal 10-minute cooldown.
- **Copy** copies the bare Star Code and shows **Keep** / **Sold out**.
- **Sold out** bans the code until the next midnight reset.

## Data and behavior

- Items: Meteorite Ore, Dracaena Wood, Tree Sap, Frostpine Wood.
- Every selected item is polled every 5 s in a foreground service.
- New code cards appear on the right, vertically centered, one card at a time.
- `shown` (cooldown), `banned`, and `history` are stored for the current day. Midnight clears all of them.
- The foreground notification has a **Stop** action.
- Without overlay permission, alerts use notifications with Copy, Keep, and Sold out.

## OTA updates

The public GitHub repository is already configured as `BelkaBoi/petittracker` in `app/src/main/res/values/strings.xml`.

Publish a release with a higher tag and attach `PetitTracker.apk`. The app checks the latest release, downloads the APK through `DownloadManager`, and opens the system installer. The user must allow installs from this app. Keep the same signing key so updates install over the old APK.

## Build

Manual build using SDK 37 (falls back to SDK 34):

```powershell
.\build-apk.ps1
```

The script writes `dist/PetitTracker.apk` and reuses `keystore/petittracker.jks` for stable update signing.

Android Studio / Gradle: open this folder and sync. The project uses AGP 8.13.0, compileSdk 37, targetSdk 37, no AndroidX dependencies.

The internal Android package ID remains `com.belka.petitplanettracker` so this release installs over the previous version.

## Limitations

- Android may throttle background networking; allow the battery optimization exemption and keep the foreground notification.
- Runtime on a physical Android 17 device was not tested on this machine.
- Public GitHub releases only; private repository authentication is not implemented.
