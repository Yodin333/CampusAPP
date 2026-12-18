package com.campusdesk.app.util;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Centralized SharedPreferences manager for all user customization,
 * Dashboard widget layout, Focus Shield config, Pomodoro, and Notification rules.
 */
public final class PrefsManager {

    private static final String PREFS_NAME = "campusdesk_prefs";

    // Theme & Appearance
    public static final String THEME_SYSTEM = "SYSTEM";
    public static final String THEME_LIGHT = "LIGHT";
    public static final String THEME_DARK = "DARK";

    public static final String ACCENT_TEAL = "TEAL";
    public static final String ACCENT_INDIGO = "INDIGO";
    public static final String ACCENT_AMBER = "AMBER";
    public static final String ACCENT_ROSE = "ROSE";
    public static final String ACCENT_EMERALD = "EMERALD";

    public static final String FONT_SMALL = "SMALL";
    public static final String FONT_NORMAL = "NORMAL";
    public static final String FONT_LARGE = "LARGE";

    public static final String TZ_NEPAL = "NEPAL";
    public static final String TZ_DEVICE = "DEVICE";

    // Dashboard widget IDs
    public static final String WIDGET_OVERVIEW = "OVERVIEW";
    public static final String WIDGET_TASKS = "TASKS";
    public static final String WIDGET_POMODORO = "POMODORO";
    public static final String WIDGET_PERSONAL = "PERSONAL_SPACE";
    public static final String WIDGET_EXPENSES = "EXPENSES";
    public static final String WIDGET_QUICK_ACTIONS = "QUICK_ACTIONS";
    public static final String WIDGET_SHIELD = "FOCUS_SHIELD";

    // Focus Shield intervention types
    public static final String INTERVENTION_NOTIFICATION = "NOTIFICATION";
    public static final String INTERVENTION_HEADS_UP = "HEADS_UP";
    public static final String INTERVENTION_REALITY_SCREEN = "REALITY_SCREEN";
    public static final String INTERVENTION_OVERLAY = "OVERLAY";

    // Quote rotation modes
    public static final String QUOTE_MODE_DAILY = "DAILY";
    public static final String QUOTE_MODE_RANDOM = "RANDOM";
    public static final String QUOTE_MODE_FIXED = "FIXED";

    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_ACCENT_COLOR = "accent_color";
    private static final String KEY_FONT_SCALE = "font_scale";
    private static final String KEY_COMPACT_DENSITY = "compact_density";
    private static final String KEY_TIMEZONE_MODE = "timezone_mode";

    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_PINNED_GOAL = "pinned_goal";
    private static final String KEY_PINNED_NOTE_ID = "pinned_note_id";
    private static final String KEY_DASHBOARD_WIDGETS = "dashboard_widgets_json";

    private static final String KEY_QUOTE_MODE = "quote_mode";
    private static final String KEY_QUOTE_AUTO_ROTATE = "quote_auto_rotate";
    private static final String KEY_SELECTED_QUOTE_ID = "selected_quote_id";
    private static final String KEY_DAILY_QUOTE_DATE = "daily_quote_date";
    private static final String KEY_DAILY_QUOTE_ID = "daily_quote_id";

    private static final String KEY_POMODORO_MINS = "pomodoro_mins";
    private static final String KEY_SHORT_BREAK_MINS = "short_break_mins";
    private static final String KEY_LONG_BREAK_MINS = "long_break_mins";
    private static final String KEY_LONG_BREAK_INTERVAL = "long_break_interval";
    private static final String KEY_POMODORO_SOUND = "pomodoro_sound";

    private static final String KEY_CURRENCY_CODE = "currency_code";
    private static final String KEY_MONTHLY_BUDGET = "monthly_budget";

    private static final String KEY_ACTIVE_WHEEL_ID = "active_wheel_id";
    private static final String KEY_WHEEL_VIBRATION = "wheel_vibration";

    private static final String KEY_SHIELD_ENABLED = "shield_enabled";
    private static final String KEY_SHIELD_PACKAGES = "shield_packages";
    private static final String KEY_SHIELD_THRESHOLD_MINS = "shield_threshold_mins";
    private static final String KEY_SHIELD_INTERVENTION = "shield_intervention";
    private static final String KEY_SHIELD_COOLDOWN_MINS = "shield_cooldown_mins";
    private static final String KEY_SHIELD_MAX_PER_HOUR = "shield_max_per_hour";
    private static final String KEY_SHIELD_TONE_FILTER = "shield_tone_filter";
    private static final String KEY_SHIELD_SELECTED_MSG_ID = "shield_selected_msg_id";
    private static final String KEY_SHIELD_LAST_INTERVENTION = "shield_last_intervention";
    private static final String KEY_SHIELD_HOUR_WINDOW_START = "shield_hour_window_start";
    private static final String KEY_SHIELD_HOUR_COUNT = "shield_hour_count";
    private static final String KEY_SHIELD_SNOOZE_UNTIL = "shield_snooze_until";

