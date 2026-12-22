<!-- Improved compatibility of back to top link -->
<a id="readme-top"></a>

<!-- PROJECT SHIELDS -->
[![Release][release-shield]][release-url]
[![Stars][stars-shield]][stars-url]
[![Issues][issues-shield]][issues-url]
[![Windows][windows-shield]][release-url]
[![Android][android-shield]][release-url]
[![Linux][linux-shield]][release-url]

<!-- PROJECT LOGO -->
<br />
<div align="center">
  <a href="https://github.com/BelkaBoi/petittracker">
    <img src="petittrackericon.svg" alt="PetitTracker icon" width="120" height="120">
  </a>

  <h3 align="center">PetitTracker</h3>

  <p align="center">
    A gameta.gg offers tracker for Petit Planet on Windows, Android and Linux.
    <br />
    Watches the public EU, Asia, US or TW, HK, MO trading offers feed, alerts you with Star Code cards, and keeps a daily Kept/Banned list.
    <br />
    <br />
    <a href="#getting-started"><strong>Explore the docs »</strong></a>
    <br />
    <br />
    <a href="#demo">View Demo</a>
    &middot;
    <a href="https://github.com/BelkaBoi/petittracker/issues/new?labels=bug">Report Bug</a>
    &middot;
    <a href="https://github.com/BelkaBoi/petittracker/issues/new?labels=enhancement">Request Feature</a>
  </p>
</div>

<!-- TABLE OF CONTENTS -->
<details>
  <summary>Table of Contents</summary>
  <ol>
    <li>
      <a href="#about-the-project">About The Project</a>
      <ul>
        <li><a href="#built-with">Built With</a></li>
      </ul>
    </li>
    <li>
      <a href="#getting-started">Getting Started</a>
      <ul>
        <li><a href="#prerequisites">Prerequisites</a></li>
        <li><a href="#installation">Installation</a></li>
      </ul>
    </li>
    <li><a href="#demo">Demo</a></li>
    <li><a href="#usage">Usage</a></li>
    <li><a href="#how-it-works">How It Works</a></li>
    <li><a href="#permissions-and-restricted-settings">Permissions and Restricted Settings</a></li>
    <li><a href="#ota-updates">OTA Updates</a></li>
    <li><a href="#build">Build</a></li>
    <li><a href="#project-structure">Project Structure</a></li>
    <li><a href="#roadmap">Roadmap</a></li>
    <li><a href="#contributing">Contributing</a></li>
    <li><a href="#license">License</a></li>
    <li><a href="#contact">Contact</a></li>
    <li><a href="#acknowledgments">Acknowledgments</a></li>
  </ol>
</details>

<!-- ABOUT THE PROJECT -->
## About The Project

PetitTracker is a read-only client for the public **gameta.gg Petit Planet trading offers API**. It polls the EU, Asia, US or TW, HK, MO offers feed every five seconds, turns new racks into Star Code alerts, and keeps a daily list of codes you kept or marked as sold out. It does not sign in, does not use a game account, and does not read or inject into the game client.

Here's why it exists:
* You want new Star Codes without refreshing gameta.gg by hand.
* You want alerts over the game on Android, or beside it on Windows and Linux.
* You want a daily Kept/Banned list, cooldowns, and searchable filters instead of a wall of codes.
* You want the same private, read-only tracker on desktop and phone.

PetitTracker is not affiliated with gameta.gg or Petit Planet. The public API is unofficial and can change at any time.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

### Built With

* [![Python][python-shield]][python-url]
* [![Tkinter][tkinter-shield]][tkinter-url]
* [![Java][java-shield]][java-url]
* [![Android][android-badge-shield]][android-url]
* [![Windows][windows-badge-shield]][windows-url]
* [![Linux][linux-badge-shield]][linux-url]
* [![GitHub Releases][github-shield]][release-url]
* [![Plus Jakarta Sans][font-shield]][font-url]

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- GETTING STARTED -->
## Getting Started

Grab the latest build for your platform or run it from source.

