package com.campusdesk.app.shield;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.campusdesk.app.R;
import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.dao.CampusDao;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.data.entity.NotificationHistoryEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.ui.MainActivity;
import com.campusdesk.app.ui.RealityCheckActivity;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.util.PrefsManager;

import java.time.ZoneId;
import java.util.List;

/**
 * Centralized Notification Manager with proper Android channels, interactive actions,
 * quiet hours enforcement, duplicate suppression, and honest alarm scheduling.
 */
public final class NotificationHelper {

    public static final String CHANNEL_SHIELD = "campusdesk_shield";
    public static final String CHANNEL_REALITY = "campusdesk_reality";
    public static final String CHANNEL_TASKS = "campusdesk_tasks";
    public static final String CHANNEL_POMODORO = "campusdesk_pomodoro";
    public static final String CHANNEL_NOTES = "campusdesk_notes";

    public static final int NOTIF_SHIELD_SERVICE_ID = 1001;
    public static final int NOTIF_SHIELD_INTERVENTION_ID = 1002;
    public static final int NOTIF_REALITY_ID = 2001;
    public static final int NOTIF_POMODORO_ID = 3001;

    public static final String EXTRA_NAV_TARGET = "nav_target";
    public static final String EXTRA_TARGET_ID = "target_id";
    public static final String EXTRA_TRIGGER_POMODORO = "trigger_pomodoro";
    public static final String EXTRA_TASK_ID = "task_id";
    public static final String EXTRA_NOTE_ID = "note_id";
    public static final String EXTRA_NOTIF_ID = "notif_id";
    public static final String EXTRA_MESSAGE_BODY = "message_body";
    public static final String EXTRA_BLOCKED_PKG = "blocked_pkg";

    private NotificationHelper() {}

