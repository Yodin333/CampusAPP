package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Outgoing expense entry ONLY (no income tracking).
 */
@Entity(tableName = "expenses")
public class ExpenseEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public double amount;
    public String category;
    public String description;

    /** ISO date yyyy-MM-dd */
    public String dateIso;
    /** Minutes since midnight (0..1439) */
    public int timeMinutes;

    public long createdAt;

    public ExpenseEntity() {}
}
