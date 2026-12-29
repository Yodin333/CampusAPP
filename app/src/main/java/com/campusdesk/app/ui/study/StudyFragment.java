package com.campusdesk.app.ui.study;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.SubjectEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.data.entity.WheelEntity;
import com.campusdesk.app.data.entity.WheelItemEntity;
import com.campusdesk.app.shield.NotificationHelper;
import com.campusdesk.app.ui.common.CampusDialogs;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * StudyBoard: task management, time-blocking, daily agenda, habits, subjects, and reminders.
 */
public class StudyFragment extends Fragment implements TaskAdapter.TaskActionListener {

    private CampusViewModel viewModel;
    private PrefsManager prefs;
    private TaskAdapter adapter;
    private TextView tvEmpty;
    private Spinner spSubjectFilter, spSort;
    private ChipGroup cgFilter;
    private EditText etSearch;

    private List<TaskEntity> allTasks = new ArrayList<>();
    private List<SubjectEntity> allSubjects = new ArrayList<>();
    private List<WheelEntity> allWheels = new ArrayList<>();
    private List<WheelItemEntity> allWheelItems = new ArrayList<>();
    private long activeWheelId = 1L;
    private final List<String> subjectFilterOptions = new ArrayList<>();
    private String selectedSubject = "All Subjects";
    private int sortIndex = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_study, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(CampusViewModel.class);
        prefs = PrefsManager.getInstance(requireContext());
        activeWheelId = prefs.getActiveWheelId();

