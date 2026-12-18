package com.campusdesk.app.shield;

import android.app.AppOpsManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.campusdesk.app.R;
import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.ui.MainActivity;
import com.campusdesk.app.ui.RealityCheckActivity;
import com.campusdesk.app.util.PrefsManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Battery-conscious Focus Shield foreground service.
 * Polls foreground app via UsageStatsManager only when enabled and Usage Access is granted.
 * Triggers normal notifications by default, or optional heads-up / Reality screen / overlay
 * while strictly enforcing threshold, cooldown, hourly cap, and quiet hours.
 */
public class DoomscrollShieldService extends Service {

    private static final long POLL_INTERVAL_MS = 10_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PrefsManager prefs;

    private String currentWatchedPkg = "";
    private long currentSessionStartMs = 0L;
    private View overlayView;
    private WindowManager windowManager;

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!prefs.isShieldEnabled() || !hasUsageStatsPermission(DoomscrollShieldService.this)) {
                stopSelf();
                return;
            }
            checkForegroundApp();
            handler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    public static boolean hasUsageStatsPermission(Context context) {
        AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) return false;
        int mode;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.getPackageName());
        } else {
            mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.getPackageName());
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    public static void startIfPermitted(Context context) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        if (!prefs.isShieldEnabled() || !hasUsageStatsPermission(context)) {
            stop(context);
            return;
        }
        Intent intent = new Intent(context, DoomscrollShieldService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, DoomscrollShieldService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = PrefsManager.getInstance(this);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        NotificationHelper.ensureChannels(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!prefs.isShieldEnabled() || !hasUsageStatsPermission(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Notification notif = buildForegroundNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NotificationHelper.NOTIF_SHIELD_SERVICE_ID, notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NotificationHelper.NOTIF_SHIELD_SERVICE_ID, notif);
        }
        handler.removeCallbacks(pollRunnable);
        handler.post(pollRunnable);
        return START_STICKY;
    }

    private Notification buildForegroundNotification() {
        Intent openIntent = new Intent(this, MainActivity.class)
                .putExtra(NotificationHelper.EXTRA_NAV_TARGET, "SETTINGS");
        PendingIntent pi = PendingIntent.getActivity(this, 1001, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        int count = prefs.getMonitoredPackages().size();
        return new NotificationCompat.Builder(this, NotificationHelper.CHANNEL_SHIELD)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle("Focus Shield Active")
                .setContentText("Watching " + count + " app(s) • Threshold " + prefs.getShieldThresholdMinutes() + "m")
                .setOngoing(true)
                .setSilent(true)
                .setContentIntent(pi)
                .build();
    }

    private void checkForegroundApp() {
        Set<String> watched = prefs.getMonitoredPackages();
        if (watched.isEmpty()) {
            currentWatchedPkg = "";
            currentSessionStartMs = 0L;
            return;
        }

        String fg = queryCurrentForegroundPackage();
        if (fg == null || fg.isEmpty()) return;

        // Ignore CampusDesk itself
        if (getPackageName().equals(fg)) {
            currentWatchedPkg = "";
            currentSessionStartMs = 0L;
            return;
        }

        long now = System.currentTimeMillis();
        if (!watched.contains(fg)) {
            currentWatchedPkg = "";
            currentSessionStartMs = 0L;
            return;
        }

        if (!fg.equals(currentWatchedPkg)) {
            currentWatchedPkg = fg;
            currentSessionStartMs = now;
            return;
        }

        long elapsedMs = now - currentSessionStartMs;
        long thresholdMs = prefs.getShieldThresholdMinutes() * 60_000L;
        if (elapsedMs >= thresholdMs && !NotificationHelper.isBlockedByQuietHours(this)
                && prefs.canTriggerInterventionNow(now)) {
            prefs.recordIntervention(now);
            currentSessionStartMs = now; // reset window after triggering
            triggerIntervention(fg);
        }
    }

    @Nullable
    private String queryCurrentForegroundPackage() {
        try {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return null;
            long end = System.currentTimeMillis();
            long begin = end - 60_000L;
            UsageEvents events = usm.queryEvents(begin, end);
            if (events == null) return null;
            UsageEvents.Event event = new UsageEvents.Event();
            String latestPkg = null;
            long latestTime = 0L;
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                int type = event.getEventType();
                if ((type == UsageEvents.Event.ACTIVITY_RESUMED || type == UsageEvents.Event.MOVE_TO_FOREGROUND)
                        && event.getTimeStamp() >= latestTime) {
                    latestTime = event.getTimeStamp();
                    latestPkg = event.getPackageName();
                }
            }
            return latestPkg;
        } catch (Exception e) {
            return null;
        }
    }

    private void triggerIntervention(String packageName) {
        String appLabel = resolveAppLabel(packageName);
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            String message = pickRealityMessage();
            String type = prefs.getShieldInterventionType();
            handler.post(() -> {
                if (PrefsManager.INTERVENTION_OVERLAY.equals(type) && Settings.canDrawOverlays(this)) {
                    showDismissibleOverlay(appLabel, message);
                } else if (PrefsManager.INTERVENTION_REALITY_SCREEN.equals(type)) {
                    // Send heads-up notification AND attempt RealityCheckActivity (Android BAL may gate background starts)
                    NotificationHelper.showShieldInterventionNotification(this, appLabel, message, true);
                    try {
                        Intent rc = new Intent(this, RealityCheckActivity.class)
                                .putExtra(NotificationHelper.EXTRA_MESSAGE_BODY, message)
                                .putExtra(NotificationHelper.EXTRA_BLOCKED_PKG, appLabel)
                                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(rc);
                    } catch (Exception ignored) {}
                } else if (PrefsManager.INTERVENTION_HEADS_UP.equals(type)) {
                    NotificationHelper.showShieldInterventionNotification(this, appLabel, message, true);
                } else {
                    // Normal interactive notification (default per specification)
                    NotificationHelper.showShieldInterventionNotification(this, appLabel, message, false);
                }
            });
        });
    }

    private String pickRealityMessage() {
        List<RealityMessageEntity> all = CampusDatabase.getInstance(this).campusDao().getAllRealityMessagesSync();
        long specificId = prefs.getShieldSelectedMessageId();
        String toneFilter = prefs.getShieldToneFilter();

        List<RealityMessageEntity> pool = new ArrayList<>();
        for (RealityMessageEntity m : all) {
            if (m.id == specificId && specificId > 0) return m.body;
            if (!m.useInFocusShield) continue;
            if (!"ALL".equals(toneFilter) && !toneFilter.equals(m.tone)) continue;
            pool.add(m);
        }
        if (pool.isEmpty()) pool.addAll(all);
        if (pool.isEmpty()) {
            return "Pause for a moment. You planned to work on something important today. Is continuing to scroll what you intended to do?";
        }
        return pool.get(new Random().nextInt(pool.size())).body;
    }

    private void showDismissibleOverlay(String appLabel, String message) {
        removeOverlay();
        try {
            overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_doomscroll_shield, null);
            TextView tvApp = overlayView.findViewById(R.id.tv_overlay_app);
            TextView tvMsg = overlayView.findViewById(R.id.tv_overlay_message);
            tvApp.setText("FOCUS SHIELD • " + appLabel);
            tvMsg.setText(message);

            overlayView.findViewById(R.id.btn_overlay_return_task).setOnClickListener(v -> {
                removeOverlay();
                startActivity(new Intent(this, MainActivity.class)
                        .putExtra(NotificationHelper.EXTRA_NAV_TARGET, "STUDY")
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            });
            overlayView.findViewById(R.id.btn_overlay_focus).setOnClickListener(v -> {
                removeOverlay();
                startActivity(new Intent(this, MainActivity.class)
                        .putExtra(NotificationHelper.EXTRA_NAV_TARGET, "DASHBOARD")
                        .putExtra(NotificationHelper.EXTRA_TRIGGER_POMODORO, true)
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            });
            overlayView.findViewById(R.id.btn_overlay_snooze).setOnClickListener(v -> {
                prefs.setShieldSnoozeMinutes(15);
                removeOverlay();
            });
            overlayView.findViewById(R.id.btn_overlay_dismiss).setOnClickListener(v -> removeOverlay());

            int layoutType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    layoutType,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
            );
            windowManager.addView(overlayView, params);
        } catch (Exception e) {
            removeOverlay();
            NotificationHelper.showShieldInterventionNotification(this, appLabel, message, true);
        }
    }

    private void removeOverlay() {
        if (overlayView != null && windowManager != null) {
            try {
                windowManager.removeView(overlayView);
            } catch (Exception ignored) {}
            overlayView = null;
        }
    }

    private String resolveAppLabel(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(pollRunnable);
        removeOverlay();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
