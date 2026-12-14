package com.belka.petitplanettracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.util.Log;
import android.view.WindowManager;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class UpdateManager {
    private static final String PREFS = "updates";
    private static final String KEY_DOWNLOAD_ID = "download_id";
    private static final String KEY_PERMISSION_OPENED = "permission_opened";
    private static final String APK_FILE_NAME = "petittracker-update.apk";
    private static final String CHANNEL_UPDATES = "app_updates";
    private static final String LOG_TAG = "PetitTracker";
    private static final int UPDATE_NOTIFICATION_ID = 2001;
    private static final int UPDATE_REQUEST_CODE = 2001;

    private static final long RECHECK_INTERVAL_MS = 30 * 60 * 1000L;
    private static volatile boolean checked = false;
    private static volatile boolean checking = false;
    private static volatile long lastCheckAt = 0L;
    private static WeakReference<Activity> foregroundActivity = new WeakReference<>(null);

    private UpdateManager() {
    }

    static void setForegroundActivity(Activity activity) {
        foregroundActivity = new WeakReference<>(activity);
    }

    static void clearForegroundActivity(Activity activity) {
        if (foregroundActivity.get() == activity) {
            foregroundActivity = new WeakReference<>(null);
        }
    }

    static void checkNow(Context context) {
        if (checking) {
            return;
        }
        checked = false;
        check(context);
    }

    static void periodicCheck(Context context) {
        if (checking) {
            return;
        }
        long now = android.os.SystemClock.elapsedRealtime();
        if (lastCheckAt != 0L && now - lastCheckAt < RECHECK_INTERVAL_MS) {
            return;
        }
        checked = false;
        check(context);
    }

    static void check(Context context) {
        if (checked || checking) {
            return;
        }
        String repo = context.getString(R.string.update_repo).trim();
        if (repo.isEmpty()) {
            return;
        }
        checking = true;
        lastCheckAt = android.os.SystemClock.elapsedRealtime();
        String agent = "PetitTracker/" + versionName(context);
        new Thread(() -> {
            try {
                JSONObject release = fetchJson(
                    "https://api.github.com/repos/" + repo + "/releases/latest",
                    agent
                );
                String tag = release.optString("tag_name", "").trim();
                if (compareVersions(tag, versionName(context)) <= 0) {
                    checked = true;
                    return;
                }
                JSONObject apk = pickApkAsset(release.optJSONArray("assets"));
                if (apk == null) {
                    checked = true;
                    return;
                }
                String url = apk.optString("browser_download_url", "");
                if (!url.startsWith("https://")) {
                    checked = true;
                    return;
                }
                if (pendingDownloadStatus(context) >= 0) {
                    checked = true;
                    return;
                }
                String version = tag.startsWith("v") || tag.startsWith("V") ? tag.substring(1) : tag;
                String notes = release.optString("body", "");
                checked = true;
                new Handler(Looper.getMainLooper()).post(
                    () -> prompt(context, version, notes, url)
                );
            } catch (Exception exception) {
                Log.w(LOG_TAG, "update check failed", exception);
            } finally {
                checking = false;
            }
        }, "update-check").start();
    }

    static long pendingDownloadId(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_DOWNLOAD_ID, -1L);
    }

    static boolean installIfReady(Activity activity) {
        long id = pendingDownloadId(activity);
        if (id < 0) {
            return false;
        }
        DownloadManager manager = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            return true;
        }
        Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(id));
        if (cursor == null) {
            return true;
        }
        try {
            if (!cursor.moveToFirst()) {
                clear(activity);
                return false;
            }
            int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            if (status == DownloadManager.STATUS_FAILED) {
                clear(activity);
                checked = false;
                Toast.makeText(activity, "Update download failed. Please try again.", Toast.LENGTH_LONG).show();
                check(activity);
                return true;
            }
            if (status != DownloadManager.STATUS_SUCCESSFUL) {
                return true;
            }
            Uri uri = manager.getUriForDownloadedFile(id);
            if (uri == null) {
                return true;
            }
            if (!downloadedFileExists(manager, id)) {
                clear(activity);
                checked = false;
                Toast.makeText(activity, "Downloaded update file is missing. Please download it again.", Toast.LENGTH_LONG).show();
                return false;
            }
            if (!canRequestPackageInstalls(activity)) {
                showUpdateReadyNotification(activity);
                if (!permissionOpened(activity)) {
                    setPermissionOpened(activity, true);
                    openUnknownSourcesSettings(activity);
                } else {
                    showPermissionDialog(activity);
                }
                return true;
            }
            setPermissionOpened(activity, false);
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.setClipData(ClipData.newRawUri("", uri));
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(install);
            clear(activity);
            checked = false;
            cancelNotifications(activity);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(activity, "No package installer found on this device.", Toast.LENGTH_LONG).show();
        } catch (Exception exception) {
            Toast.makeText(activity, "Update install failed: " + exception.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            cursor.close();
        }
        return true;
    }

    static void onDownloadComplete(Context context) {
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
                int reason = cursor.getInt(
                    cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)
                );
                clear(context);
                checked = false;
                Activity activity = foregroundActivity.get();
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                    Toast.makeText(activity, "Update download failed. Please try again.", Toast.LENGTH_LONG).show();
                    check(activity);
                } else {
                    showDownloadFailedNotification(context, reason);
                }
                return;
            }
            if (status != DownloadManager.STATUS_SUCCESSFUL) {
                return;
            }
            Activity activity = foregroundActivity.get();
            if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                installIfReady(activity);
            } else {
                showUpdateReadyNotification(context);
            }
        } catch (Exception exception) {
            Log.w(LOG_TAG, "download complete handling failed", exception);
        } finally {
            cursor.close();
        }
    }

    private static int pendingDownloadStatus(Context context) {
        long id = pendingDownloadId(context);
        if (id < 0) {
            return -1;
        }
        DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            return -1;
        }
        Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(id));
        if (cursor == null) {
            return -1;
        }
        try {
            if (!cursor.moveToFirst()) {
                return -1;
            }
            return cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
        } catch (Exception exception) {
            return -1;
        } finally {
            cursor.close();
        }
    }

    private static JSONObject pickApkAsset(JSONArray assets) {
        if (assets == null) {
            return null;
        }
        JSONObject fallback = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) {
                continue;
            }
            String name = asset.optString("name", "").toLowerCase();
            if (!name.endsWith(".apk") || name.contains("debug")) {
                continue;
            }
            if (name.equals("petittracker.apk")) {
                return asset;
            }
            if (fallback == null) {
                fallback = asset;
            }
        }
        return fallback;
    }

    private static void prompt(Context context, String version, String notes, String url) {
        boolean overlayContext = !(context instanceof Activity);
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            if (activity.isFinishing()
                || activity.isDestroyed()
                || foregroundActivity.get() != activity) {
                checked = false;
                return;
            }
        } else if (!Settings.canDrawOverlays(context)) {
            checked = false;
            return;
        }
        String message = "Version " + version + " is available.";
        if (!notes.isEmpty()) {
            message += "\n\n" + notes.substring(0, Math.min(notes.length(), 600));
        }
        AlertDialog.Builder builder = overlayContext
            ? new AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            : new AlertDialog.Builder(context);
        AlertDialog dialog = builder
            .setTitle("Update available")
            .setMessage(message)
            .setPositiveButton("Download", (d, which) -> download(context, url))
            .setNegativeButton("Later", null)
            .create();
        if (overlayContext) {
            dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        }
        dialog.show();
    }

    private static void download(Context context, String url) {
        DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            Toast.makeText(context, "Download manager unavailable", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            File dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir != null) {
                File previous = new File(dir, APK_FILE_NAME);
                if (previous.exists() && !previous.delete()) {
                    Log.w(LOG_TAG, "could not remove old update file");
                }
            }
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle("PetitTracker update");
            request.setDescription("Downloading the latest APK");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            );
            request.setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                APK_FILE_NAME
            );
            long id = manager.enqueue(request);
            if (id < 0) {
                Toast.makeText(context, "Could not start update download", Toast.LENGTH_LONG).show();
                return;
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_DOWNLOAD_ID, id)
                .remove(KEY_PERMISSION_OPENED)
                .apply();
            cancelNotifications(context);
            Toast.makeText(context, "Downloading update…", Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            Toast.makeText(context, "Download failed: " + exception.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static void showPermissionDialog(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        new AlertDialog.Builder(activity)
            .setTitle("Allow installs")
            .setMessage("Android needs permission to install updates from PetitTracker.")
            .setPositiveButton("Open settings", (dialog, which) -> openUnknownSourcesSettings(activity))
            .setNegativeButton("Later", null)
            .show();
    }

    private static void openUnknownSourcesSettings(Activity activity) {
        try {
            Intent settings = new Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + activity.getPackageName())
            );
            settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(settings);
        } catch (Exception exception) {
            Toast.makeText(
                activity,
                "Open Settings > Apps > PetitTracker > Install unknown apps",
                Toast.LENGTH_LONG
            ).show();
        }
    }

    private static boolean canRequestPackageInstalls(Context context) {
        if (Build.VERSION.SDK_INT < 26) {
            return true;
        }
        return context.getPackageManager().canRequestPackageInstalls();
    }

    private static boolean permissionOpened(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PERMISSION_OPENED, false);
    }

    private static void setPermissionOpened(Context context, boolean opened) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PERMISSION_OPENED, opened)
            .apply();
    }

    private static void showUpdateReadyNotification(Context context) {
        showUpdateNotification(
            context,
            "Update ready to install",
            "Tap to finish updating PetitTracker"
        );
    }

    private static void showDownloadFailedNotification(Context context, int reason) {
        String text = reason == DownloadManager.ERROR_INSUFFICIENT_SPACE
            ? "Not enough storage space. Tap to try again."
            : "Download failed. Tap to try again.";
        showUpdateNotification(context, "Update download failed", text);
    }

    private static void showUpdateNotification(Context context, String title, String text) {
        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        createUpdatesChannel(manager);
        Notification notification = new Notification.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build();
        try {
            manager.notify(UPDATE_NOTIFICATION_ID, notification);
        } catch (Exception exception) {
            Log.w(LOG_TAG, "update notification failed", exception);
        }
    }

    private static void cancelNotifications(Context context) {
        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(UPDATE_NOTIFICATION_ID);
        }
    }

    private static PendingIntent openAppIntent(Context context) {
        Intent open = new Intent(context, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(
            context,
            UPDATE_REQUEST_CODE,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static void createUpdatesChannel(NotificationManager manager) {
        NotificationChannel channel = new NotificationChannel(
            CHANNEL_UPDATES,
            "App updates",
            NotificationManager.IMPORTANCE_DEFAULT
        );
        manager.createNotificationChannel(channel);
    }

    private static boolean downloadedFileExists(DownloadManager manager, long id) {
        try (ParcelFileDescriptor descriptor = manager.openDownloadedFile(id)) {
            return descriptor != null;
        } catch (Exception exception) {
            return false;
        }
    }

    private static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_DOWNLOAD_ID)
            .remove(KEY_PERMISSION_OPENED)
            .apply();
    }

    private static String versionName(Context context) {
        try {
            PackageManager manager = context.getPackageManager();
            String name = manager.getPackageInfo(context.getPackageName(), 0).versionName;
            return name == null ? "0" : name;
        } catch (Exception exception) {
            return "0";
        }
    }

    private static JSONObject fetchJson(String urlText, String userAgent) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("User-Agent", userAgent);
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
        String leftText = left == null ? "" : left.trim();
        String rightText = right == null ? "" : right.trim();
        String[] a = leftText.replaceFirst("^[vV]", "").split("[.\\-+]");
        String[] b = rightText.replaceFirst("^[vV]", "").split("[.\\-+]");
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
