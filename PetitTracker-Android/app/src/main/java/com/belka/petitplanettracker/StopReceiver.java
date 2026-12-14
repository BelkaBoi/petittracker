package com.belka.petitplanettracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class StopReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        synchronized (TrackerService.selectedIds) {
            TrackerService.selectedIds.clear();
        }
        context.stopService(new Intent(context, TrackerService.class));
    }
}