    private static final String KEY_NOTIF_TASKS = "notif_tasks";
    private static final String KEY_NOTIF_POMODORO = "notif_pomodoro";
    private static final String KEY_NOTIF_REALITY = "notif_reality";
    private static final String KEY_NOTIF_SHIELD = "notif_shield";
    private static final String KEY_NOTIF_NOTES = "notif_notes";
    private static final String KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled";
    private static final String KEY_QUIET_START_MINS = "quiet_start_mins";
    private static final String KEY_QUIET_END_MINS = "quiet_end_mins";
    private static final String KEY_NOTIF_SOUND = "notif_sound";
    private static final String KEY_NOTIF_VIBRATE = "notif_vibrate";
    private static final String KEY_DEFAULT_TASK_REMINDER_MINS = "default_task_reminder_mins";
    private static final String KEY_REALITY_INTERVAL_MINS = "reality_interval_mins";

    private static final String KEY_LAST_HABIT_RESET_ISO = "last_habit_reset_iso";
    private static final String KEY_STUDY_DEFAULT_TIME_MINS = "study_default_time_mins";

    public static class DashboardWidgetConfig {
        public String id;
        public String label;
        public boolean visible;
        public boolean expanded;
        public boolean pinned;

        public DashboardWidgetConfig() {}

        public DashboardWidgetConfig(String id, String label, boolean visible, boolean expanded, boolean pinned) {
            this.id = id;
            this.label = label;
            this.visible = visible;
            this.expanded = expanded;
            this.pinned = pinned;
        }
    }

    private static volatile PrefsManager instance;
    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    private PrefsManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static PrefsManager getInstance(Context context) {
        if (instance == null) {
            synchronized (PrefsManager.class) {
                if (instance == null) {
                    instance = new PrefsManager(context);
                }
            }
        }
        return instance;
    }

    // --- Theme & Appearance ---
    public String getThemeMode() { return prefs.getString(KEY_THEME_MODE, THEME_SYSTEM); }
    public void setThemeMode(String mode) { prefs.edit().putString(KEY_THEME_MODE, mode).apply(); }

    public String getAccentColor() { return prefs.getString(KEY_ACCENT_COLOR, ACCENT_TEAL); }
    public void setAccentColor(String accent) { prefs.edit().putString(KEY_ACCENT_COLOR, accent).apply(); }

    public String getFontScale() { return prefs.getString(KEY_FONT_SCALE, FONT_NORMAL); }
    public void setFontScale(String scale) { prefs.edit().putString(KEY_FONT_SCALE, scale).apply(); }

    public float getFontScaleMultiplier() {
        String s = getFontScale();
        if (FONT_SMALL.equals(s)) return 0.9f;
        if (FONT_LARGE.equals(s)) return 1.15f;
        return 1.0f;
    }

    public boolean isCompactDensity() { return prefs.getBoolean(KEY_COMPACT_DENSITY, false); }
    public void setCompactDensity(boolean compact) { prefs.edit().putBoolean(KEY_COMPACT_DENSITY, compact).apply(); }

    public String getTimezoneMode() { return prefs.getString(KEY_TIMEZONE_MODE, TZ_NEPAL); }
    public void setTimezoneMode(String mode) { prefs.edit().putString(KEY_TIMEZONE_MODE, mode).apply(); }

    // --- Dashboard & Identity ---
    public String getUserName() { return prefs.getString(KEY_USER_NAME, "Student"); }
    public void setUserName(String name) { prefs.edit().putString(KEY_USER_NAME, name == null ? "Student" : name.trim()).apply(); }

    public String getPinnedGoal() {
        return prefs.getString(KEY_PINNED_GOAL, "Stay consistent with my top priority today.");
    }
    public void setPinnedGoal(String goal) {
        prefs.edit().putString(KEY_PINNED_GOAL, goal == null ? "" : goal.trim()).apply();
    }

    public long getPinnedNoteId() { return prefs.getLong(KEY_PINNED_NOTE_ID, -1L); }
    public void setPinnedNoteId(long id) { prefs.edit().putLong(KEY_PINNED_NOTE_ID, id).apply(); }

