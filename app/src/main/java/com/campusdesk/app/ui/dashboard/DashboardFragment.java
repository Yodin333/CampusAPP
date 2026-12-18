package com.campusdesk.app.ui.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.data.entity.FocusSessionEntity;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.data.entity.QuoteEntity;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.data.entity.SubjectEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.shield.NotificationHelper;
import com.campusdesk.app.ui.MainActivity;
import com.campusdesk.app.ui.RealityCheckActivity;
import com.campusdesk.app.ui.common.CampusDialogs;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.util.PrefsManager.DashboardWidgetConfig;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Personal Command Center Dashboard driven completely by real Room data and
 * user-configurable widget visibility, ordering, pinning, and density.
 */
public class DashboardFragment extends Fragment {

    private CampusViewModel viewModel;
    private PrefsManager prefs;
    private LinearLayout widgetsContainer;
    private TextView tvDate, tvGreeting;

    // Live cached lists from Room
    private List<TaskEntity> latestTasks = new ArrayList<>();
    private List<SubjectEntity> latestSubjects = new ArrayList<>();
    private List<NoteEntity> latestNotes = new ArrayList<>();
    private List<ExpenseEntity> latestExpenses = new ArrayList<>();
    private List<QuoteEntity> latestQuotes = new ArrayList<>();
    private List<RealityMessageEntity> latestMessages = new ArrayList<>();
    private List<FocusSessionEntity> latestFocusSessions = new ArrayList<>();

    // Pomodoro state
    private CountDownTimer pomodoroTimer;
    private boolean pomodoroRunning = false;
    private String pomodoroPhase = FocusSessionEntity.TYPE_POMODORO;
    private long pomodoroRemainingMs = 25 * 60_000L;
    private int completedFocusCount = 0;

    // Bound Pomodoro views (rebound when layout rebuilds)
    private TextView boundClockTv, boundModeTv;
    private MaterialButton boundToggleBtn;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        prefs = PrefsManager.getInstance(requireContext());
        viewModel = new ViewModelProvider(requireActivity()).get(CampusViewModel.class);

        tvDate = view.findViewById(R.id.tv_dash_date);
        tvGreeting = view.findViewById(R.id.tv_dash_greeting);
        widgetsContainer = view.findViewById(R.id.dashboard_widgets_container);

        if (!pomodoroRunning && pomodoroRemainingMs == 25 * 60_000L) {
            pomodoroRemainingMs = prefs.getPomodoroMins() * 60_000L;
        }

        view.findViewById(R.id.btn_customize_dashboard).setOnClickListener(v ->
                DashboardCustomizeDialog.show(requireContext(), this::renderDashboard));

