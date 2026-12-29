package com.campusdesk.app.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;

import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.dao.CampusDao;
import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.data.entity.FocusSessionEntity;
import com.campusdesk.app.data.entity.FolderEntity;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.data.entity.NoteVersionEntity;
import com.campusdesk.app.data.entity.NotificationHistoryEntity;
import com.campusdesk.app.data.entity.QuoteEntity;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.data.entity.SubjectEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.data.entity.WheelEntity;
import com.campusdesk.app.data.entity.WheelItemEntity;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.util.PrefsManager;

import java.time.ZoneId;
import java.util.List;

/**
 * Single offline-first repository mediating Room SQLite access and background execution.
 */
public class CampusRepository {

    public interface Callback<T> {
        void onResult(T result);
    }

    private static volatile CampusRepository instance;
    private final Context appContext;
    private final CampusDao dao;
    private final PrefsManager prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private CampusRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.dao = CampusDatabase.getInstance(appContext).campusDao();
        this.prefs = PrefsManager.getInstance(appContext);
    }

    public static CampusRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (CampusRepository.class) {
                if (instance == null) {
                    instance = new CampusRepository(context);
                }
            }
        }
        return instance;
    }

    public CampusDao getDao() {
        return dao;
    }

    // --- LiveData Streams ---
    public LiveData<List<TaskEntity>> observeTasks() { return dao.observeAllTasks(); }
    public LiveData<List<SubjectEntity>> observeSubjects() { return dao.observeAllSubjects(); }
    public LiveData<List<FolderEntity>> observeFolders() { return dao.observeAllFolders(); }
    public LiveData<List<NoteEntity>> observeNotes() { return dao.observeAllNotes(); }
    public LiveData<List<ExpenseEntity>> observeExpenses() { return dao.observeAllExpenses(); }
    public LiveData<List<QuoteEntity>> observeQuotes() { return dao.observeAllQuotes(); }
    public LiveData<List<WheelEntity>> observeWheels() { return dao.observeAllWheels(); }
    public LiveData<List<WheelItemEntity>> observeWheelItems() { return dao.observeAllWheelItems(); }
    public LiveData<List<RealityMessageEntity>> observeRealityMessages() { return dao.observeAllRealityMessages(); }
    public LiveData<List<FocusSessionEntity>> observeFocusSessions() { return dao.observeAllFocusSessions(); }
    public LiveData<List<NotificationHistoryEntity>> observeNotificationHistory() { return dao.observeNotificationHistory(); }

    // --- Task Operations ---
    public void saveTask(TaskEntity task, Callback<Long> callback) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            long now = System.currentTimeMillis();
            if (task.createdAt == 0) task.createdAt = now;
            task.updatedAt = now;
            long id = dao.insertTask(task);
            task.id = id;
            // Keep any Fate Wheel option pushed from this task in sync with its title.
            if (task.title != null) {
                dao.updateWheelItemLabelsForTask(id, task.title);
            }
            if (callback != null) mainHandler.post(() -> callback.onResult(id));
        });
    }

    public void toggleTaskCompleted(TaskEntity task) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            ZoneId zone = DateUtils.getEffectiveZone(appContext);
            String todayIso = DateUtils.todayIso(zone);
            boolean nextCompleted = !task.completed;
            task.completed = nextCompleted;
            task.updatedAt = System.currentTimeMillis();
            if (nextCompleted) {
                task.lastCompletedDateIso = todayIso;
                if (!task.isDailyHabit && task.recurrenceRule != null
                        && !DateUtils.RECURRENCE_NONE.equals(task.recurrenceRule)) {
                    // Advance non-daily recurring task to next scheduled date & leave uncompleted for next occurrence
                    task.dueDateIso = DateUtils.nextRecurrenceDate(task.dueDateIso, task.recurrenceRule, zone);
                    task.completed = false;
                }
            }
            dao.updateTask(task);
            if (task.completed) {
                // Completed tasks should not stay on any Fate Wheel.
                dao.deleteWheelItemsByTask(task.id);
            }
        });
    }

    public void deleteTask(TaskEntity task) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            dao.deleteTask(task);
            dao.deleteWheelItemsByTask(task.id);
        });
    }

    /**
     * Resets daily habits once per calendar day using the user's configured timezone.
     */
    public void refreshDailyHabitsIfNeeded() {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            ZoneId zone = DateUtils.getEffectiveZone(appContext);
            String todayIso = DateUtils.todayIso(zone);
            if (todayIso.equals(prefs.getLastHabitResetIso())) {
                return;
            }
            List<TaskEntity> tasks = dao.getAllTasksSync();
            for (TaskEntity t : tasks) {
                if (t.isDailyHabit && t.completed && !todayIso.equals(t.lastCompletedDateIso)) {
                    t.completed = false;
                    t.dueDateIso = todayIso;
                    t.updatedAt = System.currentTimeMillis();
                    dao.updateTask(t);
                }
            }
            prefs.setLastHabitResetIso(todayIso);
        });
    }

    // --- Subjects ---
    public void insertSubject(SubjectEntity subject) {
        CampusDatabase.IO_EXECUTOR.execute(() -> dao.insertSubject(subject));
    }

    public void deleteSubject(SubjectEntity subject) {
        CampusDatabase.IO_EXECUTOR.execute(() -> dao.deleteSubject(subject));
    }

    // --- Folders ---
    public void saveFolder(FolderEntity folder) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            if (folder.createdAt == 0) folder.createdAt = System.currentTimeMillis();
            dao.insertFolder(folder);
        });
    }

    public void deleteFolder(FolderEntity folder) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            List<NoteEntity> notes = dao.getAllNotesSync();
            for (NoteEntity n : notes) {
                if (n.folderId == folder.id) {
                    n.folderId = folder.parentFolderId;
                    dao.updateNote(n);
                }
            }
            List<FolderEntity> folders = dao.getAllFoldersSync();
            for (FolderEntity f : folders) {
                if (f.parentFolderId == folder.id) {
                    f.parentFolderId = folder.parentFolderId;
                    dao.updateFolder(f);
                }
            }
            dao.deleteFolder(folder);
        });
    }

    // --- Notes & Versions ---
    public void saveNote(NoteEntity note, boolean recordVersion, Callback<Long> callback) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            long now = System.currentTimeMillis();
            if (note.createdAt == 0) note.createdAt = now;
            note.updatedAt = now;
            if (note.lastOpenedAt == 0) note.lastOpenedAt = now;
            long id = dao.insertNote(note);
            note.id = id;
            if (recordVersion) {
                dao.insertNoteVersion(new NoteVersionEntity(id, note.title, note.contentHtml, now));
            }
            if (callback != null) mainHandler.post(() -> callback.onResult(id));
        });
    }

    public void markNoteOpened(NoteEntity note) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            note.lastOpenedAt = System.currentTimeMillis();
            dao.updateNote(note);
        });
    }

    public void trashNote(NoteEntity note) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            note.isTrashed = true;
            note.trashedAt = System.currentTimeMillis();
            dao.updateNote(note);
        });
    }

    public void restoreNote(NoteEntity note) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            note.isTrashed = false;
            note.isArchived = false;
            note.trashedAt = 0L;
            dao.updateNote(note);
        });
    }

    public void deleteNotePermanently(NoteEntity note) {
        CampusDatabase.IO_EXECUTOR.execute(() -> dao.deleteNote(note));
    }

    public void getNoteVersions(long noteId, Callback<List<NoteVersionEntity>> callback) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            List<NoteVersionEntity> versions = dao.getNoteVersionsSync(noteId);
            mainHandler.post(() -> callback.onResult(versions));
        });
    }

    public void convertNoteToTask(NoteEntity note, Callback<Long> callback) {
        TaskEntity task = new TaskEntity();
        task.title = (note.title == null || note.title.trim().isEmpty()) ? "Note Task" : note.title.trim();
        task.description = note.plainText == null ? "" : note.plainText.trim();
        task.subject = (note.subjectName == null || note.subjectName.isEmpty()) ? "General" : note.subjectName;
        task.priority = 1;
        task.dueDateIso = DateUtils.todayIso(DateUtils.getEffectiveZone(appContext));
        saveTask(task, callback);
    }

    // --- Expenses (Outgoing only) ---
    public void saveExpense(ExpenseEntity expense) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            if (expense.createdAt == 0) expense.createdAt = System.currentTimeMillis();
            dao.insertExpense(expense);
        });
    }

    public void deleteExpense(ExpenseEntity expense) {
        CampusDatabase.IO_EXECUTOR.execute(() -> dao.deleteExpense(expense));
    }

    // --- Quotes ---
    public void saveQuote(QuoteEntity quote) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            if (quote.createdAt == 0) quote.createdAt = System.currentTimeMillis();
            dao.insertQuote(quote);
        });
    }

    public void deleteQuote(QuoteEntity quote) {
        CampusDatabase.IO_EXECUTOR.execute(() -> dao.deleteQuote(quote));
    }

    public void selectDefaultQuote(QuoteEntity quote) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            dao.clearDefaultQuoteSelection();
            quote.isDefaultSelected = true;
            dao.updateQuote(quote);
            prefs.setSelectedQuoteId(quote.id);
        });
    }

    // --- Fate Wheel ---
    public void saveWheel(WheelEntity wheel, Callback<Long> callback) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            if (wheel.createdAt == 0) wheel.createdAt = System.currentTimeMillis();
            long id = dao.insertWheel(wheel);
            if (callback != null) mainHandler.post(() -> callback.onResult(id));
        });
    }

    public void deleteWheel(WheelEntity wheel) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            dao.deleteWheelItemsByWheel(wheel.id);
            dao.deleteWheel(wheel);
        });
    }

    public void saveWheelItem(WheelItemEntity item) {
        CampusDatabase.IO_EXECUTOR.execute(() -> dao.insertWheelItem(item));
    }

    public void saveWheelItemsOrder(List<WheelItemEntity> items) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            for (int i = 0; i < items.size(); i++) {
                WheelItemEntity item = items.get(i);
                item.sortOrder = i;
                dao.updateWheelItem(item);
            }
        });
    }

    public void deleteWheelItem(WheelItemEntity item) {
        CampusDatabase.IO_EXECUTOR.execute(() -> dao.deleteWheelItem(item));
    }

    private static final String[] WHEEL_PALETTE = {
            "#0F766E", "#3B82F6", "#F97316", "#10B981", "#8B5CF6", "#EC4899", "#DC2626", "#D97706"
    };

    /**
     * Pushes an open StudyBoard task into the selected wheel, or removes it if already there.
     * Callback receives true when the task was pushed, false when it was removed.
     */
    public void toggleTaskInWheel(TaskEntity task, long wheelId, Callback<Boolean> callback) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            WheelItemEntity existing = dao.getWheelItemForTaskInWheelSync(task.id, wheelId);
            boolean pushed;
            if (existing != null) {
                dao.deleteWheelItem(existing);
                pushed = false;
            } else {
                int order = dao.countWheelItemsForWheel(wheelId);
                String color = WHEEL_PALETTE[order % WHEEL_PALETTE.length];
                dao.insertWheelItem(new WheelItemEntity(wheelId, task.title, color, 1f, order, task.id));
                pushed = true;
            }
            if (callback != null) mainHandler.post(() -> callback.onResult(pushed));
        });
    }

    public void resetWheelToDefaultItems(long wheelId) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            dao.deleteWheelItemsByWheel(wheelId);
            dao.insertWheelItem(new WheelItemEntity(wheelId, "25m Deep Study", "#0F766E", 1f, 0));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "Review Notes", "#3B82F6", 1f, 1));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "Clear 1 Small Task", "#F97316", 1f, 2));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "Drink Water & Stretch", "#10B981", 1f, 3));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "Practice Problems", "#8B5CF6", 1f, 4));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "5m Walk Offline", "#EC4899", 1f, 5));
        });
    }

    // --- Reality Messages & Future Self ---
    public void saveRealityMessage(RealityMessageEntity msg) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            if (msg.createdAt == 0) msg.createdAt = System.currentTimeMillis();
            dao.insertRealityMessage(msg);
        });
    }

    public void deleteRealityMessage(RealityMessageEntity msg) {
        CampusDatabase.IO_EXECUTOR.execute(() -> dao.deleteRealityMessage(msg));
    }

    // --- Focus Sessions ---
    public void recordFocusSession(int durationMinutes, String sessionType, long taskId) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            String todayIso = DateUtils.todayIso(DateUtils.getEffectiveZone(appContext));
            dao.insertFocusSession(new FocusSessionEntity(
                    durationMinutes, sessionType, taskId, todayIso, System.currentTimeMillis()
            ));
        });
    }

    // --- Notification History ---
    public void logNotification(String type, String title, String message, String targetType, long targetId) {
        CampusDatabase.IO_EXECUTOR.execute(() ->
                dao.insertNotificationHistory(new NotificationHistoryEntity(
                        type, title, message, targetType, targetId, System.currentTimeMillis()
                )));
    }

    public void clearNotificationHistory() {
        CampusDatabase.IO_EXECUTOR.execute(dao::clearNotificationHistory);
    }
}