    public List<DashboardWidgetConfig> getDashboardWidgets() {
        String json = prefs.getString(KEY_DASHBOARD_WIDGETS, null);
        if (json != null && !json.isEmpty()) {
            try {
                Type type = new TypeToken<List<DashboardWidgetConfig>>() {}.getType();
                List<DashboardWidgetConfig> list = gson.fromJson(json, type);
                if (list != null && !list.isEmpty()) {
                    return ensureAllDefaultWidgetsPresent(list);
                }
            } catch (Exception ignored) {}
        }
        return getDefaultDashboardWidgets();
    }

    public void saveDashboardWidgets(List<DashboardWidgetConfig> widgets) {
        prefs.edit().putString(KEY_DASHBOARD_WIDGETS, gson.toJson(widgets)).apply();
    }

    public void resetDashboardWidgets() {
        saveDashboardWidgets(getDefaultDashboardWidgets());
    }

    public List<DashboardWidgetConfig> getDefaultDashboardWidgets() {
        List<DashboardWidgetConfig> defaults = new ArrayList<>();
        defaults.add(new DashboardWidgetConfig(WIDGET_OVERVIEW, "Today's Overview", true, true, true));
        defaults.add(new DashboardWidgetConfig(WIDGET_QUICK_ACTIONS, "Quick Actions", true, true, false));
        defaults.add(new DashboardWidgetConfig(WIDGET_TASKS, "Priorities & Tasks", true, true, false));
        defaults.add(new DashboardWidgetConfig(WIDGET_POMODORO, "Time & Focus", true, true, false));
        defaults.add(new DashboardWidgetConfig(WIDGET_PERSONAL, "Personal Space", true, true, false));
        defaults.add(new DashboardWidgetConfig(WIDGET_EXPENSES, "Expense Snapshot", true, false, false));
        defaults.add(new DashboardWidgetConfig(WIDGET_SHIELD, "Focus Shield", true, false, false));
        return defaults;
    }

    private List<DashboardWidgetConfig> ensureAllDefaultWidgetsPresent(List<DashboardWidgetConfig> existing) {
        List<DashboardWidgetConfig> defaults = getDefaultDashboardWidgets();
        Set<String> seen = new HashSet<>();
        for (DashboardWidgetConfig w : existing) seen.add(w.id);
        for (DashboardWidgetConfig def : defaults) {
            if (!seen.contains(def.id)) existing.add(def);
        }
        return existing;
    }

    // --- Quotes ---
    public String getQuoteMode() { return prefs.getString(KEY_QUOTE_MODE, QUOTE_MODE_DAILY); }
    public void setQuoteMode(String mode) { prefs.edit().putString(KEY_QUOTE_MODE, mode).apply(); }

    public boolean isQuoteAutoRotate() { return prefs.getBoolean(KEY_QUOTE_AUTO_ROTATE, true); }
    public void setQuoteAutoRotate(boolean auto) { prefs.edit().putBoolean(KEY_QUOTE_AUTO_ROTATE, auto).apply(); }

    public long getSelectedQuoteId() { return prefs.getLong(KEY_SELECTED_QUOTE_ID, -1L); }
    public void setSelectedQuoteId(long id) { prefs.edit().putLong(KEY_SELECTED_QUOTE_ID, id).apply(); }

    public String getDailyQuoteDate() { return prefs.getString(KEY_DAILY_QUOTE_DATE, ""); }
    public long getDailyQuoteId() { return prefs.getLong(KEY_DAILY_QUOTE_ID, -1L); }
    public void setDailyQuote(String dateIso, long quoteId) {
        prefs.edit().putString(KEY_DAILY_QUOTE_DATE, dateIso).putLong(KEY_DAILY_QUOTE_ID, quoteId).apply();
    }

    // --- Pomodoro & Routines ---
    public int getPomodoroMins() { return prefs.getInt(KEY_POMODORO_MINS, 25); }
    public void setPomodoroMins(int mins) { prefs.edit().putInt(KEY_POMODORO_MINS, Math.max(1, mins)).apply(); }

    public int getShortBreakMins() { return prefs.getInt(KEY_SHORT_BREAK_MINS, 5); }
    public void setShortBreakMins(int mins) { prefs.edit().putInt(KEY_SHORT_BREAK_MINS, Math.max(1, mins)).apply(); }

    public int getLongBreakMins() { return prefs.getInt(KEY_LONG_BREAK_MINS, 15); }
    public void setLongBreakMins(int mins) { prefs.edit().putInt(KEY_LONG_BREAK_MINS, Math.max(1, mins)).apply(); }