    public static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) return;

        NotificationChannel shield = new NotificationChannel(
                CHANNEL_SHIELD,
                context.getString(R.string.shield_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        shield.setDescription("Focus Shield foreground monitor & gentle interventions");

        NotificationChannel reality = new NotificationChannel(
                CHANNEL_REALITY,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        reality.setDescription("Reality Check and Future Self awareness reminders");

        NotificationChannel tasks = new NotificationChannel(
                CHANNEL_TASKS,
                context.getString(R.string.tasks_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        tasks.setDescription("Scheduled StudyBoard tasks and upcoming deadlines");

        NotificationChannel pomodoro = new NotificationChannel(
                CHANNEL_POMODORO,
                context.getString(R.string.pomodoro_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        pomodoro.setDescription("Pomodoro focus and break completion alerts");

        NotificationChannel notes = new NotificationChannel(
                CHANNEL_NOTES,
                context.getString(R.string.notes_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        notes.setDescription("Reminders attached to personal notes");

        nm.createNotificationChannel(shield);
        nm.createNotificationChannel(reality);
        nm.createNotificationChannel(tasks);
        nm.createNotificationChannel(pomodoro);
        nm.createNotificationChannel(notes);
    }

    public static boolean hasPostNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true;
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isBlockedByQuietHours(Context context) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        if (!prefs.isQuietHoursEnabled()) return false;
        ZoneId zone = DateUtils.getEffectiveZone(context);
        int nowMins = DateUtils.nowTimeMinutes(zone);
        return DateUtils.isWithinQuietHours(nowMins, prefs.getQuietStartMinutes(), prefs.getQuietEndMinutes());
    }

    public static void showTaskReminder(Context context, long taskId, String title, String subject) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        if (!prefs.isNotifTasksEnabled() || isBlockedByQuietHours(context) || !hasPostNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);
        int notifId = 10000 + (int) (taskId % 50000);

        Intent openIntent = new Intent(context, MainActivity.class)
                .putExtra(EXTRA_NAV_TARGET, "STUDY")
                .putExtra(EXTRA_TARGET_ID, taskId)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(context, notifId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent completeIntent = new Intent(context, NotificationActionReceiver.class)
                .setAction(NotificationActionReceiver.ACTION_COMPLETE_TASK)
                .putExtra(EXTRA_TASK_ID, taskId)
                .putExtra(EXTRA_NOTIF_ID, notifId);
        PendingIntent completePi = PendingIntent.getBroadcast(context, notifId + 1, completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent snoozeIntent = new Intent(context, NotificationActionReceiver.class)
                .setAction(NotificationActionReceiver.ACTION_SNOOZE_TASK)
                .putExtra(EXTRA_TASK_ID, taskId)
                .putExtra(EXTRA_NOTIF_ID, notifId);
        PendingIntent snoozePi = PendingIntent.getBroadcast(context, notifId + 2, snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent focusIntent = new Intent(context, MainActivity.class)
                .putExtra(EXTRA_NAV_TARGET, "DASHBOARD")
                .putExtra(EXTRA_TRIGGER_POMODORO, true)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent focusPi = PendingIntent.getActivity(context, notifId + 3, focusIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String body = (subject == null || subject.isEmpty()) ? "Scheduled StudyBoard task" : subject + " • Scheduled now";
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_TASKS)
                .setSmallIcon(R.drawable.ic_study)
                .setContentTitle(title == null || title.isEmpty() ? "Study Reminder" : title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(R.drawable.ic_check, "Complete", completePi)
                .addAction(R.drawable.ic_time, "Snooze 15m", snoozePi)
                .addAction(R.drawable.ic_timer, "Focus", focusPi);

        applySoundAndVibration(builder, prefs);
        NotificationManagerCompat.from(context).notify(notifId, builder.build());
        recordHistory(context, "TASK", title, body, "TASK", taskId);
    }

    public static void showNoteReminder(Context context, long noteId, String title, String preview) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        if (!prefs.isNotifNotesEnabled() || isBlockedByQuietHours(context) || !hasPostNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);
        int notifId = 20000 + (int) (noteId % 50000);

        Intent openIntent = new Intent(context, MainActivity.class)
                .putExtra(EXTRA_NAV_TARGET, "NOTES")
                .putExtra(EXTRA_TARGET_ID, noteId)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(context, notifId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String safeTitle = (title == null || title.isEmpty()) ? "Note Reminder" : title;
        String safeBody = (preview == null || preview.isEmpty()) ? "Tap to open your note in CampusDesk" : preview;
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_NOTES)
                .setSmallIcon(R.drawable.ic_notes)
                .setContentTitle(safeTitle)
                .setContentText(safeBody)
                .setAutoCancel(true)
                .setContentIntent(openPi);

        applySoundAndVibration(builder, prefs);
        NotificationManagerCompat.from(context).notify(notifId, builder.build());
        recordHistory(context, "NOTE", safeTitle, safeBody, "NOTE", noteId);
    }

    public static void showPomodoroNotification(Context context, String title, String body) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        if (!prefs.isNotifPomodoroEnabled() || !hasPostNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);
        Intent openIntent = new Intent(context, MainActivity.class)
                .putExtra(EXTRA_NAV_TARGET, "DASHBOARD")
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(context, NOTIF_POMODORO_ID, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_POMODORO)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPi);

        applySoundAndVibration(builder, prefs);
        NotificationManagerCompat.from(context).notify(NOTIF_POMODORO_ID, builder.build());
        recordHistory(context, "POMODORO", title, body, "DASHBOARD", -1L);
    }

    public static void showRealityReminderNotification(Context context, String title, String message) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        if (!prefs.isNotifRealityEnabled() || isBlockedByQuietHours(context) || !hasPostNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);

        Intent checkIntent = new Intent(context, RealityCheckActivity.class)
                .putExtra(EXTRA_MESSAGE_BODY, message)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent checkPi = PendingIntent.getActivity(context, NOTIF_REALITY_ID, checkIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent focusIntent = new Intent(context, MainActivity.class)
                .putExtra(EXTRA_NAV_TARGET, "DASHBOARD")
                .putExtra(EXTRA_TRIGGER_POMODORO, true)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent focusPi = PendingIntent.getActivity(context, NOTIF_REALITY_ID + 1, focusIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent dismissIntent = new Intent(context, NotificationActionReceiver.class)
                .setAction(NotificationActionReceiver.ACTION_DISMISS_NOTIF)
                .putExtra(EXTRA_NOTIF_ID, NOTIF_REALITY_ID);
        PendingIntent dismissPi = PendingIntent.getBroadcast(context, NOTIF_REALITY_ID + 2, dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_REALITY)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(checkPi)
                .addAction(R.drawable.ic_shield, "Reality Check", checkPi)
                .addAction(R.drawable.ic_timer, "Start Focus", focusPi)
                .addAction(R.drawable.ic_delete, "Dismiss", dismissPi);

        applySoundAndVibration(builder, prefs);
        NotificationManagerCompat.from(context).notify(NOTIF_REALITY_ID, builder.build());
        recordHistory(context, "REALITY", title, message, "REALITY", -1L);
    }

    public static void showShieldInterventionNotification(Context context, String appLabel, String message, boolean headsUp) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        if (!prefs.isNotifShieldEnabled() || isBlockedByQuietHours(context) || !hasPostNotificationPermission(context)) {
            return;
        }
        ensureChannels(context);
        String channel = headsUp ? CHANNEL_REALITY : CHANNEL_SHIELD;

        Intent checkIntent = new Intent(context, RealityCheckActivity.class)
                .putExtra(EXTRA_MESSAGE_BODY, message)
                .putExtra(EXTRA_BLOCKED_PKG, appLabel)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent checkPi = PendingIntent.getActivity(context, NOTIF_SHIELD_INTERVENTION_ID, checkIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent studyIntent = new Intent(context, MainActivity.class)
                .putExtra(EXTRA_NAV_TARGET, "STUDY")
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent studyPi = PendingIntent.getActivity(context, NOTIF_SHIELD_INTERVENTION_ID + 1, studyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent snoozeIntent = new Intent(context, NotificationActionReceiver.class)
                .setAction(NotificationActionReceiver.ACTION_SNOOZE_SHIELD)
                .putExtra(EXTRA_NOTIF_ID, NOTIF_SHIELD_INTERVENTION_ID);
        PendingIntent snoozePi = PendingIntent.getBroadcast(context, NOTIF_SHIELD_INTERVENTION_ID + 2, snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = "Focus Shield • " + (appLabel == null ? "Pause & Reflect" : appLabel);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(headsUp ? NotificationCompat.PRIORITY_HIGH : NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(checkPi)
                .addAction(R.drawable.ic_study, "My Tasks", studyPi)
                .addAction(R.drawable.ic_shield, "Open Message", checkPi)
                .addAction(R.drawable.ic_time, "Snooze 15m", snoozePi);

        applySoundAndVibration(builder, prefs);
        NotificationManagerCompat.from(context).notify(NOTIF_SHIELD_INTERVENTION_ID, builder.build());
        recordHistory(context, "SHIELD", title, message, "REALITY", -1L);
    }

    private static void applySoundAndVibration(NotificationCompat.Builder builder, PrefsManager prefs) {
        int defaults = 0;
        if (prefs.isNotifSoundEnabled()) defaults |= NotificationCompat.DEFAULT_SOUND;
        if (prefs.isNotifVibrateEnabled()) defaults |= NotificationCompat.DEFAULT_VIBRATE;
        if (defaults == 0) {
            builder.setSilent(true);
        } else {
            builder.setDefaults(defaults);
        }
    }

    private static void recordHistory(Context context, String type, String title, String body, String targetType, long targetId) {
        CampusDatabase.IO_EXECUTOR.execute(() ->
                CampusDatabase.getInstance(context).campusDao().insertNotificationHistory(
                        new NotificationHistoryEntity(type, title == null ? "" : title,
                                body == null ? "" : body, targetType, targetId, System.currentTimeMillis())
                ));
    }

    /**
     * Schedules a StudyBoard task reminder. Returns true ONLY if scheduling actually succeeded.
     */
    public static boolean scheduleTaskReminder(Context context, TaskEntity task) {
        if (task == null || !task.reminderEnabled || task.completed
                || task.dueDateIso == null || task.dueDateIso.isEmpty() || task.startTimeMinutes < 0) {
            cancelTaskReminder(context, task == null ? 0 : task.id);
            return false;
        }
        ZoneId zone = DateUtils.getEffectiveZone(context);
        long dueMillis = DateUtils.toEpochMillis(task.dueDateIso, task.startTimeMinutes, zone);
        long triggerAt = dueMillis - Math.max(0, task.reminderMinutesBefore) * 60_000L;
        if (triggerAt <= System.currentTimeMillis()) {
            return false;
        }
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return false;

        Intent intent = new Intent(context, NotificationActionReceiver.class)
                .setAction(NotificationActionReceiver.ACTION_FIRE_TASK_REMINDER)
                .putExtra(EXTRA_TASK_ID, task.id);
        int reqCode = 10000 + (int) (task.id % 50000);
        PendingIntent pi = PendingIntent.getBroadcast(context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            }
            return true;
        } catch (SecurityException e) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                return true;
            } catch (Exception ignored) {
                return false;
            }
        } catch (Exception e) {
            return false;
        }
    }

    public static void cancelTaskReminder(Context context, long taskId) {
        if (taskId <= 0) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(context, NotificationActionReceiver.class)
                .setAction(NotificationActionReceiver.ACTION_FIRE_TASK_REMINDER);
        int reqCode = 10000 + (int) (taskId % 50000);
        PendingIntent pi = PendingIntent.getBroadcast(context, reqCode, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }

    public static boolean scheduleNoteReminder(Context context, NoteEntity note) {
        if (note == null || note.reminderAtMillis <= System.currentTimeMillis() || note.isTrashed) {
            cancelNoteReminder(context, note == null ? 0 : note.id);
            return false;
        }
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return false;

        Intent intent = new Intent(context, NotificationActionReceiver.class)
                .setAction(NotificationActionReceiver.ACTION_FIRE_NOTE_REMINDER)
                .putExtra(EXTRA_NOTE_ID, note.id);
        int reqCode = 20000 + (int) (note.id % 50000);
        PendingIntent pi = PendingIntent.getBroadcast(context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, note.reminderAtMillis, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, note.reminderAtMillis, pi);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void cancelNoteReminder(Context context, long noteId) {
        if (noteId <= 0) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(context, NotificationActionReceiver.class)
                .setAction(NotificationActionReceiver.ACTION_FIRE_NOTE_REMINDER);
        int reqCode = 20000 + (int) (noteId % 50000);
        PendingIntent pi = PendingIntent.getBroadcast(context, reqCode, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }

    public static void rescheduleAllReminders(Context context) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            CampusDao dao = CampusDatabase.getInstance(context).campusDao();
            List<TaskEntity> tasks = dao.getAllTasksSync();
            for (TaskEntity t : tasks) {
                if (t.reminderEnabled && !t.completed) {
                    scheduleTaskReminder(context, t);
                }
            }
            List<NoteEntity> notes = dao.getAllNotesSync();
            long now = System.currentTimeMillis();
            for (NoteEntity n : notes) {
                if (!n.isTrashed && n.reminderAtMillis > now) {
                    scheduleNoteReminder(context, n);
                }
            }
        });
    }
}
