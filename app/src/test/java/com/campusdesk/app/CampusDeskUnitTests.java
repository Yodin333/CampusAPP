package com.campusdesk.app;

import static org.junit.Assert.*;

import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.data.entity.WheelItemEntity;
import com.campusdesk.app.ui.expenses.ExpenseCalculator;
import com.campusdesk.app.ui.notes.RichTextHelper;
import com.campusdesk.app.ui.views.WheelView;
import com.campusdesk.app.util.BackupManager;
import com.campusdesk.app.util.DateUtils;

import org.junit.Test;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CampusDeskUnitTests {

    private static final ZoneId NEPAL = ZoneId.of("Asia/Kathmandu");

    @Test
    public void dateUtils_timeRangeValidation() {
        assertTrue(DateUtils.isValidTimeRange(-1, -1));
        assertTrue(DateUtils.isValidTimeRange(540, -1));
        assertTrue(DateUtils.isValidTimeRange(540, 600));
        assertFalse(DateUtils.isValidTimeRange(600, 540));
        assertFalse(DateUtils.isValidTimeRange(600, 600));
        assertFalse(DateUtils.isValidTimeRange(-1, 600));
    }

    @Test
    public void dateUtils_quietHoursOvernightAndDaytime() {
        // Overnight 22:00 (1320) -> 07:00 (420)
        assertTrue(DateUtils.isWithinQuietHours(1380, 1320, 420)); // 23:00
        assertTrue(DateUtils.isWithinQuietHours(120, 1320, 420));  // 02:00
        assertFalse(DateUtils.isWithinQuietHours(600, 1320, 420)); // 10:00
        // Daytime 13:00 (780) -> 15:00 (900)
        assertTrue(DateUtils.isWithinQuietHours(800, 780, 900));
        assertFalse(DateUtils.isWithinQuietHours(700, 780, 900));
    }

    @Test
    public void dateUtils_weekdayRecurrenceSkipsWeekend() {
        // 2030-01-04 is Friday -> next weekday is Monday 2030-01-07
        String next = DateUtils.nextRecurrenceDate("2030-01-04", DateUtils.RECURRENCE_WEEKDAYS, NEPAL);
        assertEquals("2030-01-07", next);
    }

    @Test
    public void dateUtils_currencyFormatting() {
        assertEquals("NPR 1,250", DateUtils.formatCurrency(1250.0, "NPR"));
        assertEquals("NPR 99.50", DateUtils.formatCurrency(99.5, "NPR"));
    }

    @Test
    public void wheelView_pointerAngleMatchesSegmentsMathematically() {
        List<WheelItemEntity> items = Arrays.asList(
                new WheelItemEntity(1, "A", "#0F766E", 1f, 0), // 0..90 deg
                new WheelItemEntity(1, "B", "#3B82F6", 1f, 1), // 90..180 deg
                new WheelItemEntity(1, "C", "#F97316", 2f, 2)  // 180..360 deg
        );
        // Pointer is at 270 deg. With rotation=0, localAngle=270 -> falls in C (180..360)
        assertEquals(2, WheelView.getSegmentIndexAtRotation(0f, items));
        // With rotation=225, localAngle=(270-225)=45 -> falls in A (0..90)
        assertEquals(0, WheelView.getSegmentIndexAtRotation(225f, items));
        // With rotation=135, localAngle=(270-135)=135 -> falls in B (90..180)
        assertEquals(1, WheelView.getSegmentIndexAtRotation(135f, items));
    }

    @Test
    public void expenseCalculator_computesMonthTotalsAndComparison() {
        List<ExpenseEntity> list = new ArrayList<>();
        ExpenseEntity e1 = new ExpenseEntity();
        e1.amount = 300;
        e1.category = "Food";
        e1.dateIso = "2026-12-05";
        list.add(e1);

        ExpenseEntity e2 = new ExpenseEntity();
        e2.amount = 700;
        e2.category = "Books";
        e2.dateIso = "2026-12-05";
        list.add(e2);

        ExpenseEntity e3 = new ExpenseEntity();
        e3.amount = 500;
        e3.category = "Transport";
        e3.dateIso = "2026-11-20";
        list.add(e3);

        ExpenseCalculator.MonthSummary summary = ExpenseCalculator.compute(list, "2026-12", NEPAL);
        assertEquals(1000.0, summary.monthTotal, 0.001);
        assertEquals(500.0, summary.previousMonthTotal, 0.001);
        assertEquals("2026-12-05", summary.highestDayIso);
        assertEquals(1000.0, summary.highestDayAmount, 0.001);
        assertEquals(300.0, summary.categoryTotals.get("Food"), 0.001);
        assertEquals(700.0, summary.categoryTotals.get("Books"), 0.001);
    }

    @Test
    public void backupManager_validatesAndRejectsMalformedPayloads() {
        String valid = "{\"app\":\"CampusDesk\",\"schemaVersion\":2,\"tasks\":[]}";
        BackupManager.BackupPayload payload = BackupManager.parseAndValidate(valid);
        assertEquals(2, payload.schemaVersion);

        try {
            BackupManager.parseAndValidate("{broken json");
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Malformed"));
        }

        try {
            BackupManager.parseAndValidate("{\"app\":\"OtherApp\",\"schemaVersion\":2,\"tasks\":[]}");
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("CampusDesk"));
        }

        try {
            BackupManager.parseAndValidate("{\"app\":\"CampusDesk\",\"schemaVersion\":99,\"tasks\":[]}");
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("version"));
        }
    }

    @Test
    public void richTextHelper_countsWordsAndChars() {
        assertEquals(0, RichTextHelper.countWords("   "));
        assertEquals(3, RichTextHelper.countWords("Study  notes\ntoday"));
        assertEquals(11, RichTextHelper.countChars("Hello World"));
    }
}
