package com.campusdesk.app.ui.study;

import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.util.DateUtils;

import java.time.ZoneId;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class TaskAdapter extends ListAdapter<TaskEntity, TaskAdapter.Holder> {

    public interface TaskActionListener {
        void onToggleComplete(TaskEntity task);
        void onTaskClick(TaskEntity task);
        void onDeleteTask(TaskEntity task);
        void onPushToWheel(TaskEntity task);
    }

    private final TaskActionListener listener;
    private final Set<Long> pushedTaskIds = new HashSet<>();
    private ZoneId zone;

    public TaskAdapter(TaskActionListener listener, ZoneId zone) {
        super(DIFF);
        this.listener = listener;
        this.zone = zone;
    }

    public void setZone(ZoneId zone) {
        this.zone = zone;
    }

    public void setPushedTaskIds(Set<Long> ids) {
        pushedTaskIds.clear();
        if (ids != null) pushedTaskIds.addAll(ids);
        notifyDataSetChanged();
    }

    private static final DiffUtil.ItemCallback<TaskEntity> DIFF = new DiffUtil.ItemCallback<TaskEntity>() {
        @Override
        public boolean areItemsTheSame(@NonNull TaskEntity a, @NonNull TaskEntity b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull TaskEntity a, @NonNull TaskEntity b) {
            return a.completed == b.completed
                    && a.priority == b.priority
                    && a.startTimeMinutes == b.startTimeMinutes
                    && a.endTimeMinutes == b.endTimeMinutes
                    && a.isDailyHabit == b.isDailyHabit
                    && a.reminderEnabled == b.reminderEnabled
                    && Objects.equals(a.title, b.title)
                    && Objects.equals(a.description, b.description)
                    && Objects.equals(a.subject, b.subject)
                    && Objects.equals(a.dueDateIso, b.dueDateIso)
                    && Objects.equals(a.recurrenceRule, b.recurrenceRule);
        }
    };

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        TaskEntity t = getItem(position);
        h.cb.setOnCheckedChangeListener(null);
        h.cb.setChecked(t.completed);
        h.cb.setOnCheckedChangeListener((buttonView, isChecked) -> listener.onToggleComplete(t));

        h.tvTitle.setText(t.title);
        if (t.completed) {
            h.tvTitle.setPaintFlags(h.tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            h.tvTitle.setAlpha(0.6f);
        } else {
            h.tvTitle.setPaintFlags(h.tvTitle.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            h.tvTitle.setAlpha(1.0f);
        }

        boolean overdue = DateUtils.isOverdue(t.dueDateIso, t.endTimeMinutes, t.completed, zone);
        StringBuilder meta = new StringBuilder();
        if (t.subject != null && !t.subject.isEmpty()) meta.append(t.subject);
        if (t.dueDateIso != null && !t.dueDateIso.isEmpty()) {
            if (meta.length() > 0) meta.append(" • ");
            meta.append(DateUtils.formatDateDisplay(t.dueDateIso, zone));
        }
        if (t.startTimeMinutes >= 0) {
            meta.append(" • ").append(DateUtils.formatTimeRange(t.startTimeMinutes, t.endTimeMinutes));
        }
        if (t.isDailyHabit) meta.append(" • Habit");
        else if (t.recurrenceRule != null && !DateUtils.RECURRENCE_NONE.equals(t.recurrenceRule)) {
            meta.append(" • ").append(t.recurrenceRule);
        }
        if (t.reminderEnabled) meta.append(" • Bell");
        if (overdue) meta.append(" • OVERDUE");

        h.tvMeta.setText(meta.toString());
        h.tvMeta.setTextColor(ContextCompat.getColor(h.itemView.getContext(),
                overdue ? R.color.status_danger : R.color.md_theme_onSurfaceVariant));

        if (t.description != null && !t.description.trim().isEmpty()) {
            h.tvDesc.setVisibility(View.VISIBLE);
            h.tvDesc.setText(t.description.trim());
        } else {
            h.tvDesc.setVisibility(View.GONE);
        }

        h.tvPriority.setText(t.priority == 2 ? "HIGH" : (t.priority == 1 ? "MED" : "LOW"));
        int pColor = ContextCompat.getColor(h.itemView.getContext(),
                t.priority == 2 ? R.color.priority_high : (t.priority == 1 ? R.color.priority_medium : R.color.priority_low));
        h.tvPriority.setTextColor(pColor);

        boolean pushed = pushedTaskIds.contains(t.id);
        h.btnWheel.setContentDescription(h.itemView.getContext().getString(
                pushed ? R.string.cd_remove_task_wheel : R.string.cd_push_task_wheel));
        h.btnWheel.setEnabled(!t.completed);
        h.btnWheel.setAlpha(t.completed ? 0.35f : 1.0f);
        h.btnWheel.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(
                h.itemView.getContext(),
                pushed ? R.color.md_theme_primary : R.color.md_theme_onSurfaceVariant)));
        h.btnWheel.setOnClickListener(v -> listener.onPushToWheel(t));

        h.itemView.setOnClickListener(v -> listener.onTaskClick(t));
        h.btnDelete.setOnClickListener(v -> listener.onDeleteTask(t));
    }

    static class Holder extends RecyclerView.ViewHolder {
        final CheckBox cb;
        final TextView tvTitle, tvMeta, tvDesc, tvPriority;
        final ImageButton btnWheel, btnDelete;

        Holder(@NonNull View itemView) {
            super(itemView);
            cb = itemView.findViewById(R.id.cb_task_done);
            tvTitle = itemView.findViewById(R.id.tv_task_title);
            tvMeta = itemView.findViewById(R.id.tv_task_meta);
            tvDesc = itemView.findViewById(R.id.tv_task_desc);
            tvPriority = itemView.findViewById(R.id.tv_task_priority_badge);
            btnWheel = itemView.findViewById(R.id.btn_task_wheel);
            btnDelete = itemView.findViewById(R.id.btn_task_delete);
        }
    }
}