    public int getLongBreakInterval() { return prefs.getInt(KEY_LONG_BREAK_INTERVAL, 4); }
    public void setLongBreakInterval(int count) { prefs.edit().putInt(KEY_LONG_BREAK_INTERVAL, Math.max(2, count)).apply(); }

    public boolean isPomodoroSoundEnabled() { return prefs.getBoolean(KEY_POMODORO_SOUND, true); }
    public void setPomodoroSoundEnabled(boolean enabled) { prefs.edit().putBoolean(KEY_POMODORO_SOUND, enabled).apply(); }

    public int getStudyDefaultTimeMins() { return prefs.getInt(KEY_STUDY_DEFAULT_TIME_MINS, 9 * 60); }
    public void setStudyDefaultTimeMins(int mins) { prefs.edit().putInt(KEY_STUDY_DEFAULT_TIME_MINS, mins).apply(); }

    // --- Expenses ---
    public String getCurrencyCode() { return prefs.getString(KEY_CURRENCY_CODE, "NPR"); }
    public void setCurrencyCode(String code) { prefs.edit().putString(KEY_CURRENCY_CODE, code).apply(); }

    public double getMonthlyBudget() { return Double.longBitsToDouble(prefs.getLong(KEY_MONTHLY_BUDGET, Double.doubleToRawLongBits(15000.0))); }
    public void setMonthlyBudget(double budget) { prefs.edit().putLong(KEY_MONTHLY_BUDGET, Double.doubleToRawLongBits(Math.max(0.0, budget))).apply(); }

    // --- Fate Wheel ---
    public long getActiveWheelId() { return prefs.getLong(KEY_ACTIVE_WHEEL_ID, 1L); }
    public void setActiveWheelId(long id) { prefs.edit().putLong(KEY_ACTIVE_WHEEL_ID, id).apply(); }

    public boolean isWheelVibrationEnabled() { return prefs.getBoolean(KEY_WHEEL_VIBRATION, true); }
    public void setWheelVibrationEnabled(boolean enabled) { prefs.edit().putBoolean(KEY_WHEEL_VIBRATION, enabled).apply(); }

    // --- Focus Shield ---
    public boolean isShieldEnabled() { return prefs.getBoolean(KEY_SHIELD_ENABLED, false); }
    public void setShieldEnabled(boolean enabled) { prefs.edit().putBoolean(KEY_SHIELD_ENABLED, enabled).apply(); }

    public Set<String> getMonitoredPackages() {
        return new HashSet<>(prefs.getStringSet(KEY_SHIELD_PACKAGES, new HashSet<>()));
    }
    public void setMonitoredPackages(Set<String> packages) {
        prefs.edit().putStringSet(KEY_SHIELD_PACKAGES, packages == null ? new HashSet<>() : new HashSet<>(packages)).apply();
    }

    public int getShieldThresholdMinutes() { return prefs.getInt(KEY_SHIELD_THRESHOLD_MINS, 15); }
    public void setShieldThresholdMinutes(int mins) { prefs.edit().putInt(KEY_SHIELD_THRESHOLD_MINS, Math.max(1, mins)).apply(); }

    public String getShieldInterventionType() { return prefs.getString(KEY_SHIELD_INTERVENTION, INTERVENTION_NOTIFICATION); }
    public void setShieldInterventionType(String type) { prefs.edit().putString(KEY_SHIELD_INTERVENTION, type).apply(); }

    public int getShieldCooldownMinutes() { return prefs.getInt(KEY_SHIELD_COOLDOWN_MINS, 15); }
    public void setShieldCooldownMinutes(int mins) { prefs.edit().putInt(KEY_SHIELD_COOLDOWN_MINS, Math.max(1, mins)).apply(); }

    public int getShieldMaxPerHour() { return prefs.getInt(KEY_SHIELD_MAX_PER_HOUR, 3); }
    public void setShieldMaxPerHour(int max) { prefs.edit().putInt(KEY_SHIELD_MAX_PER_HOUR, Math.max(1, max)).apply(); }

    public String getShieldToneFilter() { return prefs.getString(KEY_SHIELD_TONE_FILTER, "ALL"); }
    public void setShieldToneFilter(String tone) { prefs.edit().putString(KEY_SHIELD_TONE_FILTER, tone).apply(); }

    public long getShieldSelectedMessageId() { return prefs.getLong(KEY_SHIELD_SELECTED_MSG_ID, -1L); }
    public void setShieldSelectedMessageId(long id) { prefs.edit().putLong(KEY_SHIELD_SELECTED_MSG_ID, id).apply(); }

