package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "subjects")
public class SubjectEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name;
    public String colorHex;
    public int sortOrder;

    public SubjectEntity() {}

    public SubjectEntity(String name, String colorHex, int sortOrder) {
        this.name = name;
        this.colorHex = colorHex;
        this.sortOrder = sortOrder;
    }
}
