package com.campusdesk.app.ui.views;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;

import com.campusdesk.app.data.entity.WheelItemEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Interactive Fate Wheel with weighted segments, smooth deceleration, optional haptic ticks,
 * and guaranteed mathematical consistency between the top pointer and the selected winner.
 */
public class WheelView extends View {

    public interface OnSpinCompleteListener {
        void onSpinComplete(WheelItemEntity selectedItem, int index);
    }

    private static final float POINTER_ANGLE_DEG = 270f; // 12 o'clock in Canvas coordinates

    private final List<WheelItemEntity> items = new ArrayList<>();
    private final Paint slicePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pointerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF wheelRect = new RectF();
    private final Path pointerPath = new Path();
    private final Random random = new Random();

    private float currentRotationDeg = 0f;
    private boolean isSpinning = false;
    private boolean vibrationEnabled = true;
    private int lastTickIndex = -1;
    private ValueAnimator animator;

    public WheelView(Context context) {
        super(context);
        init();
    }

    public WheelView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public WheelView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(dp(2f));

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(sp(12f));
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.RIGHT);

        pointerPaint.setColor(0xFF0F172A);
        pointerPaint.setStyle(Paint.Style.FILL);

        hubPaint.setColor(Color.WHITE);
        hubPaint.setStyle(Paint.Style.FILL);
    }

    public void setItems(List<WheelItemEntity> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        invalidate();
    }

    public void setVibrationEnabled(boolean enabled) {
        this.vibrationEnabled = enabled;
    }

    public boolean isSpinning() {
        return isSpinning;
    }

    public void spin(OnSpinCompleteListener listener) {
        if (isSpinning || items.isEmpty()) return;
        isSpinning = true;
        lastTickIndex = getSegmentIndexAtRotation(currentRotationDeg, items);

        // Choose a random final spin offset between 5 and 8 full rotations + random angle
        float extraTurns = (5 + random.nextInt(3)) * 360f + random.nextFloat() * 360f;
        float start = currentRotationDeg;
        float target = start + extraTurns;

        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(start, target);
        animator.setDuration(3600L);
        animator.setInterpolator(new DecelerateInterpolator(2.6f));
        animator.addUpdateListener(anim -> {
            currentRotationDeg = (float) anim.getAnimatedValue();
            int idx = getSegmentIndexAtRotation(currentRotationDeg, items);
            if (idx != lastTickIndex) {
                lastTickIndex = idx;
                if (vibrationEnabled) performTickVibration();
            }
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                isSpinning = false;
                currentRotationDeg = ((currentRotationDeg % 360f) + 360f) % 360f;
                int winnerIdx = getSegmentIndexAtRotation(currentRotationDeg, items);
                if (winnerIdx >= 0 && winnerIdx < items.size() && listener != null) {
                    listener.onSpinComplete(items.get(winnerIdx), winnerIdx);
                }
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                isSpinning = false;
            }
        });
        animator.start();
    }

    /**
     * Pure mathematical mapping from final wheel rotation angle to the slice under the 12 o'clock pointer.
     * Guaranteed to match the rendered Canvas arc for any item weights.
     */
    public static int getSegmentIndexAtRotation(float rotationDeg, List<WheelItemEntity> items) {
        if (items == null || items.isEmpty()) return -1;
        float totalWeight = 0f;
        for (WheelItemEntity item : items) {
            totalWeight += Math.max(0.1f, item.weight);
        }
        float normalizedRot = ((rotationDeg % 360f) + 360f) % 360f;
        float pointerLocalAngle = ((POINTER_ANGLE_DEG - normalizedRot) % 360f + 360f) % 360f;

        float startAngle = 0f;
        for (int i = 0; i < items.size(); i++) {
            float sweep = 360f * Math.max(0.1f, items.get(i).weight) / totalWeight;
            float endAngle = startAngle + sweep;
            if (pointerLocalAngle >= startAngle && pointerLocalAngle < endAngle) {
                return i;
            }
            startAngle = endAngle;
        }
        return items.size() - 1;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float size = Math.min(w, h) - dp(28f);
        if (size <= 0) return;
        float cx = w / 2f;
        float cy = h / 2f + dp(6f);
        float radius = size / 2f;
        wheelRect.set(cx - radius, cy - radius, cx + radius, cy + radius);

        if (items.isEmpty()) {
            slicePaint.setColor(0xFF94A3B8);
            canvas.drawCircle(cx, cy, radius, slicePaint);
            return;
        }

        float totalWeight = 0f;
        for (WheelItemEntity item : items) {
            totalWeight += Math.max(0.1f, item.weight);
        }

        float startAngle = ((currentRotationDeg % 360f) + 360f) % 360f;
        for (int i = 0; i < items.size(); i++) {
            WheelItemEntity item = items.get(i);
            float sweep = 360f * Math.max(0.1f, item.weight) / totalWeight;
            int color = parseColorSafe(item.colorHex, i);
            slicePaint.setColor(color);
            canvas.drawArc(wheelRect, startAngle, sweep, true, slicePaint);
            canvas.drawArc(wheelRect, startAngle, sweep, true, strokePaint);

            // Draw label along the bisector of this slice
            float midAngle = startAngle + sweep / 2f;
            canvas.save();
            canvas.rotate(midAngle, cx, cy);
            String label = item.label == null ? "" : item.label;
            if (label.length() > 16) label = label.substring(0, 14) + "..";
            textPaint.setTextSize(sweep < 28f ? sp(10f) : sp(12f));
            canvas.drawText(label, cx + radius - dp(14f), cy + dp(4f), textPaint);
            canvas.restore();

            startAngle += sweep;
        }

        // Center hub
        canvas.drawCircle(cx, cy, dp(14f), hubPaint);
        canvas.drawCircle(cx, cy, dp(14f), pointerPaint);
        hubPaint.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, dp(10f), hubPaint);

        // Top 12 o'clock pointer triangle
        float tipY = cy - radius + dp(6f);
        float baseY = cy - radius - dp(14f);
        pointerPath.reset();
        pointerPath.moveTo(cx, tipY);
        pointerPath.lineTo(cx - dp(11f), baseY);
        pointerPath.lineTo(cx + dp(11f), baseY);
        pointerPath.close();
        canvas.drawPath(pointerPath, pointerPaint);
    }

    private int parseColorSafe(String hex, int idx) {
        int[] fallback = {0xFF0F766E, 0xFF3B82F6, 0xFFF97316, 0xFF10B981, 0xFF8B5CF6, 0xFFEC4899};
        try {
            if (hex != null && !hex.isEmpty()) return Color.parseColor(hex);
        } catch (Exception ignored) {}
        return fallback[idx % fallback.length];
    }

    private void performTickVibration() {
        try {
            Vibrator vibrator = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(12, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(12);
            }
        } catch (Exception ignored) {}
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }
}
