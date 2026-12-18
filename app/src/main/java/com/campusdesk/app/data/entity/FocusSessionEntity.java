package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "focus_sessions")
public class FocusSessionEntity {

    public static final String TYPE_POMODORO = "POMODORO";
    public static final String TYPE_SHORT_BREAK = "SHORT_BREAK";
    public static final String TYPE_LONG_BREAK = "LONG_BREAK";

    @PrimaryKey(autoGenerate = true)
    public long id;

    public int durationMinutes;
    public String sessionType = TYPE_POMODORO;
    public long taskId = -1L;
    public String dateIso;
    public long completedAtMillis;

    public FocusSessionEntity() {}

    public FocusSessionEntity(int durationMinutes, String sessionType, long taskId, String dateIso, long completedAtMillis) {
        this.durationMinutes = durationMinutes;
        this.sessionType = sessionType;
        this.taskId = taskId;
        this.dateIso = dateIso;
        this.completedAtMillis = completedAtMillis;
    }
}
