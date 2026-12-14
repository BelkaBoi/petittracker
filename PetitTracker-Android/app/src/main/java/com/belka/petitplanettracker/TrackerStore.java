package com.belka.petitplanettracker;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TrackerStore {
    static final long COOLDOWN_MS = 10 * 60 * 1000L;

    private static TrackerStore instance;

    private final SharedPreferences prefs;
    private final Map<String, Long> shown = new HashMap<>();
    private final Set<String> banned = new HashSet<>();
    private final Map<String, HistoryEntry> history = new LinkedHashMap<>();
    private String date = "";
    private int revision = 0;

    static synchronized TrackerStore getInstance(Context context) {
        if (instance == null) {
            instance = new TrackerStore(context.getApplicationContext());
        }
        return instance;
    }

    private TrackerStore(Context context) {
        prefs = context.getSharedPreferences("tracker_state", Context.MODE_PRIVATE);
        load();
    }

    synchronized void load() {
        String raw = prefs.getString("state", null);
        if (raw != null) {
            try {
                JSONObject obj = new JSONObject(raw);
                date = obj.optString("date", "");
                JSONObject shownObj = obj.optJSONObject("shown");
                if (shownObj != null) {
                    Iterator<String> keys = shownObj.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        shown.put(key, shownObj.optLong(key, 0L));
                    }
                }
                JSONArray bannedArray = obj.optJSONArray("banned");
                if (bannedArray == null) {
                    bannedArray = obj.optJSONArray("blocked");
                }
                if (bannedArray != null) {
                    for (int i = 0; i < bannedArray.length(); i++) {
                        String key = bannedArray.optString(i, "");
                        if (!key.isEmpty()) {
                            banned.add(key);
                        }
                    }
                }
                JSONObject historyObj = obj.optJSONObject("history");
                if (historyObj != null) {
                    Iterator<String> keys = historyObj.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        JSONObject entry = historyObj.optJSONObject(key);
                        if (entry != null) {
                            history.put(key, readHistoryEntry(key, entry));
                        }
                    }
                } else {
                    JSONArray historyArray = obj.optJSONArray("history");
                    if (historyArray != null) {
                        for (int i = 0; i < historyArray.length(); i++) {
                            JSONObject entry = historyArray.optJSONObject(i);
                            if (entry == null) {
                                continue;
                            }
                            String key = entry.optString("key", "");
                            if (key.isEmpty() && entry.has("code")) {
                                key = entry.optInt("item_id", 30136) + ":" + cleanCode(entry.optString("code", ""));
                            }
                            if (!key.isEmpty()) {
                                history.put(key, readHistoryEntry(key, entry));
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        long now = System.currentTimeMillis();
        for (String key : new HashSet<>(shown.keySet())) {
            if (!history.containsKey(key)) {
                history.put(key, minimalEntry(key, shown.get(key) == null ? now : shown.get(key), now));
            }
        }
        for (String key : banned) {
            if (!history.containsKey(key)) {
                history.put(key, minimalEntry(key, now, now));
            }
        }
        midnightCheck();
    }

    synchronized boolean midnightCheck() {
        String today = LocalDate.now().toString();
        if (!today.equals(date)) {
            date = today;
            shown.clear();
            banned.clear();
            history.clear();
            revision++;
            save();
            return true;
        }
        return false;
    }

    synchronized void resetForServer() {
        shown.clear();
        banned.clear();
        history.clear();
        revision++;
        save();
    }

    synchronized List<Rack> collect(int itemId, String itemName, JSONArray racks, long now) {
        List<Rack> fresh = new ArrayList<>();
        if (racks == null) {
            return fresh;
        }
        boolean dirty = false;
        for (int i = 0; i < racks.length(); i++) {
            JSONObject rack = racks.optJSONObject(i);
            if (rack == null) {
                continue;
            }
            String planet = rack.optString("planet", "").trim();
            String code = cleanCode(rack.optString("code", ""));
            if (planet.isEmpty() || code.isEmpty()) {
                continue;
            }
            String key = itemId + ":" + code;
            int amount = rack.has("n") ? rack.optInt("n", -1) : -1;
            int price = rack.has("price") ? rack.optInt("price", -1) : -1;
            HistoryEntry entry = history.get(key);
            if (entry == null) {
                entry = new HistoryEntry();
                entry.key = key;
                entry.itemId = itemId;
                entry.itemName = itemName;
                entry.planet = planet;
                entry.code = code;
                entry.amount = amount;
                entry.price = price;
                entry.firstSeen = now;
                entry.lastSeen = now;
                entry.statusAt = now;
                entry.banned = banned.contains(key);
                history.put(key, entry);
                dirty = true;
            } else {
                if (entry.itemName == null || !entry.itemName.equals(itemName)) {
                    entry.itemName = itemName;
                    dirty = true;
                }
                if (!planet.equals(entry.planet)) {
                    entry.planet = planet;
                    dirty = true;
                }
                if (!code.equals(entry.code)) {
                    entry.code = code;
                    dirty = true;
                }
                if (entry.amount != amount) {
                    entry.amount = amount;
                    dirty = true;
                }
                if (entry.price != price) {
                    entry.price = price;
                    dirty = true;
                }
                entry.lastSeen = now;
                entry.banned = banned.contains(key);
            }
            if (banned.contains(key)) {
                continue;
            }
            Long last = shown.get(key);
            if (last != null && now - last < COOLDOWN_MS) {
                continue;
            }
            shown.put(key, now);
            dirty = true;
            fresh.add(new Rack(itemId, itemName, planet, code, amount, price, key));
        }
        if (dirty) {
            revision++;
            save();
        }
        return fresh;
    }

    synchronized void keep(String key) {
        banned.remove(key);
        shown.put(key, System.currentTimeMillis());
        HistoryEntry entry = history.get(key);
        if (entry != null) {
            entry.statusAt = System.currentTimeMillis();
            entry.banned = false;
        }
        revision++;
        save();
    }

    synchronized void ban(String key) {
        shown.remove(key);
        banned.add(key);
        HistoryEntry entry = history.get(key);
        if (entry != null) {
            entry.statusAt = System.currentTimeMillis();
            entry.banned = true;
        }
        revision++;
        save();
    }

    synchronized List<HistoryEntry> getHistory() {
        midnightCheck();
        List<HistoryEntry> result = new ArrayList<>();
        for (HistoryEntry entry : history.values()) {
            HistoryEntry copy = entry.copy();
            copy.banned = banned.contains(entry.key);
            result.add(copy);
        }
        return result;
    }

    synchronized int cooldownCount() {
        prune(System.currentTimeMillis());
        return shown.size();
    }

    synchronized int bannedCount() {
        return banned.size();
    }

    synchronized int getRevision() {
        return revision;
    }

    static String cleanCode(String code) {
        if (code == null) {
            return "";
        }
        return code.trim().replaceFirst("^[A-Za-z]{2,4}-", "");
    }

    private void prune(long now) {
        Iterator<Map.Entry<String, Long>> iterator = shown.entrySet().iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().getValue() >= COOLDOWN_MS) {
                iterator.remove();
            }
        }
    }

    private void save() {
        try {
            JSONObject obj = new JSONObject();
            obj.put("date", date);
            JSONObject shownObj = new JSONObject();
            long now = System.currentTimeMillis();
            for (Map.Entry<String, Long> entry : shown.entrySet()) {
                if (now - entry.getValue() < COOLDOWN_MS) {
                    shownObj.put(entry.getKey(), entry.getValue());
                }
            }
            obj.put("shown", shownObj);
            JSONArray bannedArray = new JSONArray();
            for (String key : banned) {
                bannedArray.put(key);
            }
            obj.put("banned", bannedArray);
            obj.put("blocked", bannedArray);
            JSONObject historyObj = new JSONObject();
            for (Map.Entry<String, HistoryEntry> item : history.entrySet()) {
                historyObj.put(item.getKey(), item.getValue().toJson());
            }
            obj.put("history", historyObj);
            prefs.edit().putString("state", obj.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private HistoryEntry readHistoryEntry(String key, JSONObject raw) {
        HistoryEntry entry = minimalEntry(key, raw.optLong("first_seen", raw.optLong("last_seen", System.currentTimeMillis())), System.currentTimeMillis());
        entry.itemName = raw.optString("item_name", entry.itemName);
        entry.planet = raw.optString("planet", entry.planet);
        entry.code = raw.optString("code", entry.code);
        entry.amount = raw.has("amount") ? raw.optInt("amount", -1) : raw.optInt("n", -1);
        entry.price = raw.optInt("price", -1);
        entry.lastSeen = raw.optLong("last_seen", entry.lastSeen);
        entry.statusAt = raw.optLong("status_at", entry.lastSeen);
        entry.banned = banned.contains(key);
        return entry;
    }

    private HistoryEntry minimalEntry(String key, long firstSeen, long now) {
        int itemId;
        String code;
        int separator = key.indexOf(':');
        if (separator >= 0) {
            try {
                itemId = Integer.parseInt(key.substring(0, separator));
            } catch (Exception exception) {
                itemId = 30136;
            }
            code = key.substring(separator + 1);
        } else {
            itemId = 30136;
            code = key;
        }
        Item item = Item.byId(itemId);
        HistoryEntry entry = new HistoryEntry();
        entry.key = key;
        entry.itemId = itemId;
        entry.itemName = item == null ? "Item " + itemId : item.name;
        entry.planet = "—";
        entry.code = code;
        entry.amount = -1;
        entry.price = -1;
        entry.firstSeen = firstSeen;
        entry.lastSeen = now;
        entry.statusAt = firstSeen;
        entry.banned = banned.contains(key);
        return entry;
    }

    static final class HistoryEntry {
        String key;
        int itemId;
        String itemName;
        String planet;
        String code;
        int amount;
        int price;
        long firstSeen;
        long lastSeen;
        long statusAt;
        boolean banned;

        HistoryEntry copy() {
            HistoryEntry copy = new HistoryEntry();
            copy.key = key;
            copy.itemId = itemId;
            copy.itemName = itemName;
            copy.planet = planet;
            copy.code = code;
            copy.amount = amount;
            copy.price = price;
            copy.firstSeen = firstSeen;
            copy.lastSeen = lastSeen;
            copy.statusAt = statusAt;
            copy.banned = banned;
            return copy;
        }

        JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("item_id", itemId);
                obj.put("item_name", itemName);
                obj.put("planet", planet);
                obj.put("code", code);
                obj.put("amount", amount);
                obj.put("price", price);
                obj.put("first_seen", firstSeen);
                obj.put("last_seen", lastSeen);
                obj.put("status_at", statusAt);
            } catch (Exception ignored) {
            }
            return obj;
        }
    }
}
