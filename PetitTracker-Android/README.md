# PetitTracker — Android

[github.com/BelkaBoi/petittracker](https://github.com/BelkaBoi/petittracker) · [Releases](https://github.com/BelkaBoi/petittracker/releases/latest)

Android 17 port of PetitTracker — a gameta.gg offers tracker. Polls the public EU, Asia, US and TW/HK/MO trading API every 5 seconds and shows Star Codes in overlays over other apps. Read-only; it never connects to a game account.

## APK

Download: [PetitTracker.apk](https://github.com/BelkaBoi/petittracker/releases/latest/download/PetitTracker.apk)

Local build output: `dist/PetitTracker.apk` — version 2.2.1, versionCode 16, target SDK 37. `dist/` is ignored by git.

Debug-signed for sideloading. Install with:

```powershell
adb install -r dist\PetitTracker.apk
```

or copy the APK to the phone and allow installs from unknown sources.

## First run

1. Open the app — an intro screen explains what PetitTracker does and why each permission is needed.
2. Allow **Display over other apps** (required) — used for the floating menu and code cards.
3. Allow **Notifications**, background activity, and app installs as needed.
4. If a permission is greyed out or says "Restricted setting", use the **Permission won't turn on?** card: open App info → ⋮ → Allow restricted settings, then try again.
5. Tap **Start tracker**; the menu appears as a floating overlay in the top-left corner. Select one or more modes there.

## UI

- The main menu is a constant floating overlay that starts in the top-left corner over other apps; it is not part of the app window.
- Pick the **server** with the **Server** button on the app's intro screen (EU / Asia / US / TW, HK, MO); it opens a selection dialog. The overlay header shows the active server (`server EU`). Switching the server resets the current day's Kept/Banned history.
- Drag the grip (`⠿`) or the title to move the menu, drag the `◢` corner to resize it, or tap outside the menu to collapse it to the `☰` handle.
- Tap `‹` to hide the menu to the small `☰` handle; tap `☰` to reopen it. The handle can also be dragged.
- Alert cards and Keep/Sold out status cards are smaller by default; each is draggable by its grip/header and resizable with its own `◢` corner.
- The launcher label is **PetitTracker**; the launcher icon is generated from `petittrackericon.svg`.
- **Accent color** button on the app's intro screen opens a dialog with presets plus a custom hex field (the overlay menu no longer has accent settings).
- All UI text uses the bundled **Plus Jakarta Sans** typeface (`assets/fonts/PlusJakartaSans-Variable.ttf`, applied via `Fonts.java`).
- **Codes list** opens the daily Kept/Banned list. While the Codes page is open, the menu overlay is hidden completely; it returns when you leave the page.
- **Codes list** has item filters, newest-first ordering, amount, price/item, total, and timestamps.
- **Restore** puts a banned code back into rotation; **Ban for today** blocks it until midnight.
- Code cards show the item name larger, amount, price/item, and total.
- **Close & Keep** closes the card and starts the normal 10-minute cooldown.
- **Copy** copies the bare Star Code and shows **Keep** / **Sold out**.
- **Sold out** bans the code until the next midnight reset.

## Where the codes come from

PetitTracker-Android is a read-only client for the public **gameta.gg Petit Planet trading offers API** — the same endpoints as the Windows app. It never connects to a game account or logs in.

Base URL: `https://gameta.gg/petit-planet`

1. **Offers list**

   ```text
   GET /api/trading/offers?server=eu   (or server=asia, server=us, server=cht for TW, HK, MO)
   ```

   Returns every offer on the server (`checked` + an `items` array with `id`, `price`, `n`). The app makes one request per selected item.

2. **Item detail** — requested only when the item appears in the offers list:

   ```text
   GET /api/trading/offers/item?server=eu&id=<itemId>   (same server value)
   ```

   Returns a `racks` array. Each rack is one player's offer:

   ```json
   {
     "code": "EUR-PWVM8PWE",
     "planet": "tranqulity",
     "price": 20,
     "n": 5,
     "at": "2026-12-14T16:40:02+00:00"
   }
   ```

   - `code` is the Star Code. The app removes the 2–4 letter server prefix (for example `EUR-`) and copies/uses the bare code.
   - `planet` is the seller/planet name.
   - `price` is the price per item; `n` is the amount on the rack; the card shows amount, `price/item`, and total.

Requests use an 8-second timeout, `no-cache` headers, and a cache-busting `_=<milliseconds>` parameter.

## Data and behavior

- Items: Meteorite Ore, Dracaena Wood, Tree Sap, Frostpine Wood.
- Every selected item is polled every 5 s (min 1 s between polls) in a foreground service.
- New code cards appear on the right, vertically centered, one card at a time.
- `shown` (cooldown), `banned`, and `history` are stored for the current day. Midnight clears all of them.
- The foreground notification has a **Stop** action.
- Without overlay permission, alerts use notifications with Copy, Keep, and Sold out.

## OTA updates

The public GitHub repository is compiled into `app/src/main/res/values/strings.xml` as `BelkaBoi/petittracker`.

Publish a release with a higher tag and attach `PetitTracker.apk`. The app checks the latest release, downloads the APK through `DownloadManager`, and opens the system installer. The user must allow installs from this app.

Android updates must use the same signing key so they install over the existing APK. The keystore is intentionally not in git; see the signing note below.

## Build

Manual build using SDK 37 (falls back to SDK 34):

```powershell
.\build-apk.ps1
```

The script writes `dist/PetitTracker.apk` and uses `keystore/petittracker.jks` for stable update signing.

The keystore is intentionally ignored by git. If `keystore/petittracker.jks` is missing, the build stops. Restore it from your private backup to build an update-compatible APK, or run:

```powershell
.\build-apk.ps1 -CreateDebugKey
```

Use `-CreateDebugKey` only for a fresh install-only build; a new key cannot update over an APK signed with the old key.

Android Studio / Gradle: open this folder and sync. The project uses AGP 8.13.0, compileSdk 37, targetSdk 37, no AndroidX dependencies. `local.properties` is machine-specific and ignored.

The internal Android package ID remains `com.belka.petitplanettracker` so this release installs over the previous version when signed with the same key.

## Limitations

- Android may throttle background networking; allow the battery optimization exemption and keep the foreground notification.
- Runtime was verified on a MuMu Android 15 VM (overlay menu, hide/reopen, drag, launcher label/icon); a physical Android 17 device was not tested on this machine.
- Public GitHub releases only; private repository authentication is not implemented.
