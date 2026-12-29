package com.campusdesk.app.ui.wheel;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.WheelEntity;
import com.campusdesk.app.data.entity.WheelItemEntity;
import com.campusdesk.app.ui.views.WheelView;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Fully customizable Fate Wheel supporting multiple saved wheels, weighted options,
 * custom colors, drag reordering, vibration preference, and reset to defaults.
 */
public class FateWheelFragment extends Fragment {

    private static final List<String> PALETTE_NAMES = Arrays.asList(
            "Teal", "Blue", "Orange", "Emerald", "Violet", "Pink", "Crimson", "Amber"
    );
    private static final List<String> PALETTE_HEX = Arrays.asList(
            "#0F766E", "#3B82F6", "#F97316", "#10B981", "#8B5CF6", "#EC4899", "#DC2626", "#D97706"
    );

    private CampusViewModel viewModel;
    private PrefsManager prefs;
    private WheelView wheelView;
    private Spinner spWheels;
    private TextView tvResult;
    private OptionsAdapter adapter;

    private List<WheelEntity> allWheels = new ArrayList<>();
    private List<WheelItemEntity> allItems = new ArrayList<>();
    private final List<WheelItemEntity> activeItems = new ArrayList<>();
    private long activeWheelId = 1L;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_fate_wheel, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        prefs = PrefsManager.getInstance(requireContext());
        viewModel = new ViewModelProvider(requireActivity()).get(CampusViewModel.class);
        activeWheelId = prefs.getActiveWheelId();

        wheelView = view.findViewById(R.id.fate_wheel_view);
        spWheels = view.findViewById(R.id.spinner_wheels);
        tvResult = view.findViewById(R.id.tv_wheel_result);
        MaterialSwitch swVibrate = view.findViewById(R.id.switch_wheel_vibrate);
        RecyclerView rvOptions = view.findViewById(R.id.rv_wheel_options);

        swVibrate.setChecked(prefs.isWheelVibrationEnabled());
        wheelView.setVibrationEnabled(prefs.isWheelVibrationEnabled());
        swVibrate.setOnCheckedChangeListener((b, checked) -> {
            prefs.setWheelVibrationEnabled(checked);
            wheelView.setVibrationEnabled(checked);
        });

