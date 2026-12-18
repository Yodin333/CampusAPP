package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "quotes")
public class QuoteEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String text;
    public String author;
    public String category;
    public boolean isFavorite;
    public boolean isDefaultSelected;
    public long createdAt;

    public QuoteEntity() {}

    public QuoteEntity(String text, String author, String category, boolean isFavorite, boolean isDefaultSelected, long createdAt) {
        this.text = text;
        this.author = author;
        this.category = category;
        this.isFavorite = isFavorite;
        this.isDefaultSelected = isDefaultSelected;
        this.createdAt = createdAt;
    }
}
