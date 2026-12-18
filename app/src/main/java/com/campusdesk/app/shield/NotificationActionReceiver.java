package com.campusdesk.app.shield;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationManagerCompat;

import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.repository.CampusRepository;
import com.campusdesk.app.util.PrefsManager;

/**
 * Handles interactive notification action buttons and scheduled task/note alarms.
 */
public class NotificationActionReceiver extends BroadcastReceiver {

    public static final String ACTION_FIRE_TASK_REMINDER = "com.campusdesk.app.ACTION_FIRE_TASK_REMINDER";
    public static final String ACTION_FIRE_NOTE_REMINDER = "com.campusdesk.app.ACTION_FIRE_NOTE_REMINDER";
    public static final String ACTION_COMPLETE_TASK = "com.campusdesk.app.ACTION_COMPLETE_TASK";
    public static final String ACTION_SNOOZE_TASK = "com.campusdesk.app.ACTION_SNOOZE_TASK";
    public static final String ACTION_SNOOZE_SHIELD = "com.campusdesk.app.ACTION_SNOOZE_SHIELD";
    public static final String ACTION_DISMISS_NOTIF = "com.campusdesk.app.ACTION_DISMISS_NOTIF";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        int notifId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIF_ID, -1);

        if (ACTION_DISMISS_NOTIF.equals(action)) {
            if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId);
            return;
        }

        if (ACTION_SNOOZE_SHIELD.equals(action)) {
            PrefsManager.getInstance(context).setShieldSnoozeMinutes(15);
            if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId);
            return;
        }

        PendingResult pendingResult = goAsync();
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            try {
                if (ACTION_FIRE_TASK_REMINDER.equals(action)) {
                    long taskId = intent.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L);
                    TaskEntity task = CampusDatabase.getInstance(context).campusDao().getTaskByIdSync(taskId);
                    if (task != null && !task.completed) {
                        NotificationHelper.showTaskReminder(context, task.id, task.title, task.subject);
                    }
                } else if (ACTION_FIRE_NOTE_REMINDER.equals(action)) {
                    long noteId = intent.getLongExtra(NotificationHelper.EXTRA_NOTE_ID, -1L);
                    NoteEntity note = CampusDatabase.getInstance(context).campusDao().getNoteByIdSync(noteId);
                    if (note != null && !note.isTrashed) {
                        NotificationHelper.showNoteReminder(context, note.id, note.title, note.plainText);
                    }
                } else if (ACTION_COMPLETE_TASK.equals(action)) {
                    long taskId = intent.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L);
                    TaskEntity task = CampusDatabase.getInstance(context).campusDao().getTaskByIdSync(taskId);
                    if (task != null && !task.completed) {
                        CampusRepository.getInstance(context).toggleTaskCompleted(task);
                    }
                    if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId);
                } else if (ACTION_SNOOZE_TASK.equals(action)) {
                    long taskId = intent.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L);
                    if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId);
                    AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
                    if (am != null && taskId > 0) {
                        Intent retry = new Intent(context, NotificationActionReceiver.class)
                                .setAction(ACTION_FIRE_TASK_REMINDER)
                                .putExtra(NotificationHelper.EXTRA_TASK_ID, taskId);
                        PendingIntent pi = PendingIntent.getBroadcast(context,
                                10000 + (int) (taskId % 50000), retry,
                                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 15 * 60_000L, pi);
                    }
                }
            } finally {
                pendingResult.finish();
            }
        });
    }
}
