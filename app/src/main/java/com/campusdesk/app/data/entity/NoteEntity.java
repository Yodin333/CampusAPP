package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Rich-text / academic note supporting templates, nested folders, tags,
 * checklists, pinning, archive, trash recovery, and reminders.
 */
@Entity(tableName = "notes")
public class NoteEntity {

    public static final String TYPE_QUICK = "QUICK";
    public static final String TYPE_STUDY = "STUDY";
    public static final String TYPE_JOURNAL = "JOURNAL";
    public static final String TYPE_PROJECT = "PROJECT";
    public static final String TYPE_LECTURE = "LECTURE";
    public static final String TYPE_BOOK = "BOOK";
    public static final String TYPE_CODE = "CODE";
    public static final String TYPE_LOG = "LOG";
    public static final String TYPE_CHECKLIST = "CHECKLIST";

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String title;
    /** Stored as clean HTML so headings, bold, italic, underline, strike, highlight, lists, links, code survive reopen */
    public String contentHtml;
    /** Plain-text cache for fast search & preview */
    public String plainText;

    /** Legacy / checklist JSON array string when noteType == CHECKLIST or optional inline checklist */
    public String checklistJson = "";

    public long folderId;
    public String noteType = TYPE_QUICK;
    public String tagsCsv = "";
    public String subjectName = "";

    public boolean isPinned;
    public boolean isFavorite;
    public boolean isArchived;
    public boolean isTrashed;
    public long trashedAt;

    public long reminderAtMillis;
    public long lastOpenedAt;
    public long createdAt;
    public long updatedAt;

    public NoteEntity() {}
}
