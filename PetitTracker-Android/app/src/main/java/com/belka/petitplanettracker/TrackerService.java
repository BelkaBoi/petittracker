package com.belka.petitplanettracker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.webkit.CookieManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class TrackerService extends Service {
    public static final Set<String> selectedIds = Collections.synchronizedSet(new LinkedHashSet<>());
    public static volatile boolean isRunning = false;

    private static final String BASE = "https://gameta.gg/petit-planet";
    static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 17) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/150.0.0.0 Mobile Safari/537.36";
    private static final String CHANNEL_SERVICE = "tracker_service";
    private static final String CHANNEL_ALERTS = "code_alerts";
    private static final int SERVICE_ID = 1;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running;
    private Thread worker;
    private TrackerStore store;
    private OverlayManager overlay;
    private MenuOverlay menuOverlay;
    private NotificationManager notifications;
    private volatile String lastServiceStatus;
    private MediaPlayer sound;
    private PowerManager.WakeLock wakeLock;

    @Override
    public void onCreate() {
        super.onCreate();
        isRunning = true;
        TrackerStatus.serviceRunning = true;
        notifications = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        createChannels();
        startForegroundCompat(buildServiceNotification("Starting…"));
        store = TrackerStore.getInstance(this);
        overlay = new OverlayManager(this, store, this::notifyCode);
        syncMenuOverlay();
        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PetitTracker:poll");
        wakeLock.acquire();
        running = true;
        worker = new Thread(this::pollLoop, "tracker-poll");
        worker.start();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (selectedIds.isEmpty()) {
            TrackerStatus.status = "No modes selected";
            TrackerStatus.details = "select one or more modes";
            updateServiceNotification("No modes selected");
        } else {
            TrackerStatus.status = "Starting…";
            updateServiceNotification("Starting…");
        }
        syncMenuOverlay();
        return START_NOT_STICKY;
    }

    private void pollLoop() {
        while (running) {
            long started = System.currentTimeMillis();
            syncMenuOverlay();
            UpdateManager.periodicCheck(this);
            List<String> ids = snapshotSelected();
            if (ids.isEmpty()) {
                TrackerStatus.status = "No modes selected";
                TrackerStatus.details = "select one or more modes";
                updateServiceNotification("No modes selected");
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException exception) {
                    break;
                }
                continue;
            }
            if (store.midnightCheck()) {
                Log.i("PetitTracker", "midnight reset");
            }
            List<Result> results = new ArrayList<>();
            List<Rack> newRacks = new ArrayList<>();
            for (String idText : ids) {
                int id;
                try {
                    id = Integer.parseInt(idText);
                } catch (Exception exception) {
                    continue;
                }
                Item item = Item.byId(id);
                if (item == null) {
                    continue;
                }
                try {
                    OffersData data = fetchOffers(item.id);
                    results.add(new Result(item, data, null));
                    if (!data.stale) {
                        long now = System.currentTimeMillis();
                        List<Rack> fresh = store.collect(item.id, item.name, data.racks, now);
                        newRacks.addAll(fresh);
                    }
                } catch (Exception exception) {
                    results.add(new Result(item, null, exception.getMessage()));
                    Log.w("PetitTracker", "poll error " + item.name, exception);
                }
            }
            String time = LocalTime.now().format(TIME);
            String status = buildStatus(time, results);
            String details = buildDetails(results);
            TrackerStatus.status = status;
            TrackerStatus.details = details;
            updateServiceNotification(status);
            boolean anyStale = false;
            boolean anyFresh = false;
            for (Result result : results) {
                if (result.error == null && result.data != null) {
                    if (result.data.stale) {
                        anyStale = true;
                    } else {
                        anyFresh = true;
                    }
                }
            }
            if (anyStale && !anyFresh) {
                overlay.showCheckRequired();
            } else if (anyFresh) {
                overlay.hideCheckRequired();
            }
            if (!newRacks.isEmpty()) {
                List<Rack> batch = new ArrayList<>(newRacks);
                main.post(() -> {
                    playSound();
                    for (Rack rack : batch) {
                        if (Settings.canDrawOverlays(this)) {
                            overlay.enqueueAlert(rack);
                        } else {
                            notifyCode(rack);
                        }
                    }
                });
            }
            long elapsed = System.currentTimeMillis() - started;
            long wait = Math.max(1000L, 5000L - elapsed);
            try {
                Thread.sleep(wait);
            } catch (InterruptedException exception) {
                break;
            }
        }
    }

    private List<String> snapshotSelected() {
        synchronized (selectedIds) {
            return new ArrayList<>(selectedIds);
        }
    }

    private OffersData fetchOffers(int itemId) throws Exception {
        String server = AppSettings.server(this);
        JSONObject offers = fetchJson("/api/trading/offers?server=" + server);
        JSONArray items = offers.optJSONArray("items");
        int total = items == null ? 0 : items.length();
        String checked = offers.optString("checked", "");
        JSONObject entry = null;
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject candidate = items.optJSONObject(i);
                if (candidate != null && candidate.optInt("id", -1) == itemId) {
                    entry = candidate;
                    break;
                }
            }
        }
        if (entry == null) {
            return new OffersData(false, null, total, -1, checked, checkedIsStale(checked));
        }
        int price = entry.optInt("price", -1);
        JSONObject detail = fetchJson("/api/trading/offers/item?server=" + AppSettings.server(this) + "&id=" + itemId);
        return new OffersData(true, detail.optJSONArray("racks"), total, price, checked,
            checkedIsStale(checked));
    }

    private static boolean checkedIsStale(String value) {
        try {
            OffsetDateTime checked = OffsetDateTime.parse(value);
            return checked.plusSeconds(120).isBefore(OffsetDateTime.now());
        } catch (Exception exception) {
            return true;
        }
    }

    private JSONObject fetchJson(String path) throws Exception {
        String urlText = BASE + path + (path.contains("?") ? "&" : "?") + "_=" + System.currentTimeMillis();
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("User-Agent", USER_AGENT);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0");
        connection.setRequestProperty("Pragma", "no-cache");
        try {
            CookieManager.getInstance().setAcceptCookie(true);
            String cookies = CookieManager.getInstance().getCookie(urlText);
            if (cookies != null && !cookies.isEmpty()) {
                connection.setRequestProperty("Cookie", cookies);
            }
        } catch (Exception ignored) {
        }
        try {
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                ? connection.getInputStream()
                : connection.getErrorStream();
            StringBuilder text = new StringBuilder();
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        text.append(line);
                    }
                }
            }
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code);
            }
            return new JSONObject(text.toString());
        } finally {
            connection.disconnect();
        }
    }

    private String buildStatus(String time, List<Result> results) {
        if (results.isEmpty()) {
            return time + " · no modes selected";
        }
        boolean anyStale = false;
        boolean anyError = false;
        for (Result result : results) {
            if (result.error != null) {
                anyError = true;
            } else if (result.data != null && result.data.stale) {
                anyStale = true;
            }
        }
        if (anyStale && !anyError) {
            return time + " · site data stale — browser check required";
        }
        if (results.size() == 1 && results.get(0).error == null) {
            Result result = results.get(0);
            if (result.data.inOffers) {
                return time + " · " + result.item.shortName + " · price " + result.data.price
                    + "/item, racks: " + countRacks(result.data.racks);
            }
            return time + " · " + result.item.shortName + " · not listed now";
        }
        StringBuilder text = new StringBuilder(time);
        for (Result result : results) {
            text.append(" · ").append(result.item.shortName);
            if (result.error != null) {
                text.append(" !");
            } else if (result.data.inOffers) {
                text.append(" ").append(countRacks(result.data.racks));
            } else {
                text.append(" —");
            }
        }
        return text.toString();
    }

    private String buildDetails(List<Result> results) {
        Result first = null;
        for (Result result : results) {
            if (result.error == null && result.data != null) {
                first = result;
                break;
            }
        }
        String items = first == null ? "—" : String.valueOf(first.data.total);
        String site = first == null ? "—" : formatChecked(first.data.checked);
        return "modes: " + results.size() + " · items: " + items + " · site: " + site
            + " · cooldown: " + store.cooldownCount() + " · banned: " + store.bannedCount();
    }

    private String formatChecked(String value) {
        try {
            return OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault()).format(TIME);
        } catch (Exception exception) {
            return "—";
        }
    }

    private static int countRacks(JSONArray racks) {
        return racks == null ? 0 : racks.length();
    }

    private void playSound() {
        try {
            if (sound != null) {
                sound.release();
                sound = null;
            }
            sound = MediaPlayer.create(this, R.raw.sound);
            if (sound != null) {
                sound.setOnCompletionListener(player -> {
                    player.release();
                    if (sound == player) {
                        sound = null;
                    }
                });
                sound.start();
            }
        } catch (Exception exception) {
            Log.w("PetitTracker", "sound", exception);
        }
    }

    private void notifyCode(Rack rack) {
        int notificationId = 1000 + Math.abs(rack.key.hashCode() % 100000);
        String info = rackInfo(rack);
        Intent copy = new Intent(this, CopyReceiver.class).setAction("copy").putExtra("code", rack.code);
        PendingIntent copyIntent = PendingIntent.getBroadcast(
            this,
            rack.key.hashCode(),
            copy,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Intent keep = new Intent(this, CodeActionReceiver.class)
            .setAction("keep")
            .putExtra("key", rack.key)
            .putExtra("notification_id", notificationId);
        PendingIntent keepIntent = PendingIntent.getBroadcast(
            this,
            rack.key.hashCode() + 1,
            keep,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Intent soldOut = new Intent(this, CodeActionReceiver.class)
            .setAction("ban")
            .putExtra("key", rack.key)
            .putExtra("notification_id", notificationId);
        PendingIntent soldOutIntent = PendingIntent.getBroadcast(
            this,
            rack.key.hashCode() + 2,
            soldOut,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openIntent = PendingIntent.getActivity(
            this,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Notification notification = new Notification.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(rack.itemName + " · " + rack.planet)
            .setContentText(rack.code + " · " + info)
            .setStyle(new Notification.BigTextStyle().bigText(
                rack.itemName + " on " + rack.planet + "\nStar Code: " + rack.code + "\n" + info
            ))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(
                android.R.drawable.ic_menu_save,
                "Copy",
                copyIntent
            ).build())
            .addAction(new Notification.Action.Builder(
                android.R.drawable.ic_menu_save,
                "Keep",
                keepIntent
            ).build())
            .addAction(new Notification.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Sold out",
                soldOutIntent
            ).build())
            .build();
        notifications.notify(notificationId, notification);
    }

    private String rackInfo(Rack rack) {
        String amount = rack.amount >= 0 ? String.valueOf(rack.amount) : "—";
        String price = rack.price >= 0 ? rack.price + "/item" : "—/item";
        return "Amount: " + amount + " · Price: " + price;
    }

    private Notification buildServiceNotification(String status) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openIntent = PendingIntent.getActivity(
            this,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Intent stop = new Intent(this, StopReceiver.class);
        PendingIntent stopIntent = PendingIntent.getBroadcast(
            this,
            1,
            stop,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        return new Notification.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("PetitTracker")
            .setContentText(status)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(new Notification.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                stopIntent
            ).build())
            .build();
    }

    private void updateServiceNotification(String status) {
        if (status != null && status.equals(lastServiceStatus)) {
            return;
        }
        lastServiceStatus = status;
        try {
            notifications.notify(SERVICE_ID, buildServiceNotification(status));
        } catch (Exception ignored) {
        }
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(SERVICE_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(SERVICE_ID, notification);
        }
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel service = new NotificationChannel(
                CHANNEL_SERVICE,
                "Tracker",
                NotificationManager.IMPORTANCE_LOW
            );
            service.setShowBadge(false);
            NotificationChannel alerts = new NotificationChannel(
                CHANNEL_ALERTS,
                "Code alerts",
                NotificationManager.IMPORTANCE_HIGH
            );
            alerts.setSound(null, null);
            alerts.enableVibration(false);
            notifications.createNotificationChannel(service);
            notifications.createNotificationChannel(alerts);
        }
    }

    private void syncMenuOverlay() {
        main.post(() -> {
            boolean can = Settings.canDrawOverlays(this);
            if (can && menuOverlay == null) {
                menuOverlay = new MenuOverlay(this);
                menuOverlay.attach();
                UpdateManager.check(this);
            } else if (!can && menuOverlay != null) {
                menuOverlay.remove();
                menuOverlay = null;
            }
        });
    }

    @Override
    public void onDestroy() {
        running = false;
        if (worker != null) {
            worker.interrupt();
        }
        if (menuOverlay != null) {
            menuOverlay.remove();
            menuOverlay = null;
        }
        if (overlay != null) {
            overlay.removeAll();
        }
        if (sound != null) {
            sound.release();
            sound = null;
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        isRunning = false;
        TrackerStatus.serviceRunning = false;
        TrackerStatus.status = "No modes selected";
        TrackerStatus.details = "select one or more modes";
        synchronized (selectedIds) {
            selectedIds.clear();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private static final class Result {
        final Item item;
        final OffersData data;
        final String error;

        Result(Item item, OffersData data, String error) {
            this.item = item;
            this.data = data;
            this.error = error;
        }
    }

    private static final class OffersData {
        final boolean inOffers;
        final JSONArray racks;
        final int total;
        final int price;
        final String checked;
        final boolean stale;

        OffersData(boolean inOffers, JSONArray racks, int total, int price, String checked, boolean stale) {
            this.inOffers = inOffers;
            this.racks = racks;
            this.total = total;
            this.price = price;
            this.checked = checked;
            this.stale = stale;
        }
    }
}
