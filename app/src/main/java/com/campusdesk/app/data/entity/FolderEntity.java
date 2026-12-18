package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "folders")
public class FolderEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name;
    /** 0 for top-level folder, otherwise parent folder ID */
    public long parentFolderId;
    public String colorHex = "#0F766E";
    public long createdAt;

    public FolderEntity() {}

    public FolderEntity(String name, long parentFolderId, String colorHex, long createdAt) {
        this.name = name;
        this.parentFolderId = parentFolderId;
        this.colorHex = colorHex;
        this.createdAt = createdAt;
    }
}
