# PetitTracker — Linux

[github.com/BelkaBoi/petittracker](https://github.com/BelkaBoi/petittracker) · [Releases](https://github.com/BelkaBoi/petittracker/releases/latest)

Linux Tkinter desktop port of PetitTracker — a **gameta.gg offers tracker** for Petit Planet. It uses the same public EU, Asia, US and TW/HK/MO trading offers feeds as the Windows and Android apps: polls every 5 seconds, shows Star Code alert cards, and keeps a daily Kept/Banned list.

## Requirements

- Python 3 with Tkinter:
  - Debian/Ubuntu: `sudo apt install python3-tk`
  - Fedora: `sudo dnf install python3-tkinter`
  - Arch: `sudo pacman -S tk`
- X11, or Wayland through XWayland (Tk runs as an X client; topmost behavior depends on the window manager/compositor).
- Optional sound: a player such as `aplay` (ALSA), `paplay` (PulseAudio/PipeWire), `mpg123`, or `ffplay` (ffmpeg). If `ffmpeg` is installed, `sound.mp3` is converted to WAV for `aplay`; otherwise the app tries the other players in order and stays silent if none is available.
- No third-party Python packages. `requirements.txt` only documents this.

## Run

```bash
cd petittracker-linux
python3 petittracker.py
```

Useful flags:

```bash
python3 petittracker.py --once        # print the current tracked racks as JSON
python3 petittracker.py --test-sound  # play the alert sound and exit after 7 s
```

## Where the codes come from

PetitTracker is a read-only client for the public **gameta.gg Petit Planet trading offers API**. It does not sign in, does not use a game account, and does not read or inject into the game client.

Base URL: `https://gameta.gg/petit-planet`

For each selected item:

1. `GET /api/trading/offers?server=eu` — server offers list (`checked` and `items` with `id`, `price`, `n`). Use `asia`, `us` or `cht` (TW, HK, MO) for the other servers (selected in the app). If the item is not listed, no detail request is made.
2. `GET /api/trading/offers/item?server=eu&id=<itemId>` — the item's `racks` array (same server value):

```json
{
  "code": "EUR-PWVM8PWE",
  "planet": "tranqulity",
  "price": 20,
  "n": 5,
  "at": "2026-12-14T16:40:02+00:00"
}
```

- `code` is the Star Code; the app strips the 2–4 letter server prefix (`EUR-`) and uses/copies the bare code.
- `planet` is the seller/planet name.
- `price` is the price per item; `n` is the amount on the rack. Cards show amount, `price/item`, and the total.

Requests use an 8-second timeout, `no-cache` headers, and a cache-busting `_=<milliseconds>` parameter.

### Tracked items

| Item ID | Item |
|---|---|
| `30136` | Meteorite Ore |
| `30113` | Dracaena Wood |
| `30031` | Tree Sap |
| `30115` | Frostpine Wood |

## Behavior

- Polls selected items every 5 seconds (at least 1 second between polls).
- Rack key is `itemId:code` (for example `30136:PWVM8PWE`).
- **Cooldown:** 10 minutes after a code is shown/copied/kept.
- **Sold out:** bans the code until the next local midnight reset.
- At local midnight `shown`, `banned`, and `history` are cleared. The daily Codes list is today's `history`.
- **Copy** copies the bare code and shows a Keep/Sold out status card. **Close & Keep** keeps the normal cooldown. **Codes list** shows Kept (all non-banned codes seen today) and Banned tabs, newest status change first, with an item filter and Restore / Ban for today actions.
- Alert cards are positioned along the right edge of the screen (vertically centered); status cards sit at the bottom right.
- Accent color is chosen with the Tk color picker and saved to `settings.json`.
- Server EU / Asia / US / TW, HK, MO is chosen in the window and saved to `settings.json`; switching it resets the current day's state.
- UI text uses the bundled **Plus Jakarta Sans** font from `fonts/PlusJakartaSans-Variable.ttf`; it is installed into `~/.fonts` on first launch if missing.

## Local files

Created next to `petittracker.py`:

- `seen-planets.json` — today's `shown`, `banned`, and `history` state.
- `settings.json` — accent color and selected server.
- `petittracker.log` — startup, polling, alerts, and update logs.
- Optional `update_config.json` — overrides `github_repo` / `asset_name`.

Single-instance lock: `$TMPDIR/petittracker.lock` (usually `/tmp/petittracker.lock`). Update log: `$TMPDIR/petittracker-update.log`.

The bundled `sound.mp3` is used first; when running from source without it, the app falls back to `~/Downloads/sound.mp3`.

## OTA updates

The app checks the public GitHub Releases feed for `BelkaBoi/petittracker` and compares the latest tag with `APP_VERSION`.

- Default Linux asset: `petittracker-linux.tar.gz` (override with `update_config.json` or `PETIT_UPDATE_REPO` / `PETIT_UPDATE_ASSET`).
- When a newer release with that asset exists, the app asks before downloading. The download is checked against the release asset size and the gzip magic bytes.
- For a script install, the archive is saved to `~/Downloads/petittracker-linux.tar.gz` and the app shows its path. Extract it over this folder to update, then restart the app. The running script does not replace itself or restart automatically.

To publish a Linux update, create a release with a higher tag (for example `v2.1.1`) and attach `petittracker-linux.tar.gz` containing this folder. Keep the asset name matching `DEFAULT_UPDATE_ASSET`.

## Limitations

- Wayland compositors may restrict always-on-top/positioning for Tk/XWayland windows; X11 sessions work best.
- Sound depends on an available system player.
- Linux OTA is manual extract-and-restart; there is no self-replacing binary.
- Relies on gameta.gg's public endpoints and response fields; a site change can break polling until parsers are updated.
- Not affiliated with gameta.gg or Petit Planet. No gameta.gg login, trading, or automated in-game actions are implemented.
- Public GitHub releases only; private repository authentication is not implemented.
