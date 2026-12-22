import base64
import ctypes
import json
import os
import queue
import re
import shutil
import socket
import struct
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.request
import webbrowser
from datetime import date, datetime, timezone

import tkinter as tk
from tkinter import colorchooser, messagebox

APP_NAME = "PetitTracker"
APP_AUTHOR = "Belka"
APP_AUTHOR_URL = "https://belka.eu.org"
APP_AUTHOR_LABEL = "by Belka · belka.eu.org"
APP_VERSION = "2.2.2"
BASE = "https://gameta.gg/petit-planet"
SERVER = "eu"
FONT_FAMILY = "Plus Jakarta Sans"
SERVERS = [
    {"id": "eu", "label": "EU"},
    {"id": "asia", "label": "Asia"},
    {"id": "us", "label": "US"},
    {"id": "cht", "label": "TW, HK, MO"},
]


def server_label(server_id):
    return next(
        (entry["label"] for entry in SERVERS if entry["id"] == server_id),
        server_id.upper(),
    )
ITEMS = [
    {"id": 30136, "name": "Meteorite Ore", "short": "Ore"},
    {"id": 30113, "name": "Dracaena Wood", "short": "Wood"},
    {"id": 30031, "name": "Tree Sap", "short": "Sap"},
    {"id": 30115, "name": "Frostpine Wood", "short": "Frost"},
    {"id": 30106, "name": "Ginkgo Wood", "short": "Ginkgo"},
    {"id": 30107, "name": "Fir Wood", "short": "Fir"},
]
POLL_SECONDS = 5
COOLDOWN_SECONDS = 600
UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/150.0.0.0 Safari/537.36"
)

if getattr(sys, "frozen", False):
    APP_DIR = os.path.dirname(os.path.abspath(sys.executable))
    RESOURCE_DIR = getattr(sys, "_MEIPASS", APP_DIR)
else:
    APP_DIR = os.path.dirname(os.path.abspath(__file__))
    RESOURCE_DIR = APP_DIR

STATE_PATH = os.path.join(APP_DIR, "seen-planets.json")
SETTINGS_PATH = os.path.join(APP_DIR, "settings.json")
LOG_PATH = os.path.join(APP_DIR, "petittracker.log")
UPDATE_CONFIG_PATH = os.path.join(APP_DIR, "update_config.json")
UPDATE_LOG_PATH = os.path.join(tempfile.gettempdir(), "petittracker-update.log")
DEFAULT_UPDATE_REPO = "BelkaBoi/petittracker"
DEFAULT_UPDATE_ASSET = "PetitTracker.exe"
BUNDLED_SOUND = os.path.join(RESOURCE_DIR, "sound.mp3")
SOUND_PATH = (
    BUNDLED_SOUND
    if os.path.exists(BUNDLED_SOUND)
    else os.path.join(os.path.expanduser("~"), "Downloads", "sound.mp3")
)
FFMPEG = shutil.which("ffmpeg")
MUTEX_HANDLE = None

BG = "#1e1f22"
PANEL = "#2b2d31"
FG = "#f2f3f5"
MUTED = "#a9adb5"
DEFAULT_ACCENT = "#f5c542"
ACCENT = DEFAULT_ACCENT
DANGER = "#ff8a80"
DANGER_BG = "#c0392b"


def load_embedded_font():
    candidates = [
        os.path.join(RESOURCE_DIR, "fonts", "PlusJakartaSans-Variable.ttf"),
        os.path.join(APP_DIR, "fonts", "PlusJakartaSans-Variable.ttf"),
    ]
    font_path = next((path for path in candidates if os.path.exists(path)), None)
    if not font_path:
        return False
    if sys.platform == "win32":
        try:
            import ctypes

            added = ctypes.windll.gdi32.AddFontResourceExW(font_path, 0x10, 0)
            if added == 0:
                added = ctypes.windll.gdi32.AddFontResourceW(font_path)
            return added > 0
        except Exception:
            return False
    try:
        fonts_dir = os.path.join(os.path.expanduser("~"), ".fonts")
        os.makedirs(fonts_dir, exist_ok=True)
        target = os.path.join(fonts_dir, "PlusJakartaSans-Variable.ttf")
        if not os.path.exists(target) or os.path.getmtime(target) < os.path.getmtime(font_path):
            shutil.copy2(font_path, target)
        subprocess.run(
            ["fc-cache", "-f", fonts_dir],
            timeout=15,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )
        return True
    except Exception:
        return False


def normalize_hex(value, fallback=DEFAULT_ACCENT):
    text = str(value or "").strip()
    if re.fullmatch(r"#[0-9a-fA-F]{6}", text):
        return text.lower()
    return fallback


def mix_hex(color, other, amount):
    color = normalize_hex(color)
    other = normalize_hex(other)
    a = tuple(int(color[index : index + 2], 16) for index in (1, 3, 5))
    b = tuple(int(other[index : index + 2], 16) for index in (1, 3, 5))
    mixed = tuple(round(x + (y - x) * amount) for x, y in zip(a, b))
    return "#{:02x}{:02x}{:02x}".format(*mixed)


def accent_active(color):
    return mix_hex(color, "#ffffff", 0.18)


def text_on(color):
    color = normalize_hex(color)
    r, g, b = (int(color[index : index + 2], 16) for index in (1, 3, 5))
    luminance = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255
    return "#1e1f22" if luminance > 0.58 else "#ffffff"


def load_settings():
    try:
        with open(SETTINGS_PATH, encoding="utf-8-sig") as f:
            data = json.load(f)
        server_id = str(data.get("server") or "eu").lower().strip()
        if not any(entry["id"] == server_id for entry in SERVERS):
            server_id = "eu"
        return {
            "accent": normalize_hex(data.get("accent")),
            "server": server_id,
        }
    except Exception:
        return {"accent": DEFAULT_ACCENT, "server": "eu"}


def save_settings(settings):
    try:
        temp_path = SETTINGS_PATH + ".tmp"
        with open(temp_path, "w", encoding="utf-8") as f:
            json.dump(
                {
                    "accent": normalize_hex(settings.get("accent")),
                    "server": settings.get("server") or "eu",
                },
                f,
                indent=2,
            )
        os.replace(temp_path, SETTINGS_PATH)
    except OSError:
        pass


def log(message):
    try:
        with open(LOG_PATH, "a", encoding="utf-8") as f:
            f.write(f"{datetime.now():%Y-%m-%d %H:%M:%S} {message}\n")
    except OSError:
        pass


def ensure_sound_wav():
    if not FFMPEG or not os.path.exists(SOUND_PATH):
        return None
    cache_dir = os.path.join(tempfile.gettempdir(), "gigatool")
    wav_path = os.path.join(cache_dir, "sound-alert.wav")
    try:
        if (
            os.path.exists(wav_path)
            and os.path.getmtime(wav_path) >= os.path.getmtime(SOUND_PATH)
        ):
            return wav_path
        os.makedirs(cache_dir, exist_ok=True)
        subprocess.run(
            [
                FFMPEG,
                "-y",
                "-hide_banner",
                "-loglevel",
                "error",
                "-i",
                SOUND_PATH,
                "-map",
                "0:a:0",
                "-c:a",
                "pcm_s16le",
                wav_path,
            ],
            check=True,
            timeout=10,
            creationflags=0x08000000,
        )
        return wav_path
    except Exception as exc:
        log(f"sound: conversion failed: {exc}")
        return None


def play_sound():
    if sys.platform != "win32" or not os.path.exists(SOUND_PATH):
        return
    wav_path = ensure_sound_wav()
    if wav_path:
        try:
            import winsound

            winsound.PlaySound(wav_path, winsound.SND_FILENAME | winsound.SND_ASYNC)
            log("sound: wav")
            return
        except Exception as exc:
            log(f"sound: wav {exc}")
    try:
        winmm = ctypes.windll.winmm
        alias = "petittracker_alert"
        winmm.mciSendStringW(f"close {alias}", None, 0, None)
        result = winmm.mciSendStringW(
            f'open "{SOUND_PATH}" type mpegvideo alias {alias}', None, 0, None
        )
        if result != 0:
            log(f"sound: open returned code {result}")
            return
        winmm.mciSendStringW(f"set {alias} volume to 1000", None, 0, None)
        result = winmm.mciSendStringW(f"play {alias}", None, 0, None)
        if result != 0:
            log(f"sound: play returned code {result}")
        else:
            log("sound: play")
    except Exception as exc:
        log(f"sound: {exc}")


def acquire_single_instance():
    global MUTEX_HANDLE
    kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    kernel32.CreateMutexW.argtypes = [ctypes.c_void_p, ctypes.c_bool, ctypes.c_wchar_p]
    kernel32.CreateMutexW.restype = ctypes.c_void_p
    kernel32.CloseHandle.argtypes = [ctypes.c_void_p]
    handle = kernel32.CreateMutexW(None, False, "PetitTrackerByBelkaMutex")
    if not handle:
        return False
    if ctypes.get_last_error() == 183:
        kernel32.CloseHandle(handle)
        return False
    MUTEX_HANDLE = handle
    return True


def fetch_json(path, timeout=8, bust=False):
    if bust:
        separator = "&" if "?" in path else "?"
        path = f"{path}{separator}_={int(time.time() * 1000)}"
    return fetch_url_json(BASE + path, timeout)


SITE_COOKIE = ""
BROWSER_PROFILE_DIR = os.path.join(tempfile.gettempdir(), "petittracker-browser-profile")
BROWSER_CHECK_URL = "https://gameta.gg/petit-planet/trading/"


def fetch_url_json(url, timeout=8):
    headers = {
        "User-Agent": UA,
        "Accept": "application/json",
        "Cache-Control": "no-cache, no-store, max-age=0",
        "Pragma": "no-cache",
    }
    if SITE_COOKIE and url.startswith("https://gameta.gg/"):
        headers["Cookie"] = SITE_COOKIE
    request = urllib.request.Request(url, headers=headers)
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return json.loads(response.read().decode("utf-8"))


