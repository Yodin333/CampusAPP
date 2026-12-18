package com.campusdesk.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.campusdesk.app.R;
import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.dao.CampusDao;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.shield.NotificationHelper;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.util.ThemeHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen calm Reality Check & personal commitment reflection screen.
 * Always easily dismissible and provides actionable focus redirects.
 */
public class RealityCheckActivity extends AppCompatActivity {

    private TextView tvBody, tvGoalTasks, tvHeader;
    private final List<RealityMessageEntity> messages = new ArrayList<>();
    private int currentIdx = 0;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(ThemeHelper.wrapContextWithFontScale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        ThemeHelper.applyAccentOverlay(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reality_check);

        tvHeader = findViewById(R.id.tv_rc_header);
        tvBody = findViewById(R.id.tv_rc_message_body);
        tvGoalTasks = findViewById(R.id.tv_rc_goal_and_tasks);

        String passedMsg = getIntent() != null ? getIntent().getStringExtra(NotificationHelper.EXTRA_MESSAGE_BODY) : null;
        String pkgApp = getIntent() != null ? getIntent().getStringExtra(NotificationHelper.EXTRA_BLOCKED_PKG) : null;
        if (pkgApp != null && !pkgApp.isEmpty()) {
            tvHeader.setText("FOCUS SHIELD • " + pkgApp.toUpperCase(Locale.ENGLISH));
        }

        if (passedMsg != null && !passedMsg.isEmpty()) {
            tvBody.setText(passedMsg);
        } else {
            tvBody.setText("Pause for a moment.\n\nYou planned to work on something important today. Remember what you wanted to achieve when you started using CampusDesk.\n\nIs continuing to scroll what you intended to do?");
        }

        loadData(passedMsg == null || passedMsg.isEmpty());

        findViewById(R.id.btn_rc_return_tasks).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)
                    .putExtra(NotificationHelper.EXTRA_NAV_TARGET, "STUDY")
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        });

        findViewById(R.id.btn_rc_start_focus).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)
                    .putExtra(NotificationHelper.EXTRA_NAV_TARGET, "DASHBOARD")
                    .putExtra(NotificationHelper.EXTRA_TRIGGER_POMODORO, true)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
        });

        findViewById(R.id.btn_rc_next_message).setOnClickListener(v -> showNextMessage());

        findViewById(R.id.btn_rc_snooze).setOnClickListener(v -> {
            PrefsManager.getInstance(this).setShieldSnoozeMinutes(15);
            Toast.makeText(this, "Focus Shield snoozed for 15 minutes.", Toast.LENGTH_SHORT).show();
            finish();
        });

        findViewById(R.id.btn_rc_continue).setOnClickListener(v -> finish());
    }

    private void loadData(boolean replaceBodyWithStored) {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            CampusDao dao = CampusDatabase.getInstance(this).campusDao();
            int pendingTasks = dao.countIncompleteTasksSync();
            List<RealityMessageEntity> list = dao.getAllRealityMessagesSync();
            String goal = PrefsManager.getInstance(this).getPinnedGoal();

            runOnUiThread(() -> {
                messages.clear();
                messages.addAll(list);
                tvGoalTasks.setText(String.format(Locale.ENGLISH,
                        "Goal: %s\nIncomplete StudyBoard tasks: %d", goal, pendingTasks));
                if (replaceBodyWithStored && !messages.isEmpty()) {
                    tvBody.setText(messages.get(0).body);
                }
            });
        });
    }

    private void showNextMessage() {
        if (messages.isEmpty()) return;
        currentIdx = (currentIdx + 1) % messages.size();
        RealityMessageEntity msg = messages.get(currentIdx);
        tvBody.setText(msg.body);
    }
}
