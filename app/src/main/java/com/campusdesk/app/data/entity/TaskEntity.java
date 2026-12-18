package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Represents a StudyBoard task, time-blocked activity, or daily/recurring habit.
 */
@Entity(tableName = "tasks")
public class TaskEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String title;
    public String subject;
    public String description;

    /** 0 = Low, 1 = Medium, 2 = High */
    public int priority;

    /** ISO date yyyy-MM-dd, or empty string if unscheduled */
    public String dueDateIso;

    /** Minutes since midnight (0..1439), or -1 if no start time */
    public int startTimeMinutes = -1;

    /** Minutes since midnight (0..1440), or -1 if no end time */
    public int endTimeMinutes = -1;

    public boolean isDailyHabit;

    /** NONE, DAILY, WEEKDAYS, WEEKLY */
    public String recurrenceRule = "NONE";

    public boolean completed;
    public String lastCompletedDateIso = "";

    public boolean reminderEnabled;
    public int reminderMinutesBefore = 15;

    public long createdAt;
    public long updatedAt;

    public TaskEntity() {}
}
