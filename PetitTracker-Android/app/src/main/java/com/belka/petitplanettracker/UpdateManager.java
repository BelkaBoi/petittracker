package com.belka.petitplanettracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class UpdateManager {
    private static final String PREFS = "updates";
    private static final String KEY_DOWNLOAD_ID = "download_id";
    private static final String USER_AGENT = "PetitTracker/2.0.1";
    private static boolean checked = false;

    private UpdateManager() {
    }

    static void check(Activity activity) {
        if (checked) {
            return;
        }
        checked = true;
        String repo = activity.getString(R.string.update_repo).trim();
        if (repo.isEmpty()) {
            return;
        }
        new Thread(() -> {
            try {
                JSONObject release = fetchJson("https://api.github.com/repos/" + repo + "/releases/latest");
                String tag = release.optString("tag_name", "");
                if (compareVersions(tag, versionName(activity)) <= 0) {
                    return;
                }
                JSONArray assets = release.optJSONArray("assets");
                JSONObject apk = null;
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset == null) {
                            continue;
                        }
                        String name = asset.optString("name", "").toLowerCase();
                        if (name.endsWith(".apk")) {
                            apk = asset;
                            break;
                        }
                    }
                }
                if (apk == null) {
                    return;
                }
                String url = apk.optString("browser_download_url", "");
                if (!url.startsWith("https://")) {
                    return;
                }
                String version = tag.startsWith("v") || tag.startsWith("V") ? tag.substring(1) : tag;
                String notes = release.optString("body", "");
                activity.runOnUiThread(() -> prompt(activity, version, notes, url));
            } catch (Exception ignored) {
            }
        }, "update-check").start();
    }

    static long pendingDownloadId(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_DOWNLOAD_ID, -1L);
    }

    static void installIfReady(Context context) {
        long id = pendingDownloadId(context);
        if (id < 0) {
            return;
        }
        DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            return;
        }
        Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(id));
        if (cursor == null) {
            return;
        }
        try {
            if (!cursor.moveToFirst()) {
                clear(context);
                return;
            }
            int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            if (status == DownloadManager.STATUS_FAILED) {
                clear(context);
                return;
            }
            if (status != DownloadManager.STATUS_SUCCESSFUL) {
                return;
            }
            Uri uri = manager.getUriForDownloadedFile(id);
            if (uri == null) {
                return;
            }
            if (Build.VERSION.SDK_INT >= 26
                && !context.getPackageManager().canRequestPackageInstalls()) {
                Intent settings = new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + context.getPackageName())
                );
                settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(settings);
                return;
            }
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(install);
            clear(context);
        } catch (Exception exception) {
            Toast.makeText(context, "Update install failed: " + exception.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            cursor.close();
        }
    }

    private static void prompt(Activity activity, String version, String notes, String url) {
        if (activity.isFinishing()) {
            return;
        }
        String message = "Version " + version + " is available.";
        if (!notes.isEmpty()) {
            message += "\n\n" + notes.substring(0, Math.min(notes.length(), 600));
        }
        new AlertDialog.Builder(activity)
            .setTitle("Update available")
            .setMessage(message)
            .setPositiveButton("Download", (dialog, which) -> download(activity, url))
            .setNegativeButton("Later", null)
            .show();
    }

    private static void download(Activity activity, String url) {
        DownloadManager manager = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            return;
        }
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle("PetitTracker update");
            request.setDescription("Downloading the latest APK");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            );
            request.setDestinationInExternalFilesDir(
                activity,
                Environment.DIRECTORY_DOWNLOADS,
                "petittracker-update.apk"
            );
            long id = manager.enqueue(request);
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_DOWNLOAD_ID, id)
                .apply();
            Toast.makeText(activity, "Downloading update…", Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            Toast.makeText(activity, "Download failed: " + exception.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_DOWNLOAD_ID)
            .apply();
    }

    private static String versionName(Context context) {
        try {
            PackageManager manager = context.getPackageManager();
            return manager.getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Exception exception) {
            return "0";
        }
    }

    private static JSONObject fetchJson(String urlText) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("User-Agent", USER_AGENT);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new Exception("HTTP " + code);
            }
            StringBuilder text = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)
            )) {
                String line;
                while ((line = reader.readLine()) != null) {
                    text.append(line);
                }
            }
            return new JSONObject(text.toString());
        } finally {
            connection.disconnect();
        }
    }

    private static int compareVersions(String left, String right) {
        String[] a = left.replaceFirst("^[vV]", "").split("[.\\-+]");
        String[] b = right.replaceFirst("^[vV]", "").split("[.\\-+]");
        int length = Math.max(a.length, b.length);
        for (int i = 0; i < length; i++) {
            int x = i < a.length ? leadingInt(a[i]) : 0;
            int y = i < b.length ? leadingInt(b[i]) : 0;
            if (x != y) {
                return x < y ? -1 : 1;
            }
        }
        return 0;
    }

    private static int leadingInt(String value) {
        int result = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') {
                break;
            }
            result = result * 10 + (c - '0');
        }
        return result;
    }
}