        observeData();
        renderHeader();
    }

    @Override
    public void onResume() {
        super.onResume();
        renderHeader();
        renderDashboard();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        boundClockTv = null;
        boundModeTv = null;
        boundToggleBtn = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (pomodoroTimer != null) pomodoroTimer.cancel();
    }

    private void observeData() {
        viewModel.observeTasks().observe(getViewLifecycleOwner(), list -> {
            latestTasks = list != null ? list : new ArrayList<>();
            renderDashboard();
        });
        viewModel.observeSubjects().observe(getViewLifecycleOwner(), list ->
                latestSubjects = list != null ? list : new ArrayList<>());
        viewModel.observeNotes().observe(getViewLifecycleOwner(), list -> {
            latestNotes = list != null ? list : new ArrayList<>();
            renderDashboard();
        });
        viewModel.observeExpenses().observe(getViewLifecycleOwner(), list -> {
            latestExpenses = list != null ? list : new ArrayList<>();
            renderDashboard();
        });
        viewModel.observeQuotes().observe(getViewLifecycleOwner(), list -> {
            latestQuotes = list != null ? list : new ArrayList<>();
            renderDashboard();
        });
        viewModel.observeRealityMessages().observe(getViewLifecycleOwner(), list -> {
            latestMessages = list != null ? list : new ArrayList<>();
            renderDashboard();
        });
        viewModel.observeFocusSessions().observe(getViewLifecycleOwner(), list -> {
            latestFocusSessions = list != null ? list : new ArrayList<>();
            renderDashboard();
        });
        viewModel.observeDashboardRefreshTick().observe(getViewLifecycleOwner(), tick -> renderDashboard());
    }

    private void renderHeader() {
        if (!isAdded()) return;
        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        tvDate.setText(DateUtils.formatFullTodayHeader(zone).toUpperCase(Locale.ENGLISH));
        String name = prefs.getUserName();
        tvGreeting.setText(DateUtils.getGreeting(zone) + (name.isEmpty() ? "" : ", " + name));
    }

    private void renderDashboard() {
        if (!isAdded() || widgetsContainer == null) return;
        widgetsContainer.removeAllViews();
        boundClockTv = null;
        boundModeTv = null;
        boundToggleBtn = null;

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        List<DashboardWidgetConfig> configs = prefs.getDashboardWidgets();
        for (DashboardWidgetConfig cfg : configs) {
            if (!cfg.visible) continue;
            View card = buildWidgetView(inflater, cfg);
            if (card != null) {
                widgetsContainer.addView(card);
            }
        }
    }

    @Nullable
    private View buildWidgetView(LayoutInflater inflater, DashboardWidgetConfig cfg) {
        switch (cfg.id) {
            case PrefsManager.WIDGET_OVERVIEW:
                return buildOverviewWidget(inflater, cfg);
            case PrefsManager.WIDGET_QUICK_ACTIONS:
                return buildQuickActionsWidget(inflater);
            case PrefsManager.WIDGET_TASKS:
                return buildTasksWidget(inflater, cfg);
            case PrefsManager.WIDGET_POMODORO:
                return buildPomodoroWidget(inflater, cfg);
            case PrefsManager.WIDGET_PERSONAL:
                return buildPersonalSpaceWidget(inflater, cfg);
            case PrefsManager.WIDGET_EXPENSES:
                return buildExpensesWidget(inflater);
            case PrefsManager.WIDGET_SHIELD:
                return buildShieldWidget(inflater);
            default:
                return null;
        }
    }

    private View buildOverviewWidget(LayoutInflater inflater, DashboardWidgetConfig cfg) {
        View v = inflater.inflate(R.layout.widget_dash_overview, widgetsContainer, false);
        TextView tvGoal = v.findViewById(R.id.tv_overview_goal);
        TextView tvProgress = v.findViewById(R.id.tv_overview_progress_label);
        TextView tvBadge = v.findViewById(R.id.tv_overview_deadlines_badge);
        TextView tvDetail = v.findViewById(R.id.tv_overview_deadlines_detail);
        LinearProgressIndicator progressBar = v.findViewById(R.id.progress_today_tasks);

        tvGoal.setText(prefs.getPinnedGoal());
        v.findViewById(R.id.btn_edit_goal).setOnClickListener(btn -> showEditGoalDialog());

        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        int totalToday = 0;
        int doneToday = 0;
        int upcomingCount = 0;
        int overdueCount = 0;
        StringBuilder deadlineNames = new StringBuilder();

        for (TaskEntity t : latestTasks) {
            if (DateUtils.isDueToday(t.dueDateIso, zone)) {
                totalToday++;
                if (t.completed) doneToday++;
            }
            if (DateUtils.isOverdue(t.dueDateIso, t.endTimeMinutes, t.completed, zone)) {
                overdueCount++;
            } else if (!t.completed && DateUtils.isWithinNextDays(t.dueDateIso, 3, zone)) {
                upcomingCount++;
                if (deadlineNames.length() > 0) deadlineNames.append(" • ");
                deadlineNames.append(t.title);
            }
        }
        int remaining = Math.max(0, totalToday - doneToday);
        tvProgress.setText(String.format(Locale.ENGLISH,
                "Today: %d done, %d remaining (%d total)", doneToday, remaining, totalToday));
        int pct = totalToday == 0 ? 0 : (int) Math.round(doneToday * 100.0 / totalToday);
        progressBar.setProgressCompat(pct, true);

        tvBadge.setText(overdueCount > 0
                ? overdueCount + " overdue"
                : upcomingCount + " due soon");

        if (!cfg.expanded) {
            tvDetail.setVisibility(View.GONE);
        } else {
            tvDetail.setVisibility(View.VISIBLE);
            if (deadlineNames.length() == 0) {
                tvDetail.setText("No deadlines in the next 3 days. Keep building momentum.");
            } else {
                tvDetail.setText("Upcoming (3d): " + deadlineNames);
            }
        }
        return v;
    }

    private View buildQuickActionsWidget(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.widget_dash_quick_actions, widgetsContainer, false);
        MainActivity.CampusNavigator nav = getNavigator();

        v.findViewById(R.id.qa_add_task).setOnClickListener(btn ->
                CampusDialogs.showTaskDialog(requireContext(), viewModel.getRepository(), null, latestSubjects, latestTasks, null));

        v.findViewById(R.id.qa_add_note).setOnClickListener(btn -> {
            if (nav != null) nav.openNotesWithId(-2L); // -2 triggers immediate new note editor
        });

        v.findViewById(R.id.qa_add_expense).setOnClickListener(btn ->
                CampusDialogs.showExpenseDialog(requireContext(), viewModel.getRepository(), null, null));

        v.findViewById(R.id.qa_start_pomodoro).setOnClickListener(btn -> startPomodoroExternal());

        v.findViewById(R.id.qa_fate_wheel).setOnClickListener(btn -> {
            if (nav != null) nav.openFateWheel();
        });

        v.findViewById(R.id.qa_reality_check).setOnClickListener(btn ->
                startActivity(new Intent(requireContext(), RealityCheckActivity.class)));

        return v;
    }

    private View buildTasksWidget(LayoutInflater inflater, DashboardWidgetConfig cfg) {
        View v = inflater.inflate(R.layout.widget_dash_tasks, widgetsContainer, false);
        TextView tvSummary = v.findViewById(R.id.tv_dash_task_summary);
        LinearLayout listLayout = v.findViewById(R.id.dash_tasks_list);

        v.findViewById(R.id.btn_dash_quick_task).setOnClickListener(btn ->
                CampusDialogs.showTaskDialog(requireContext(), viewModel.getRepository(), null, latestSubjects, latestTasks, null));
        v.findViewById(R.id.btn_dash_view_study).setOnClickListener(btn -> {
            MainActivity.CampusNavigator nav = getNavigator();
            if (nav != null) nav.switchTab(R.id.nav_study);
        });

        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        List<TaskEntity> active = new ArrayList<>();
        int overdue = 0;
        for (TaskEntity t : latestTasks) {
            if (!t.completed) {
                active.add(t);
                if (DateUtils.isOverdue(t.dueDateIso, t.endTimeMinutes, false, zone)) overdue++;
            }
        }
        tvSummary.setText(active.isEmpty()
                ? "All caught up! Add a study task or daily habit."
                : String.format(Locale.ENGLISH, "%d active • %d overdue", active.size(), overdue));

        int maxShown = cfg.expanded ? 5 : 3;
        for (int i = 0; i < Math.min(maxShown, active.size()); i++) {
            TaskEntity t = active.get(i);
            View row = createCompactTaskRow(inflater, listLayout, t, zone);
            listLayout.addView(row);
        }
        return v;
    }

    private View createCompactTaskRow(LayoutInflater inflater, ViewGroup parent, TaskEntity task, ZoneId zone) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int pad = (int) (4 * getResources().getDisplayMetrics().density);
        row.setPadding(0, pad, 0, pad);

        CheckBox cb = new CheckBox(requireContext());
        cb.setChecked(task.completed);
        cb.setOnCheckedChangeListener((buttonView, isChecked) ->
                viewModel.getRepository().toggleTaskCompleted(task));

        LinearLayout textCol = new LinearLayout(requireContext());
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textCol.setLayoutParams(lp);

        TextView titleTv = new TextView(requireContext());
        titleTv.setText(task.title);
        titleTv.setTextSize(14f);
        titleTv.setTextColor(getResources().getColor(
                DateUtils.isOverdue(task.dueDateIso, task.endTimeMinutes, task.completed, zone)
                        ? R.color.status_danger : R.color.md_theme_onSurface, requireContext().getTheme()));

        String meta = (task.subject == null ? "" : task.subject)
                + (task.dueDateIso == null || task.dueDateIso.isEmpty() ? "" : " • " + DateUtils.formatDateDisplay(task.dueDateIso, zone))
                + (task.startTimeMinutes >= 0 ? " " + DateUtils.formatTimeRange(task.startTimeMinutes, task.endTimeMinutes) : "");
        TextView metaTv = new TextView(requireContext());
        metaTv.setText(meta);
        metaTv.setTextSize(11f);
        metaTv.setTextColor(getResources().getColor(R.color.md_theme_onSurfaceVariant, requireContext().getTheme()));

        textCol.addView(titleTv);
        if (!meta.isEmpty()) textCol.addView(metaTv);

        TextView prioTv = new TextView(requireContext());
        prioTv.setText(task.priority == 2 ? "HIGH" : (task.priority == 1 ? "MED" : "LOW"));
        prioTv.setTextSize(10f);
        prioTv.setPadding(12, 4, 12, 4);
        int prioColor = task.priority == 2 ? R.color.priority_high : (task.priority == 1 ? R.color.priority_medium : R.color.priority_low);
        prioTv.setTextColor(getResources().getColor(prioColor, requireContext().getTheme()));

        row.addView(cb);
        row.addView(textCol);
        row.addView(prioTv);
        row.setOnClickListener(v ->
                CampusDialogs.showTaskDialog(requireContext(), viewModel.getRepository(), task, latestSubjects, latestTasks, null));
        return row;
    }

    private View buildPomodoroWidget(LayoutInflater inflater, DashboardWidgetConfig cfg) {
        View v = inflater.inflate(R.layout.widget_dash_pomodoro, widgetsContainer, false);
        TextView tvFocusStat = v.findViewById(R.id.tv_focus_today_stat);
        boundModeTv = v.findViewById(R.id.tv_pomodoro_mode);
        boundClockTv = v.findViewById(R.id.tv_pomodoro_clock);
        boundToggleBtn = v.findViewById(R.id.btn_pomodoro_toggle);
        MaterialButton btnReset = v.findViewById(R.id.btn_pomodoro_reset);
        View extras = v.findViewById(R.id.layout_pomodoro_extras);
        Chip chipFocus = v.findViewById(R.id.chip_mode_focus);
        Chip chipShort = v.findViewById(R.id.chip_mode_short);
        Chip chipLong = v.findViewById(R.id.chip_mode_long);
        TextView tvSchedule = v.findViewById(R.id.tv_upcoming_schedule);

        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        String todayIso = DateUtils.todayIso(zone);
        int todayFocusMins = 0;
        for (FocusSessionEntity fs : latestFocusSessions) {
            if (todayIso.equals(fs.dateIso) && FocusSessionEntity.TYPE_POMODORO.equals(fs.sessionType)) {
                todayFocusMins += fs.durationMinutes;
            }
        }
        tvFocusStat.setText("Today: " + DateUtils.formatDurationMinutes(todayFocusMins));
        updatePomodoroViews();

        boundToggleBtn.setOnClickListener(btn -> {
            if (pomodoroRunning) pausePomodoro();
            else startPomodoro();
        });
        btnReset.setOnClickListener(btn -> resetPomodoroPhase(pomodoroPhase));

        extras.setVisibility(cfg.expanded ? View.VISIBLE : View.GONE);

        chipFocus.setChecked(FocusSessionEntity.TYPE_POMODORO.equals(pomodoroPhase));
        chipShort.setChecked(FocusSessionEntity.TYPE_SHORT_BREAK.equals(pomodoroPhase));
        chipLong.setChecked(FocusSessionEntity.TYPE_LONG_BREAK.equals(pomodoroPhase));

        chipFocus.setOnClickListener(c -> resetPomodoroPhase(FocusSessionEntity.TYPE_POMODORO));
        chipShort.setOnClickListener(c -> resetPomodoroPhase(FocusSessionEntity.TYPE_SHORT_BREAK));
        chipLong.setOnClickListener(c -> resetPomodoroPhase(FocusSessionEntity.TYPE_LONG_BREAK));

        int nowMins = DateUtils.nowTimeMinutes(zone);
        String nextAct = "";
        for (TaskEntity t : latestTasks) {
            if (!t.completed && todayIso.equals(t.dueDateIso) && t.startTimeMinutes >= nowMins) {
                nextAct = "Next scheduled: " + t.title + " at " + DateUtils.formatTimeMinutes(t.startTimeMinutes);
                break;
            }
        }
        tvSchedule.setText(nextAct.isEmpty() ? "No remaining timed blocks today." : nextAct);
        return v;
    }

    private View buildPersonalSpaceWidget(LayoutInflater inflater, DashboardWidgetConfig cfg) {
        View v = inflater.inflate(R.layout.widget_dash_personal, widgetsContainer, false);
        TextView tvQuote = v.findViewById(R.id.tv_personal_quote);
        TextView tvAuthor = v.findViewById(R.id.tv_personal_quote_author);
        View expanded = v.findViewById(R.id.layout_personal_expanded);
        TextView tvPinnedNote = v.findViewById(R.id.tv_personal_pinned_note);
        TextView tvFutureMsg = v.findViewById(R.id.tv_personal_future_msg);

        QuoteEntity activeQuote = pickQuoteForDashboard();
        if (activeQuote != null) {
            tvQuote.setText("\"" + activeQuote.text + "\"");
            tvAuthor.setText("— " + (activeQuote.author == null || activeQuote.author.isEmpty() ? "Personal Quote" : activeQuote.author));
        } else {
            tvQuote.setText("Add your own guiding quotes in Personal Space.");
            tvAuthor.setText("");
        }

        v.findViewById(R.id.btn_next_quote).setOnClickListener(btn -> {
            if (!latestQuotes.isEmpty()) {
                QuoteEntity next = latestQuotes.get(new Random().nextInt(latestQuotes.size()));
                prefs.setSelectedQuoteId(next.id);
                prefs.setQuoteMode(PrefsManager.QUOTE_MODE_FIXED);
                renderDashboard();
            }
        });

        expanded.setVisibility(cfg.expanded ? View.VISIBLE : View.GONE);

        NoteEntity pinnedNote = findPinnedOrRecentNote();
        if (pinnedNote != null) {
            tvPinnedNote.setText("Pinned Note: " + (pinnedNote.title.isEmpty() ? "Untitled" : pinnedNote.title)
                    + (pinnedNote.plainText == null || pinnedNote.plainText.isEmpty() ? "" : "\n" + truncate(pinnedNote.plainText, 85)));
            tvPinnedNote.setOnClickListener(btn -> {
                MainActivity.CampusNavigator nav = getNavigator();
                if (nav != null) nav.openNotesWithId(pinnedNote.id);
            });
        } else {
            tvPinnedNote.setText("No pinned note yet — tap to open Notes.");
            tvPinnedNote.setOnClickListener(btn -> {
                MainActivity.CampusNavigator nav = getNavigator();
                if (nav != null) nav.switchTab(R.id.nav_notes);
            });
        }

        RealityMessageEntity futureMsg = null;
        for (RealityMessageEntity m : latestMessages) {
            if (m.isPinned || RealityMessageEntity.TRIGGER_FUTURE_SELF.equals(m.triggerType)) {
                futureMsg = m;
                break;
            }
        }
        if (futureMsg == null && !latestMessages.isEmpty()) futureMsg = latestMessages.get(0);
        tvFutureMsg.setText(futureMsg != null
                ? "Future Self: " + truncate(futureMsg.body, 110)
                : "Write a Future Self letter to anchor your focus.");

        v.findViewById(R.id.btn_open_future_self).setOnClickListener(btn -> {
            MainActivity.CampusNavigator nav = getNavigator();
            if (nav != null) nav.openFutureSelf();
        });
        v.findViewById(R.id.btn_open_fate_wheel).setOnClickListener(btn -> {
            MainActivity.CampusNavigator nav = getNavigator();
            if (nav != null) nav.openFateWheel();
        });
        return v;
    }

    private View buildExpensesWidget(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.widget_dash_expenses, widgetsContainer, false);
        TextView tvToday = v.findViewById(R.id.tv_dash_spend_today);
        TextView tvMonth = v.findViewById(R.id.tv_dash_spend_month);
        LinearProgressIndicator progress = v.findViewById(R.id.progress_dash_budget);

        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        String todayIso = DateUtils.todayIso(zone);
        String monthKey = DateUtils.currentMonthKey(zone);
        double todaySum = 0.0;
        double monthSum = 0.0;

        for (ExpenseEntity e : latestExpenses) {
            if (todayIso.equals(e.dateIso)) todaySum += e.amount;
            if (monthKey.equals(DateUtils.monthKeyFromIsoDate(e.dateIso, zone))) monthSum += e.amount;
        }
        String currency = prefs.getCurrencyCode();
        tvToday.setText(DateUtils.formatCurrency(todaySum, currency));
        tvMonth.setText(DateUtils.formatCurrency(monthSum, currency));

        double budget = prefs.getMonthlyBudget();
        int pct = budget <= 0 ? 0 : (int) Math.min(100, Math.round(monthSum * 100.0 / budget));
        progress.setProgressCompat(pct, true);

        v.findViewById(R.id.btn_open_expenses).setOnClickListener(btn -> {
            MainActivity.CampusNavigator nav = getNavigator();
            if (nav != null) nav.switchTab(R.id.nav_expenses);
        });
        return v;
    }

    private View buildShieldWidget(LayoutInflater inflater) {
        View v = inflater.inflate(R.layout.widget_dash_shield, widgetsContainer, false);
        TextView tvStatus = v.findViewById(R.id.tv_dash_shield_status);
        int count = prefs.getMonitoredPackages().size();
        tvStatus.setText(prefs.isShieldEnabled()
                ? "Active • Watching " + count + " app(s) • " + prefs.getShieldThresholdMinutes() + "m threshold"
                : "Paused • Configure in Settings to watch distraction apps");
        v.findViewById(R.id.btn_dash_reality_check).setOnClickListener(btn ->
                startActivity(new Intent(requireContext(), RealityCheckActivity.class)));
        return v;
    }

    // --- Pomodoro Controller ---
    public void startPomodoroExternal() {
        if (!pomodoroRunning) startPomodoro();
    }

    private void startPomodoro() {
        if (pomodoroTimer != null) pomodoroTimer.cancel();
        pomodoroRunning = true;
        pomodoroTimer = new CountDownTimer(pomodoroRemainingMs, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                pomodoroRemainingMs = millisUntilFinished;
                updatePomodoroViews();
            }

            @Override
            public void onFinish() {
                pomodoroRunning = false;
                onPomodoroPhaseComplete();
            }
        }.start();
        updatePomodoroViews();
    }

    private void pausePomodoro() {
        if (pomodoroTimer != null) pomodoroTimer.cancel();
        pomodoroRunning = false;
        updatePomodoroViews();
    }

    private void resetPomodoroPhase(String phase) {
        if (pomodoroTimer != null) pomodoroTimer.cancel();
        pomodoroRunning = false;
        pomodoroPhase = phase;
        if (FocusSessionEntity.TYPE_SHORT_BREAK.equals(phase)) {
            pomodoroRemainingMs = prefs.getShortBreakMins() * 60_000L;
        } else if (FocusSessionEntity.TYPE_LONG_BREAK.equals(phase)) {
            pomodoroRemainingMs = prefs.getLongBreakMins() * 60_000L;
        } else {
            pomodoroRemainingMs = prefs.getPomodoroMins() * 60_000L;
        }
        updatePomodoroViews();
    }

    private void onPomodoroPhaseComplete() {
        if (!isAdded()) return;
        int mins = FocusSessionEntity.TYPE_SHORT_BREAK.equals(pomodoroPhase) ? prefs.getShortBreakMins()
                : (FocusSessionEntity.TYPE_LONG_BREAK.equals(pomodoroPhase) ? prefs.getLongBreakMins() : prefs.getPomodoroMins());
        viewModel.getRepository().recordFocusSession(mins, pomodoroPhase, -1L);

        if (FocusSessionEntity.TYPE_POMODORO.equals(pomodoroPhase)) {
            completedFocusCount++;
            NotificationHelper.showPomodoroNotification(requireContext(),
                    "Focus Session Complete!", "Great work. Time for a short recharge.");
            String nextPhase = (completedFocusCount % prefs.getLongBreakInterval() == 0)
                    ? FocusSessionEntity.TYPE_LONG_BREAK : FocusSessionEntity.TYPE_SHORT_BREAK;
            resetPomodoroPhase(nextPhase);
        } else {
            NotificationHelper.showPomodoroNotification(requireContext(),
                    "Break Complete", "Ready to start your next focus block.");
            resetPomodoroPhase(FocusSessionEntity.TYPE_POMODORO);
        }
        Toast.makeText(requireContext(), "Session recorded!", Toast.LENGTH_SHORT).show();
    }

    private void updatePomodoroViews() {
        if (boundClockTv != null) {
            long totalSecs = Math.max(0, pomodoroRemainingMs / 1000L);
            boundClockTv.setText(String.format(Locale.ENGLISH, "%02d:%02d", totalSecs / 60, totalSecs % 60));
        }
        if (boundModeTv != null) {
            String label = FocusSessionEntity.TYPE_SHORT_BREAK.equals(pomodoroPhase) ? "Short Break"
                    : (FocusSessionEntity.TYPE_LONG_BREAK.equals(pomodoroPhase) ? "Long Break" : "Focus Session");
            boundModeTv.setText(label);
        }
        if (boundToggleBtn != null) {
            boundToggleBtn.setText(pomodoroRunning ? "Pause" : "Start");
        }
    }

    private void showEditGoalDialog() {
        EditText et = new EditText(requireContext());
        et.setText(prefs.getPinnedGoal());
        et.setPadding(48, 32, 48, 16);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Main Pinned Goal")
                .setView(et)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    prefs.setPinnedGoal(et.getText().toString());
                    renderDashboard();
                })
                .show();
    }

    @Nullable
    private QuoteEntity pickQuoteForDashboard() {
        if (latestQuotes.isEmpty()) return null;
        String mode = prefs.getQuoteMode();
        if (PrefsManager.QUOTE_MODE_FIXED.equals(mode) || !prefs.isQuoteAutoRotate()) {
            long selId = prefs.getSelectedQuoteId();
            for (QuoteEntity q : latestQuotes) if (q.id == selId) return q;
            for (QuoteEntity q : latestQuotes) if (q.isDefaultSelected) return q;
        }
        if (PrefsManager.QUOTE_MODE_DAILY.equals(mode)) {
            String todayIso = DateUtils.todayIso(DateUtils.getEffectiveZone(requireContext()));
            if (todayIso.equals(prefs.getDailyQuoteDate())) {
                long dailyId = prefs.getDailyQuoteId();
                for (QuoteEntity q : latestQuotes) if (q.id == dailyId) return q;
            }
            int idx = Math.abs(todayIso.hashCode()) % latestQuotes.size();
            QuoteEntity picked = latestQuotes.get(idx);
            prefs.setDailyQuote(todayIso, picked.id);
            return picked;
        }
        return latestQuotes.get(0);
    }

    @Nullable
    private NoteEntity findPinnedOrRecentNote() {
        long pinnedId = prefs.getPinnedNoteId();
        NoteEntity fallback = null;
        for (NoteEntity n : latestNotes) {
            if (n.isTrashed || n.isArchived) continue;
            if (n.id == pinnedId) return n;
            if (n.isPinned && fallback == null) fallback = n;
        }
        return fallback;
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        String clean = s.replace('\n', ' ').trim();
        return clean.length() <= max ? clean : clean.substring(0, max - 1) + "…";
    }

    @Nullable
    private MainActivity.CampusNavigator getNavigator() {
        if (getActivity() instanceof MainActivity) {
            return ((MainActivity) getActivity()).getNavigator();
        }
        return null;
    }
}