    public long getLastInterventionMillis() { return prefs.getLong(KEY_SHIELD_LAST_INTERVENTION, 0L); }
    public void recordIntervention(long nowMillis) {
        long windowStart = prefs.getLong(KEY_SHIELD_HOUR_WINDOW_START, 0L);
        int count = prefs.getInt(KEY_SHIELD_HOUR_COUNT, 0);
        if (nowMillis - windowStart > 3600_000L) {
            windowStart = nowMillis;
            count = 1;
        } else {
            count++;
        }
        prefs.edit()
                .putLong(KEY_SHIELD_LAST_INTERVENTION, nowMillis)
                .putLong(KEY_SHIELD_HOUR_WINDOW_START, windowStart)
                .putInt(KEY_SHIELD_HOUR_COUNT, count)
                .apply();
    }

    public boolean canTriggerInterventionNow(long nowMillis) {
        if (nowMillis < getShieldSnoozeUntil()) return false;
        long cooldownMs = getShieldCooldownMinutes() * 60_000L;
        if (nowMillis - getLastInterventionMillis() < cooldownMs) return false;
        long windowStart = prefs.getLong(KEY_SHIELD_HOUR_WINDOW_START, 0L);
        int count = prefs.getInt(KEY_SHIELD_HOUR_COUNT, 0);
        if (nowMillis - windowStart <= 3600_000L && count >= getShieldMaxPerHour()) {
            return false;
        }
        return true;
    }

    public long getShieldSnoozeUntil() { return prefs.getLong(KEY_SHIELD_SNOOZE_UNTIL, 0L); }
    public void setShieldSnoozeMinutes(int mins) {
        prefs.edit().putLong(KEY_SHIELD_SNOOZE_UNTIL, System.currentTimeMillis() + mins * 60_000L).apply();
    }

    // --- Notifications ---
    public boolean isNotifTasksEnabled() { return prefs.getBoolean(KEY_NOTIF_TASKS, true); }
    public void setNotifTasksEnabled(boolean v) { prefs.edit().putBoolean(KEY_NOTIF_TASKS, v).apply(); }

    public boolean isNotifPomodoroEnabled() { return prefs.getBoolean(KEY_NOTIF_POMODORO, true); }
    public void setNotifPomodoroEnabled(boolean v) { prefs.edit().putBoolean(KEY_NOTIF_POMODORO, v).apply(); }

    public boolean isNotifRealityEnabled() { return prefs.getBoolean(KEY_NOTIF_REALITY, true); }
    public void setNotifRealityEnabled(boolean v) { prefs.edit().putBoolean(KEY_NOTIF_REALITY, v).apply(); }

    public boolean isNotifShieldEnabled() { return prefs.getBoolean(KEY_NOTIF_SHIELD, true); }
    public void setNotifShieldEnabled(boolean v) { prefs.edit().putBoolean(KEY_NOTIF_SHIELD, v).apply(); }

    public boolean isNotifNotesEnabled() { return prefs.getBoolean(KEY_NOTIF_NOTES, true); }
    public void setNotifNotesEnabled(boolean v) { prefs.edit().putBoolean(KEY_NOTIF_NOTES, v).apply(); }

    public boolean isQuietHoursEnabled() { return prefs.getBoolean(KEY_QUIET_HOURS_ENABLED, false); }
    public void setQuietHoursEnabled(boolean v) { prefs.edit().putBoolean(KEY_QUIET_HOURS_ENABLED, v).apply(); }

    public int getQuietStartMinutes() { return prefs.getInt(KEY_QUIET_START_MINS, 22 * 60); }
    public void setQuietStartMinutes(int mins) { prefs.edit().putInt(KEY_QUIET_START_MINS, mins).apply(); }

    public int getQuietEndMinutes() { return prefs.getInt(KEY_QUIET_END_MINS, 7 * 60); }
    public void setQuietEndMinutes(int mins) { prefs.edit().putInt(KEY_QUIET_END_MINS, mins).apply(); }

    public boolean isNotifSoundEnabled() { return prefs.getBoolean(KEY_NOTIF_SOUND, true); }
    public void setNotifSoundEnabled(boolean v) { prefs.edit().putBoolean(KEY_NOTIF_SOUND, v).apply(); }

    public boolean isNotifVibrateEnabled() { return prefs.getBoolean(KEY_NOTIF_VIBRATE, true); }
    public void setNotifVibrateEnabled(boolean v) { prefs.edit().putBoolean(KEY_NOTIF_VIBRATE, v).apply(); }

