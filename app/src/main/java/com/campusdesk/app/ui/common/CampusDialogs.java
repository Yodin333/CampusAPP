package com.campusdesk.app.ui.common;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.data.entity.SubjectEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.repository.CampusRepository;
import com.campusdesk.app.shield.NotificationHelper;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.util.PrefsManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Shared Task and Expense creation/editing dialogs reused across Dashboard, StudyBoard, and Expenses.
 */
public final class CampusDialogs {

    public static final List<String> EXPENSE_CATEGORIES = Arrays.asList(
            "Food", "Transport", "Bills", "Books", "Fun", "Health", "Other"
    );

    private CampusDialogs() {}

    public static void showTaskDialog(Context context,
                                      CampusRepository repo,
                                      @Nullable TaskEntity existing,
                                      List<SubjectEntity> subjects,
                                      List<TaskEntity> allTasks,
                                      @Nullable Runnable onSaved) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_add_task, null);
        EditText etTitle = view.findViewById(R.id.et_task_title);
        EditText etDesc = view.findViewById(R.id.et_task_desc);
        Spinner spSubject = view.findViewById(R.id.spinner_task_subject);
        RadioGroup rgPrio = view.findViewById(R.id.rg_priority);
        MaterialButton btnDate = view.findViewById(R.id.btn_pick_due_date);
        MaterialButton btnClearDate = view.findViewById(R.id.btn_clear_due_date);
        MaterialButton btnStart = view.findViewById(R.id.btn_pick_start_time);
        MaterialButton btnEnd = view.findViewById(R.id.btn_pick_end_time);
        TextView tvHint = view.findViewById(R.id.tv_time_validation_hint);
        MaterialSwitch swHabit = view.findViewById(R.id.switch_daily_habit);
        Spinner spRecurrence = view.findViewById(R.id.spinner_recurrence);
        MaterialSwitch swReminder = view.findViewById(R.id.switch_task_reminder);

        ZoneId zone = DateUtils.getEffectiveZone(context);
        List<String> subjectNames = new ArrayList<>();
        if (subjects != null) {
            for (SubjectEntity s : subjects) subjectNames.add(s.name);
        }
        if (subjectNames.isEmpty()) subjectNames.add("General");
        ArrayAdapter<String> subAdapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, subjectNames);
        spSubject.setAdapter(subAdapter);

        List<String> recLabels = Arrays.asList("No Repeat", "Daily", "Weekdays (Mon-Fri)", "Weekly");
        List<String> recValues = Arrays.asList(
                DateUtils.RECURRENCE_NONE, DateUtils.RECURRENCE_DAILY,
                DateUtils.RECURRENCE_WEEKDAYS, DateUtils.RECURRENCE_WEEKLY);
        spRecurrence.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, recLabels));

        final String[] dueDate = { existing != null ? existing.dueDateIso : DateUtils.todayIso(zone) };
        final int[] startMins = { existing != null ? existing.startTimeMinutes : -1 };
        final int[] endMins = { existing != null ? existing.endTimeMinutes : -1 };

        if (existing != null) {
            etTitle.setText(existing.title);
            etDesc.setText(existing.description);
            int idx = subjectNames.indexOf(existing.subject);
            if (idx >= 0) spSubject.setSelection(idx);
            if (existing.priority == 0) rgPrio.check(R.id.rb_prio_low);
            else if (existing.priority == 2) rgPrio.check(R.id.rb_prio_high);
            else rgPrio.check(R.id.rb_prio_medium);
            swHabit.setChecked(existing.isDailyHabit);
            int recIdx = recValues.indexOf(existing.recurrenceRule);
            if (recIdx >= 0) spRecurrence.setSelection(recIdx);
            swReminder.setChecked(existing.reminderEnabled);
        }

        Runnable refreshLabels = () -> {
            btnDate.setText(dueDate[0] == null || dueDate[0].isEmpty()
                    ? "Due Date: None"
                    : "Due: " + DateUtils.formatDateDisplay(dueDate[0], zone));
            btnStart.setText(startMins[0] < 0 ? "Start Time" : "Start: " + DateUtils.formatTimeMinutes(startMins[0]));
            btnEnd.setText(endMins[0] < 0 ? "End Time" : "End: " + DateUtils.formatTimeMinutes(endMins[0]));

            if (!DateUtils.isValidTimeRange(startMins[0], endMins[0])) {
                tvHint.setVisibility(View.VISIBLE);
                tvHint.setText("End time must be after start time (and requires a start time).");
            } else {
                String conflict = findScheduleConflict(allTasks, existing == null ? -1 : existing.id,
                        dueDate[0], startMins[0], endMins[0]);
                if (conflict != null) {
                    tvHint.setVisibility(View.VISIBLE);
                    tvHint.setText("Heads up: overlaps with \"" + conflict + "\"");
                } else {
                    tvHint.setVisibility(View.GONE);
                }
            }
        };
        refreshLabels.run();

        btnDate.setOnClickListener(v -> {
            LocalDate base = DateUtils.today(zone);
            try {
                if (dueDate[0] != null && !dueDate[0].isEmpty()) base = LocalDate.parse(dueDate[0]);
            } catch (Exception ignored) {}
            new DatePickerDialog(context, (dp, y, m, d) -> {
                dueDate[0] = LocalDate.of(y, m + 1, d).toString();
                refreshLabels.run();
            }, base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth()).show();
        });

        btnClearDate.setOnClickListener(v -> {
            dueDate[0] = "";
            startMins[0] = -1;
            endMins[0] = -1;
            refreshLabels.run();
        });

        btnStart.setOnClickListener(v -> {
            int init = startMins[0] >= 0 ? startMins[0] : PrefsManager.getInstance(context).getStudyDefaultTimeMins();
            new TimePickerDialog(context, (tp, h, m) -> {
                startMins[0] = h * 60 + m;
                if (dueDate[0] == null || dueDate[0].isEmpty()) dueDate[0] = DateUtils.todayIso(zone);
                refreshLabels.run();
            }, init / 60, init % 60, false).show();
        });

        btnEnd.setOnClickListener(v -> {
            int init = endMins[0] >= 0 ? endMins[0] : (startMins[0] >= 0 ? Math.min(1439, startMins[0] + 60) : 10 * 60);
            new TimePickerDialog(context, (tp, h, m) -> {
                endMins[0] = h * 60 + m;
                if (dueDate[0] == null || dueDate[0].isEmpty()) dueDate[0] = DateUtils.todayIso(zone);
                refreshLabels.run();
            }, init / 60, init % 60, false).show();
        });

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? "New Study Task" : "Edit Task")
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = etTitle.getText() == null ? "" : etTitle.getText().toString().trim();
            if (title.isEmpty()) {
                etTitle.setError("Please enter a task title");
                return;
            }
            if (!DateUtils.isValidTimeRange(startMins[0], endMins[0])) {
                Toast.makeText(context, "Fix invalid start/end time range first.", Toast.LENGTH_SHORT).show();
                return;
            }
            TaskEntity task = existing != null ? existing : new TaskEntity();
            task.title = title;
            task.description = etDesc.getText() == null ? "" : etDesc.getText().toString().trim();
            task.subject = String.valueOf(spSubject.getSelectedItem());
            int checked = rgPrio.getCheckedRadioButtonId();
            task.priority = checked == R.id.rb_prio_low ? 0 : (checked == R.id.rb_prio_high ? 2 : 1);
            task.dueDateIso = dueDate[0] == null ? "" : dueDate[0];
            task.startTimeMinutes = startMins[0];
            task.endTimeMinutes = endMins[0];
            task.isDailyHabit = swHabit.isChecked();
            task.recurrenceRule = recValues.get(spRecurrence.getSelectedItemPosition());
            if (task.isDailyHabit && (task.dueDateIso == null || task.dueDateIso.isEmpty())) {
                task.dueDateIso = DateUtils.todayIso(zone);
            }
            task.reminderEnabled = swReminder.isChecked();
            task.reminderMinutesBefore = PrefsManager.getInstance(context).getDefaultTaskReminderMinutes();

            repo.saveTask(task, id -> {
                if (task.reminderEnabled) {
                    boolean ok = NotificationHelper.scheduleTaskReminder(context, task);
                    if (!ok) {
                        Toast.makeText(context,
                                "Task saved, but reminder needs a future date and start time.",
                                Toast.LENGTH_SHORT).show();
                    }
                } else {
                    NotificationHelper.cancelTaskReminder(context, id);
                }
                if (onSaved != null) onSaved.run();
            });
            dialog.dismiss();
        }));
        dialog.show();
    }

    private static String findScheduleConflict(List<TaskEntity> tasks, long selfId, String dateIso, int start, int end) {
        if (tasks == null || dateIso == null || dateIso.isEmpty() || start < 0) return null;
        int effectiveEnd = end > start ? end : start + 30;
        for (TaskEntity t : tasks) {
            if (t.id == selfId || t.completed || !dateIso.equals(t.dueDateIso) || t.startTimeMinutes < 0) continue;
            int tEnd = t.endTimeMinutes > t.startTimeMinutes ? t.endTimeMinutes : t.startTimeMinutes + 30;
            if (start < tEnd && effectiveEnd > t.startTimeMinutes) {
                return t.title;
            }
        }
        return null;
    }

    public static void showExpenseDialog(Context context,
                                         CampusRepository repo,
                                         @Nullable ExpenseEntity existing,
                                         @Nullable Runnable onSaved) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_add_expense, null);
        EditText etAmount = view.findViewById(R.id.et_expense_amount);
        Spinner spCat = view.findViewById(R.id.spinner_expense_category);
        EditText etDesc = view.findViewById(R.id.et_expense_desc);
        MaterialButton btnDate = view.findViewById(R.id.btn_expense_date);
        MaterialButton btnTime = view.findViewById(R.id.btn_expense_time);

        ZoneId zone = DateUtils.getEffectiveZone(context);
        spCat.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, EXPENSE_CATEGORIES));

        final String[] dateIso = { existing != null ? existing.dateIso : DateUtils.todayIso(zone) };
        final int[] timeMins = { existing != null ? existing.timeMinutes : DateUtils.nowTimeMinutes(zone) };

        if (existing != null) {
            etAmount.setText(String.format(Locale.ENGLISH, "%.2f", existing.amount));
            etDesc.setText(existing.description);
            int idx = EXPENSE_CATEGORIES.indexOf(existing.category);
            if (idx >= 0) spCat.setSelection(idx);
        }

        Runnable refresh = () -> {
            btnDate.setText(DateUtils.formatDateDisplay(dateIso[0], zone));
            btnTime.setText(DateUtils.formatTimeMinutes(timeMins[0]));
        };
        refresh.run();

        btnDate.setOnClickListener(v -> {
            LocalDate base = LocalDate.parse(dateIso[0]);
            new DatePickerDialog(context, (dp, y, m, d) -> {
                dateIso[0] = LocalDate.of(y, m + 1, d).toString();
                refresh.run();
            }, base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth()).show();
        });

        btnTime.setOnClickListener(v -> new TimePickerDialog(context, (tp, h, m) -> {
            timeMins[0] = h * 60 + m;
            refresh.run();
        }, timeMins[0] / 60, timeMins[0] % 60, false).show());

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? "Log Outgoing Expense" : "Edit Expense")
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String amtStr = etAmount.getText() == null ? "" : etAmount.getText().toString().trim();
            double amount;
            try {
                amount = Double.parseDouble(amtStr);
            } catch (Exception e) {
                etAmount.setError("Enter a valid positive amount");
                return;
            }
            if (amount <= 0) {
                etAmount.setError("Amount must be greater than 0");
                return;
            }
            ExpenseEntity entity = existing != null ? existing : new ExpenseEntity();
            entity.amount = amount;
            entity.category = String.valueOf(spCat.getSelectedItem());
            entity.description = etDesc.getText() == null ? "" : etDesc.getText().toString().trim();
            entity.dateIso = dateIso[0];
            entity.timeMinutes = timeMins[0];
            repo.saveExpense(entity);
            if (onSaved != null) onSaved.run();
            dialog.dismiss();
        }));
        dialog.show();
    }
}
