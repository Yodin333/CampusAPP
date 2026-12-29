package com.campusdesk.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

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

import java.util.List;

@Dao
public interface CampusDao {

    // --- Tasks ---
    @Query("SELECT * FROM tasks ORDER BY completed ASC, priority DESC, dueDateIso ASC, startTimeMinutes ASC, id DESC")
    LiveData<List<TaskEntity>> observeAllTasks();

    @Query("SELECT * FROM tasks")
    List<TaskEntity> getAllTasksSync();

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    TaskEntity getTaskByIdSync(long id);

    @Query("SELECT COUNT(*) FROM tasks WHERE completed = 0")
    int countIncompleteTasksSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertTask(TaskEntity task);

    @Update
    void updateTask(TaskEntity task);

    @Delete
    void deleteTask(TaskEntity task);

    @Query("DELETE FROM tasks")
    void clearTasks();

    // --- Subjects ---
    @Query("SELECT * FROM subjects ORDER BY sortOrder ASC, name ASC")
    LiveData<List<SubjectEntity>> observeAllSubjects();

    @Query("SELECT * FROM subjects ORDER BY sortOrder ASC, name ASC")
    List<SubjectEntity> getAllSubjectsSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertSubject(SubjectEntity subject);

    @Delete
    void deleteSubject(SubjectEntity subject);

    @Query("DELETE FROM subjects")
    void clearSubjects();

    // --- Folders ---
    @Query("SELECT * FROM folders ORDER BY name ASC")
    LiveData<List<FolderEntity>> observeAllFolders();

    @Query("SELECT * FROM folders ORDER BY name ASC")
    List<FolderEntity> getAllFoldersSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertFolder(FolderEntity folder);

    @Update
    void updateFolder(FolderEntity folder);

    @Delete
    void deleteFolder(FolderEntity folder);

    @Query("DELETE FROM folders")
    void clearFolders();

    // --- Notes ---
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    LiveData<List<NoteEntity>> observeAllNotes();