def find_system_browser():
    if sys.platform == "win32":
        local = os.environ.get("LOCALAPPDATA", "")
        program_files = os.environ.get("PROGRAMFILES", r"C:\Program Files")
        program_files_x86 = os.environ.get("PROGRAMFILES(X86)", r"C:\Program Files (x86)")
        candidates = [
            os.path.join(local, "Google", "Chrome", "Application", "chrome.exe"),
            os.path.join(program_files, "Google", "Chrome", "Application", "chrome.exe"),
            os.path.join(program_files_x86, "Google", "Chrome", "Application", "chrome.exe"),
            os.path.join(program_files_x86, "Microsoft", "Edge", "Application", "msedge.exe"),
            os.path.join(program_files, "Microsoft", "Edge", "Application", "msedge.exe"),
            os.path.join(local, "Microsoft", "Edge", "Application", "msedge.exe"),
            os.path.join(local, "BraveSoftware", "Brave-Browser", "Application", "brave.exe"),
            os.path.join(program_files, "BraveSoftware", "Brave-Browser", "Application", "brave.exe"),
        ]
        for path in candidates:
            if path and os.path.exists(path):
                return path
        return None
    for name in (
        "google-chrome",
        "google-chrome-stable",
        "chromium",
        "chromium-browser",
        "microsoft-edge",
        "brave-browser",
    ):
        path = shutil.which(name)
        if path:
            return path
    return None


def free_local_port():
    sock = socket.socket()
    try:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]
    finally:
        sock.close()


class CdpSocket:
    def __init__(self, url):
        rest = url[5:]
        hostport, _, path = rest.partition("/")
        host, _, port = hostport.partition(":")
        self.sock = socket.create_connection((host, int(port)), timeout=6)
        key = base64.b64encode(os.urandom(16)).decode()
        self.sock.sendall(
            (
                f"GET /{path} HTTP/1.1\r\nHost: {hostport}\r\nUpgrade: websocket\r\n"
                f"Connection: Upgrade\r\nSec-WebSocket-Key: {key}\r\n"
                "Sec-WebSocket-Version: 13\r\n\r\n"
            ).encode()
        )
        buffer = b""
        while b"\r\n\r\n" not in buffer:
            chunk = self.sock.recv(4096)
            if not chunk:
                raise OSError("CDP socket closed")
            buffer += chunk
        head, _, self.buffer = buffer.partition(b"\r\n\r\n")
        if b" 101 " not in head.split(b"\r\n")[0]:
            raise OSError("CDP handshake failed")

    def _write_frame(self, opcode, payload):
        header = bytearray([0x80 | opcode])
        size = len(payload)
        if size < 126:
            header.append(0x80 | size)
        elif size < 65536:
            header.append(0x80 | 126)
            header += struct.pack(">H", size)
        else:
            header.append(0x80 | 127)
            header += struct.pack(">Q", size)
        mask = os.urandom(4)
        header += mask
        masked = bytes(byte ^ mask[index % 4] for index, byte in enumerate(payload))
        self.sock.sendall(bytes(header) + masked)

    def send(self, message):
        self._write_frame(0x1, json.dumps(message).encode("utf-8"))

    def _read_exact(self, size):
        while len(self.buffer) < size:
            chunk = self.sock.recv(65536)
            if not chunk:
                raise OSError("CDP socket closed")
            self.buffer += chunk
        data, self.buffer = self.buffer[:size], self.buffer[size:]
        return data

    def recv(self):
        fragments = []
        while True:
            first, second = self._read_exact(2)
            fin = first & 0x80
            opcode = first & 0x0F
            masked = second & 0x80
            length = second & 0x7F
            if length == 126:
                length = struct.unpack(">H", self._read_exact(2))[0]
            elif length == 127:
                length = struct.unpack(">Q", self._read_exact(8))[0]
            mask = self._read_exact(4) if masked else None
            payload = self._read_exact(length)
            if mask:
                payload = bytes(
                    byte ^ mask[index % 4] for index, byte in enumerate(payload)
                )
            if opcode == 0x9:
                self._write_frame(0xA, payload)
                continue
            if opcode == 0xA:
                continue
            if opcode == 0x8:
                raise OSError("CDP socket closed")
            fragments.append(payload)
            if fin:
                return b"".join(fragments).decode("utf-8", "replace")

    def close(self):
        try:
            self.sock.close()
        except OSError:
            pass


def cdp_gameta_cookie(port):
    with urllib.request.urlopen(
        f"http://127.0.0.1:{port}/json/list", timeout=2
    ) as response:
        targets = json.loads(response.read().decode("utf-8"))
    pages = [
        target
        for target in targets
        if target.get("type") == "page"
        and "gameta.gg" in (target.get("url") or "")
    ]
    if not pages:
        return ""
    socket_client = CdpSocket(pages[0]["webSocketDebuggerUrl"])
    try:
        socket_client.send({"id": 1, "method": "Network.getAllCookies"})
        cookies = []
        deadline = time.time() + 5
        while time.time() < deadline:
            message = json.loads(socket_client.recv())
            if message.get("id") == 1:
                cookies = message.get("result", {}).get("cookies", [])
                break
    finally:
        socket_client.close()
    gameta = [
        cookie
        for cookie in cookies
        if (cookie.get("domain") or "").lstrip(".").endswith("gameta.gg")
    ]
    if not any(cookie.get("name") == "pp_pass" for cookie in gameta):
        return ""
    return "; ".join(f"{cookie['name']}={cookie['value']}" for cookie in gameta)


class BrowserCheck:
    def __init__(self):
        self.process = None
        self.port = None

    def running(self):
        return self.process is not None and self.process.poll() is None

    def start(self):
        if self.running():
            return True, "Browser is already open. Pass the check in it."
        browser = find_system_browser()
        if not browser:
            return False, "No Chrome, Edge or Chromium browser found."
        self.port = free_local_port()
        os.makedirs(BROWSER_PROFILE_DIR, exist_ok=True)
        args = [
            browser,
            f"--remote-debugging-port={self.port}",
            f"--user-data-dir={BROWSER_PROFILE_DIR}",
            "--no-first-run",
            "--no-default-browser-check",
            "--window-size=1000,800",
            BROWSER_CHECK_URL,
        ]
        creationflags = 0x08000000 if sys.platform == "win32" else 0
        self.process = subprocess.Popen(
            args,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            creationflags=creationflags,
        )
        log(f"browser check: opened {os.path.basename(browser)} on port {self.port}")
        threading.Thread(
            target=self._watch, args=(self.process, self.port), daemon=True
        ).start()
        return True, "Browser opened. Pass the check there; tracking resumes automatically."

    def _watch(self, process, port):
        global SITE_COOKIE
        while process.poll() is None:
            try:
                cookie = cdp_gameta_cookie(port)
                if cookie and cookie != SITE_COOKIE:
                    SITE_COOKIE = cookie
                    log("browser check: pp_pass cookie received")
            except Exception:
                pass
            time.sleep(2)


BROWSER_CHECK = BrowserCheck()


def start_browser_check():
    return BROWSER_CHECK.start()


def clean_code(code):
    return re.sub(r"^[A-Za-z]{2,4}-", "", (code or "").strip())


def state_key(code):
    code = str(code)
    return code if ":" in code else f"30136:{code}"


def split_key(key):
    key = state_key(key)
    item_id, _, code = key.partition(":")
    try:
        parsed_id = int(item_id)
    except ValueError:
        parsed_id = 30136
    return parsed_id, code


def item_by_id(item_id):
    return next((item for item in ITEMS if item["id"] == item_id), None)


def entry_times(entry):
    return int(entry.get("first_seen") or 0), int(entry.get("last_seen") or 0)


def make_history_entry(key, raw=None, fallback_now=None):
    item_id, bare_code = split_key(key)
    item = item_by_id(item_id)
    raw = raw if isinstance(raw, dict) else {}
    now = time.time() if fallback_now is None else fallback_now
    first_seen = float(raw.get("first_seen") or raw.get("last_seen") or now)
    last_seen = float(raw.get("last_seen") or raw.get("first_seen") or now)
    status_at = float(raw.get("status_at") or raw.get("last_seen") or now)
    price = raw.get("price")
    amount = raw.get("amount", raw.get("n"))
    return {
        "key": key,
        "item_id": item_id,
        "item_name": raw.get("item_name") or (item["name"] if item else f"Item {item_id}"),
        "planet": raw.get("planet") or "—",
        "code": raw.get("code") or bare_code,
        "amount": amount,
        "price": price,
        "first_seen": first_seen,
        "last_seen": last_seen,
        "status_at": status_at,
    }


def load_state():
    empty = ({}, set(), {})
    try:
        with open(STATE_PATH, encoding="utf-8") as f:
            data = json.load(f)
        stored_date = data.get("date")
        if stored_date and stored_date != date.today().isoformat():
            return empty
        now = time.time()
        shown_raw = data.get("shown")
        shown = {}
        if isinstance(shown_raw, dict):
            shown = {
                state_key(code): float(ts)
                for code, ts in shown_raw.items()
                if now - float(ts) < COOLDOWN_SECONDS
            }
        banned_raw = data.get("banned")
        if banned_raw is None:
            banned_raw = data.get("blocked") or []
        banned = {state_key(code) for code in banned_raw}
        history = {}
        history_raw = data.get("history")
        if isinstance(history_raw, dict):
            for key, raw in history_raw.items():
                normalized_key = state_key(key)
                history[normalized_key] = make_history_entry(normalized_key, raw, now)
        elif isinstance(history_raw, list):
            for raw in history_raw:
                if not isinstance(raw, dict):
                    continue
                key = raw.get("key")
                if not key and raw.get("code") is not None:
                    key = f"{raw.get('item_id', 30136)}:{clean_code(raw.get('code'))}"
                if key:
                    normalized_key = state_key(key)
                    history[normalized_key] = make_history_entry(normalized_key, raw, now)
        for key in set(shown) | banned:
            if key not in history:
                history[key] = make_history_entry(
                    key, {"first_seen": shown.get(key, now), "status_at": shown.get(key, now)}, now
                )
        return shown, banned, history
    except Exception:
        return empty


