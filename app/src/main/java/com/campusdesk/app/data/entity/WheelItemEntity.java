package com.campusdesk.app.data.entity;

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

    public WheelItemEntity() {}

    public WheelItemEntity(long wheelId, String label, String colorHex, float weight, int sortOrder) {
        this.wheelId = wheelId;
        this.label = label;
        this.colorHex = colorHex;
        this.weight = weight <= 0f ? 1.0f : weight;
        this.sortOrder = sortOrder;
    }
}
