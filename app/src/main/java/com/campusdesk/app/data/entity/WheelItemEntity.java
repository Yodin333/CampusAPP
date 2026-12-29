package com.campusdesk.app.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "wheel_items")
public class WheelItemEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long wheelId;
    public String label;
    public String colorHex;
    /** Positive weight (default 1.0) controlling segment angle proportion */
    public float weight = 1.0f;
    public int sortOrder;
    /** Linked StudyBoard task id, or -1 for a standalone wheel option. */
    @ColumnInfo(defaultValue = "-1")
    public long taskId = -1L;

    public WheelItemEntity() {}

    public WheelItemEntity(long wheelId, String label, String colorHex, float weight, int sortOrder) {
        this(wheelId, label, colorHex, weight, sortOrder, -1L);
    }

    public WheelItemEntity(long wheelId, String label, String colorHex, float weight, int sortOrder, long taskId) {
        this.wheelId = wheelId;
        this.label = label;
        this.colorHex = colorHex;
        this.weight = weight <= 0f ? 1.0f : weight;
        this.sortOrder = sortOrder;
        this.taskId = taskId;
    }
}