def save_state(shown, banned, history):
    now = time.time()
    active = {
        code: ts for code, ts in shown.items() if now - ts < COOLDOWN_SECONDS
    }
    clean_history = {}
    for key, entry in history.items():
        if isinstance(entry, dict):
            clean_history[key] = entry
    temp_path = STATE_PATH + ".tmp"
    try:
        with open(temp_path, "w", encoding="utf-8") as f:
            json.dump(
                {
                    "date": date.today().isoformat(),
                    "shown": active,
                    "banned": sorted(banned),
                    "blocked": sorted(banned),
                    "history": clean_history,
                },
                f,
                ensure_ascii=False,
                indent=2,
            )
        os.replace(temp_path, STATE_PATH)
    except OSError as exc:
        log(f"state save failed: {exc}")


def collect_new(racks, shown, banned, history, now, item):
    new = []
    changed = False
    item_id = item["id"]
    item_name = item["name"]
    for rack in racks:
        planet = (rack.get("planet") or "").strip()
        code = clean_code(rack.get("code"))
        if not planet or not code:
            continue
        key = f"{item_id}:{code}"
        amount = rack.get("n")
        price = rack.get("price")
        entry = history.get(key)
        if entry is None:
            entry = make_history_entry(
                key,
                {
                    "item_name": item_name,
                    "planet": planet,
                    "code": code,
                    "amount": amount,
                    "price": price,
                    "first_seen": now,
                    "last_seen": now,
                    "status_at": now,
                },
                now,
            )
            history[key] = entry
            changed = True
        else:
            updates = {
                "item_name": item_name,
                "planet": planet,
                "code": code,
                "amount": amount,
                "price": price,
            }
            for field, value in updates.items():
                if value is not None and entry.get(field) != value:
                    entry[field] = value
                    changed = True
            if entry.get("last_seen") != now:
                entry["last_seen"] = now
            if not entry.get("status_at"):
                entry["status_at"] = now
                changed = True
        if key in banned:
            continue
        if now - shown.get(key, 0) < COOLDOWN_SECONDS:
            continue
        shown[key] = now
        changed = True
        new.append(
            {
                "key": key,
                "item_id": item_id,
                "item_name": item_name,
                "planet": planet,
                "code": code,
                "amount": amount,
                "price": price,
            }
        )
    return new, changed


def fetch_racks(item_id):
    offers = fetch_json(f"/api/trading/offers?server={SERVER}", bust=True)
    items = offers.get("items", [])
    entry = next((item for item in items if item.get("id") == item_id), None)
    if entry is None:
        return [], None, offers
    detail = fetch_json(
        f"/api/trading/offers/item?server={SERVER}&id={item_id}", bust=True
    )
    return detail.get("racks", []), entry, offers


def site_time(value):
    try:
        return datetime.fromisoformat(value).astimezone().strftime("%H:%M:%S")
    except Exception:
        return "—"


STALE_AFTER_SECONDS = 120


def checked_is_stale(value, threshold=STALE_AFTER_SECONDS):
    try:
        checked = datetime.fromisoformat(value)
        if checked.tzinfo is None:
            checked = checked.replace(tzinfo=timezone.utc)
        return (datetime.now(timezone.utc) - checked).total_seconds() > threshold
    except Exception:
        return True


def format_time(ts):
    try:
        return datetime.fromtimestamp(float(ts)).strftime("%H:%M:%S")
    except Exception:
        return "—"


def format_amount_price(entry, include_total=False):
    amount = entry.get("amount")
    price = entry.get("price")
    amount_text = f"Amount: {amount}" if amount is not None else "Amount: —"
    price_text = f"Price: {price}/item" if price is not None else "Price: —/item"
    text = f"{amount_text} · {price_text}"
    if include_total and isinstance(amount, (int, float)) and isinstance(price, (int, float)):
        total = amount * price
        if isinstance(total, float) and total.is_integer():
            total = int(total)
        text += f" · Total: {total}"
    return text


class Tracker(threading.Thread):
    def __init__(self, events, item_ids):
        super().__init__(daemon=True)
        self.events = events
        self.stopped = threading.Event()
        self.item_ids = list(item_ids)
        self.shown, self.banned, self.history = load_state()
        self.state_lock = threading.Lock()
        self.revision = 0

    def run(self):
        self.save_now()
        current_day = date.today()
        while not self.stopped.is_set():
            started = time.time()
            if date.today() != current_day:
                with self.state_lock:
                    current_day = date.today()
                    self.shown.clear()
                    self.banned.clear()
                    self.history.clear()
                    self.revision += 1
                    save_state(self.shown, self.banned, self.history)
                log("midnight: cooldown, banned list and history cleared")
            item_ids = list(self.item_ids)
            selected = [item for item in ITEMS if item["id"] in item_ids]
            results = []
            for item in selected:
                try:
                    racks, entry, offers = fetch_racks(item["id"])
                    results.append(
                        {
                            "item_id": item["id"],
                            "item_name": item["name"],
                            "short": item.get("short", item["name"]),
                            "entry": entry,
                            "racks": len(racks),
                            "total": len(offers.get("items", [])),
                            "checked": offers.get("checked"),
                            "stale": checked_is_stale(offers.get("checked")),
                            "_racks": racks,
                        }
                    )
                except Exception as exc:
                    log(f"poll error ({item['name']}): {exc}")
                    results.append(
                        {
                            "item_id": item["id"],
                            "item_name": item["name"],
                            "short": item.get("short", item["name"]),
                            "error": str(exc),
                        }
                    )
            now = time.time()
            new = []
            changed = False
            with self.state_lock:
                for result in results:
                    racks = result.pop("_racks", None)
                    if racks is None or result.get("stale"):
                        continue
                    fresh, was_changed = collect_new(
                        racks,
                        self.shown,
                        self.banned,
                        self.history,
                        now,
                        {
                            "id": result["item_id"],
                            "name": result["item_name"],
                        },
                    )
                    new.extend(fresh)
                    changed = changed or was_changed
                for code, ts in list(self.shown.items()):
                    if now - ts >= COOLDOWN_SECONDS:
                        del self.shown[code]
                        changed = True
                if new or changed:
                    self.revision += 1
                    save_state(self.shown, self.banned, self.history)
                cooldown_count = len(self.shown)
                banned_count = len(self.banned)
            if new:
                log(
                    "new codes: "
                    + ", ".join(
                        f"{r['item_name']} {r['planet']} {r['code']}"
                        for r in new
                    )
                )
            self.events.put(
                (
                    "tick",
                    {
                        "time": datetime.now().strftime("%H:%M:%S"),
                        "mode_ids": [item["id"] for item in selected],
                        "results": results,
                        "new": new,
                        "cooldown": cooldown_count,
                        "banned": banned_count,
                    },
                )
            )
            wait = POLL_SECONDS - (time.time() - started)
            self.stopped.wait(max(1.0, wait))

    def save_now(self):
        with self.state_lock:
            save_state(self.shown, self.banned, self.history)

    def keep(self, key):
        now = time.time()
        with self.state_lock:
            self.banned.discard(key)
            self.shown[key] = now
            entry = self.history.get(key)
            if entry:
                entry["status_at"] = now
            self.revision += 1
            save_state(self.shown, self.banned, self.history)
        log(f"keep: {key}")

    def ban(self, key):
        now = time.time()
        with self.state_lock:
            self.shown.pop(key, None)
            self.banned.add(key)
            entry = self.history.get(key)
            if entry:
                entry["status_at"] = now
            self.revision += 1
            save_state(self.shown, self.banned, self.history)
        log(f"banned: {key}")

    def codes_snapshot(self):
        with self.state_lock:
            result = []
            for key, entry in self.history.items():
                copy = dict(entry)
                copy["key"] = key
                copy["banned"] = key in self.banned
                result.append(copy)
            return result

    def reset_for_server(self):
        with self.state_lock:
            self.shown.clear()
            self.banned.clear()
            self.history.clear()
            self.revision += 1
            save_state(self.shown, self.banned, self.history)
        log(f"server switched to {server_label(SERVER)}: state reset")

    def stop(self):
        self.stopped.set()


class Popup:
    WIDTH = 380
    HEIGHT = 212

    def __init__(self, app, rack, mode):
        self.app = app
        self.rack = rack
        self.item_name = rack["item_name"]
        self.key = rack["key"]
        self.planet = rack["planet"]
        self.code = rack["code"]
        self.mode = mode
        self.win = tk.Toplevel(app.root)
        self.win.withdraw()
        self.win.title(f"{self.item_name} · {rack['planet']}")
        self.win.overrideredirect(True)
        self.win.configure(bg=PANEL)
        self.win.attributes("-topmost", True)
        self.win.protocol("WM_DELETE_WINDOW", self.close_keep)

        title = tk.Frame(self.win, bg=PANEL)
        title.pack(fill="x", padx=14, pady=(12, 0))
        self.title_label = tk.Label(
            title,
            text=self.item_name,
            bg=PANEL,
            fg=ACCENT,
            font=(FONT_FAMILY, 14, "bold"),
        )
        self.title_label.pack(side="left")
        tk.Label(
            title,
            text=rack["planet"],
            bg=PANEL,
            fg=FG,
            font=(FONT_FAMILY, 10),
        ).pack(side="right")

        code_row = tk.Frame(self.win, bg=PANEL)
        code_row.pack(fill="x", padx=14, pady=(6, 2))
        tk.Label(
            code_row,
            text=rack["code"],
            bg=PANEL,
            fg="#ffffff",
            font=("Consolas", 24, "bold"),
        ).pack(side="left")

        meta = tk.Label(
            self.win,
            text=format_amount_price(rack),
            bg=PANEL,
            fg=MUTED,
            font=(FONT_FAMILY, 9),
        )
        meta.pack(anchor="w", padx=14)

        buttons = tk.Frame(self.win, bg=PANEL)
        buttons.pack(fill="x", padx=14, pady=10)
        self.copy_button = tk.Button(
            buttons,
            text="Copy",
            bg=ACCENT,
            fg=text_on(ACCENT),
            activebackground=accent_active(ACCENT),
            activeforeground=text_on(ACCENT),
            relief="flat",
            font=(FONT_FAMILY, 10, "bold"),
            padx=16,
            pady=4,
            cursor="hand2",
            command=lambda: self.copy(rack["code"]),
        )
        self.copy_button.pack(side="left")
        tk.Button(
            buttons,
            text="Close & Keep",
            bg=PANEL,
            fg=FG,
            activebackground="#3a3d43",
            activeforeground=FG,
            relief="flat",
            font=(FONT_FAMILY, 10),
            padx=12,
            pady=4,
            cursor="hand2",
            command=self.close_keep,
        ).pack(side="right")

        self.win.update_idletasks()
        self.width = max(Popup.WIDTH, self.win.winfo_reqwidth())
        self.height = max(Popup.HEIGHT, self.win.winfo_reqheight() + 6)

    def apply_accent(self, color):
        self.title_label.config(fg=color)
        self.copy_button.config(
            bg=color,
            fg=text_on(color),
            activebackground=accent_active(color),
            activeforeground=text_on(color),
        )

    def copy(self, code):
        self.win.clipboard_clear()
        self.win.clipboard_append(code)
        self.win.update()
        self.close(copied=True)

    def close_keep(self):
        self.app.keep_code(self.key)
        self.close()

    def close(self, copied=False):
        if self.win.winfo_exists():
            self.win.destroy()
        self.app.forget_popup(self, copied)


