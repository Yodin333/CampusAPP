package com.campusdesk.app.shield;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.campusdesk.app.util.PrefsManager;

/**
 * Reschedules reminders and WorkManager/Focus Shield checks after device boot,
 * time/timezone changes, or app updates.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            NotificationHelper.rescheduleAllReminders(context);
            if (PrefsManager.getInstance(context).isNotifRealityEnabled()) {
                RealityReminderWorker.schedulePeriodic(context);
            }
        }
    }
}
