package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "wheels")
public class WheelEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name;
    public boolean isDefault;
    public long createdAt;

    public WheelEntity() {}

    public WheelEntity(String name, boolean isDefault, long createdAt) {
        this.name = name;
        this.isDefault = isDefault;
        this.createdAt = createdAt;
    }
}