class CheckPopup:
    WIDTH = 380

    def __init__(self, app):
        self.app = app
        self.win = tk.Toplevel(app.root)
        self.win.withdraw()
        self.win.title("Browser check required")
        self.win.overrideredirect(True)
        self.win.configure(bg=PANEL)
        self.win.attributes("-topmost", True)
        self.win.protocol("WM_DELETE_WINDOW", self.dismiss)

        self.title_label = tk.Label(
            self.win,
            text="Browser check required",
            bg=PANEL,
            fg=DANGER,
            font=(FONT_FAMILY, 14, "bold"),
            anchor="w",
        )
        self.title_label.pack(fill="x", padx=14, pady=(12, 0))
        self.message = tk.Label(
            self.win,
            text="",
            bg=PANEL,
            fg=FG,
            font=(FONT_FAMILY, 9),
            justify="left",
            anchor="w",
            wraplength=344,
        )
        self.message.pack(fill="x", padx=14, pady=(6, 0))
        self.hint = tk.Label(
            self.win,
            text="Pass the check in the opened browser; tracking resumes automatically.",
            bg=PANEL,
            fg=MUTED,
            font=(FONT_FAMILY, 8),
            justify="left",
            anchor="w",
            wraplength=344,
        )
        self.hint.pack(fill="x", padx=14, pady=(4, 0))

        buttons = tk.Frame(self.win, bg=PANEL)
        buttons.pack(fill="x", padx=14, pady=10)
        self.check_button = tk.Button(
            buttons,
            text="Pass browser check",
            bg=ACCENT,
            fg=text_on(ACCENT),
            activebackground=accent_active(ACCENT),
            activeforeground=text_on(ACCENT),
            relief="flat",
            font=(FONT_FAMILY, 10, "bold"),
            padx=14,
            pady=4,
            cursor="hand2",
            command=self.open_check,
        )
        self.check_button.pack(side="left")
        tk.Button(
            buttons,
            text="Later",
            bg=PANEL,
            fg=FG,
            activebackground="#3a3d43",
            activeforeground=FG,
            relief="flat",
            font=(FONT_FAMILY, 9),
            padx=12,
            pady=4,
            cursor="hand2",
            command=self.dismiss,
        ).pack(side="right")
        self.win.update_idletasks()
        self.width = max(CheckPopup.WIDTH, self.win.winfo_reqwidth())
        self.height = max(150, self.win.winfo_reqheight() + 6)

    def set_checked(self, checked_text):
        self.message.config(
            text=(
                f"Site data is stale (checked {checked_text}).\n"
                "gameta.gg now requires a browser check before live offers load."
            )
        )

    def open_check(self):
        ok, note = start_browser_check()
        self.hint.config(text=note, fg=MUTED if ok else DANGER)
        log("check popup: browser check requested")

    def apply_accent(self, color):
        self.title_label.config(fg=color)
        self.check_button.config(
            bg=color,
            fg=text_on(color),
            activebackground=accent_active(color),
            activeforeground=text_on(color),
        )

    def dismiss(self):
        if self.win.winfo_exists():
            self.win.destroy()
        self.app.dismiss_check_popup()

    def close(self):
        if self.win.winfo_exists():
            self.win.destroy()
        self.app.forget_check_popup()


class StatusPanel:
    WIDTH = 330
    HEIGHT = 106

    def __init__(self, app, rack):
        self.app = app
        self.rack = rack
        self.item_name = rack["item_name"]
        self.planet = rack["planet"]
        self.code = rack["code"]
        self.key = rack["key"]
        self.win = tk.Toplevel(app.root)
        self.win.withdraw()
        self.win.overrideredirect(True)
        self.win.attributes("-topmost", True)
        self.win.configure(
            bg=PANEL, highlightthickness=1, highlightbackground="#3a3d43"
        )

        self.item_label = tk.Label(
            self.win,
            text=self.item_name,
            bg=PANEL,
            fg=ACCENT,
            font=(FONT_FAMILY, 10, "bold"),
            anchor="w",
        )
        self.item_label.pack(fill="x", padx=10, pady=(7, 0))
        tk.Label(
            self.win,
            text=f"{self.planet} · {self.code}",
            bg=PANEL,
            fg=MUTED,
            font=(FONT_FAMILY, 8),
            anchor="w",
        ).pack(fill="x", padx=10, pady=(0, 1))
        tk.Label(
            self.win,
            text=format_amount_price(rack),
            bg=PANEL,
            fg=MUTED,
            font=(FONT_FAMILY, 8),
            anchor="w",
        ).pack(fill="x", padx=10, pady=(0, 2))

        buttons = tk.Frame(self.win, bg=PANEL)
        buttons.pack(fill="x", padx=10, pady=(0, 7))
        tk.Button(
            buttons,
            text="Keep",
            bg=PANEL,
            fg=FG,
            activebackground="#3a3d43",
            activeforeground=FG,
            relief="flat",
            font=(FONT_FAMILY, 9),
            padx=14,
            pady=2,
            cursor="hand2",
            command=self.keep,
        ).pack(side="left")
        tk.Button(
            buttons,
            text="Sold out",
            bg=DANGER_BG,
            fg="#ffffff",
            activebackground="#e74c3c",
            activeforeground="#ffffff",
            relief="flat",
            font=(FONT_FAMILY, 9, "bold"),
            padx=14,
            pady=2,
            cursor="hand2",
            command=self.sold_out,
        ).pack(side="right")

        self.win.update_idletasks()
        self.width = max(StatusPanel.WIDTH, self.win.winfo_reqwidth())
        self.height = max(StatusPanel.HEIGHT, self.win.winfo_reqheight() + 6)

    def apply_accent(self, color):
        self.item_label.config(fg=color)

    def keep(self):
        self.app.keep_code(self.key)
        self.close()

    def sold_out(self):
        self.app.ban_code(self.key)
        self.close()

    def close(self):
        if self.win.winfo_exists():
            self.win.destroy()
        self.app.forget_status_panel(self)


