package com.campusdesk.app.ui.settings;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.campusdesk.app.R;
import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.entity.NotificationHistoryEntity;
import com.campusdesk.app.shield.DoomscrollShieldService;
import com.campusdesk.app.shield.NotificationHelper;
import com.campusdesk.app.shield.RealityReminderWorker;
import com.campusdesk.app.ui.MainActivity;
import com.campusdesk.app.ui.dashboard.DashboardCustomizeDialog;
import com.campusdesk.app.util.BackupManager;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Centralized Settings: Appearance, Dashboard layout, Time & Routines,
 * Quotes/Wheel links, Focus Shield permissions & config, Notifications, and Backup/Restore.
 */
public class SettingsFragment extends Fragment {

    private PrefsManager prefs;
    private CampusViewModel viewModel;

    private TextView tvShieldPermStatus;
    private MaterialButton btnQuietStart, btnQuietEnd;

    private final ActivityResultLauncher<String> notifPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                Toast.makeText(requireContext(),
                        granted ? "Notification permission granted!" : "Notifications remain disabled.",
                        Toast.LENGTH_SHORT).show();
                refreshPermissionStatus();
            });

    private final ActivityResultLauncher<String> createBackupDocLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri == null) return;
                CampusDatabase.IO_EXECUTOR.execute(() -> {
                    try {
                        String json = BackupManager.createBackupJson(requireContext());
                        BackupManager.writeJsonToUri(requireContext(), uri, json);
                        if (isAdded()) requireActivity().runOnUiThread(() ->
                                Toast.makeText(requireContext(), "Backup saved!", Toast.LENGTH_SHORT).show());
                    } catch (Exception e) {
                        if (isAdded()) requireActivity().runOnUiThread(() ->
                                Toast.makeText(requireContext(), "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                });
            });

    private final ActivityResultLauncher<String[]> openBackupDocLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                CampusDatabase.IO_EXECUTOR.execute(() -> {
                    try {
                        String json = BackupManager.readTextFromUri(requireContext(), uri);
                        BackupManager.BackupPayload payload = BackupManager.parseAndValidate(json);
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> confirmAndRestore(payload));
                    } catch (Exception e) {
                        if (isAdded()) requireActivity().runOnUiThread(() ->
                                new MaterialAlertDialogBuilder(requireContext())
                                        .setTitle("Invalid Backup File")
                                        .setMessage(e.getMessage())
                                        .setPositiveButton(R.string.close, null)
                                        .show());
                    }
                });
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        prefs = PrefsManager.getInstance(requireContext());
        viewModel = new ViewModelProvider(requireActivity()).get(CampusViewModel.class);

        setupProfileAndAppearance(view);
        setupDashboardAndPersonal(view);
        setupRoutinesAndExpenses(view);
        setupFocusShield(view);
        setupNotifications(view);
        setupBackupRestore(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshPermissionStatus();
    }

    private void setupProfileAndAppearance(View view) {
        EditText etName = view.findViewById(R.id.et_set_user_name);
        etName.setText(prefs.getUserName());
        view.findViewById(R.id.btn_set_save_name).setOnClickListener(v -> {
            prefs.setUserName(etName.getText().toString());
            Toast.makeText(requireContext(), "Greeting name saved", Toast.LENGTH_SHORT).show();
        });

        Spinner spTheme = view.findViewById(R.id.sp_set_theme);
        List<String> themeVals = Arrays.asList(PrefsManager.THEME_SYSTEM, PrefsManager.THEME_LIGHT, PrefsManager.THEME_DARK);
        spTheme.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("System Default", "Light Theme", "Dark Theme")));
        spTheme.setSelection(Math.max(0, themeVals.indexOf(prefs.getThemeMode())));

        Spinner spAccent = view.findViewById(R.id.sp_set_accent);
        List<String> accentVals = Arrays.asList(
                PrefsManager.ACCENT_TEAL, PrefsManager.ACCENT_INDIGO,
                PrefsManager.ACCENT_AMBER, PrefsManager.ACCENT_ROSE, PrefsManager.ACCENT_EMERALD);
        spAccent.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("Teal (Default)", "Indigo", "Amber", "Rose", "Emerald")));
        spAccent.setSelection(Math.max(0, accentVals.indexOf(prefs.getAccentColor())));

        Spinner spFont = view.findViewById(R.id.sp_set_font_scale);
        List<String> fontVals = Arrays.asList(PrefsManager.FONT_SMALL, PrefsManager.FONT_NORMAL, PrefsManager.FONT_LARGE);
        spFont.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("Small", "Normal", "Large")));
        spFont.setSelection(Math.max(0, fontVals.indexOf(prefs.getFontScale())));

        MaterialSwitch swCompact = view.findViewById(R.id.sw_set_compact_density);
        swCompact.setChecked(prefs.isCompactDensity());

        view.findViewById(R.id.btn_set_apply_appearance).setOnClickListener(v -> {
            prefs.setThemeMode(themeVals.get(spTheme.getSelectedItemPosition()));
            prefs.setAccentColor(accentVals.get(spAccent.getSelectedItemPosition()));
            prefs.setFontScale(fontVals.get(spFont.getSelectedItemPosition()));
            prefs.setCompactDensity(swCompact.isChecked());
            requireActivity().recreate();
        });
    }

    private void setupDashboardAndPersonal(View view) {
        view.findViewById(R.id.btn_set_customize_dash).setOnClickListener(v ->
                DashboardCustomizeDialog.show(requireContext(), () -> viewModel.notifyDashboardPrefsChanged()));
        view.findViewById(R.id.btn_set_open_future_quotes).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).getNavigator().openFutureSelf();
        });
        view.findViewById(R.id.btn_set_open_wheel).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).getNavigator().openFateWheel();
        });
        MaterialSwitch swVibe = view.findViewById(R.id.sw_set_wheel_vibrate);
        swVibe.setChecked(prefs.isWheelVibrationEnabled());
        swVibe.setOnCheckedChangeListener((b, c) -> prefs.setWheelVibrationEnabled(c));
    }

    private void setupRoutinesAndExpenses(View view) {
        Spinner spTz = view.findViewById(R.id.sp_set_timezone);
        List<String> tzVals = Arrays.asList(PrefsManager.TZ_NEPAL, PrefsManager.TZ_DEVICE);
        spTz.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("Nepal (Asia/Kathmandu)", "Device Default Timezone")));
        spTz.setSelection(Math.max(0, tzVals.indexOf(prefs.getTimezoneMode())));

        EditText etFocus = view.findViewById(R.id.et_set_pomo_focus);
        EditText etShort = view.findViewById(R.id.et_set_pomo_short);
        EditText etLong = view.findViewById(R.id.et_set_pomo_long);
        EditText etCurrency = view.findViewById(R.id.et_set_currency);
        EditText etBudget = view.findViewById(R.id.et_set_budget);

        etFocus.setText(String.valueOf(prefs.getPomodoroMins()));
        etShort.setText(String.valueOf(prefs.getShortBreakMins()));
        etLong.setText(String.valueOf(prefs.getLongBreakMins()));
        etCurrency.setText(prefs.getCurrencyCode());
        etBudget.setText(String.valueOf((int) prefs.getMonthlyBudget()));

        view.findViewById(R.id.btn_set_save_routines).setOnClickListener(v -> {
            prefs.setTimezoneMode(tzVals.get(spTz.getSelectedItemPosition()));
            prefs.setPomodoroMins(parseIntSafe(etFocus.getText().toString(), 25));
            prefs.setShortBreakMins(parseIntSafe(etShort.getText().toString(), 5));
            prefs.setLongBreakMins(parseIntSafe(etLong.getText().toString(), 15));
            String curr = etCurrency.getText().toString().trim();
            if (!curr.isEmpty()) prefs.setCurrencyCode(curr);
            try {
                prefs.setMonthlyBudget(Double.parseDouble(etBudget.getText().toString().trim()));
            } catch (Exception ignored) {}
            Toast.makeText(requireContext(), "Routine & expense preferences saved", Toast.LENGTH_SHORT).show();
        });
    }

    private void setupFocusShield(View view) {
        MaterialSwitch swShield = view.findViewById(R.id.sw_set_shield_enabled);
        tvShieldPermStatus = view.findViewById(R.id.tv_set_shield_permissions);
        Spinner spIntervention = view.findViewById(R.id.sp_set_shield_intervention);
        EditText etThreshold = view.findViewById(R.id.et_set_shield_threshold);
        EditText etCooldown = view.findViewById(R.id.et_set_shield_cooldown);

        swShield.setChecked(prefs.isShieldEnabled());
        swShield.setOnCheckedChangeListener((b, checked) -> {
            if (checked && !DoomscrollShieldService.hasUsageStatsPermission(requireContext())) {
                swShield.setChecked(false);
                Toast.makeText(requireContext(), "Grant Usage Access permission first.", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                return;
            }
            prefs.setShieldEnabled(checked);
            if (checked) DoomscrollShieldService.startIfPermitted(requireContext());
            else DoomscrollShieldService.stop(requireContext());
            refreshPermissionStatus();
        });

        view.findViewById(R.id.btn_set_usage_perm).setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        view.findViewById(R.id.btn_set_overlay_perm).setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + requireContext().getPackageName()))));

        view.findViewById(R.id.btn_set_pick_apps).setOnClickListener(v -> showAppPickerDialog());

        List<String> intVals = Arrays.asList(
                PrefsManager.INTERVENTION_NOTIFICATION,
                PrefsManager.INTERVENTION_HEADS_UP,
                PrefsManager.INTERVENTION_REALITY_SCREEN,
                PrefsManager.INTERVENTION_OVERLAY
        );
        spIntervention.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("Normal Notification (Recommended)", "Heads-Up Notification",
                        "Reality Check Screen", "Optional Overlay (needs permission)")));
        spIntervention.setSelection(Math.max(0, intVals.indexOf(prefs.getShieldInterventionType())));

        etThreshold.setText(String.valueOf(prefs.getShieldThresholdMinutes()));
        etCooldown.setText(String.valueOf(prefs.getShieldCooldownMinutes()));

        view.findViewById(R.id.btn_set_save_shield).setOnClickListener(v -> {
            String pickedType = intVals.get(spIntervention.getSelectedItemPosition());
            if (PrefsManager.INTERVENTION_OVERLAY.equals(pickedType) && !Settings.canDrawOverlays(requireContext())) {
                Toast.makeText(requireContext(), "Overlay permission not granted; falling back to notification until granted.", Toast.LENGTH_LONG).show();
            }
            prefs.setShieldInterventionType(pickedType);
            prefs.setShieldThresholdMinutes(parseIntSafe(etThreshold.getText().toString(), 15));
            prefs.setShieldCooldownMinutes(parseIntSafe(etCooldown.getText().toString(), 15));
            if (prefs.isShieldEnabled()) DoomscrollShieldService.startIfPermitted(requireContext());
            Toast.makeText(requireContext(), "Focus Shield config saved", Toast.LENGTH_SHORT).show();
        });

        refreshPermissionStatus();
    }

    private void refreshPermissionStatus() {
        if (!isAdded() || tvShieldPermStatus == null) return;
        boolean usageOk = DoomscrollShieldService.hasUsageStatsPermission(requireContext());
        boolean overlayOk = Settings.canDrawOverlays(requireContext());
        boolean notifOk = NotificationHelper.hasPostNotificationPermission(requireContext());
        int appsCount = prefs.getMonitoredPackages().size();
        tvShieldPermStatus.setText("Usage Access: " + (usageOk ? "Granted" : "Missing")
                + " • Overlay: " + (overlayOk ? "Granted" : "Optional/Off")
                + " • Notifications: " + (notifOk ? "Granted" : "Missing")
                + "\nWatched apps: " + appsCount
                + " (Note: battery savers on some phones may pause background watchers.)");
    }

    private void showAppPickerDialog() {
        PackageManager pm = requireContext().getPackageManager();
        Intent queryIntent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(queryIntent, 0);

        List<String> labels = new ArrayList<>();
        List<String> packages = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String selfPkg = requireContext().getPackageName();

        Collections.sort(resolved, (a, b) -> a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        for (ResolveInfo ri : resolved) {
            String pkg = ri.activityInfo.packageName;
            if (selfPkg.equals(pkg) || seen.contains(pkg)) continue;
            seen.add(pkg);
            labels.add(ri.loadLabel(pm).toString());
            packages.add(pkg);
        }

        if (packages.isEmpty()) {
            Toast.makeText(requireContext(), "No launchable apps found.", Toast.LENGTH_SHORT).show();
            return;
        }

        Set<String> current = prefs.getMonitoredPackages();
        boolean[] checked = new boolean[packages.size()];
        for (int i = 0; i < packages.size(); i++) {
            checked[i] = current.contains(packages.get(i));
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Select Distracting Apps")
                .setMultiChoiceItems(labels.toArray(new String[0]), checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(R.string.save, (d, w) -> {
                    Set<String> next = new HashSet<>();
                    for (int i = 0; i < packages.size(); i++) {
                        if (checked[i]) next.add(packages.get(i));
                    }
                    prefs.setMonitoredPackages(next);
                    refreshPermissionStatus();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void setupNotifications(View view) {
        view.findViewById(R.id.btn_set_notif_perm).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                Toast.makeText(requireContext(), "Granted automatically on this Android version.", Toast.LENGTH_SHORT).show();
            }
        });

        MaterialSwitch swTasks = view.findViewById(R.id.sw_notif_tasks);
        MaterialSwitch swPomo = view.findViewById(R.id.sw_notif_pomodoro);
        MaterialSwitch swReality = view.findViewById(R.id.sw_notif_reality);
        MaterialSwitch swShield = view.findViewById(R.id.sw_notif_shield);
        MaterialSwitch swNotes = view.findViewById(R.id.sw_notif_notes);
        MaterialSwitch swQuiet = view.findViewById(R.id.sw_notif_quiet);
        MaterialSwitch swSound = view.findViewById(R.id.sw_notif_sound);
        MaterialSwitch swVibrate = view.findViewById(R.id.sw_notif_vibrate);
        btnQuietStart = view.findViewById(R.id.btn_quiet_start);
        btnQuietEnd = view.findViewById(R.id.btn_quiet_end);

        swTasks.setChecked(prefs.isNotifTasksEnabled());
        swPomo.setChecked(prefs.isNotifPomodoroEnabled());
        swReality.setChecked(prefs.isNotifRealityEnabled());
        swShield.setChecked(prefs.isNotifShieldEnabled());
        swNotes.setChecked(prefs.isNotifNotesEnabled());
        swQuiet.setChecked(prefs.isQuietHoursEnabled());
        swSound.setChecked(prefs.isNotifSoundEnabled());
        swVibrate.setChecked(prefs.isNotifVibrateEnabled());

        swTasks.setOnCheckedChangeListener((b, c) -> prefs.setNotifTasksEnabled(c));
        swPomo.setOnCheckedChangeListener((b, c) -> prefs.setNotifPomodoroEnabled(c));
        swReality.setOnCheckedChangeListener((b, c) -> {
            prefs.setNotifRealityEnabled(c);
            if (c) RealityReminderWorker.schedulePeriodic(requireContext());
            else RealityReminderWorker.cancel(requireContext());
        });
        swShield.setOnCheckedChangeListener((b, c) -> prefs.setNotifShieldEnabled(c));
        swNotes.setOnCheckedChangeListener((b, c) -> prefs.setNotifNotesEnabled(c));
        swQuiet.setOnCheckedChangeListener((b, c) -> prefs.setQuietHoursEnabled(c));
        swSound.setOnCheckedChangeListener((b, c) -> prefs.setNotifSoundEnabled(c));
        swVibrate.setOnCheckedChangeListener((b, c) -> prefs.setNotifVibrateEnabled(c));

        refreshQuietButtons();
        btnQuietStart.setOnClickListener(v -> {
            int cur = prefs.getQuietStartMinutes();
            new TimePickerDialog(requireContext(), (tp, h, m) -> {
                prefs.setQuietStartMinutes(h * 60 + m);
                refreshQuietButtons();
            }, cur / 60, cur % 60, false).show();
        });
        btnQuietEnd.setOnClickListener(v -> {
            int cur = prefs.getQuietEndMinutes();
            new TimePickerDialog(requireContext(), (tp, h, m) -> {
                prefs.setQuietEndMinutes(h * 60 + m);
                refreshQuietButtons();
            }, cur / 60, cur % 60, false).show();
        });

        view.findViewById(R.id.btn_view_notif_history).setOnClickListener(v -> showNotificationHistoryDialog());
    }

    private void refreshQuietButtons() {
        btnQuietStart.setText("From: " + DateUtils.formatTimeMinutes(prefs.getQuietStartMinutes()));
        btnQuietEnd.setText("To: " + DateUtils.formatTimeMinutes(prefs.getQuietEndMinutes()));
    }

    private void showNotificationHistoryDialog() {
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            List<NotificationHistoryEntity> list = CampusDatabase.getInstance(requireContext())
                    .campusDao().getNotificationHistorySync();
            ZoneId zone = DateUtils.getEffectiveZone(requireContext());
            StringBuilder sb = new StringBuilder();
            for (NotificationHistoryEntity h : list) {
                sb.append("[").append(h.type).append("] ")
                        .append(DateUtils.formatMillisRelative(h.createdAtMillis, zone))
                        .append("\n").append(h.title).append(" — ").append(h.message).append("\n\n");
            }
            String text = sb.length() == 0 ? "No notifications recorded yet." : sb.toString();
            if (isAdded()) {
                requireActivity().runOnUiThread(() -> new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Notification History")
                        .setMessage(text)
                        .setNeutralButton("Clear", (d, w) -> viewModel.getRepository().clearNotificationHistory())
                        .setPositiveButton(R.string.close, null)
                        .show());
            }
        });
    }

    private void setupBackupRestore(View view) {
        view.findViewById(R.id.btn_backup_share).setOnClickListener(v -> CampusDatabase.IO_EXECUTOR.execute(() -> {
            try {
                String json = BackupManager.createBackupJson(requireContext());
                if (isAdded()) requireActivity().runOnUiThread(() -> {
                    try {
                        BackupManager.shareBackupFile(requireContext(), json);
                    } catch (Exception ex) {
                        Toast.makeText(requireContext(), "Share failed: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                if (isAdded()) requireActivity().runOnUiThread(() ->
                        Toast.makeText(requireContext(), "Backup failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }));

        view.findViewById(R.id.btn_backup_save_file).setOnClickListener(v ->
                createBackupDocLauncher.launch("campusdesk_backup.json"));

        view.findViewById(R.id.btn_backup_restore).setOnClickListener(v ->
                openBackupDocLauncher.launch(new String[]{"application/json", "text/plain", "*/*"}));
    }

    private void confirmAndRestore(BackupManager.BackupPayload payload) {
        int tasks = payload.tasks == null ? 0 : payload.tasks.size();
        int notes = payload.notes == null ? 0 : payload.notes.size();
        int expenses = payload.expenses == null ? 0 : payload.expenses.size();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Confirm Backup Restore")
                .setMessage("This backup is valid (Schema v" + payload.schemaVersion + ").\n\n"
                        + "Contains: " + tasks + " tasks, " + notes + " notes, " + expenses + " expenses.\n\n"
                        + "Restoring will replace current CampusDesk records with the backup contents. Continue?")
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.restore, (d, w) -> CampusDatabase.IO_EXECUTOR.execute(() -> {
                    BackupManager.restoreValidatedPayload(requireContext(), payload);
                    NotificationHelper.rescheduleAllReminders(requireContext());
                    if (isAdded()) requireActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "Backup restored successfully!", Toast.LENGTH_SHORT).show();
                        requireActivity().recreate();
                    });
                }))
                .show();
    }

    private int parseIntSafe(String text, int fallback) {
        try {
            int val = Integer.parseInt(text.trim());
            return Math.max(1, val);
        } catch (Exception e) {
            return fallback;
        }
    }
}
