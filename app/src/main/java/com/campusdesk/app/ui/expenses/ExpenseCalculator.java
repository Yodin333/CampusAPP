package com.campusdesk.app.ui.expenses;

import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.util.DateUtils;

import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure calculation helper for outgoing expense statistics and reports.
 */
public final class ExpenseCalculator {

    public static class MonthSummary {
        public double monthTotal;
        public double previousMonthTotal;
        public double todayTotal;
        public double weekTotal;
        public double avgDaily;
        public String highestDayIso = "";
        public double highestDayAmount;
        public Map<String, Double> categoryTotals = new HashMap<>();
        public Map<Integer, Double> dailyTotals = new HashMap<>();
    }

    private ExpenseCalculator() {}

    public static MonthSummary compute(List<ExpenseEntity> expenses, String monthKey, ZoneId zone) {
        MonthSummary s = new MonthSummary();
        if (expenses == null) return s;

        String todayIso = DateUtils.todayIso(zone);
        String prevMonthKey = DateUtils.monthKeyOffset(monthKey, -1);
        Map<String, Double> daySums = new HashMap<>();

        for (ExpenseEntity e : expenses) {
            if (e == null || e.amount <= 0) continue;
            if (todayIso.equals(e.dateIso)) {
                s.todayTotal += e.amount;
            }
            if (DateUtils.isInCurrentWeek(e.dateIso, zone)) {
                s.weekTotal += e.amount;
            }
            String eMonth = DateUtils.monthKeyFromIsoDate(e.dateIso, zone);
            if (monthKey.equals(eMonth)) {
                s.monthTotal += e.amount;
                String cat = (e.category == null || e.category.isEmpty()) ? "Other" : e.category;
                s.categoryTotals.put(cat, s.categoryTotals.getOrDefault(cat, 0.0) + e.amount);

                if (e.dateIso != null && e.dateIso.length() >= 10) {
                    daySums.put(e.dateIso, daySums.getOrDefault(e.dateIso, 0.0) + e.amount);
                    try {
                        int day = Integer.parseInt(e.dateIso.substring(8, 10));
                        s.dailyTotals.put(day, s.dailyTotals.getOrDefault(day, 0.0) + e.amount);
                    } catch (Exception ignored) {}
                }
            } else if (prevMonthKey.equals(eMonth)) {
                s.previousMonthTotal += e.amount;
            }
        }

        int days = DateUtils.daysInMonth(monthKey);
        if (monthKey.equals(DateUtils.currentMonthKey(zone))) {
            days = Math.max(1, DateUtils.today(zone).getDayOfMonth());
        }
        s.avgDaily = s.monthTotal / Math.max(1, days);

        for (Map.Entry<String, Double> entry : daySums.entrySet()) {
            if (entry.getValue() > s.highestDayAmount) {
                s.highestDayAmount = entry.getValue();
                s.highestDayIso = entry.getKey();
            }
        }
        return s;
    }
}