class CodesWindow:
    def __init__(self, app):
        self.app = app
        self.tab = "kept"
        self.filter_id = None
        self._signature = None
        self.win = tk.Toplevel(app.root)
        self.win.title("Codes — current base")
        self.win.geometry("720x650+70+60")
        self.win.configure(bg=BG)
        self.win.protocol("WM_DELETE_WINDOW", self.close)

        header = tk.Frame(self.win, bg=BG)
        header.pack(fill="x", padx=16, pady=(12, 0))
        self.title_label = tk.Label(
            header,
            text="Codes · current base",
            bg=BG,
            fg=ACCENT,
            font=(FONT_FAMILY, 15, "bold"),
        )
        self.title_label.pack(side="left")
        tk.Button(
            header,
            text="Close",
            bg=PANEL,
            fg=FG,
            activebackground="#3a3d43",
            activeforeground=FG,
            relief="flat",
            font=(FONT_FAMILY, 9),
            padx=12,
            pady=3,
            cursor="hand2",
            command=self.close,
        ).pack(side="right")

        self.tabs_frame = tk.Frame(self.win, bg=BG)
        self.tabs_frame.pack(fill="x", padx=16, pady=(10, 0))
        self.tab_buttons = {}
        for tab, label in (("kept", "Kept"), ("banned", "Banned")):
            button = tk.Button(
                self.tabs_frame,
                text=label,
                bg=PANEL,
                fg=FG,
                activebackground="#3a3d43",
                activeforeground=FG,
                relief="flat",
                font=(FONT_FAMILY, 10, "bold"),
                padx=16,
                pady=4,
                cursor="hand2",
                command=lambda value=tab: self.set_tab(value),
            )
            button.pack(side="left", padx=(0, 6))
            self.tab_buttons[tab] = button

        filters = tk.Frame(self.win, bg=BG)
        filters.pack(fill="x", padx=16, pady=(8, 0))
        self.filter_buttons = {}
        filter_options = [(None, "All items")] + [
            (item["id"], item["name"]) for item in ITEMS
        ]
        for item_id, label in filter_options:
            button = tk.Button(
                filters,
                text=label,
                bg=PANEL,
                fg=FG,
                activebackground="#3a3d43",
                activeforeground=FG,
                relief="flat",
                font=(FONT_FAMILY, 8),
                padx=7,
                pady=3,
                cursor="hand2",
                command=lambda value=item_id: self.set_filter(value),
            )
            button.pack(side="left", padx=(0, 4))
            self.filter_buttons[item_id] = button

        body_wrap = tk.Frame(self.win, bg=BG)
        body_wrap.pack(fill="both", expand=True, padx=10, pady=(10, 12))
        self.canvas = tk.Canvas(
            body_wrap, bg=BG, highlightthickness=0, bd=0
        )
        self.scrollbar = tk.Scrollbar(
            body_wrap, orient="vertical", command=self.canvas.yview
        )
        self.canvas.configure(yscrollcommand=self.scrollbar.set)
        self.scrollbar.pack(side="right", fill="y")
        self.canvas.pack(side="left", fill="both", expand=True)
        self.body = tk.Frame(self.canvas, bg=BG)
        self.window_id = self.canvas.create_window(
            (0, 0), window=self.body, anchor="nw"
        )
        self.body.bind("<Configure>", self._on_body_configure)
        self.canvas.bind("<Configure>", self._on_canvas_configure)
        self.canvas.bind_all("<MouseWheel>", self._on_mousewheel)
        self.win.update_idletasks()
        codes_width = max(720, self.win.winfo_reqwidth() + 16)
        codes_height = max(650, self.win.winfo_reqheight() + 16)
        self.win.geometry(f"{codes_width}x{codes_height}+70+60")
        self.refresh(force=True)

    def _on_body_configure(self, event):
        self.canvas.configure(scrollregion=self.canvas.bbox("all"))

    def _on_canvas_configure(self, event):
        self.canvas.itemconfigure(self.window_id, width=event.width)

    def _on_mousewheel(self, event):
        if self.win.winfo_exists():
            self.canvas.yview_scroll(int(-1 * (event.delta / 120)), "units")

    def set_tab(self, tab):
        self.tab = tab
        self.refresh(force=True)

    def set_filter(self, item_id):
        self.filter_id = item_id
        self.refresh(force=True)

    def apply_accent(self):
        self.title_label.config(fg=ACCENT)
        self.refresh(force=True)

    def refresh(self, force=False):
        if not self.win.winfo_exists():
            return
        snapshot = self.app.tracker.codes_snapshot()
        signature = tuple(
            sorted(
                (
                    entry["key"],
                    entry.get("banned"),
                    entry.get("item_name"),
                    entry.get("planet"),
                    entry.get("code"),
                    entry.get("amount"),
                    entry.get("price"),
                    entry.get("status_at"),
                )
                for entry in snapshot
            )
        )
        if not force and signature == self._signature:
            return
        self._signature = signature
        kept_count = sum(1 for entry in snapshot if not entry.get("banned"))
        banned_count = sum(1 for entry in snapshot if entry.get("banned"))
        for tab, count in (("kept", kept_count), ("banned", banned_count)):
            button = self.tab_buttons[tab]
            label = "Kept" if tab == "kept" else "Banned"
            button.config(
                text=f"{label} ({count})",
                bg=ACCENT if self.tab == tab else PANEL,
                fg=text_on(ACCENT) if self.tab == tab else FG,
                activebackground=accent_active(ACCENT) if self.tab == tab else "#3a3d43",
                activeforeground=text_on(ACCENT) if self.tab == tab else FG,
            )
        for item_id, button in self.filter_buttons.items():
            selected = item_id == self.filter_id
            button.config(
                bg=ACCENT if selected else PANEL,
                fg=text_on(ACCENT) if selected else FG,
                activebackground=accent_active(ACCENT) if selected else "#3a3d43",
                activeforeground=text_on(ACCENT) if selected else FG,
            )
        for child in list(self.body.winfo_children()):
            child.destroy()
        wanted_banned = self.tab == "banned"
        rows = [
            entry
            for entry in snapshot
            if bool(entry.get("banned")) == wanted_banned
            and (self.filter_id is None or entry.get("item_id") == self.filter_id)
        ]
        rows.sort(
            key=lambda entry: (
                entry.get("status_at") or 0,
                entry.get("first_seen") or 0,
            ),
            reverse=True,
        )
        if not rows:
            tk.Label(
                self.body,
                text="No codes in this list yet today.",
                bg=BG,
                fg=MUTED,
                font=(FONT_FAMILY, 10),
            ).pack(pady=30)
        else:
            for entry in rows:
                self._build_row(entry)
        self.canvas.yview_moveto(0)

    def _build_row(self, entry):
        banned = bool(entry.get("banned"))
        card = tk.Frame(
            self.body,
            bg=PANEL,
            highlightthickness=1,
            highlightbackground="#3a3d43",
        )
        card.pack(fill="x", padx=6, pady=5)

        top = tk.Frame(card, bg=PANEL)
        top.pack(fill="x", padx=12, pady=(9, 0))
        tk.Label(
            top,
            text=entry.get("item_name") or "?",
            bg=PANEL,
            fg=ACCENT,
            font=(FONT_FAMILY, 11, "bold"),
        ).pack(side="left")
        tk.Label(
            top,
            text="Banned" if banned else "Kept",
            bg=PANEL,
            fg=DANGER if banned else MUTED,
            font=(FONT_FAMILY, 9, "bold"),
        ).pack(side="right")

        tk.Label(
            card,
            text=entry.get("planet") or "—",
            bg=PANEL,
            fg=FG,
            font=(FONT_FAMILY, 10),
            anchor="w",
        ).pack(fill="x", padx=12, pady=(3, 0))
        tk.Label(
            card,
            text=entry.get("code") or "",
            bg=PANEL,
            fg="#ffffff",
            font=("Consolas", 18, "bold"),
            anchor="w",
        ).pack(fill="x", padx=12, pady=(0, 2))
        tk.Label(
            card,
            text=format_amount_price(entry, include_total=True),
            bg=PANEL,
            fg=MUTED,
            font=(FONT_FAMILY, 9),
            anchor="w",
        ).pack(fill="x", padx=12)
        times = (
            f"Added {format_time(entry.get('first_seen'))} · "
            f"Last seen {format_time(entry.get('last_seen'))} · "
            f"Status {format_time(entry.get('status_at'))}"
        )
        tk.Label(
            card,
            text=times,
            bg=PANEL,
            fg=MUTED,
            font=(FONT_FAMILY, 8),
            anchor="w",
        ).pack(fill="x", padx=12, pady=(0, 6))

        actions = tk.Frame(card, bg=PANEL)
        actions.pack(fill="x", padx=12, pady=(0, 8))
        if banned:
            tk.Button(
                actions,
                text="Restore",
                bg=ACCENT,
                fg=text_on(ACCENT),
                activebackground=accent_active(ACCENT),
                activeforeground=text_on(ACCENT),
                relief="flat",
                font=(FONT_FAMILY, 9, "bold"),
                padx=12,
                pady=3,
                cursor="hand2",
                command=lambda key=entry["key"]: self.app.restore_code(key),
            ).pack(side="left")
        else:
            tk.Button(
                actions,
                text="Ban for today",
                bg=DANGER_BG,
                fg="#ffffff",
                activebackground="#e74c3c",
                activeforeground="#ffffff",
                relief="flat",
                font=(FONT_FAMILY, 9, "bold"),
                padx=12,
                pady=3,
                cursor="hand2",
                command=lambda key=entry["key"]: self.app.ban_code(key),
            ).pack(side="left")

    def close(self):
        try:
            self.canvas.unbind_all("<MouseWheel>")
        except Exception:
            pass
        if self.win.winfo_exists():
            self.win.destroy()
        self.app.codes_window = None


