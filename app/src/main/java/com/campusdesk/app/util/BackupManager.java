package com.campusdesk.app.util;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.dao.CampusDao;
import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.data.entity.FocusSessionEntity;
import com.campusdesk.app.data.entity.FolderEntity;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.data.entity.NoteVersionEntity;
import com.campusdesk.app.data.entity.QuoteEntity;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.data.entity.SubjectEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.data.entity.WheelEntity;
import com.campusdesk.app.data.entity.WheelItemEntity;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Versioned JSON backup and validated restore covering all CampusDesk records and preferences.
 */
public final class BackupManager {

    public static final int CURRENT_SCHEMA_VERSION = 2;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class BackupPayload {
        public String app;
        public int schemaVersion;
        public long exportedAtMillis;

        public List<TaskEntity> tasks;
        public List<SubjectEntity> subjects;
        public List<FolderEntity> folders;
        public List<NoteEntity> notes;
        public List<NoteVersionEntity> noteVersions;
        public List<ExpenseEntity> expenses;
        public List<QuoteEntity> quotes;
        public List<WheelEntity> wheels;
        public List<WheelItemEntity> wheelItems;
        public List<RealityMessageEntity> realityMessages;
        public List<FocusSessionEntity> focusSessions;
        public Map<String, Object> preferences;
    }

    private BackupManager() {}

    public static String createBackupJson(Context context) {
        CampusDao dao = CampusDatabase.getInstance(context).campusDao();
        BackupPayload payload = new BackupPayload();
        payload.app = "CampusDesk";
        payload.schemaVersion = CURRENT_SCHEMA_VERSION;
        payload.exportedAtMillis = System.currentTimeMillis();

        payload.tasks = dao.getAllTasksSync();
        payload.subjects = dao.getAllSubjectsSync();
        payload.folders = dao.getAllFoldersSync();
        payload.notes = dao.getAllNotesSync();
        payload.noteVersions = dao.getAllNoteVersionsSync();
        payload.expenses = dao.getAllExpensesSync();
        payload.quotes = dao.getAllQuotesSync();
        payload.wheels = dao.getAllWheelsSync();
        payload.wheelItems = dao.getAllWheelItemsSync();
        payload.realityMessages = dao.getAllRealityMessagesSync();
        payload.focusSessions = dao.getAllFocusSessionsSync();
        payload.preferences = PrefsManager.getInstance(context).exportAllPreferences();
        return GSON.toJson(payload);
    }

    /**
     * Parses and strictly validates a backup JSON string before modifying any database tables.
     */
    public static BackupPayload parseAndValidate(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("Backup file is empty.");
        }
        BackupPayload payload;
        try {
            payload = GSON.fromJson(json, BackupPayload.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed JSON backup file: " + e.getMessage());
        }
        if (payload == null) {
            throw new IllegalArgumentException("Could not decode backup contents.");
        }
        if (payload.schemaVersion <= 0 || payload.schemaVersion > CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported backup schema version: " + payload.schemaVersion);
        }
        if (payload.app != null && !"CampusDesk".equals(payload.app)) {
            throw new IllegalArgumentException("File does not belong to CampusDesk.");
        }
        boolean hasAnySection = payload.tasks != null || payload.notes != null || payload.expenses != null
                || payload.quotes != null || payload.wheels != null || payload.realityMessages != null;
        if (!hasAnySection) {
            throw new IllegalArgumentException("Backup contains no recognizable CampusDesk data.");
        }
        return payload;
    }

    public static void restoreValidatedPayload(Context context, BackupPayload payload) {
        CampusDatabase db = CampusDatabase.getInstance(context);
        CampusDao dao = db.campusDao();

        db.runInTransaction(() -> {
            dao.clearTasks();
            dao.clearSubjects();
            dao.clearFolders();
            dao.clearNotes();
            dao.clearNoteVersions();
            dao.clearExpenses();
            dao.clearQuotes();
            dao.clearWheels();
            dao.clearWheelItems();
            dao.clearRealityMessages();
            dao.clearFocusSessions();

            if (payload.subjects != null) for (SubjectEntity s : payload.subjects) dao.insertSubject(s);
            if (payload.tasks != null) for (TaskEntity t : payload.tasks) dao.insertTask(t);
            if (payload.folders != null) for (FolderEntity f : payload.folders) dao.insertFolder(f);
            if (payload.notes != null) for (NoteEntity n : payload.notes) dao.insertNote(n);
            if (payload.noteVersions != null) for (NoteVersionEntity nv : payload.noteVersions) dao.insertNoteVersion(nv);
            if (payload.expenses != null) for (ExpenseEntity e : payload.expenses) dao.insertExpense(e);
            if (payload.quotes != null) for (QuoteEntity q : payload.quotes) dao.insertQuote(q);
            if (payload.wheels != null) for (WheelEntity w : payload.wheels) dao.insertWheel(w);
            if (payload.wheelItems != null) for (WheelItemEntity wi : payload.wheelItems) dao.insertWheelItem(wi);
            if (payload.realityMessages != null) for (RealityMessageEntity rm : payload.realityMessages) dao.insertRealityMessage(rm);
            if (payload.focusSessions != null) for (FocusSessionEntity fs : payload.focusSessions) dao.insertFocusSession(fs);
        });

        if (payload.preferences != null) {
            PrefsManager.getInstance(context).importPreferences(payload.preferences);
        }
    }

    public static void shareBackupFile(Context context, String json) throws Exception {
        File dir = new File(context.getCacheDir(), "backups");
        if (!dir.exists()) dir.mkdirs();
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.ENGLISH).format(new Date());
        File out = new File(dir, "campusdesk_backup_" + stamp + ".json");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(json.getBytes(StandardCharsets.UTF_8));
        }
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", out);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(intent, "Share CampusDesk Backup"));
    }

    public static void writeJsonToUri(Context context, Uri uri, String json) throws Exception {
        try (OutputStream os = context.getContentResolver().openOutputStream(uri)) {
            if (os == null) throw new IllegalStateException("Cannot open output stream");
            os.write(json.getBytes(StandardCharsets.UTF_8));
        }
    }

    public static String readTextFromUri(Context context, Uri uri) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (InputStream is = context.getContentResolver().openInputStream(uri);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}
