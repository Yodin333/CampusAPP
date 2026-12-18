package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Snapshot history for safe note recovery.
 */
@Entity(tableName = "note_versions")
public class NoteVersionEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long noteId;
    public String title;
    public String contentHtml;
    public long savedAt;

    public NoteVersionEntity() {}

    public NoteVersionEntity(long noteId, String title, String contentHtml, long savedAt) {
        this.noteId = noteId;
        this.title = title;
        this.contentHtml = contentHtml;
        this.savedAt = savedAt;
    }
}
