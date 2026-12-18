package com.campusdesk.app.shield;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.util.PrefsManager;

import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Periodic WorkManager job delivering gentle Reality Check reminders
 * respecting quiet hours and user interval preferences.
 */
public class RealityReminderWorker extends Worker {

    private static final String WORK_NAME = "campusdesk_reality_reminder";

    public RealityReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        PrefsManager prefs = PrefsManager.getInstance(ctx);
        if (!prefs.isNotifRealityEnabled() || NotificationHelper.isBlockedByQuietHours(ctx)) {
            return Result.success();
        }
        List<RealityMessageEntity> list = CampusDatabase.getInstance(ctx).campusDao().getAllRealityMessagesSync();
        String msg = prefs.getPinnedGoal();
        if (!list.isEmpty()) {
            msg = list.get(new Random().nextInt(list.size())).body;
        }
        NotificationHelper.showRealityReminderNotification(ctx, "Reality Check", msg);
        return Result.success();
    }

    public static void schedulePeriodic(Context context) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        if (!prefs.isNotifRealityEnabled()) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME);
            return;
        }
        int mins = Math.max(15, prefs.getRealityIntervalMinutes());
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(
                RealityReminderWorker.class, mins, TimeUnit.MINUTES)
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req);
    }

    public static void cancel(Context context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME);
    }
}