class App:
    def __init__(self):
        global ACCENT
        global SERVER
        load_embedded_font()
        settings = load_settings()
        ACCENT = settings["accent"]
        SERVER = settings["server"]
        self.root = tk.Tk()
        self.root.title(f"{APP_NAME} by {APP_AUTHOR} {APP_VERSION}")
        self.root.configure(bg=BG)
        self.root.resizable(False, False)
        self.root.protocol("WM_DELETE_WINDOW", self.close)
        self.root.report_callback_exception = self.report_callback_exception

        self.events = queue.Queue()
        self.popups = []
        self.pending = []
        self.status_panels = []
        self.center_active = False
        self.selected_items = set()
        self.mode_buttons = {}
        self.codes_window = None
        self.check_popup = None
        self.check_popup_dismissed = False

        header = tk.Frame(self.root, bg=BG)
        header.pack(fill="x", padx=16, pady=(12, 0))
        title_block = tk.Frame(header, bg=BG)
        title_block.pack(side="left")
        self.header_title = tk.Label(
            title_block,
            text=APP_NAME,
            bg=BG,
            fg=ACCENT,
            font=(FONT_FAMILY, 15, "bold"),
        )
        self.header_title.pack(anchor="w")
        self.author_label = tk.Label(
            title_block,
            text=APP_AUTHOR_LABEL,
            bg=BG,
            fg=ACCENT,
            font=(FONT_FAMILY, 8, "underline"),
            cursor="hand2",
        )
        self.author_label.pack(anchor="w")
        self.author_label.bind("<Button-1>", lambda event: webbrowser.open(APP_AUTHOR_URL))
        self.server_header_label = tk.Label(
            header,
            text=f"server {server_label(SERVER)} · v{APP_VERSION}",
            bg=BG,
            fg=MUTED,
            font=(FONT_FAMILY, 9),
        )
        self.server_header_label.pack(side="right")

        modes = tk.Frame(self.root, bg=BG)
        modes.pack(fill="x", padx=16, pady=(8, 0))
        for index, item in enumerate(ITEMS):
            if index == 2:
                modes = tk.Frame(self.root, bg=BG)
                modes.pack(fill="x", padx=16, pady=(4, 0))
            button = tk.Button(
                modes,
                text=item["name"],
                bg=PANEL,
                fg=FG,
                activebackground="#3a3d43",
                activeforeground=FG,
                relief="flat",
                font=(FONT_FAMILY, 9),
                padx=8,
                pady=3,
                cursor="hand2",
                command=lambda item_id=item["id"]: self.toggle_mode(item_id),
            )
            button.pack(side="left", padx=(0, 6))
            self.mode_buttons[item["id"]] = button
        self.update_mode_buttons()

        server_row = tk.Frame(self.root, bg=BG)
        server_row.pack(fill="x", padx=16, pady=(8, 0))
        tk.Label(
            server_row,
            text="Server",
            bg=BG,
            fg=MUTED,
            font=(FONT_FAMILY, 9, "bold"),
        ).pack(side="left", padx=(0, 8))
        self.server_buttons = {}
        for entry in SERVERS:
            button = tk.Button(
                server_row,
                text=entry["label"],
                bg=PANEL,
                fg=FG,
                activebackground="#3a3d43",
                activeforeground=FG,
                relief="flat",
                font=(FONT_FAMILY, 9, "bold"),
                padx=12,
                pady=3,
                cursor="hand2",
                command=lambda server_id=entry["id"]: self.choose_server(server_id),
            )
            button.pack(side="left", padx=(0, 6))
            self.server_buttons[entry["id"]] = button
        self.update_server_buttons()

        toolbar = tk.Frame(self.root, bg=BG)
        toolbar.pack(fill="x", padx=16, pady=(10, 0))
        self.codes_button = tk.Button(
            toolbar,
            text="Codes list",
            bg=PANEL,
            fg=ACCENT,
            activebackground="#3a3d43",
            activeforeground=ACCENT,
            relief="flat",
            font=(FONT_FAMILY, 9, "bold"),
            padx=12,
            pady=3,
            cursor="hand2",
            command=self.open_codes_window,
        )
        self.codes_button.pack(side="left")
        self.accent_button = tk.Button(
            toolbar,
            text="Accent color",
            bg=PANEL,
            fg=FG,
            activebackground="#3a3d43",
            activeforeground=FG,
            relief="flat",
            font=(FONT_FAMILY, 9),
            padx=12,
            pady=3,
            cursor="hand2",
            command=self.choose_accent,
        )
        self.accent_button.pack(side="left", padx=(6, 0))

        self.status = tk.Label(
            self.root,
            text="No modes selected",
            bg=BG,
            fg=FG,
            font=(FONT_FAMILY, 10),
            justify="left",
            anchor="w",
            wraplength=388,
        )
        self.status.pack(fill="x", padx=16, pady=(10, 2))

        self.details = tk.Label(
            self.root,
            text="select one or more modes",
            bg=BG,
            fg=MUTED,
            font=(FONT_FAMILY, 9),
            justify="left",
            anchor="w",
            wraplength=388,
        )
        self.details.pack(fill="x", padx=16)

        footer = tk.Frame(self.root, bg=BG)
        footer.pack(fill="x", padx=16, pady=12, side="bottom")
        tk.Label(
            footer,
            text=f"every {POLL_SECONDS} s · cooldown {COOLDOWN_SECONDS // 60} min",
            bg=BG,
            fg=MUTED,
            font=(FONT_FAMILY, 9),
        ).pack(side="left")
        tk.Button(
            footer,
            text="Close",
            bg=PANEL,
            fg=FG,
            activebackground="#3a3d43",
            activeforeground=FG,
            relief="flat",
            font=(FONT_FAMILY, 9),
            padx=14,
            pady=3,
            cursor="hand2",
            command=self.close,
        ).pack(side="right")
        self.root.update_idletasks()
        window_width = max(420, self.root.winfo_reqwidth() + 8)
        window_height = max(356, self.root.winfo_reqheight() + 8)
        self.root.geometry(f"{window_width}x{window_height}+40+40")
        log(
            f"startup: v{APP_VERSION} "
            f"frozen={bool(getattr(sys, 'frozen', False))} dir={APP_DIR}"
        )
        self.tracker = Tracker(self.events, sorted(self.selected_items))
        self.tracker.start()
        self.root.after(100, self.process_events)
        self.root.after(1500, self.start_update_check)

    def choose_server(self, server_id):
        global SERVER
        if server_id == SERVER:
            return
        SERVER = server_id
        save_settings({"accent": ACCENT, "server": SERVER})
        self.update_server_buttons()
        self.server_header_label.config(text=f"server {server_label(SERVER)} · v{APP_VERSION}")
        self.tracker.reset_for_server()
        self.status.config(text=f"Switched to {server_label(SERVER)}", fg=MUTED)
        self.details.config(text="")
        log(f"server: {SERVER}")

    def update_server_buttons(self):
        for server_id, button in self.server_buttons.items():
            if server_id == SERVER:
                button.config(
                    bg=ACCENT,
                    fg=text_on(ACCENT),
                    activebackground=accent_active(ACCENT),
                    activeforeground=text_on(ACCENT),
                )
            else:
                button.config(
                    bg=PANEL,
                    fg=FG,
                    activebackground="#3a3d43",
                    activeforeground=FG,
                )

    def choose_accent(self):
        global ACCENT
        _, color = colorchooser.askcolor(color=ACCENT, title="Accent color")
        if not color:
            return
        ACCENT = normalize_hex(color)
        save_settings({"accent": ACCENT})
        self.apply_accent()

    def apply_accent(self):
        self.header_title.config(fg=ACCENT)
        self.author_label.config(fg=ACCENT)
        self.codes_button.config(fg=ACCENT, activeforeground=ACCENT)
        self.update_mode_buttons()
        for popup in list(self.popups):
            popup.apply_accent(ACCENT)
        for panel in list(self.status_panels):
            panel.apply_accent(ACCENT)
        if self.codes_window is not None:
            self.codes_window.apply_accent()
        if self.check_popup is not None:
            self.check_popup.apply_accent(ACCENT)
        log(f"accent: {ACCENT}")

    def update_mode_buttons(self):
        for item_id, button in self.mode_buttons.items():
            if item_id in self.selected_items:
                button.config(
                    bg=ACCENT,
                    fg=text_on(ACCENT),
                    activebackground=accent_active(ACCENT),
                    activeforeground=text_on(ACCENT),
                )
            else:
                button.config(
                    bg=PANEL,
                    fg=FG,
                    activebackground="#3a3d43",
                    activeforeground=FG,
                )

    def toggle_mode(self, item_id):
        if item_id in self.selected_items:
            self.selected_items.remove(item_id)
        else:
            self.selected_items.add(item_id)
        self.tracker.item_ids = sorted(self.selected_items)
        self.update_mode_buttons()
        if self.selected_items:
            self.status.config(text="Switching…", fg=MUTED)
            self.details.config(text="")
        else:
            self.status.config(text="No modes selected", fg=MUTED)
            self.details.config(text="select one or more modes")

    def open_codes_window(self):
        if self.codes_window is not None and self.codes_window.win.winfo_exists():
            self.codes_window.win.lift()
            self.codes_window.win.focus_force()
            self.codes_window.refresh(force=True)
            return
        self.codes_window = CodesWindow(self)

    def process_events(self):
        try:
            while True:
                kind, payload = self.events.get_nowait()
                if kind == "tick":
                    self.show_tick(payload)
                elif kind == "error":
                    self.status.config(
                        text=f"Network error: {payload}. Retrying in {POLL_SECONDS} s",
                        fg=DANGER,
                    )
        except queue.Empty:
            pass
        if self.root.winfo_exists():
            self.root.after(100, self.process_events)

    def show_tick(self, payload):
        if set(payload.get("mode_ids", [])) != set(self.selected_items):
            return
        results = payload.get("results", [])
        if not results:
            self.status.config(
                text=f"{payload['time']} · no modes selected", fg=MUTED
            )
            self.details.config(
                text=(
                    f"cooldown: {payload['cooldown']} · "
                    f"banned: {payload['banned']}"
                )
            )
        else:
            parts = []
            first = None
            has_entry = False
            has_error = False
            for result in results:
                short = result.get("short") or result.get("item_name", "?")
                if result.get("error"):
                    has_error = True
                    parts.append(f"{short} !")
                    continue
                if first is None:
                    first = result
                if result.get("entry"):
                    has_entry = True
                    parts.append(f"{short} {result['racks']}")
                else:
                    parts.append(f"{short} —")
            if len(results) == 1 and results[0].get("entry") and not results[0].get(
                "error"
            ):
                result = results[0]
                status_text = (
                    f"{payload['time']} · {result['short']} · "
                    f"price {result['entry'].get('price', '—')}/item, "
                    f"racks: {result['racks']}"
                )
            elif len(results) == 1 and not results[0].get("error"):
                status_text = f"{payload['time']} · {results[0]['short']} · not listed now"
            else:
                status_text = f"{payload['time']} · " + " · ".join(
                    parts or ["no modes"]
                )
            color = DANGER if has_error and not has_entry else (FG if has_entry else MUTED)
            stale_results = [
                result for result in results if result.get("stale") and not result.get("error")
            ]
            if stale_results and not has_error:
                checked_text = site_time(stale_results[0].get("checked"))
                status_text = (
                    f"{payload['time']} · site data stale (checked {checked_text}) — "
                    f"browser check required"
                )
                color = DANGER
                self.show_check_popup(checked_text)
            elif any(
                not result.get("error") and not result.get("stale") for result in results
            ):
                self.clear_check_popup()
            self.status.config(text=status_text, fg=color)
            if first:
                self.details.config(
                    text=(
                        f"modes: {len(results)} · items: {first.get('total', '—')} · "
                        f"site: {site_time(first.get('checked'))} · "
                        f"cooldown: {payload['cooldown']} · banned: {payload['banned']}"
                    )
                )
            else:
                self.details.config(
                    text=(
                        f"modes: {len(results)} · site: — · "
                        f"cooldown: {payload['cooldown']} · banned: {payload['banned']}"
                    )
                )
        if self.codes_window is not None:
            self.codes_window.refresh()
        if payload["new"]:
            play_sound()
            for rack in payload["new"]:
                self.enqueue_popup(rack)

    def show_check_popup(self, checked_text):
        if self.check_popup is not None and self.check_popup.win.winfo_exists():
            self.check_popup.set_checked(checked_text)
            return
        if self.check_popup_dismissed:
            return
        popup = CheckPopup(self)
        popup.set_checked(checked_text)
        self.check_popup = popup
        screen_width = self.root.winfo_screenwidth()
        screen_height = self.root.winfo_screenheight()
        x = max(24, screen_width - popup.width - 24)
        y = max(24, (screen_height - popup.height) // 2)
        popup.win.geometry(f"{popup.width}x{popup.height}+{x}+{y}")
        popup.win.deiconify()
        log(f"check popup shown (checked {checked_text})")

    def dismiss_check_popup(self):
        self.check_popup = None
        self.check_popup_dismissed = True

    def forget_check_popup(self):
        self.check_popup = None

    def clear_check_popup(self):
        self.check_popup_dismissed = False
        if self.check_popup is not None:
            popup = self.check_popup
            self.check_popup = None
            if popup.win.winfo_exists():
                popup.win.destroy()

    def enqueue_popup(self, rack):
        if self.center_active or self.popups:
            self.pending.append(rack)
            return
        self.start_center(rack)

    def start_center(self, rack):
        self.add_popup(rack, "center")
        self.center_active = True

    def add_popup(self, rack, mode):
        popup = Popup(self, rack, mode)
        self.popups.append(popup)
        self.layout()
        log(
            f"popup shown ({mode}): "
            f"{rack['item_name']} {rack['planet']} {rack['code']}"
        )

    def forget_popup(self, popup, copied=False):
        if popup in self.popups:
            self.popups.remove(popup)
        log(f"popup closed: {popup.planet}")
        if popup.mode == "center":
            self.center_active = False
            pending, self.pending = self.pending, []
            for rack in pending:
                self.add_popup(rack, "corner")
        self.layout()
        if not self.popups and not self.center_active and self.pending:
            self.start_center(self.pending.pop(0))
        if copied:
            self.show_status_panel(popup.rack)

    def layout(self):
        if not self.popups:
            return
        screen_width = self.root.winfo_screenwidth()
        screen_height = self.root.winfo_screenheight()
        margin = 24
        gap = 10
        count = len(self.popups)
        total = sum(popup.height for popup in self.popups) + (count - 1) * gap
        y = max(margin, (screen_height - total) // 2)
        for popup in self.popups:
            x = max(margin, screen_width - popup.width - margin)
            popup.win.geometry(f"{popup.width}x{popup.height}+{x}+{y}")
            popup.win.deiconify()
            y += popup.height + gap

    def show_status_panel(self, rack):
        key = rack["key"]
        for panel in list(self.status_panels):
            if panel.key == key:
                panel.close()
        panel = StatusPanel(self, rack)
        self.status_panels.append(panel)
        self.layout_status_panels()
        log(f"status panel: {rack['item_name']} {rack['planet']} {rack['code']}")

    def forget_status_panel(self, panel):
        if panel in self.status_panels:
            self.status_panels.remove(panel)
        self.layout_status_panels()

    def layout_status_panels(self):
        if not self.status_panels:
            return
        screen_width = self.root.winfo_screenwidth()
        screen_height = self.root.winfo_screenheight()
        margin = 24
        bottom = 72
        gap = 8
        y = screen_height - bottom
        for panel in reversed(self.status_panels):
            y -= panel.height
            x = max(margin, screen_width - panel.width - margin)
            panel.win.geometry(
                f"{panel.width}x{panel.height}+{x}+{max(margin, y)}"
            )
            panel.win.deiconify()
            y -= gap

    def keep_code(self, key):
        self.tracker.keep(key)
        if self.codes_window is not None:
            self.codes_window.refresh(force=True)

    def ban_code(self, key):
        self.pending = [rack for rack in self.pending if rack["key"] != key]
        for popup in list(self.popups):
            if popup.key == key:
                popup.close()
        for panel in list(self.status_panels):
            if panel.key == key:
                panel.close()
        self.tracker.ban(key)
        if self.codes_window is not None:
            self.codes_window.refresh(force=True)

    def restore_code(self, key):
        self.tracker.keep(key)
        if self.codes_window is not None:
            self.codes_window.refresh(force=True)

    def report_callback_exception(self, exc, val, tb):
        log(f"UI error: {val}")

    def start_update_check(self):
        cleanup_old_update_dirs()
        config = load_update_config()
        if not config:
            return
        threading.Thread(
            target=self._update_check_worker,
            args=(config,),
            daemon=True,
        ).start()

    def _call_in_ui(self, callback):
        try:
            self.root.after(0, callback)
        except Exception as exc:
            log(f"update: ui callback failed: {exc}")

    def _update_check_worker(self, config):
        try:
            repo = config["github_repo"]
            log(f"update: checking {repo} (current v{APP_VERSION})")
            try:
                release = fetch_url_json(
                    f"https://api.github.com/repos/{repo}/releases/latest"
                )
            except urllib.error.HTTPError as exc:
                if exc.code != 404:
                    raise
                release = newest_release_from_list(repo)
                if not release:
                    log("update: no published releases found")
                    return
            tag = str(release.get("tag_name") or "")
            if compare_versions(tag, APP_VERSION) <= 0:
                log(f"update: up to date (latest tag {tag or '?'})")
                return
            asset = find_update_asset(release, config.get("asset_name"))
            if not asset:
                log(f"update: release {tag} has no Windows exe asset")
                return
            info = {
                "tag": tag,
                "version": tag.lstrip("vV"),
                "url": asset.get("browser_download_url"),
                "name": asset.get("name") or DEFAULT_UPDATE_ASSET,
                "size": asset.get("size"),
                "notes": release.get("body") or "",
            }
            if info["url"]:
                log(f"update: available {tag} ({info['name']})")
                self._call_in_ui(lambda: self.prompt_update(info))
        except Exception as exc:
            log(f"update check failed: {exc}")

    def prompt_update(self, info):
        if not self.root.winfo_exists():
            return
        if not messagebox.askyesno(
            "Update available",
            f"Version {info['version']} is available (current {APP_VERSION}).\n\n"
            f"{info['notes'][:500]}\n\nDownload and install?",
            parent=self.root,
        ):
            log("update: postponed by user")
            return
        threading.Thread(
            target=self._update_download_worker, args=(info,), daemon=True
        ).start()

    def _update_download_worker(self, info):
        target_dir = None
        try:
            target_dir = tempfile.mkdtemp(prefix="petittracker-update-")
            target_path = os.path.join(
                target_dir, safe_update_filename(info.get("name"))
            )
            log(f"update: downloading {info.get('url')}")
            request = urllib.request.Request(info["url"], headers={"User-Agent": UA})
            with urllib.request.urlopen(request, timeout=120) as response, open(
                target_path, "wb"
            ) as output:
                shutil.copyfileobj(response, output)
            size = verify_downloaded_exe(target_path, info.get("size"))
            log(f"update: downloaded {size} bytes to {target_path}")
            self._call_in_ui(lambda path=target_path: self.finish_update(path))
        except Exception as exc:
            log(f"update download failed: {exc}")
            if target_dir:
                shutil.rmtree(target_dir, ignore_errors=True)
            message = str(exc)
            self._call_in_ui(
                lambda text=message: messagebox.showerror(
                    "Update failed", text, parent=self.root
                )
            )

    def finish_update(self, downloaded):
        if not getattr(sys, "frozen", False):
            messagebox.showinfo(
                "Update downloaded",
                f"Downloaded to:\n{downloaded}",
                parent=self.root,
            )
            return
        exe = os.path.abspath(sys.executable)
        if not exe.lower().endswith(".exe"):
            messagebox.showinfo("Update downloaded", downloaded, parent=self.root)
            return
        try:
            script_path = start_update_installer(
                exe, downloaded, log_path=UPDATE_LOG_PATH
            )
            log(f"update: started updater {script_path} for {exe}")
        except Exception as exc:
            log(f"update: updater launch failed: {exc}")
            messagebox.showerror("Update failed", str(exc), parent=self.root)
            return
        self.close()

    def close(self):
        self.tracker.stop()
        self.tracker.save_now()
        self.root.destroy()


UPDATE_SCRIPT = r"""param(
    [Parameter(Mandatory = $true)][int]$WaitPid,
    [Parameter(Mandatory = $true)][string]$Source,
    [Parameter(Mandatory = $true)][string]$Destination,
    [string]$LogPath = '',
    [switch]$NoRestart
)
$ErrorActionPreference = 'Stop'
function Write-UpdateLog([string]$Message) {
    if ($LogPath) {
        try {
            Add-Content -LiteralPath $LogPath -Value ("{0} updater: {1}" -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $Message) -Encoding UTF8
        } catch { }
    }
}
$scriptPath = $PSCommandPath
$scriptDir = Split-Path -Parent $scriptPath
$sourceDir = Split-Path -Parent $Source
$staged = "$Destination.new"
$exitCode = 0
try {
    $deadline = (Get-Date).AddSeconds(120)
    $exeName = [System.IO.Path]::GetFileNameWithoutExtension($Destination)
    while ($true) {
        $running = $false
        if (Get-Process -Id $WaitPid -ErrorAction SilentlyContinue) { $running = $true }
        if ($exeName -and (Get-Process -Name $exeName -ErrorAction SilentlyContinue)) { $running = $true }
        if (-not $running) { break }
        if ((Get-Date) -gt $deadline) {
            Write-UpdateLog "timeout waiting for process $WaitPid"
            break
        }
        Start-Sleep -Milliseconds 300
    }
    $replaced = $false
    $lastError = ''
    for ($attempt = 1; $attempt -le 120; $attempt++) {
        try {
            Copy-Item -LiteralPath $Source -Destination $staged -Force
            [System.IO.File]::Copy($staged, $Destination, $true)
            $replaced = $true
            break
        } catch {
            $lastError = $_.Exception.Message
            Start-Sleep -Milliseconds 500
        }
    }
    if (-not $replaced) {
        Write-UpdateLog ("replace failed: " + $lastError)
        $exitCode = 1
    } else {
        Write-UpdateLog "replaced $Destination"
    }
} catch {
    Write-UpdateLog ("update failed: " + $_.Exception.Message)
    $exitCode = 1
} finally {
    Remove-Item -LiteralPath $staged -Force -ErrorAction SilentlyContinue
    Remove-Item -LiteralPath $Source -Force -ErrorAction SilentlyContinue
    if (-not $NoRestart) {
        $mutexName = 'PetitTrackerByBelkaMutex'
        $mutexDeadline = (Get-Date).AddSeconds(30)
        while ((Get-Date) -lt $mutexDeadline) {
            try {
                $mutex = [System.Threading.Mutex]::OpenExisting($mutexName)
                $mutex.Dispose()
                Start-Sleep -Milliseconds 200
            } catch {
                break
            }
        }
        Get-ChildItem Env: | Where-Object {
            $_.Name -like '_PYI*' -or $_.Name -like '_MEI*' -or $_.Name -eq 'PYINSTALLER_RESET_ENVIRONMENT'
        } | ForEach-Object {
            Remove-Item -LiteralPath ("Env:" + $_.Name) -ErrorAction SilentlyContinue
        }
        $started = $false
        for ($attempt = 1; $attempt -le 20; $attempt++) {
            try {
                Start-Process -FilePath $Destination -WorkingDirectory (Split-Path -Parent $Destination)
                Start-Sleep -Milliseconds 1000
                if (Get-Process -Name $exeName -ErrorAction SilentlyContinue) {
                    $started = $true
                    Write-UpdateLog "restarted $Destination"
                    break
                }
            } catch {
                Write-UpdateLog ("restart attempt failed: " + $_.Exception.Message)
            }
            Start-Sleep -Milliseconds 500
        }
        if (-not $started) {
            Write-UpdateLog "restart failed after retries"
            $exitCode = 1
        }
    }
}
Remove-Item -LiteralPath $scriptPath -Force -ErrorAction SilentlyContinue
if ($scriptDir -and ($scriptDir -ne $sourceDir)) {
    Remove-Item -LiteralPath $sourceDir -Recurse -Force -ErrorAction SilentlyContinue
}
Remove-Item -LiteralPath $scriptDir -Recurse -Force -ErrorAction SilentlyContinue
exit $exitCode
"""


def parse_version(value):
    text = str(value or "").strip()
    match = re.search(r"\d+(?:\.\d+)*", text)
    if not match:
        return (0,)
    return tuple(int(piece) for piece in match.group().split("."))


def compare_versions(left, right):
    a = parse_version(left)
    b = parse_version(right)
    length = max(len(a), len(b))
    a += (0,) * (length - len(a))
    b += (0,) * (length - len(b))
    return (a > b) - (a < b)


def normalize_repo(value):
    text = str(value or "").strip()
    text = re.sub(r"^(?:https?://)?(?:www\.)?github\.com/", "", text, flags=re.I)
    text = text.strip("/")
    if text.lower().endswith(".git"):
        text = text[:-4]
    if re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", text):
        return text
    return ""


def load_update_config():
    config = {
        "github_repo": DEFAULT_UPDATE_REPO,
        "asset_name": DEFAULT_UPDATE_ASSET,
    }
    if os.path.exists(UPDATE_CONFIG_PATH):
        try:
            with open(UPDATE_CONFIG_PATH, encoding="utf-8") as f:
                data = json.load(f)
            if isinstance(data, dict):
                for key in ("github_repo", "asset_name"):
                    value = data.get(key)
                    if isinstance(value, str) and value.strip():
                        config[key] = value.strip()
        except Exception as exc:
            log(f"update: ignored invalid config: {exc}")
    repo_override = os.environ.get("PETIT_UPDATE_REPO")
    if repo_override and repo_override.strip():
        config["github_repo"] = repo_override.strip()
    asset_override = os.environ.get("PETIT_UPDATE_ASSET")
    if asset_override and asset_override.strip():
        config["asset_name"] = asset_override.strip()
    repo = normalize_repo(config.get("github_repo"))
    if not repo:
        log(
            f"update: invalid repo {config.get('github_repo')!r}, "
            f"using {DEFAULT_UPDATE_REPO}"
        )
        repo = DEFAULT_UPDATE_REPO
    config["github_repo"] = repo
    asset_name = os.path.basename(str(config.get("asset_name") or "").strip())
    config["asset_name"] = asset_name or DEFAULT_UPDATE_ASSET
    return config


def find_update_asset(release, asset_name):
    assets = release.get("assets") if isinstance(release, dict) else None
    if not isinstance(assets, list):
        return None
    usable = []
    for asset in assets:
        if not isinstance(asset, dict):
            continue
        name = str(asset.get("name") or "")
        if not name or not asset.get("browser_download_url"):
            continue
        size = asset.get("size")
        if isinstance(size, (int, float)) and size <= 0:
            continue
        usable.append(asset)
    if asset_name:
        wanted = str(asset_name).lower()
        for asset in usable:
            if str(asset.get("name") or "").lower() == wanted:
                return asset
    fallback = None
    for asset in usable:
        name = str(asset.get("name") or "").lower()
        if not name.endswith(".exe"):
            continue
        if "petittracker" in name and "setup" not in name and "installer" not in name:
            return asset
        if fallback is None:
            fallback = asset
    return fallback


def safe_update_filename(name):
    base = os.path.basename(str(name or "").strip())
    base = re.sub(r"[^A-Za-z0-9._-]", "_", base)
    if not base.lower().endswith(".exe") or base.startswith("."):
        return DEFAULT_UPDATE_ASSET
    return base


def verify_downloaded_exe(path, expected_size=None):
    size = os.path.getsize(path)
    if size <= 0:
        raise ValueError("downloaded update file is empty")
    if (
        isinstance(expected_size, (int, float))
        and expected_size > 0
        and size != int(expected_size)
    ):
        raise ValueError(
            f"downloaded update size {size} does not match release asset size "
            f"{int(expected_size)}"
        )
    with open(path, "rb") as f:
        header = f.read(2)
    if header != b"MZ":
        raise ValueError("downloaded update is not a Windows executable")
    return size


def newest_release_from_list(repo):
    releases = fetch_url_json(
        f"https://api.github.com/repos/{repo}/releases?per_page=20"
    )
    if not isinstance(releases, list):
        return None
    best = None
    best_version = None
    for release in releases:
        if not isinstance(release, dict) or release.get("draft"):
            continue
        version = parse_version(release.get("tag_name"))
        if best_version is None or version > best_version:
            best = release
            best_version = version
    return best


def cleanup_old_update_dirs(max_age_seconds=86400):
    try:
        temp_root = tempfile.gettempdir()
        now = time.time()
        names = os.listdir(temp_root)
    except OSError:
        return
    for entry in names:
        if not entry.startswith("petittracker-update-"):
            continue
        path = os.path.join(temp_root, entry)
        try:
            if os.path.isdir(path) and now - os.path.getmtime(path) > max_age_seconds:
                shutil.rmtree(path, ignore_errors=True)
        except OSError:
            pass


def start_update_installer(exe_path, downloaded_path, wait_pid=None, log_path=None):
    script_dir = os.path.dirname(downloaded_path)
    script_path = os.path.join(script_dir, "petittracker-update.ps1")
    with open(script_path, "w", encoding="utf-8") as f:
        f.write(UPDATE_SCRIPT)
    powershell = os.path.join(
        os.environ.get("SystemRoot", r"C:\Windows"),
        "System32",
        "WindowsPowerShell",
        "v1.0",
        "powershell.exe",
    )
    if not os.path.exists(powershell):
        powershell = "powershell"
    pid = os.getpid() if wait_pid is None else wait_pid
    args = [
        powershell,
        "-NoProfile",
        "-ExecutionPolicy",
        "Bypass",
        "-WindowStyle",
        "Hidden",
        "-File",
        script_path,
        "-WaitPid",
        str(int(pid)),
        "-Source",
        downloaded_path,
        "-Destination",
        exe_path,
    ]
    if log_path:
        args += ["-LogPath", log_path]
    env = {}
    for key, value in os.environ.items():
        upper = key.upper()
        if upper.startswith("_PYI") or upper.startswith("_MEI") or upper == "PYINSTALLER_RESET_ENVIRONMENT":
            continue
        env[key] = value
    subprocess.Popen(
        args,
        stdin=subprocess.DEVNULL,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        close_fds=True,
        creationflags=0x08000000,
        env=env,
    )
    return script_path


def run_once():
    global SERVER
    SERVER = load_settings()["server"]
    shown, banned, history = load_state()
    results = []
    for item in ITEMS:
        try:
            racks, entry, offers = fetch_racks(item["id"])
        except Exception as exc:
            results.append(
                {
                    "item": item["name"],
                    "item_id": item["id"],
                    "error": str(exc),
                }
            )
            continue
        now = time.time()
        rows = []
        for rack in racks:
            code = clean_code(rack.get("code"))
            key = f"{item['id']}:{code}"
            last = shown.get(key, 0)
            rows.append(
                {
                    "planet": (rack.get("planet") or "").strip(),
                    "code": code,
                    "amount": rack.get("n"),
                    "price": rack.get("price"),
                    "in_cooldown": now - last < COOLDOWN_SECONDS,
                    "cooldown_left": max(
                        0, int(COOLDOWN_SECONDS - (now - last))
                    ),
                    "banned": key in banned,
                }
            )
        results.append(
            {
                "item": item["name"],
                "item_id": item["id"],
                "in_offers": entry is not None,
                "entry": entry,
                "total_items": len(offers.get("items", [])),
                "site_checked": offers.get("checked"),
                "stale": checked_is_stale(offers.get("checked")),
                "racks": rows,
            }
        )
    print(
        json.dumps(
            {
                "fetched_at": datetime.now().astimezone().strftime(
                    "%Y-%m-%d %H:%M:%S"
                ),
                "items": results,
            },
            ensure_ascii=False,
            indent=2,
        )
    )


if __name__ == "__main__":
    if "--once" in sys.argv:
        run_once()
    elif "--test-sound" in sys.argv:
        play_sound()
        time.sleep(7)
    else:
        if acquire_single_instance():
            App().root.mainloop()
        else:
            ctypes.windll.user32.MessageBoxW(
                0,
                "PetitTracker by Belka is already running.",
                "PetitTracker by Belka",
                0x40,
            )
