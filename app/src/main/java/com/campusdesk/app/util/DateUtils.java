package com.campusdesk.app.util;

import android.content.Context;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Timezone-aware date, time, recurrence, and formatting utilities.
 * Uses java.time (desugared for API 24+) with Asia/Kathmandu as default
 * while respecting device timezone when configured. Never hardcodes UTC offsets.
 */
public final class DateUtils {

    public static final String ZONE_NEPAL = "Asia/Kathmandu";
    public static final String RECURRENCE_NONE = "NONE";
    public static final String RECURRENCE_DAILY = "DAILY";
    public static final String RECURRENCE_WEEKDAYS = "WEEKDAYS";
    public static final String RECURRENCE_WEEKLY = "WEEKLY";

    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_DISPLAY =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_SHORT =
            DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);

    private DateUtils() {}

    public static ZoneId getEffectiveZone(Context context) {
        if (context == null) {
            return ZoneId.of(ZONE_NEPAL);
        }
        PrefsManager prefs = PrefsManager.getInstance(context);
        return getZoneForMode(prefs.getTimezoneMode());
    }

    public static ZoneId getZoneForMode(String mode) {
        if (PrefsManager.TZ_DEVICE.equals(mode)) {
            return ZoneId.systemDefault();
        }
        return ZoneId.of(ZONE_NEPAL);
    }

    public static LocalDate today(ZoneId zone) {
        return LocalDate.now(zone);
    }

    public static String todayIso(ZoneId zone) {
        return today(zone).toString();
    }

    public static int nowTimeMinutes(ZoneId zone) {
        LocalTime now = LocalTime.now(zone);
        return now.getHour() * 60 + now.getMinute();
    }

    public static String getGreeting(ZoneId zone) {
        int hour = LocalTime.now(zone).getHour();
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }

    public static String formatFullTodayHeader(ZoneId zone) {
        return today(zone).format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH));
    }

    public static String formatDateDisplay(String isoDate, ZoneId zone) {
        if (isoDate == null || isoDate.trim().isEmpty()) return "No date";
        try {
            LocalDate date = LocalDate.parse(isoDate);
            LocalDate today = today(zone);
            if (date.equals(today)) return "Today";
            if (date.equals(today.plusDays(1))) return "Tomorrow";
            if (date.equals(today.minusDays(1))) return "Yesterday";
            return date.format(DISPLAY_DATE);
        } catch (Exception e) {
            return isoDate;
        }
    }

    public static String formatShortDate(String isoDate) {
        if (isoDate == null || isoDate.trim().isEmpty()) return "";
        try {
            return LocalDate.parse(isoDate).format(SHORT_DATE);
        } catch (Exception e) {
            return isoDate;
        }
    }

    public static String formatTimeMinutes(int minutes) {
        if (minutes < 0) return "";
        int clamped = ((minutes % 1440) + 1440) % 1440;
        int h24 = clamped / 60;
        int m = clamped % 60;
        String amPm = h24 >= 12 ? "PM" : "AM";
        int h12 = h24 % 12;
        if (h12 == 0) h12 = 12;
        return String.format(Locale.ENGLISH, "%d:%02d %s", h12, m, amPm);
    }

    public static String formatTimeRange(int startMinutes, int endMinutes) {
        if (startMinutes < 0) return "";
        if (endMinutes > startMinutes) {
            return formatTimeMinutes(startMinutes) + " - " + formatTimeMinutes(endMinutes);
        }
        return formatTimeMinutes(startMinutes);
    }

    public static boolean isValidTimeRange(int startMinutes, int endMinutes) {
        if (startMinutes < 0 && endMinutes < 0) return true;
        if (startMinutes >= 0 && endMinutes < 0) return true;
        if (startMinutes < 0) return false;
        return endMinutes > startMinutes && startMinutes < 1440 && endMinutes <= 1440;
    }

    public static boolean isDueToday(String isoDate, ZoneId zone) {
        if (isoDate == null || isoDate.isEmpty()) return false;
        try {
            return LocalDate.parse(isoDate).equals(today(zone));
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isOverdue(String isoDate, int endTimeMinutes, boolean completed, ZoneId zone) {
        if (completed || isoDate == null || isoDate.isEmpty()) return false;
        try {
            LocalDate due = LocalDate.parse(isoDate);
            LocalDate today = today(zone);
            if (due.isBefore(today)) return true;
            if (due.equals(today) && endTimeMinutes >= 0) {
                return nowTimeMinutes(zone) > endTimeMinutes;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isWithinNextDays(String isoDate, int days, ZoneId zone) {
        if (isoDate == null || isoDate.isEmpty()) return false;
        try {
            LocalDate due = LocalDate.parse(isoDate);
            LocalDate today = today(zone);
            return !due.isBefore(today) && !due.isAfter(today.plusDays(days));
        } catch (Exception e) {
            return false;
        }
    }

    public static String nextRecurrenceDate(String currentIso, String rule, ZoneId zone) {
        LocalDate base;
        try {
            base = (currentIso != null && !currentIso.isEmpty()) ? LocalDate.parse(currentIso) : today(zone);
        } catch (Exception e) {
            base = today(zone);
        }
        LocalDate today = today(zone);
        if (base.isBefore(today)) {
            base = today;
        }
        if (RECURRENCE_WEEKLY.equals(rule)) {
            return base.plusWeeks(1).toString();
        }
        if (RECURRENCE_WEEKDAYS.equals(rule)) {
            LocalDate next = base.plusDays(1);
            while (next.getDayOfWeek().getValue() >= 6) {
                next = next.plusDays(1);
            }
            return next.toString();
        }
        if (RECURRENCE_DAILY.equals(rule)) {
            return base.plusDays(1).toString();
        }
        return currentIso;
    }

    public static String currentMonthKey(ZoneId zone) {
        return YearMonth.now(zone).toString(); // yyyy-MM
    }

    public static String monthKeyFromIsoDate(String isoDate, ZoneId zone) {
        if (isoDate != null && isoDate.length() >= 7) {
            return isoDate.substring(0, 7);
        }
        return currentMonthKey(zone);
    }

    public static String monthKeyOffset(String monthKey, int deltaMonths) {
        try {
            return YearMonth.parse(monthKey).plusMonths(deltaMonths).toString();
        } catch (Exception e) {
            return monthKey;
        }
    }

    public static String formatMonthDisplay(String monthKey) {
        try {
            return YearMonth.parse(monthKey).format(MONTH_DISPLAY);
        } catch (Exception e) {
            return monthKey;
        }
    }

    public static String formatMonthShort(String monthKey) {
        try {
            return YearMonth.parse(monthKey).format(MONTH_SHORT);
        } catch (Exception e) {
            return monthKey;
        }
    }

    public static List<String> lastNMonthKeys(String endMonthKey, int count) {
        List<String> keys = new ArrayList<>();
        YearMonth end;
        try {
            end = YearMonth.parse(endMonthKey);
        } catch (Exception e) {
            end = YearMonth.now();
        }
        for (int i = count - 1; i >= 0; i--) {
            keys.add(end.minusMonths(i).toString());
        }
        return keys;
    }

    public static boolean isInCurrentWeek(String isoDate, ZoneId zone) {
        if (isoDate == null || isoDate.isEmpty()) return false;
        try {
            LocalDate date = LocalDate.parse(isoDate);
            LocalDate today = today(zone);
            LocalDate weekStart = today.minusDays(today.getDayOfWeek().getValue() - 1L);
            LocalDate weekEnd = weekStart.plusDays(6);
            return !date.isBefore(weekStart) && !date.isAfter(weekEnd);
        } catch (Exception e) {
            return false;
        }
    }

    public static int daysInMonth(String monthKey) {
        try {
            return YearMonth.parse(monthKey).lengthOfMonth();
        } catch (Exception e) {
            return 30;
        }
    }

    public static long toEpochMillis(String isoDate, int timeMinutes, ZoneId zone) {
        try {
            LocalDate date = LocalDate.parse(isoDate);
            int clamped = Math.max(0, Math.min(1439, timeMinutes));
            LocalTime time = LocalTime.of(clamped / 60, clamped % 60);
            return ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli();
        } catch (Exception e) {
            return System.currentTimeMillis();
        }
    }

    public static String formatMillisRelative(long millis, ZoneId zone) {
        if (millis <= 0) return "";
        ZonedDateTime zdt = Instant.ofEpochMilli(millis).atZone(zone);
        return zdt.format(DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.ENGLISH));
    }

    public static boolean isWithinQuietHours(int nowMinutes, int startMinutes, int endMinutes) {
        if (startMinutes == endMinutes) return false;
        if (startMinutes < endMinutes) {
            return nowMinutes >= startMinutes && nowMinutes < endMinutes;
        }
        // Overnight e.g. 22:00 (1320) -> 07:00 (420)
        return nowMinutes >= startMinutes || nowMinutes < endMinutes;
    }

    public static String formatCurrency(double amount, String currencyCode) {
        String code = (currencyCode == null || currencyCode.isEmpty()) ? "NPR" : currencyCode;
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.ENGLISH);
        if (nf instanceof DecimalFormat) {
            if (Math.abs(amount - Math.rint(amount)) < 0.005) {
                nf.setMaximumFractionDigits(0);
            } else {
                nf.setMinimumFractionDigits(2);
                nf.setMaximumFractionDigits(2);
            }
        }
        return code + " " + nf.format(amount);
    }

    public static String formatDurationMinutes(int totalMinutes) {
        if (totalMinutes < 60) return totalMinutes + "m";
        int h = totalMinutes / 60;
        int m = totalMinutes % 60;
        return m == 0 ? h + "h" : h + "h " + m + "m";
    }
}