        adapter = new OptionsAdapter();
        rvOptions.setLayoutManager(new LinearLayoutManager(requireContext()));
        ItemTouchHelper touchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder target) {
                int from = vh.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                Collections.swap(activeItems, from, to);
                adapter.notifyItemMoved(from, to);
                wheelView.setItems(activeItems);
                viewModel.getRepository().saveWheelItemsOrder(activeItems);
                return true;
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {}
        });
        touchHelper.attachToRecyclerView(rvOptions);
        adapter.setTouchHelper(touchHelper);
        rvOptions.setAdapter(adapter);

        spWheels.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (pos >= 0 && pos < allWheels.size()) {
                    activeWheelId = allWheels.get(pos).id;
                    prefs.setActiveWheelId(activeWheelId);
                    refreshActiveWheelItems();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        view.findViewById(R.id.btn_spin_wheel).setOnClickListener(v -> {
            if (activeItems.size() < 2) {
                Toast.makeText(requireContext(), "Add at least 2 options to spin!", Toast.LENGTH_SHORT).show();
                return;
            }
            tvResult.setText("Spinning...");
            wheelView.spin((selected, index) -> {
                if (isAdded()) {
                    tvResult.setText("Selected: " + selected.label);
                }
            });
        });

        view.findViewById(R.id.btn_add_wheel_option).setOnClickListener(v -> showOptionDialog(null));
        view.findViewById(R.id.btn_wheel_manage).setOnClickListener(v -> showManageWheelsMenu());

        viewModel.observeWheels().observe(getViewLifecycleOwner(), list -> {
            allWheels = list != null ? list : new ArrayList<>();
            refreshWheelSpinner();
        });
        viewModel.observeWheelItems().observe(getViewLifecycleOwner(), list -> {
            allItems = list != null ? list : new ArrayList<>();
            refreshActiveWheelItems();
        });
    }

    private void refreshWheelSpinner() {
        if (!isAdded() || allWheels.isEmpty()) return;
        List<String> names = new ArrayList<>();
        int selIdx = 0;
        for (int i = 0; i < allWheels.size(); i++) {
            WheelEntity w = allWheels.get(i);
            names.add(w.name);
            if (w.id == activeWheelId) selIdx = i;
        }
        activeWheelId = allWheels.get(selIdx).id;
        prefs.setActiveWheelId(activeWheelId);
        spWheels.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, names));
        spWheels.setSelection(selIdx);
        refreshActiveWheelItems();
    }

    private void refreshActiveWheelItems() {
        activeItems.clear();
        for (WheelItemEntity item : allItems) {
            if (item.wheelId == activeWheelId) activeItems.add(item);
        }
        wheelView.setItems(activeItems);
        adapter.notifyDataSetChanged();
    }

    private void showOptionDialog(@Nullable WheelItemEntity existing) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);

        EditText etLabel = new EditText(requireContext());
        etLabel.setHint("Option text (e.g., Solve 5 LeetCode problems)");
        if (existing != null) etLabel.setText(existing.label);

        EditText etWeight = new EditText(requireContext());
        etWeight.setHint("Weight / probability (default 1.0)");
        etWeight.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etWeight.setText(existing != null ? String.valueOf(existing.weight) : "1.0");

        Spinner spColor = new Spinner(requireContext());
        spColor.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, PALETTE_NAMES));
        if (existing != null) {
            int cIdx = PALETTE_HEX.indexOf(existing.colorHex);
            if (cIdx >= 0) spColor.setSelection(cIdx);
        } else {
            spColor.setSelection(activeItems.size() % PALETTE_HEX.size());
        }

        layout.addView(etLabel);
        layout.addView(etWeight);
        layout.addView(spColor);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? "Add Wheel Option" : "Edit Option")
                .setView(layout)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String label = etLabel.getText().toString().trim();
                    if (label.isEmpty()) return;
                    float weight = 1.0f;
                    try {
                        weight = Float.parseFloat(etWeight.getText().toString().trim());
                    } catch (Exception ignored) {}
                    if (weight <= 0f) weight = 1.0f;

                    String color = PALETTE_HEX.get(spColor.getSelectedItemPosition());
                    WheelItemEntity item = existing != null ? existing
                            : new WheelItemEntity(activeWheelId, label, color, weight, activeItems.size());
                    item.label = label;
                    item.weight = weight;
                    item.colorHex = color;
                    viewModel.getRepository().saveWheelItem(item);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showManageWheelsMenu() {
        String[] actions = {
                "Create New Wheel",
                "Rename Current Wheel",
                "Reset Current Wheel to Default",
                "Delete Current Wheel"
        };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Manage Fate Wheels")
                .setItems(actions, (d, which) -> {
                    if (which == 0) createNewWheel();
                    else if (which == 1) renameCurrentWheel();
                    else if (which == 2) viewModel.getRepository().resetWheelToDefaultItems(activeWheelId);
                    else if (which == 3) deleteCurrentWheel();
                })
                .show();
    }

    private void createNewWheel() {
        EditText et = new EditText(requireContext());
        et.setHint("Wheel Name (e.g., Weekend Tasks)");
        et.setPadding(48, 24, 48, 16);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("New Saved Wheel")
                .setView(et)
                .setPositiveButton("Create", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.isEmpty()) return;
                    WheelEntity wheel = new WheelEntity(name, false, System.currentTimeMillis());
                    viewModel.getRepository().saveWheel(wheel, newId -> {
                        activeWheelId = newId;
                        prefs.setActiveWheelId(newId);
                        viewModel.getRepository().saveWheelItem(new WheelItemEntity(newId, "Option 1", "#0F766E", 1f, 0));
                        viewModel.getRepository().saveWheelItem(new WheelItemEntity(newId, "Option 2", "#3B82F6", 1f, 1));
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void renameCurrentWheel() {
        WheelEntity current = findActiveWheel();
        if (current == null) return;
        EditText et = new EditText(requireContext());
        et.setText(current.name);
        et.setPadding(48, 24, 48, 16);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Rename Wheel")
                .setView(et)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (!name.isEmpty()) {
                        current.name = name;
                        viewModel.getRepository().saveWheel(current, null);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void deleteCurrentWheel() {
        if (allWheels.size() <= 1) {
            Toast.makeText(requireContext(), "Keep at least one wheel.", Toast.LENGTH_SHORT).show();
            return;
        }
        WheelEntity current = findActiveWheel();
        if (current != null) {
            viewModel.getRepository().deleteWheel(current);
        }
    }

    @Nullable
    private WheelEntity findActiveWheel() {
        for (WheelEntity w : allWheels) {
            if (w.id == activeWheelId) return w;
        }
        return null;
    }

    private class OptionsAdapter extends RecyclerView.Adapter<OptionsAdapter.Holder> {
        private ItemTouchHelper touchHelper;

        void setTouchHelper(ItemTouchHelper helper) { this.touchHelper = helper; }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_wheel_option, parent, false);
            return new Holder(v);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            WheelItemEntity item = activeItems.get(position);
            h.tvLabel.setText(item.label);
            h.tvWeight.setText(String.format(Locale.ENGLISH, "Weight: %.1f", item.weight)
                    + (item.taskId != -1L ? " • From Study Task" : ""));
            try {
                h.colorBox.setBackgroundColor(Color.parseColor(item.colorHex));
            } catch (Exception e) {
                h.colorBox.setBackgroundColor(0xFF0F766E);
            }
            h.btnEdit.setOnClickListener(v -> showOptionDialog(item));
            h.btnDelete.setOnClickListener(v -> viewModel.getRepository().deleteWheelItem(item));
            h.ivDrag.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN && touchHelper != null) {
                    touchHelper.startDrag(h);
                }
                return false;
            });
        }

        @Override
        public int getItemCount() {
            return activeItems.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final ImageView ivDrag;
            final View colorBox;
            final TextView tvLabel, tvWeight;
            final ImageButton btnEdit, btnDelete;

            Holder(@NonNull View itemView) {
                super(itemView);
                ivDrag = itemView.findViewById(R.id.iv_option_drag);
                colorBox = itemView.findViewById(R.id.view_option_color);
                tvLabel = itemView.findViewById(R.id.tv_option_label);
                tvWeight = itemView.findViewById(R.id.tv_option_weight);
                btnEdit = itemView.findViewById(R.id.btn_option_edit);
                btnDelete = itemView.findViewById(R.id.btn_option_delete);
            }
        }
    }
}