        tvEmpty = view.findViewById(R.id.tv_study_empty);
        etSearch = view.findViewById(R.id.et_study_search);
        cgFilter = view.findViewById(R.id.cg_study_filter);
        spSubjectFilter = view.findViewById(R.id.spinner_study_subject_filter);
        spSort = view.findViewById(R.id.spinner_study_sort);
        RecyclerView rv = view.findViewById(R.id.rv_study_tasks);

        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        adapter = new TaskAdapter(this, zone);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        spSort.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("Sort: Smart", "Sort: Due Date & Time", "Sort: Priority", "Sort: Title")));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilters(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        cgFilter.setOnCheckedStateChangeListener((group, checkedIds) -> applyFilters());

        spSubjectFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (pos >= 0 && pos < subjectFilterOptions.size()) {
                    selectedSubject = subjectFilterOptions.get(pos);
                    applyFilters();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        spSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                sortIndex = pos;
                applyFilters();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        view.findViewById(R.id.btn_manage_subjects).setOnClickListener(v -> showManageSubjectsDialog());
        view.findViewById(R.id.fab_add_task).setOnClickListener(v ->
                CampusDialogs.showTaskDialog(requireContext(), viewModel.getRepository(), null, allSubjects, allTasks, null));

        viewModel.observeTasks().observe(getViewLifecycleOwner(), list -> {
            allTasks = list != null ? list : new ArrayList<>();
            applyFilters();
        });
        viewModel.observeSubjects().observe(getViewLifecycleOwner(), list -> {
            allSubjects = list != null ? list : new ArrayList<>();
            refreshSubjectSpinner();
        });
        viewModel.observeWheels().observe(getViewLifecycleOwner(), list -> {
            allWheels = list != null ? list : new ArrayList<>();
            resolveActiveWheel();
            refreshWheelState();
        });
        viewModel.observeWheelItems().observe(getViewLifecycleOwner(), list -> {
            allWheelItems = list != null ? list : new ArrayList<>();
            refreshWheelState();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (prefs != null && adapter != null) {
            activeWheelId = prefs.getActiveWheelId();
            resolveActiveWheel();
            refreshWheelState();
        }
    }

    private void resolveActiveWheel() {
        if (allWheels.isEmpty()) return;
        for (WheelEntity w : allWheels) {
            if (w.id == activeWheelId) return;
        }
        activeWheelId = allWheels.get(0).id;
        prefs.setActiveWheelId(activeWheelId);
    }

    @Nullable
    private WheelEntity findActiveWheel() {
        for (WheelEntity w : allWheels) {
            if (w.id == activeWheelId) return w;
        }
        return null;
    }

    private void refreshWheelState() {
        if (adapter == null) return;
        Set<Long> pushedIds = new HashSet<>();
        for (WheelItemEntity item : allWheelItems) {
            if (item.wheelId == activeWheelId && item.taskId != -1L) {
                pushedIds.add(item.taskId);
            }
        }
        adapter.setPushedTaskIds(pushedIds);
    }

    @Override
    public void onPushToWheel(TaskEntity task) {
        if (task.completed) {
            Toast.makeText(requireContext(), "Reopen the task before pushing it to the wheel.", Toast.LENGTH_SHORT).show();
            return;
        }
        WheelEntity active = findActiveWheel();
        if (active == null) {
            Toast.makeText(requireContext(), "No Fate Wheel available yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        viewModel.getRepository().toggleTaskInWheel(task, active.id, pushed -> {
            if (!isAdded()) return;
            String message = pushed
                    ? "Pushed to " + active.name
                    : "Removed from " + active.name;
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        });
    }

    private void refreshSubjectSpinner() {
        subjectFilterOptions.clear();
        subjectFilterOptions.add("All Subjects");
        for (SubjectEntity s : allSubjects) subjectFilterOptions.add(s.name);
        spSubjectFilter.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, subjectFilterOptions));
        int prev = subjectFilterOptions.indexOf(selectedSubject);
        if (prev >= 0) spSubjectFilter.setSelection(prev);
    }

    private void applyFilters() {
        if (!isAdded()) return;
        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        adapter.setZone(zone);
        String query = etSearch.getText() == null ? "" : etSearch.getText().toString().trim().toLowerCase(Locale.ENGLISH);
        int checkedId = cgFilter.getCheckedChipId();

        List<TaskEntity> filtered = new ArrayList<>();
        for (TaskEntity t : allTasks) {
            if (!"All Subjects".equals(selectedSubject) && !selectedSubject.equals(t.subject)) continue;
            if (!query.isEmpty()) {
                String hay = ((t.title == null ? "" : t.title) + " "
                        + (t.subject == null ? "" : t.subject) + " "
                        + (t.description == null ? "" : t.description)).toLowerCase(Locale.ENGLISH);
                if (!hay.contains(query)) continue;
            }

            if (checkedId == R.id.chip_filter_today) {
                if (t.completed || !DateUtils.isDueToday(t.dueDateIso, zone)) continue;
            } else if (checkedId == R.id.chip_filter_agenda) {
                if (t.completed || !DateUtils.isDueToday(t.dueDateIso, zone)) continue;
            } else if (checkedId == R.id.chip_filter_upcoming) {
                if (t.completed || !DateUtils.isWithinNextDays(t.dueDateIso, 7, zone)) continue;
            } else if (checkedId == R.id.chip_filter_overdue) {
                if (!DateUtils.isOverdue(t.dueDateIso, t.endTimeMinutes, t.completed, zone)) continue;
            } else if (checkedId == R.id.chip_filter_habits) {
                if (!t.isDailyHabit) continue;
            } else if (checkedId == R.id.chip_filter_completed) {
                if (!t.completed) continue;
            } else {
                // All Active
                if (t.completed) continue;
            }
            filtered.add(t);
        }

        if (checkedId == R.id.chip_filter_agenda) {
            filtered.sort(Comparator.comparingInt(t -> t.startTimeMinutes < 0 ? 2000 : t.startTimeMinutes));
        } else if (sortIndex == 1) {
            filtered.sort((a, b) -> {
                String da = a.dueDateIso == null || a.dueDateIso.isEmpty() ? "9999-99-99" : a.dueDateIso;
                String db = b.dueDateIso == null || b.dueDateIso.isEmpty() ? "9999-99-99" : b.dueDateIso;
                int c = da.compareTo(db);
                return c != 0 ? c : Integer.compare(a.startTimeMinutes, b.startTimeMinutes);
            });
        } else if (sortIndex == 2) {
            filtered.sort((a, b) -> Integer.compare(b.priority, a.priority));
        } else if (sortIndex == 3) {
            filtered.sort((a, b) -> (a.title == null ? "" : a.title).compareToIgnoreCase(b.title == null ? "" : b.title));
        }

        adapter.submitList(filtered);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onToggleComplete(TaskEntity task) {
        viewModel.getRepository().toggleTaskCompleted(task);
    }

    @Override
    public void onTaskClick(TaskEntity task) {
        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        String details = "Subject: " + (task.subject == null ? "General" : task.subject)
                + "\nPriority: " + (task.priority == 2 ? "High" : (task.priority == 1 ? "Medium" : "Low"))
                + "\nDue: " + DateUtils.formatDateDisplay(task.dueDateIso, zone)
                + (task.startTimeMinutes >= 0 ? " (" + DateUtils.formatTimeRange(task.startTimeMinutes, task.endTimeMinutes) + ")" : "")
                + (task.description == null || task.description.isEmpty() ? "" : "\n\n" + task.description);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(task.title)
                .setMessage(details)
                .setPositiveButton("Edit", (d, w) ->
                        CampusDialogs.showTaskDialog(requireContext(), viewModel.getRepository(), task, allSubjects, allTasks, null))
                .setNeutralButton("Reschedule Date", (d, w) -> rescheduleDateOnly(task))
                .setNegativeButton(R.string.close, null)
                .show();
    }

    private void rescheduleDateOnly(TaskEntity task) {
        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        LocalDate base = DateUtils.today(zone);
        try {
            if (task.dueDateIso != null && !task.dueDateIso.isEmpty()) base = LocalDate.parse(task.dueDateIso);
        } catch (Exception ignored) {}
        new DatePickerDialog(requireContext(), (dp, y, m, d) -> {
            task.dueDateIso = LocalDate.of(y, m + 1, d).toString();
            viewModel.getRepository().saveTask(task, id -> {
                if (task.reminderEnabled) NotificationHelper.scheduleTaskReminder(requireContext(), task);
            });
        }, base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth()).show();
    }

    @Override
    public void onDeleteTask(TaskEntity task) {
        NotificationHelper.cancelTaskReminder(requireContext(), task.id);
        viewModel.getRepository().deleteTask(task);
        View root = getView();
        if (root != null) {
            Snackbar.make(root, "Deleted \"" + task.title + "\"", Snackbar.LENGTH_LONG)
                    .setAction(R.string.undo, v -> {
                        TaskEntity restored = copyTask(task);
                        viewModel.getRepository().saveTask(restored, id -> {
                            if (restored.reminderEnabled) NotificationHelper.scheduleTaskReminder(requireContext(), restored);
                        });
                    })
                    .show();
        }
    }

    private TaskEntity copyTask(TaskEntity src) {
        TaskEntity t = new TaskEntity();
        t.title = src.title;
        t.subject = src.subject;
        t.description = src.description;
        t.priority = src.priority;
        t.dueDateIso = src.dueDateIso;
        t.startTimeMinutes = src.startTimeMinutes;
        t.endTimeMinutes = src.endTimeMinutes;
        t.isDailyHabit = src.isDailyHabit;
        t.recurrenceRule = src.recurrenceRule;
        t.completed = src.completed;
        t.lastCompletedDateIso = src.lastCompletedDateIso;
        t.reminderEnabled = src.reminderEnabled;
        t.reminderMinutesBefore = src.reminderMinutesBefore;
        t.createdAt = src.createdAt;
        return t;
    }

    private void showManageSubjectsDialog() {
        List<String> names = new ArrayList<>();
        for (SubjectEntity s : allSubjects) names.add(s.name);
        String[] items = names.toArray(new String[0]);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Manage Subjects")
                .setItems(items, (d, which) -> {
                    SubjectEntity target = allSubjects.get(which);
                    if (allSubjects.size() <= 1) return;
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Delete Subject?")
                            .setMessage("Remove \"" + target.name + "\" from subject list?")
                            .setPositiveButton(R.string.delete, (dd, ww) -> viewModel.getRepository().deleteSubject(target))
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                })
                .setPositiveButton("Add Subject", (d, w) -> {
                    EditText et = new EditText(requireContext());
                    et.setHint("e.g., Physics, DSA, Economics");
                    et.setPadding(48, 24, 48, 16);
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("New Subject")
                            .setView(et)
                            .setPositiveButton(R.string.save, (dd, ww) -> {
                                String name = et.getText().toString().trim();
                                if (!name.isEmpty()) {
                                    viewModel.getRepository().insertSubject(
                                            new SubjectEntity(name, "#0F766E", allSubjects.size()));
                                }
                            })
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                })
                .setNegativeButton(R.string.close, null)
                .show();
    }
}