### Prerequisites

* **Android:** Android 8.0 (API 26) or newer; the current build targets API 37 (Android 17). Overlay and notification permissions are required for the floating menu and code cards.
* **Windows:** Windows 10/11 and the downloaded `PetitTracker.exe` (or Python 3 with Tkinter to run from source).
* **Linux:** Python 3 with Tkinter (`python3-tk` on Debian/Ubuntu, `python3-tkinter` on Fedora), plus X11 or XWayland. Optional sound players: `aplay`, `paplay`, `mpg123`, or `ffplay`.
* No gameta.gg account or API key is needed.

### Installation

1. Download the latest release for your platform from [Releases][release-url]:
   * Windows: `PetitTracker.exe`
   * Android: `PetitTracker.apk`
   * Linux: `petittracker-linux.tar.gz` (extract, then run the script)
2. Or clone the repository:
   ```sh
   git clone https://github.com/BelkaBoi/petittracker.git
   cd petittracker
   ```
3. **Windows from source:**
   ```powershell
   python petittracker.py
   ```
4. **Linux from source:**
   ```bash
   cd petittracker-linux
   python3 petittracker.py
   ```
5. **Android:** copy the APK to your phone or install with `adb`, then follow the on-screen intro:
   ```powershell
   adb install -r PetitTracker.apk
   ```
   Grant **Display over other apps**, notifications, and (optionally) background activity / app installs. If a permission is greyed out or says "Restricted setting", open **App info → ⋮ → Allow restricted settings** (or watch the tutorial in the section below), then try again. Tap **Start tracker** to show the floating menu.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- DEMO -->
## Demo

https://github.com/user-attachments/assets/dbf0a8c5-5f59-46e0-98d1-634fb0e5c9c6

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- USAGE EXAMPLES -->
## Usage

**Android**
* The main menu is a floating overlay that starts in the top-left corner. Drag its grip (`⠿`) or title to move it, drag the `◢` corner to resize it, or tap outside to collapse it to the `☰` handle. Tap `‹` to hide it and `☰` to reopen it.
* Pick the **server** with the **Server** button on the app's intro screen (EU / Asia / US / TW, HK, MO); it opens a selection dialog. The overlay header shows the active server (`server EU`). Switching the server resets the current day's Kept/Banned history.
* **Accent color** is changed with the **Accent color: #RRGGBB** button on the app's intro screen; the overlay menu has no accent settings.
* Select one or more tracked items in the menu. New racks show up as compact popups that are draggable by their header and resizable with their `◢` corner; text scales with the popup width.
* **Copy** copies the bare Star Code (no toast) and shows a Keep / Sold out card.
* **Close & Keep** closes a code card and keeps the normal 10-minute cooldown. **Keep** removes a ban and resets the cooldown. **Sold out** bans a code until the next local midnight reset.
* **Codes list** opens the daily Kept/Banned history (filters, amount, price/item, total, timestamps, Restore / Ban for today). While Codes is open, the menu overlay is hidden completely.
* **Close app** at the bottom of the menu stops the tracker service and removes all overlays. The notification's **Stop** action does the same.
* Permission buttons disappear from the menu once the related permission is already granted.

**Windows / Linux**
* Run the app, select a server (EU / Asia / US / TW, HK, MO) and modes, and use the same Copy / Keep / Sold out flow. Switching the server resets the current day's Kept/Banned history.
* Alerts appear from the right edge of the screen; the **Codes list** window shows Kept and Banned tabs with filters.
* Accent color is configurable in both desktop apps.
* CLI flags (desktop): `--once` prints current tracked racks as JSON; `--test-sound` plays the alert sound.

State files live next to the executable/script: `seen-planets.json`, `settings.json`, `petittracker.log`; optional `update_config.json`. On Linux the single-instance lock is `$TMPDIR/petittracker.lock`. On Android state is stored in `SharedPreferences` (`tracker_state`, `settings`).

