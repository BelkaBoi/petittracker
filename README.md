# PetitTracker — Star codes the second they drop

[![Release][release]][release-url] [![Stars][stars]][stars-url] [![Platforms: Windows · Android · Linux][platforms]][release-url]

PetitTracker watches the public **gameta.gg Petit Planet** trading feed and puts new Star Codes on your screen the moment they appear — **copy in one tap, claim the rack, done**. No refreshing the site, no spreadsheet of codes, no missed drops.

Built for anyone who plays Petit Planet and wants the good stuff (Meteorite Ore, Frostpine Wood, Tree Sap, Dracaena Wood) before someone else grabs it. On your phone over the game, or on your desktop next to it.

## Install

| Platform | Download |
|---|---|
| **Windows 10/11** | [`PetitTracker.exe`](https://github.com/BelkaBoi/petittracker/releases/latest/download/PetitTracker.exe) — run it, no setup |
| **Android 8+** | [`PetitTracker.apk`](https://github.com/BelkaBoi/petittracker/releases/latest/download/PetitTracker.apk) — sideload, allow overlays |
| **Linux (X11)** | [`petittracker-linux.tar.gz`](https://github.com/BelkaBoi/petittracker/releases/latest/download/petittracker-linux.tar.gz) — extract, `python3 petittracker.py` |

Or run from source:

```bash
git clone https://github.com/BelkaBoi/petittracker.git
cd petittracker

# Windows
python petittracker.py

# Linux
cd petittracker-linux && python3 petittracker.py
```

No account, no API key, no game login. The app only reads the public offers feed.

## Demo

<iframe width="560" height="315" src="https://www.youtube.com/embed/qpUVroPedQk?si=OYWr_OnGqgsXHtQx&amp;controls=0" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share" referrerpolicy="strict-origin-when-cross-origin" allowfullscreen></iframe>

## How it works — and how you win

PetitTracker polls the public trading feed every 5 seconds and only bothers you when there's something new:

1. Pick your server — **EU, Asia or US** — and the items you want.
2. A compact card pops up over your game: item, planet, price, amount, and the code.
3. Tap **Copy** → paste the Star Code in-game → the rack is yours. **Sold out** marks it done for the day; **Keep** saves it to your list.

New drops land as a small overlay you can drag, resize, and dismiss in one tap. Codes you've seen get a 10-minute cooldown so you're not spammed by the same rack; banned codes stay hidden until midnight, and the daily Kept/Banned list keeps a tidy record with filters, prices, and totals.

## Features

- **Instant alerts** — 5-second polling, right in front of you
- **One-tap copy** — bare code, no prefix noise
- **Server selection** — EU, Asia, US world servers
- **Kept/Banned history** — daily log with filters, restore, ban
- **Smart cooldowns** — no repeat spam, no missed racks
- **Overlay UI** (Android) — draggable, resizable cards and menu
- **Accent color** — match your setup
- **Plus Jakarta Sans** — one modern typeface across Windows, Android and Linux
- **OTA updates** — Windows self-replaces, Android installs the APK, Linux shows the archive path

## Permissions (Android)

| Permission | Why |
|---|---|
| Display over other apps | Floating menu + alert cards over the game |
| Notifications | Fallback alerts when overlays are unavailable |
| Background activity | Keeps the 5 s poll alive while you play |
| Install updates (optional) | Lets the app install OTA APKs |

If a toggle is greyed out: **App info → ⋮ → Allow restricted settings**, then retry. The in-app tutorial walks through it.

## How it works under the hood

Read-only calls to `https://gameta.gg/petit-planet`:

```text
GET /api/trading/offers?server=eu          # what's listed right now
GET /api/trading/offers/item?server=eu&id=30136   # racks for one item
```

Each rack carries `code` (the Star Code), `planet`, `price`, `n`, `at`. PetitTracker strips the server prefix, tracks what you've seen, and works purely from public data — it never touches a game account.

Tracked items: Meteorite Ore (`30136`) · Dracaena Wood (`30113`) · Tree Sap (`30031`) · Frostpine Wood (`30115`).

## Build

```powershell
# Windows EXE (Python + PyInstaller)
.\build-exe.ps1

# Android APK (SDK 37/34; keystore required for update-compatible builds)
cd PetitTracker-Android; .\build-apk.ps1
```

Linux needs no build — run `petittracker-linux/petittracker.py`.

## Contributing

Found a bug or have an idea? Open an [issue](https://github.com/BelkaBoi/petittracker/issues) or send a PR. The public API is unofficial and can change anytime — graceful failure is welcome.

## License

No license file is included; all rights reserved unless one is added.

---

[Releases](https://github.com/BelkaBoi/petittracker/releases/latest) · [GitHub](https://github.com/BelkaBoi) · [YouTube demo](https://www.youtube.com/watch?v=qpUVroPedQk)

[release]: https://img.shields.io/github/v/release/BelkaBoi/petittracker?style=flat-square
[release-url]: https://github.com/BelkaBoi/petittracker/releases/latest
[stars]: https://img.shields.io/github/stars/BelkaBoi/petittracker?style=flat-square
[stars-url]: https://github.com/BelkaBoi/petittracker/stargazers
[platforms]: https://img.shields.io/badge/Windows%20%7C%20Android%20%7C%20Linux-2.0.7-3DDC84?style=flat-square