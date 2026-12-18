package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "notification_history")
public class NotificationHistoryEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String type;
    public String title;
    public String message;
    public String targetType = "";
    public long targetId = -1L;
    public String actionTaken = "";
    public long createdAtMillis;

    public NotificationHistoryEntity() {}

    public NotificationHistoryEntity(String type, String title, String message, String targetType, long targetId, long createdAtMillis) {
        this.type = type;
        this.title = title;
        this.message = message;
        this.targetType = targetType;
        this.targetId = targetId;
        this.createdAtMillis = createdAtMillis;
    }
}