All three apps use the bundled **Plus Jakarta Sans** typeface: on Windows it is loaded from the app resources at startup, on Android it lives in `assets/fonts/` and is applied through `Fonts.java`, and on Linux the desktop app installs it into `~/.fonts` on first launch when needed.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- HOW IT WORKS -->
## How It Works

PetitTracker fetches data only from the public gameta.gg Petit Planet offers API and GitHub Releases for update checks.

Base URL: `https://gameta.gg/petit-planet`

For each selected item it makes two GET requests:

1. **Offers list:** `GET /api/trading/offers?server=eu` (or `server=asia`, `server=us`, `server=cht` for TW, HK, MO)
   Returns `checked` (last site rescan) and `items` with `id`, `price`, `n`.
2. **Item detail** (only if the item is listed): `GET /api/trading/offers/item?server=eu&id=<itemId>` (same server value)
   Returns `racks` entries:
   ```json
   {
     "code": "EUR-PWVM8PWE",
     "planet": "tranqulity",
     "price": 20,
     "n": 5,
     "at": "2026-12-14T16:40:02+00:00"
   }
   ```

* `code` is the Star Code; the leading 2–4 letter server prefix (for example `EUR-`) is removed before storing/copying.
* `planet` is the seller/planet name; `price` is per item; `n` is the amount on the rack; cards show amount, `price/item`, and total (`n × price`).
* Requests use an 8-second timeout, `no-cache` headers, and a cache-busting `_=<milliseconds>` parameter.
* Each rack is keyed as `itemId:code`. A shown/copied/kept code has a 10-minute cooldown; banned codes are hidden until the next local midnight, which also clears the daily history.
* Polling runs every 5 seconds (at least 1 second between polls). The apps start with no modes selected.

### Stale-data guard

The site now gates fresh feeds behind a Cloudflare Turnstile check (`GET/POST /api/pass`), which a desktop or mobile HTTP client cannot pass. Unverified requests still return data, but it is a snapshot about a day old (`checked` is ~24 hours behind). The trackers therefore compare `checked` with the current UTC time:

* if `checked` is missing or older than 120 seconds, the feed is treated as stale;
* stale racks do not update state and do not raise alerts or popups;
* the status line shows `site data stale (checked HH:MM:SS) — browser check required`, and `--once` reports `"stale": true`;
* while stale, a topmost **Browser check required** popup with a **Pass browser check** button appears on desktop, and an overlay card with the same button appears on Android; the button opens gameta.gg in the browser the tracker uses (Chrome/Edge/Chromium/Brave with a dedicated profile on desktop, the in-app **Browser check** WebView on Android). Pass the check there yourself; the tracker reads the `pp_pass` cookie from that browser session and fresh polling resumes automatically.

| Item ID | Item |
|---|---|
| `30136` | Meteorite Ore |
| `30113` | Dracaena Wood |
| `30031` | Tree Sap |
| `30115` | Frostpine Wood |
| `30106` | Ginkgo Wood |
| `30107` | Fir Wood |

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- PERMISSIONS -->
## Permissions and Restricted Settings

The Android intro screen explains each permission before you grant it:

| Permission | Why it is needed |
|---|---|
| Display over other apps | Shows the floating menu and Star Code popups over the game; also required for the menu overlay. |
| Notifications | Shows the ongoing tracker notification and code alerts if overlays are unavailable. |
| Background activity (recommended) | Stops Android from pausing the 5-second poll when you switch to the game. |
| Install unknown apps (optional) | Lets the app install APK updates downloaded from GitHub Releases. |

**Permission won't turn on / "Restricted setting":**

Android can block sensitive permissions for apps installed outside a store. If a switch is greyed out:

1. Open **Settings → Apps → PetitTracker** (or the **Open App info** button).
2. Tap **⋮** in the top-right corner.
3. Tap **Allow restricted settings** and confirm with your screen lock if asked.
4. Return to PetitTracker and enable the permission again.

On OnePlus / OxygenOS the path may be **Settings → Apps → App management → PetitTracker → ⋮ → Allow restricted settings**.

