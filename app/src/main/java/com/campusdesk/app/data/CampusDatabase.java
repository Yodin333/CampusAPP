package com.campusdesk.app.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.campusdesk.app.data.dao.CampusDao;
import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.data.entity.FocusSessionEntity;
import com.campusdesk.app.data.entity.FolderEntity;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.data.entity.NoteVersionEntity;
import com.campusdesk.app.data.entity.NotificationHistoryEntity;
import com.campusdesk.app.data.entity.QuoteEntity;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.data.entity.SubjectEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.data.entity.WheelEntity;
import com.campusdesk.app.data.entity.WheelItemEntity;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Offline-first Room SQLite database for CampusDesk.
 * Never uses destructive migration so user data survives updates safely.
 */
@Database(
        entities = {
                TaskEntity.class,
                SubjectEntity.class,
                FolderEntity.class,
                NoteEntity.class,
                NoteVersionEntity.class,
                ExpenseEntity.class,
                QuoteEntity.class,
                WheelEntity.class,
                WheelItemEntity.class,
                RealityMessageEntity.class,
                FocusSessionEntity.class,
                NotificationHistoryEntity.class
        },
        version = 2,
        exportSchema = false
)
public abstract class CampusDatabase extends RoomDatabase {

    private static final String DB_NAME = "campusdesk.db";
    private static volatile CampusDatabase instance;
    public static final ExecutorService IO_EXECUTOR = Executors.newFixedThreadPool(4);

    /**
     * Adds task linkage to Fate Wheel options without losing existing wheels or items.
     */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE wheel_items ADD COLUMN taskId INTEGER NOT NULL DEFAULT -1");
        }
    };

    public abstract CampusDao campusDao();

    public static CampusDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (CampusDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    CampusDatabase.class,
                                    DB_NAME
                            )
                            .addMigrations(MIGRATION_1_2)
                            .addCallback(new Callback() {
                                @Override
                                public void onCreate(@NonNull SupportSQLiteDatabase db) {
                                    super.onCreate(db);
                                    IO_EXECUTOR.execute(() -> seedInitialData(getInstance(context).campusDao()));
                                }
                            })
                            .build();
                }
            }
        }
        return instance;
    }

    public static void seedInitialData(CampusDao dao) {
        long now = System.currentTimeMillis();

        // Default subjects
        if (dao.getAllSubjectsSync().isEmpty()) {
            dao.insertSubject(new SubjectEntity("General", "#0F766E", 0));
            dao.insertSubject(new SubjectEntity("Computer Science", "#3B82F6", 1));
            dao.insertSubject(new SubjectEntity("Mathematics", "#8B5CF6", 2));
            dao.insertSubject(new SubjectEntity("Assignments", "#F97316", 3));
            dao.insertSubject(new SubjectEntity("Exam Prep", "#EC4899", 4));
        }

        // Default quotes (offline-first, editable by user)
        if (dao.getAllQuotesSync().isEmpty()) {
            dao.insertQuote(new QuoteEntity(
                    "Small daily discipline compounds into quiet mastery.",
                    "CampusDesk", "Focus", true, true, now));
            dao.insertQuote(new QuoteEntity(
                    "You do not rise to the level of your goals; you fall to the level of your systems.",
                    "James Clear", "Habits", false, false, now + 1));
            dao.insertQuote(new QuoteEntity(
                    "Protect your attention first. Everything meaningful is built inside it.",
                    "CampusDesk", "Digital Wellbeing", false, false, now + 2));
            dao.insertQuote(new QuoteEntity(
                    "Start with 10 honest minutes. Momentum follows action, not mood.",
                    "CampusDesk", "Study", false, false, now + 3));
        }

        // Default Fate Wheel
        if (dao.getAllWheelsSync().isEmpty()) {
            long wheelId = dao.insertWheel(new WheelEntity("Study Break & Next Move", true, now));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "25m Deep Study", "#0F766E", 1f, 0));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "Review Notes", "#3B82F6", 1f, 1));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "Clear 1 Small Task", "#F97316", 1f, 2));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "Drink Water & Stretch", "#10B981", 1f, 3));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "Practice Problems", "#8B5CF6", 1f, 4));
            dao.insertWheelItem(new WheelItemEntity(wheelId, "5m Walk Offline", "#EC4899", 1f, 5));
        }

        // Default Reality Messages & Future Self prompts
        if (dao.getAllRealityMessagesSync().isEmpty()) {
            RealityMessageEntity m1 = new RealityMessageEntity();
            m1.title = "Pause and check your intention";
            m1.body = "Pause for a moment. You planned to work on something important today. Is continuing to scroll what you intended to do?";
            m1.category = "Personal Commitments";
            m1.tone = RealityMessageEntity.TONE_DIRECT;
            m1.triggerType = RealityMessageEntity.TRIGGER_ALL;
            m1.recordKind = RealityMessageEntity.KIND_REALITY_MSG;
            m1.useInFocusShield = true;
            m1.isPinned = true;
            m1.createdAt = now;
            dao.insertRealityMessage(m1);

            RealityMessageEntity m2 = new RealityMessageEntity();
            m2.title = "Guard your energy gently";
            m2.body = "Your future self will thank you for choosing one honest study block over ten more minutes of mindless scrolling.";
            m2.category = "Encouragement";
            m2.tone = RealityMessageEntity.TONE_GENTLE;
            m2.triggerType = RealityMessageEntity.TRIGGER_DOOMSCROLL;
            m2.recordKind = RealityMessageEntity.KIND_REALITY_MSG;
            m2.useInFocusShield = true;
            m2.createdAt = now + 1;
            dao.insertRealityMessage(m2);

            RealityMessageEntity m3 = new RealityMessageEntity();
            m3.title = "Who I am becoming";
            m3.body = "I am building the habit of finishing what I start, keeping my promises to myself, and protecting calm focus every day.";
            m3.category = "Future Ambitions";
            m3.tone = RealityMessageEntity.TONE_DIRECT;
            m3.triggerType = RealityMessageEntity.TRIGGER_FUTURE_SELF;
            m3.recordKind = RealityMessageEntity.KIND_COMMITMENT;
            m3.useInFocusShield = true;
            m3.isPinned = true;
            m3.createdAt = now + 2;
            dao.insertRealityMessage(m3);
        }
    }
}
