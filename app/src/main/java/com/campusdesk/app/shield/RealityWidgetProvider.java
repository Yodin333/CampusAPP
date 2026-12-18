package com.campusdesk.app.shield;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import com.campusdesk.app.R;
import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.ui.MainActivity;
import com.campusdesk.app.util.PrefsManager;

import java.util.List;
import java.util.Locale;

/**
 * Home Screen Reality Widget displaying pinned goal, reality message, and live incomplete tasks.
 */
public class RealityWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        PendingResult pr = goAsync();
        CampusDatabase.IO_EXECUTOR.execute(() -> {
            try {
                int pending = CampusDatabase.getInstance(context).campusDao().countIncompleteTasksSync();
                List<RealityMessageEntity> msgs = CampusDatabase.getInstance(context).campusDao().getAllRealityMessagesSync();
                String goal = PrefsManager.getInstance(context).getPinnedGoal();
                String msgText = msgs.isEmpty() ? "Stay intentional with your time today." : msgs.get(0).body;

                for (int appWidgetId : appWidgetIds) {
                    RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_reality);
                    views.setTextViewText(R.id.tv_widget_goal, goal);
                    views.setTextViewText(R.id.tv_widget_message, msgText);
                    views.setTextViewText(R.id.tv_widget_tasks,
                            String.format(Locale.ENGLISH, "%d pending StudyBoard tasks", pending));

                    Intent open = new Intent(context, MainActivity.class);
                    PendingIntent pi = PendingIntent.getActivity(context, appWidgetId, open,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    views.setOnClickPendingIntent(R.id.widget_root, pi);
                    appWidgetManager.updateAppWidget(appWidgetId, views);
                }
            } finally {
                pr.finish();
            }
        });
    }
}