**Video tutorial:** the app's intro has a **Watch tutorial** button that plays the short tutorial inside the app. You can also open it on YouTube: [Restricted settings tutorial (YouTube Shorts)](https://youtube.com/shorts/CNfa3GF1Oxo).

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- OTA -->
## OTA Updates

All apps check the public GitHub Releases feed for `BelkaBoi/petittracker` and compare the latest tag with their local version.

* **Android:** checks on every app launch and again every 30 minutes while the overlay service is running. An **Update available** dialog appears over the menu with the release notes and a **Download** button; download uses `DownloadManager`, then the system installer opens. Update installs require the same signing key (`versionCode` increases each release). The user must allow installs from PetitTracker.
* **Windows:** checks the latest release for `PetitTracker.exe`, verifies size and the `MZ` header, then a PowerShell updater waits for the old process and replaces/restarts the EXE. Put the EXE in a writable folder. `update_config.json` and `PETIT_UPDATE_REPO` / `PETIT_UPDATE_ASSET` can override the repo/asset.
* **Linux:** checks for `petittracker-linux.tar.gz`, verifies size and gzip header, saves it to `~/Downloads/petittracker-linux.tar.gz`, and shows the path. Extract over this folder to update; there is no self-replacing binary.

Publish a release with a higher tag (for example `v2.2.2`) and attach `PetitTracker.exe`, `PetitTracker.apk`, and `petittracker-linux.tar.gz` containing the `petittracker-linux/` folder. The private Android keystore is `PetitTracker-Android/keystore/petittracker.jks`; it is ignored by git and must be kept in a private backup. `build-apk.ps1` stops if it is missing; `-CreateDebugKey` creates a new install-only key that cannot update over the published APK.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- BUILD -->
## Build

**Windows EXE:**
```powershell
.\build-exe.ps1
```
Requires Python 3 and PyInstaller. Output: `dist\PetitTracker.exe` (ignored by git); bundled sound is included.

**Android APK:**
```powershell
cd PetitTracker-Android
.\build-apk.ps1
```
Uses SDK 37 if installed and falls back to SDK 34; writes `dist\PetitTracker.apk` (ignored by git). Android Studio / Gradle sync also works (AGP 8.13.0, compileSdk 37, targetSdk 37, no AndroidX dependencies; `local.properties` is machine-specific and ignored). The package ID remains `com.belka.petitplanettracker` for update continuity.

**Linux:** no build step; run `python3 petittracker-linux/petittracker.py` or extract the release archive.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- PROJECT STRUCTURE -->
## Project Structure

```text
petittracker.py                  Windows Tkinter app + tracker logic + updater
petittrackericon.svg             App icon (also used for Android launcher icons)
sound.mp3                        Bundled alert sound
fonts/PlusJakartaSans-Variable.ttf  Bundled UI font (also copied into the Linux port and Android assets)
build-exe.ps1                    PyInstaller build for Windows
petittracker-linux/              Linux Tkinter port, README, requirements, sound, fonts
PetitTracker-Android/            Android app (Java, API 37)
  app/src/main/java/...          TrackerService, MenuOverlay, OverlayGestures,
                                 OverlayManager, MainActivity, TutorialActivity,
                                 CodesActivity, AccentActivity, TrackerStore,
                                 UpdateManager, Fonts
  app/src/main/assets/fonts/     bundled Plus Jakarta Sans font
  app/src/main/res/               strings, styles, launcher icons, notification icon, sound
  build-apk.ps1                  SDK-tool APK build
  keystore/                      private signing key (ignored by git)
```

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- ROADMAP -->
## Roadmap

- [x] Windows desktop tracker with OTA updates
- [x] Android overlay app with movable/resizable menu and code popups
- [x] Separate daily Kept/Banned list with filters and restore
- [x] Linux Tkinter port
- [x] Android intro/permission explanations and in-app restricted-settings tutorial
- [x] Periodic and launch-time OTA checks
- [x] Server selection (EU / Asia / US / TW, HK, MO) on all platforms
- [x] Plus Jakarta Sans UI font on Windows, Android and Linux
- [ ] More physical-device testing on Android 17

