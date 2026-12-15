package com.belka.petitplanettracker;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

final class AppSettings {
    static final int DEFAULT_ACCENT = 0xFFF5C542;

    private AppSettings() {
    }

    static int accent(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
        return prefs.getInt("accent", DEFAULT_ACCENT);
    }

    static void setAccent(Context context, int color) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit()
            .putInt("accent", color)
            .apply();
    }

    static final String[] SERVER_IDS = {"eu", "asia", "us", "cht"};
    static final String[] SERVER_LABELS = {"EU", "Asia", "US", "TW, HK, MO"};

    static String server(Context context) {
        String value = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getString("server", "eu");
        for (String id : SERVER_IDS) {
            if (id.equals(value)) {
                return id;
            }
        }
        return "eu";
    }

    static String serverLabel(Context context) {
        String id = server(context);
        for (int index = 0; index < SERVER_IDS.length; index++) {
            if (SERVER_IDS[index].equals(id)) {
                return SERVER_LABELS[index];
            }
        }
        return SERVER_LABELS[0];
    }

    static void setServer(Context context, String id) {
        String selected = "eu";
        for (String candidate : SERVER_IDS) {
            if (candidate.equals(id)) {
                selected = candidate;
                break;
            }
        }
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit()
            .putString("server", selected)
            .apply();
    }

    static int lighten(int color, float amount) {
        int r = Math.min(255, Math.round(Color.red(color) + (255 - Color.red(color)) * amount));
        int g = Math.min(255, Math.round(Color.green(color) + (255 - Color.green(color)) * amount));
        int b = Math.min(255, Math.round(Color.blue(color) + (255 - Color.blue(color)) * amount));
        return Color.rgb(r, g, b);
    }

    static int textOn(int color) {
        double luminance = (0.2126 * Color.red(color) + 0.7152 * Color.green(color) + 0.0722 * Color.blue(color)) / 255.0;
        return luminance > 0.58 ? 0xFF1E1F22 : 0xFFFFFFFF;
    }

    static int parseColor(String text, int fallback) {
        try {
            String value = text == null ? "" : text.trim();
            if (!value.startsWith("#")) {
                value = "#" + value;
            }
            return Color.parseColor(value);
        } catch (Exception exception) {
            return fallback;
        }
    }

    static String hex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }
}