    public int getDefaultTaskReminderMinutes() { return prefs.getInt(KEY_DEFAULT_TASK_REMINDER_MINS, 15); }
    public void setDefaultTaskReminderMinutes(int mins) { prefs.edit().putInt(KEY_DEFAULT_TASK_REMINDER_MINS, Math.max(0, mins)).apply(); }

    public int getRealityIntervalMinutes() { return prefs.getInt(KEY_REALITY_INTERVAL_MINS, 120); }
    public void setRealityIntervalMinutes(int mins) { prefs.edit().putInt(KEY_REALITY_INTERVAL_MINS, Math.max(15, mins)).apply(); }

    // --- Habit reset ---
    public String getLastHabitResetIso() { return prefs.getString(KEY_LAST_HABIT_RESET_ISO, ""); }
    public void setLastHabitResetIso(String iso) { prefs.edit().putString(KEY_LAST_HABIT_RESET_ISO, iso).apply(); }

    // --- Backup export/import of settings ---
    public Map<String, Object> exportAllPreferences() {
        Map<String, Object> map = new HashMap<>();
        map.put(KEY_THEME_MODE, getThemeMode());
        map.put(KEY_ACCENT_COLOR, getAccentColor());
        map.put(KEY_FONT_SCALE, getFontScale());
        map.put(KEY_COMPACT_DENSITY, isCompactDensity());
        map.put(KEY_TIMEZONE_MODE, getTimezoneMode());
        map.put(KEY_USER_NAME, getUserName());
        map.put(KEY_PINNED_GOAL, getPinnedGoal());
        map.put(KEY_PINNED_NOTE_ID, getPinnedNoteId());
        map.put(KEY_DASHBOARD_WIDGETS, getDashboardWidgets());
        map.put(KEY_QUOTE_MODE, getQuoteMode());
        map.put(KEY_QUOTE_AUTO_ROTATE, isQuoteAutoRotate());
        map.put(KEY_SELECTED_QUOTE_ID, getSelectedQuoteId());
        map.put(KEY_POMODORO_MINS, getPomodoroMins());
        map.put(KEY_SHORT_BREAK_MINS, getShortBreakMins());
        map.put(KEY_LONG_BREAK_MINS, getLongBreakMins());
        map.put(KEY_LONG_BREAK_INTERVAL, getLongBreakInterval());
        map.put(KEY_POMODORO_SOUND, isPomodoroSoundEnabled());
        map.put(KEY_CURRENCY_CODE, getCurrencyCode());
        map.put(KEY_MONTHLY_BUDGET, getMonthlyBudget());
        map.put(KEY_ACTIVE_WHEEL_ID, getActiveWheelId());
        map.put(KEY_WHEEL_VIBRATION, isWheelVibrationEnabled());
        map.put(KEY_SHIELD_ENABLED, isShieldEnabled());
        map.put(KEY_SHIELD_PACKAGES, new ArrayList<>(getMonitoredPackages()));
        map.put(KEY_SHIELD_THRESHOLD_MINS, getShieldThresholdMinutes());
        map.put(KEY_SHIELD_INTERVENTION, getShieldInterventionType());
        map.put(KEY_SHIELD_COOLDOWN_MINS, getShieldCooldownMinutes());
        map.put(KEY_SHIELD_MAX_PER_HOUR, getShieldMaxPerHour());
        map.put(KEY_SHIELD_TONE_FILTER, getShieldToneFilter());
        map.put(KEY_SHIELD_SELECTED_MSG_ID, getShieldSelectedMessageId());
        map.put(KEY_NOTIF_TASKS, isNotifTasksEnabled());
        map.put(KEY_NOTIF_POMODORO, isNotifPomodoroEnabled());
        map.put(KEY_NOTIF_REALITY, isNotifRealityEnabled());
        map.put(KEY_NOTIF_SHIELD, isNotifShieldEnabled());
        map.put(KEY_NOTIF_NOTES, isNotifNotesEnabled());
        map.put(KEY_QUIET_HOURS_ENABLED, isQuietHoursEnabled());
        map.put(KEY_QUIET_START_MINS, getQuietStartMinutes());
        map.put(KEY_QUIET_END_MINS, getQuietEndMinutes());
        map.put(KEY_NOTIF_SOUND, isNotifSoundEnabled());
        map.put(KEY_NOTIF_VIBRATE, isNotifVibrateEnabled());
        map.put(KEY_DEFAULT_TASK_REMINDER_MINS, getDefaultTaskReminderMinutes());
        map.put(KEY_REALITY_INTERVAL_MINS, getRealityIntervalMinutes());
        return map;
    }