See the [open issues][issues-url] for a full list of proposed features and known issues.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- CONTRIBUTING -->
## Contributing

Contributions are what make the open source community such an amazing place to learn, inspire, and create. Any contributions you make are **greatly appreciated**.

If you have a suggestion that would make this better, please fork the repo and create a pull request. You can also simply open an issue with the tag "enhancement".

1. Fork the Project
2. Create your Feature Branch (`git checkout -b feature/AmazingFeature`)
3. Commit your Changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the Branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- LICENSE -->
## License

No license file is currently included in this repository. Unless the author adds one, all rights are reserved.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- CONTACT -->
## Contact

BelkaBoi — [GitHub](https://github.com/BelkaBoi)

Project Link: [https://github.com/BelkaBoi/petittracker](https://github.com/BelkaBoi/petittracker)

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- ACKNOWLEDGMENTS -->
## Acknowledgments

* [Best-README-Template](https://github.com/othneildrew/Best-README-Template)
* [gameta.gg](https://gameta.gg/petit-planet) for the public Petit Planet offers feed
* [Img Shields](https://shields.io)
* [PyInstaller](https://pyinstaller.org)
* [Android Developer Documentation](https://developer.android.com)
* [YouTube](https://www.youtube.com) for video hosting
* [Plus Jakarta Sans](https://fonts.google.com/specimen/Plus+Jakarta+Sans) typeface (SIL Open Font License)

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- MARKDOWN LINKS & IMAGES -->
[release-shield]: https://img.shields.io/github/v/release/BelkaBoi/petittracker?style=for-the-badge
[release-url]: https://github.com/BelkaBoi/petittracker/releases/latest
[stars-shield]: https://img.shields.io/github/stars/BelkaBoi/petittracker.svg?style=for-the-badge
[stars-url]: https://github.com/BelkaBoi/petittracker/stargazers
[issues-shield]: https://img.shields.io/github/issues/BelkaBoi/petittracker.svg?style=for-the-badge
[issues-url]: https://github.com/BelkaBoi/petittracker/issues
[windows-shield]: https://img.shields.io/badge/Windows-EXE-0078D6?style=for-the-badge&logo=windows&logoColor=white
[android-shield]: https://img.shields.io/badge/Android-APK-3DDC84?style=for-the-badge&logo=android&logoColor=white
[linux-shield]: https://img.shields.io/badge/Linux-Python-FCC624?style=for-the-badge&logo=linux&logoColor=black
[python-shield]: https://img.shields.io/badge/Python-3776AB?style=for-the-badge&logo=python&logoColor=white
[python-url]: https://www.python.org/
[tkinter-shield]: https://img.shields.io/badge/Tkinter-GUI-3776AB?style=for-the-badge&logo=python&logoColor=white
[tkinter-url]: https://docs.python.org/3/library/tkinter.html
[java-shield]: https://img.shields.io/badge/Java-11-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white
[java-url]: https://www.java.com/
[android-badge-shield]: https://img.shields.io/badge/Android-SDK-3DDC84?style=for-the-badge&logo=android&logoColor=white
[android-url]: https://developer.android.com/
[windows-badge-shield]: https://img.shields.io/badge/Windows-10%2F11-0078D6?style=for-the-badge&logo=windows&logoColor=white
[windows-url]: https://www.microsoft.com/windows/
[linux-badge-shield]: https://img.shields.io/badge/Linux-X11%20%2F%20XWayland-FCC624?style=for-the-badge&logo=linux&logoColor=black
[linux-url]: https://www.kernel.org/
[github-shield]: https://img.shields.io/badge/GitHub-Releases-181717?style=for-the-badge&logo=github&logoColor=white
[font-shield]: https://img.shields.io/badge/Font-Plus%20Jakarta%20Sans-2EA44F?style=for-the-badge
[font-url]: https://fonts.google.com/specimen/Plus+Jakarta+Sans
