package com.belka.petitplanettracker;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class CodeActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String key = intent.getStringExtra("key");
        if (key == null || key.isEmpty()) {
            return;
        }
        TrackerStore store = TrackerStore.getInstance(context);
        String action = intent.getAction();
        if ("ban".equals(action)) {
            store.ban(key);
        } else if ("keep".equals(action)) {
            store.keep(key);
        }
        int notificationId = intent.getIntExtra("notification_id", -1);
        if (notificationId >= 0) {
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.cancel(notificationId);
            }
        }
    }
}
