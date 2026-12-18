package com.campusdesk.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Powers both "MY REALITY MESSAGES" (used by Focus Shield & Reality Checks)
 * and the "FUTURE SELF" personal commitment, letters, and reflection system.
 */
@Entity(tableName = "reality_messages")
public class RealityMessageEntity {

    public static final String TONE_GENTLE = "GENTLE";
    public static final String TONE_DIRECT = "DIRECT";
    public static final String TONE_SERIOUS = "SERIOUS";

    public static final String TRIGGER_ALL = "ALL";
    public static final String TRIGGER_DOOMSCROLL = "DOOMSCROLL";
    public static final String TRIGGER_REALITY_CHECK = "REALITY_CHECK";
    public static final String TRIGGER_FUTURE_SELF = "FUTURE_SELF";

    public static final String KIND_REALITY_MSG = "REALITY_MSG";
    public static final String KIND_LETTER = "FUTURE_LETTER";
    public static final String KIND_GOAL = "LONG_TERM_GOAL";
    public static final String KIND_COMMITMENT = "COMMITMENT";
    public static final String KIND_REFLECTION = "REFLECTION";

    @PrimaryKey(autoGenerate = true)
    public long id;

    public String title;
    public String body;
    public String category;
    /** GENTLE, DIRECT, SERIOUS */
    public String tone = TONE_DIRECT;
    /** ALL, DOOMSCROLL, REALITY_CHECK, FUTURE_SELF */
    public String triggerType = TRIGGER_ALL;
    /** REALITY_MSG, FUTURE_LETTER, LONG_TERM_GOAL, COMMITMENT, REFLECTION */
    public String recordKind = KIND_REALITY_MSG;

    public boolean useInFocusShield = true;
    public boolean isPinned;
    public String unlockDateIso = "";
    public long createdAt;

    public RealityMessageEntity() {}
}