    @Query("SELECT * FROM notes")
    List<NoteEntity> getAllNotesSync();

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    NoteEntity getNoteByIdSync(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertNote(NoteEntity note);

    @Update
    void updateNote(NoteEntity note);

    @Delete
    void deleteNote(NoteEntity note);

    @Query("DELETE FROM notes")
    void clearNotes();

    // --- Note Versions ---
    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY savedAt DESC LIMIT 20")
    List<NoteVersionEntity> getNoteVersionsSync(long noteId);

    @Query("SELECT * FROM note_versions")
    List<NoteVersionEntity> getAllNoteVersionsSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertNoteVersion(NoteVersionEntity version);

    @Query("DELETE FROM note_versions")
    void clearNoteVersions();

    // --- Expenses (Outgoing Only) ---
    @Query("SELECT * FROM expenses ORDER BY dateIso DESC, timeMinutes DESC, id DESC")
    LiveData<List<ExpenseEntity>> observeAllExpenses();

    @Query("SELECT * FROM expenses ORDER BY dateIso DESC, timeMinutes DESC, id DESC")
    List<ExpenseEntity> getAllExpensesSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertExpense(ExpenseEntity expense);

    @Update
    void updateExpense(ExpenseEntity expense);

    @Delete
    void deleteExpense(ExpenseEntity expense);

    @Query("DELETE FROM expenses")
    void clearExpenses();

    // --- Quotes ---
    @Query("SELECT * FROM quotes ORDER BY isFavorite DESC, id ASC")
    LiveData<List<QuoteEntity>> observeAllQuotes();

    @Query("SELECT * FROM quotes ORDER BY id ASC")
    List<QuoteEntity> getAllQuotesSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertQuote(QuoteEntity quote);

    @Update
    void updateQuote(QuoteEntity quote);

    @Delete
    void deleteQuote(QuoteEntity quote);

    @Query("UPDATE quotes SET isDefaultSelected = 0")
    void clearDefaultQuoteSelection();

    @Query("DELETE FROM quotes")
    void clearQuotes();

    // --- Fate Wheels ---
    @Query("SELECT * FROM wheels ORDER BY isDefault DESC, id ASC")
    LiveData<List<WheelEntity>> observeAllWheels();

    @Query("SELECT * FROM wheels ORDER BY id ASC")
    List<WheelEntity> getAllWheelsSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertWheel(WheelEntity wheel);

    @Update
    void updateWheel(WheelEntity wheel);

    @Delete
    void deleteWheel(WheelEntity wheel);

    @Query("DELETE FROM wheels")
    void clearWheels();

    @Query("SELECT * FROM wheel_items ORDER BY sortOrder ASC, id ASC")
    LiveData<List<WheelItemEntity>> observeAllWheelItems();

    @Query("SELECT * FROM wheel_items WHERE wheelId = :wheelId ORDER BY sortOrder ASC, id ASC")
    List<WheelItemEntity> getWheelItemsSync(long wheelId);

    @Query("SELECT * FROM wheel_items ORDER BY sortOrder ASC, id ASC")
    List<WheelItemEntity> getAllWheelItemsSync();

    @Query("SELECT * FROM wheel_items WHERE taskId = :taskId AND wheelId = :wheelId LIMIT 1")
    WheelItemEntity getWheelItemForTaskInWheelSync(long taskId, long wheelId);

    @Query("UPDATE wheel_items SET label = :label WHERE taskId = :taskId")
    void updateWheelItemLabelsForTask(long taskId, String label);

    @Query("DELETE FROM wheel_items WHERE taskId = :taskId")
    void deleteWheelItemsByTask(long taskId);

    @Query("SELECT COUNT(*) FROM wheel_items WHERE wheelId = :wheelId")
    int countWheelItemsForWheel(long wheelId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertWheelItem(WheelItemEntity item);

    @Update
    void updateWheelItem(WheelItemEntity item);

    @Delete
    void deleteWheelItem(WheelItemEntity item);

    @Query("DELETE FROM wheel_items WHERE wheelId = :wheelId")
    void deleteWheelItemsByWheel(long wheelId);

    @Query("DELETE FROM wheel_items")
    void clearWheelItems();

    // --- Reality Messages & Future Self ---
    @Query("SELECT * FROM reality_messages ORDER BY isPinned DESC, createdAt DESC")
    LiveData<List<RealityMessageEntity>> observeAllRealityMessages();

    @Query("SELECT * FROM reality_messages ORDER BY isPinned DESC, createdAt DESC")
    List<RealityMessageEntity> getAllRealityMessagesSync();

    @Query("SELECT * FROM reality_messages WHERE id = :id LIMIT 1")
    RealityMessageEntity getRealityMessageByIdSync(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertRealityMessage(RealityMessageEntity msg);

    @Update
    void updateRealityMessage(RealityMessageEntity msg);

    @Delete
    void deleteRealityMessage(RealityMessageEntity msg);

    @Query("DELETE FROM reality_messages")
    void clearRealityMessages();

    // --- Focus Sessions ---
    @Query("SELECT * FROM focus_sessions ORDER BY completedAtMillis DESC")
    LiveData<List<FocusSessionEntity>> observeAllFocusSessions();

    @Query("SELECT * FROM focus_sessions ORDER BY completedAtMillis DESC")
    List<FocusSessionEntity> getAllFocusSessionsSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertFocusSession(FocusSessionEntity session);

    @Query("DELETE FROM focus_sessions")
    void clearFocusSessions();

    // --- Notification History ---
    @Query("SELECT * FROM notification_history ORDER BY createdAtMillis DESC LIMIT 100")
    LiveData<List<NotificationHistoryEntity>> observeNotificationHistory();

    @Query("SELECT * FROM notification_history ORDER BY createdAtMillis DESC LIMIT 100")
    List<NotificationHistoryEntity> getNotificationHistorySync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertNotificationHistory(NotificationHistoryEntity history);

    @Query("DELETE FROM notification_history")
    void clearNotificationHistory();
}