    @SuppressWarnings("unchecked")
    public void importPreferences(Map<String, Object> map) {
        if (map == null) return;
        SharedPreferences.Editor ed = prefs.edit();
        if (map.get(KEY_THEME_MODE) instanceof String) ed.putString(KEY_THEME_MODE, (String) map.get(KEY_THEME_MODE));
        if (map.get(KEY_ACCENT_COLOR) instanceof String) ed.putString(KEY_ACCENT_COLOR, (String) map.get(KEY_ACCENT_COLOR));
        if (map.get(KEY_FONT_SCALE) instanceof String) ed.putString(KEY_FONT_SCALE, (String) map.get(KEY_FONT_SCALE));
        if (map.get(KEY_COMPACT_DENSITY) instanceof Boolean) ed.putBoolean(KEY_COMPACT_DENSITY, (Boolean) map.get(KEY_COMPACT_DENSITY));
        if (map.get(KEY_TIMEZONE_MODE) instanceof String) ed.putString(KEY_TIMEZONE_MODE, (String) map.get(KEY_TIMEZONE_MODE));
        if (map.get(KEY_USER_NAME) instanceof String) ed.putString(KEY_USER_NAME, (String) map.get(KEY_USER_NAME));
        if (map.get(KEY_PINNED_GOAL) instanceof String) ed.putString(KEY_PINNED_GOAL, (String) map.get(KEY_PINNED_GOAL));
        if (map.get(KEY_PINNED_NOTE_ID) instanceof Number) ed.putLong(KEY_PINNED_NOTE_ID, ((Number) map.get(KEY_PINNED_NOTE_ID)).longValue());
        if (map.get(KEY_DASHBOARD_WIDGETS) != null) ed.putString(KEY_DASHBOARD_WIDGETS, gson.toJson(map.get(KEY_DASHBOARD_WIDGETS)));
        if (map.get(KEY_QUOTE_MODE) instanceof String) ed.putString(KEY_QUOTE_MODE, (String) map.get(KEY_QUOTE_MODE));
        if (map.get(KEY_QUOTE_AUTO_ROTATE) instanceof Boolean) ed.putBoolean(KEY_QUOTE_AUTO_ROTATE, (Boolean) map.get(KEY_QUOTE_AUTO_ROTATE));
        if (map.get(KEY_SELECTED_QUOTE_ID) instanceof Number) ed.putLong(KEY_SELECTED_QUOTE_ID, ((Number) map.get(KEY_SELECTED_QUOTE_ID)).longValue());
        if (map.get(KEY_POMODORO_MINS) instanceof Number) ed.putInt(KEY_POMODORO_MINS, ((Number) map.get(KEY_POMODORO_MINS)).intValue());
        if (map.get(KEY_SHORT_BREAK_MINS) instanceof Number) ed.putInt(KEY_SHORT_BREAK_MINS, ((Number) map.get(KEY_SHORT_BREAK_MINS)).intValue());
        if (map.get(KEY_LONG_BREAK_MINS) instanceof Number) ed.putInt(KEY_LONG_BREAK_MINS, ((Number) map.get(KEY_LONG_BREAK_MINS)).intValue());
        if (map.get(KEY_LONG_BREAK_INTERVAL) instanceof Number) ed.putInt(KEY_LONG_BREAK_INTERVAL, ((Number) map.get(KEY_LONG_BREAK_INTERVAL)).intValue());
        if (map.get(KEY_POMODORO_SOUND) instanceof Boolean) ed.putBoolean(KEY_POMODORO_SOUND, (Boolean) map.get(KEY_POMODORO_SOUND));
        if (map.get(KEY_CURRENCY_CODE) instanceof String) ed.putString(KEY_CURRENCY_CODE, (String) map.get(KEY_CURRENCY_CODE));
        if (map.get(KEY_MONTHLY_BUDGET) instanceof Number) ed.putLong(KEY_MONTHLY_BUDGET, Double.doubleToRawLongBits(((Number) map.get(KEY_MONTHLY_BUDGET)).doubleValue()));
        if (map.get(KEY_ACTIVE_WHEEL_ID) instanceof Number) ed.putLong(KEY_ACTIVE_WHEEL_ID, ((Number) map.get(KEY_ACTIVE_WHEEL_ID)).longValue());
        if (map.get(KEY_WHEEL_VIBRATION) instanceof Boolean) ed.putBoolean(KEY_WHEEL_VIBRATION, (Boolean) map.get(KEY_WHEEL_VIBRATION));
        if (map.get(KEY_SHIELD_ENABLED) instanceof Boolean) ed.putBoolean(KEY_SHIELD_ENABLED, (Boolean) map.get(KEY_SHIELD_ENABLED));
        if (map.get(KEY_SHIELD_PACKAGES) instanceof List) ed.putStringSet(KEY_SHIELD_PACKAGES, new HashSet<>((List<String>) map.get(KEY_SHIELD_PACKAGES)));
        if (map.get(KEY_SHIELD_THRESHOLD_MINS) instanceof Number) ed.putInt(KEY_SHIELD_THRESHOLD_MINS, ((Number) map.get(KEY_SHIELD_THRESHOLD_MINS)).intValue());
        if (map.get(KEY_SHIELD_INTERVENTION) instanceof String) ed.putString(KEY_SHIELD_INTERVENTION, (String) map.get(KEY_SHIELD_INTERVENTION));
        if (map.get(KEY_SHIELD_COOLDOWN_MINS) instanceof Number) ed.putInt(KEY_SHIELD_COOLDOWN_MINS, ((Number) map.get(KEY_SHIELD_COOLDOWN_MINS)).intValue());
        if (map.get(KEY_SHIELD_MAX_PER_HOUR) instanceof Number) ed.putInt(KEY_SHIELD_MAX_PER_HOUR, ((Number) map.get(KEY_SHIELD_MAX_PER_HOUR)).intValue());
        if (map.get(KEY_SHIELD_TONE_FILTER) instanceof String) ed.putString(KEY_SHIELD_TONE_FILTER, (String) map.get(KEY_SHIELD_TONE_FILTER));
        if (map.get(KEY_SHIELD_SELECTED_MSG_ID) instanceof Number) ed.putLong(KEY_SHIELD_SELECTED_MSG_ID, ((Number) map.get(KEY_SHIELD_SELECTED_MSG_ID)).longValue());
        if (map.get(KEY_NOTIF_TASKS) instanceof Boolean) ed.putBoolean(KEY_NOTIF_TASKS, (Boolean) map.get(KEY_NOTIF_TASKS));
        if (map.get(KEY_NOTIF_POMODORO) instanceof Boolean) ed.putBoolean(KEY_NOTIF_POMODORO, (Boolean) map.get(KEY_NOTIF_POMODORO));
        if (map.get(KEY_NOTIF_REALITY) instanceof Boolean) ed.putBoolean(KEY_NOTIF_REALITY, (Boolean) map.get(KEY_NOTIF_REALITY));
        if (map.get(KEY_NOTIF_SHIELD) instanceof Boolean) ed.putBoolean(KEY_NOTIF_SHIELD, (Boolean) map.get(KEY_NOTIF_SHIELD));
        if (map.get(KEY_NOTIF_NOTES) instanceof Boolean) ed.putBoolean(KEY_NOTIF_NOTES, (Boolean) map.get(KEY_NOTIF_NOTES));
        if (map.get(KEY_QUIET_HOURS_ENABLED) instanceof Boolean) ed.putBoolean(KEY_QUIET_HOURS_ENABLED, (Boolean) map.get(KEY_QUIET_HOURS_ENABLED));
        if (map.get(KEY_QUIET_START_MINS) instanceof Number) ed.putInt(KEY_QUIET_START_MINS, ((Number) map.get(KEY_QUIET_START_MINS)).intValue());
        if (map.get(KEY_QUIET_END_MINS) instanceof Number) ed.putInt(KEY_QUIET_END_MINS, ((Number) map.get(KEY_QUIET_END_MINS)).intValue());
        if (map.get(KEY_NOTIF_SOUND) instanceof Boolean) ed.putBoolean(KEY_NOTIF_SOUND, (Boolean) map.get(KEY_NOTIF_SOUND));
        if (map.get(KEY_NOTIF_VIBRATE) instanceof Boolean) ed.putBoolean(KEY_NOTIF_VIBRATE, (Boolean) map.get(KEY_NOTIF_VIBRATE));
        if (map.get(KEY_DEFAULT_TASK_REMINDER_MINS) instanceof Number) ed.putInt(KEY_DEFAULT_TASK_REMINDER_MINS, ((Number) map.get(KEY_DEFAULT_TASK_REMINDER_MINS)).intValue());
        if (map.get(KEY_REALITY_INTERVAL_MINS) instanceof Number) ed.putInt(KEY_REALITY_INTERVAL_MINS, ((Number) map.get(KEY_REALITY_INTERVAL_MINS)).intValue());
        ed.apply();
    }
}
