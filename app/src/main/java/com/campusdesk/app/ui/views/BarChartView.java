package com.campusdesk.app.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Clean, lightweight Material 3 bar chart backed by real Room database totals.
 */
public class BarChartView extends View {

    public static class BarEntry {
        public final String label;
        public final double value;
        public final int color;

        public BarEntry(String label, double value, int color) {
            this.label = label;
            this.value = Math.max(0.0, value);
            this.color = color;
        }
    }

    private final List<BarEntry> entries = new ArrayList<>();
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();

    private int defaultBarColor;
    private boolean showValuesOnBars = true;

    public BarChartView(Context context) {
        super(context);
        init(context);
    }

    public BarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public BarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        defaultBarColor = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary, 0xFF0F766E);
        int textColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF64748B);
        int outlineColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline, 0xFFCBD5E1);

        labelPaint.setColor(textColor);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(sp(11f));

        valuePaint.setColor(textColor);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTextSize(sp(10f));

        gridPaint.setColor(outlineColor);
        gridPaint.setStrokeWidth(dp(1f));
        gridPaint.setAlpha(110);
    }

    public void setEntries(List<BarEntry> newEntries, boolean showValues) {
        entries.clear();
        if (newEntries != null) {
            entries.addAll(newEntries);
        }
        this.showValuesOnBars = showValues;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float padTop = dp(18f);
        float padBottom = dp(24f);
        float padSide = dp(8f);
        float chartHeight = Math.max(10f, h - padTop - padBottom);
        float baselineY = h - padBottom;

        canvas.drawLine(padSide, baselineY, w - padSide, baselineY, gridPaint);

        if (entries.isEmpty()) {
            labelPaint.setTextSize(sp(12f));
            canvas.drawText("No spending recorded yet", w / 2f, h / 2f, labelPaint);
            return;
        }

        double maxVal = 0.0;
        for (BarEntry e : entries) {
            if (e.value > maxVal) maxVal = e.value;
        }
        if (maxVal <= 0.0) maxVal = 1.0;

        int count = entries.size();
        float slotWidth = (w - 2f * padSide) / count;
        float barWidth = Math.min(dp(28f), slotWidth * 0.56f);
        float cornerRadius = Math.min(dp(6f), barWidth / 2f);

        for (int i = 0; i < count; i++) {
            BarEntry e = entries.get(i);
            float centerX = padSide + slotWidth * i + slotWidth / 2f;
            float ratio = (float) (e.value / maxVal);
            float barH = e.value <= 0 ? dp(3f) : Math.max(dp(6f), chartHeight * ratio);

            barRect.set(centerX - barWidth / 2f, baselineY - barH, centerX + barWidth / 2f, baselineY);
            barPaint.setColor(e.color != 0 ? e.color : defaultBarColor);
            if (e.value <= 0) barPaint.setAlpha(70);
            else barPaint.setAlpha(255);

            canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, barPaint);

            if (showValuesOnBars && e.value > 0 && count <= 12) {
                canvas.drawText(formatCompact(e.value), centerX, baselineY - barH - dp(4f), valuePaint);
            }
            if (count <= 12 || i % 3 == 0 || i == count - 1) {
                canvas.drawText(e.label, centerX, h - dp(6f), labelPaint);
            }
        }
    }

    private String formatCompact(double value) {
        if (value >= 100000) return String.format(Locale.ENGLISH, "%.0fk", value / 1000.0);
        if (value >= 1000) return String.format(Locale.ENGLISH, "%.1fk", value / 1000.0);
        return String.format(Locale.ENGLISH, "%.0f", value);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }
}
