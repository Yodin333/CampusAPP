package com.campusdesk.app.ui.dashboard;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.campusdesk.app.R;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.util.PrefsManager.DashboardWidgetConfig;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Interactive Dashboard layout editor supporting drag-and-drop reordering,
 * show/hide toggles, pinning, compact/expanded mode, and restoring defaults.
 */
public final class DashboardCustomizeDialog {

    private DashboardCustomizeDialog() {}

    public static void show(Context context, Runnable onChanged) {
        PrefsManager prefs = PrefsManager.getInstance(context);
        List<DashboardWidgetConfig> workingList = new ArrayList<>();
        for (DashboardWidgetConfig c : prefs.getDashboardWidgets()) {
            workingList.add(new DashboardWidgetConfig(c.id, c.label, c.visible, c.expanded, c.pinned));
        }

        BottomSheetDialog sheet = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_customize_dashboard, null);
        RecyclerView rv = view.findViewById(R.id.rv_widget_configs);
        rv.setLayoutManager(new LinearLayoutManager(context));

        ConfigAdapter adapter = new ConfigAdapter(workingList);
        ItemTouchHelper touchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                Collections.swap(workingList, from, to);
                adapter.notifyItemMoved(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {}
        });
        touchHelper.attachToRecyclerView(rv);
        adapter.setTouchHelper(touchHelper);
        rv.setAdapter(adapter);

        view.findViewById(R.id.btn_reset_layout).setOnClickListener(v -> {
            workingList.clear();
            workingList.addAll(prefs.getDefaultDashboardWidgets());
            adapter.notifyDataSetChanged();
            prefs.saveDashboardWidgets(workingList);
            onChanged.run();
        });

        view.findViewById(R.id.btn_done_layout).setOnClickListener(v -> {
            // Sort pinned items to the top while preserving relative drag order
            List<DashboardWidgetConfig> ordered = new ArrayList<>();
            for (DashboardWidgetConfig w : workingList) if (w.pinned) ordered.add(w);
            for (DashboardWidgetConfig w : workingList) if (!w.pinned) ordered.add(w);
            prefs.saveDashboardWidgets(ordered);
            onChanged.run();
            sheet.dismiss();
        });

        sheet.setOnDismissListener(d -> {
            prefs.saveDashboardWidgets(workingList);
            onChanged.run();
        });

        sheet.setContentView(view);
        sheet.show();
    }

    private static class ConfigAdapter extends RecyclerView.Adapter<ConfigAdapter.Holder> {
        private final List<DashboardWidgetConfig> items;
        private ItemTouchHelper touchHelper;

        ConfigAdapter(List<DashboardWidgetConfig> items) {
            this.items = items;
        }

        void setTouchHelper(ItemTouchHelper touchHelper) {
            this.touchHelper = touchHelper;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_dashboard_widget_config, parent, false);
            return new Holder(v);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            DashboardWidgetConfig item = items.get(position);
            h.tvName.setText(item.label);

            h.swVisible.setOnCheckedChangeListener(null);
            h.swVisible.setChecked(item.visible);
            h.swVisible.setOnCheckedChangeListener((btn, isChecked) -> item.visible = isChecked);

            h.chipPin.setOnCheckedChangeListener(null);
            h.chipPin.setChecked(item.pinned);
            h.chipPin.setOnCheckedChangeListener((btn, isChecked) -> item.pinned = isChecked);

            h.chipExpanded.setOnCheckedChangeListener(null);
            h.chipExpanded.setChecked(item.expanded);
            h.chipExpanded.setOnCheckedChangeListener((btn, isChecked) -> item.expanded = isChecked);

            h.ivDrag.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && touchHelper != null) {
                    touchHelper.startDrag(h);
                }
                return false;
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class Holder extends RecyclerView.ViewHolder {
            final ImageView ivDrag;
            final TextView tvName;
            final Chip chipPin;
            final Chip chipExpanded;
            final MaterialSwitch swVisible;

            Holder(@NonNull View itemView) {
                super(itemView);
                ivDrag = itemView.findViewById(R.id.iv_drag_handle);
                tvName = itemView.findViewById(R.id.tv_widget_name);
                chipPin = itemView.findViewById(R.id.chip_widget_pin);
                chipExpanded = itemView.findViewById(R.id.chip_widget_expanded);
                swVisible = itemView.findViewById(R.id.switch_widget_visible);
            }
        }
    }
}
