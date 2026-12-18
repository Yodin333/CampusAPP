package com.campusdesk.app.ui.expenses;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.ui.common.CampusDialogs;
import com.campusdesk.app.ui.views.BarChartView;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Simple outgoing-only Expense Tracker with monthly navigation, daily & 6-month charts,
 * category breakdown, date/category/search filters, and CSV export.
 */
public class ExpensesFragment extends Fragment implements ExpenseAdapter.ExpenseListener {

    private CampusViewModel viewModel;
    private PrefsManager prefs;
    private ExpenseAdapter adapter;

    private TextView tvMonthLabel, tvMonthTotal, tvPrevCompare, tvStatsRow, tvCatBreakdown, tvEmpty;
    private LinearProgressIndicator progressBudget;
    private BarChartView barChart;
    private EditText etSearch;
    private Spinner spCatFilter;
    private MaterialButton btnDateFilter, btnChartToggle;

    private List<ExpenseEntity> allExpenses = new ArrayList<>();
    private String selectedMonthKey;
    private String selectedCategory = "All Categories";
    private String selectedDateFilter = "";
    private boolean showSixMonthChart = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_expenses, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        prefs = PrefsManager.getInstance(requireContext());
        viewModel = new ViewModelProvider(requireActivity()).get(CampusViewModel.class);
        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        selectedMonthKey = DateUtils.currentMonthKey(zone);

        tvMonthLabel = view.findViewById(R.id.tv_expense_month_label);
        tvMonthTotal = view.findViewById(R.id.tv_exp_month_total);
        tvPrevCompare = view.findViewById(R.id.tv_exp_prev_compare);
        tvStatsRow = view.findViewById(R.id.tv_exp_stats_row);
        tvCatBreakdown = view.findViewById(R.id.tv_exp_category_breakdown);
        tvEmpty = view.findViewById(R.id.tv_expense_empty);
        progressBudget = view.findViewById(R.id.progress_expense_budget);
        barChart = view.findViewById(R.id.expense_bar_chart);
        etSearch = view.findViewById(R.id.et_expense_search);
        spCatFilter = view.findViewById(R.id.spinner_exp_cat_filter);
        btnDateFilter = view.findViewById(R.id.btn_exp_date_filter);
        btnChartToggle = view.findViewById(R.id.btn_toggle_chart_mode);

        RecyclerView rv = view.findViewById(R.id.rv_expenses);
        adapter = new ExpenseAdapter(this, prefs.getCurrencyCode(), zone);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        List<String> catOptions = new ArrayList<>();
        catOptions.add("All Categories");
        catOptions.addAll(CampusDialogs.EXPENSE_CATEGORIES);
        spCatFilter.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, catOptions));

        spCatFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                selectedCategory = catOptions.get(pos);
                refreshUi();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refreshUi(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        view.findViewById(R.id.btn_prev_month).setOnClickListener(v -> {
            selectedMonthKey = DateUtils.monthKeyOffset(selectedMonthKey, -1);
            selectedDateFilter = "";
            btnDateFilter.setText("All Dates");
            refreshUi();
        });
        view.findViewById(R.id.btn_next_month).setOnClickListener(v -> {
            selectedMonthKey = DateUtils.monthKeyOffset(selectedMonthKey, 1);
            selectedDateFilter = "";
            btnDateFilter.setText("All Dates");
            refreshUi();
        });

        btnDateFilter.setOnClickListener(v -> {
            if (!selectedDateFilter.isEmpty()) {
                selectedDateFilter = "";
                btnDateFilter.setText("All Dates");
                refreshUi();
                return;
            }
            LocalDate base = DateUtils.today(DateUtils.getEffectiveZone(requireContext()));
            new DatePickerDialog(requireContext(), (dp, y, m, d) -> {
                LocalDate picked = LocalDate.of(y, m + 1, d);
                selectedDateFilter = picked.toString();
                selectedMonthKey = selectedDateFilter.substring(0, 7);
                btnDateFilter.setText(DateUtils.formatShortDate(selectedDateFilter));
                refreshUi();
            }, base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth()).show();
        });

        btnChartToggle.setOnClickListener(v -> {
            showSixMonthChart = !showSixMonthChart;
            btnChartToggle.setText(showSixMonthChart ? "Showing: 6-Month" : "Showing: Daily");
            refreshUi();
        });
        btnChartToggle.setText("Showing: Daily");

        view.findViewById(R.id.btn_export_csv).setOnClickListener(v -> exportCsv());
        view.findViewById(R.id.fab_add_expense).setOnClickListener(v ->
                CampusDialogs.showExpenseDialog(requireContext(), viewModel.getRepository(), null, null));

        viewModel.observeExpenses().observe(getViewLifecycleOwner(), list -> {
            allExpenses = list != null ? list : new ArrayList<>();
            refreshUi();
        });
    }

    private void refreshUi() {
        if (!isAdded()) return;
        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        String currency = prefs.getCurrencyCode();
        adapter.updateFormat(currency, zone);
        tvMonthLabel.setText(DateUtils.formatMonthDisplay(selectedMonthKey));

        ExpenseCalculator.MonthSummary summary = ExpenseCalculator.compute(allExpenses, selectedMonthKey, zone);
        tvMonthTotal.setText(DateUtils.formatCurrency(summary.monthTotal, currency));

        double budget = prefs.getMonthlyBudget();
        int pct = budget <= 0 ? 0 : (int) Math.min(100, Math.round(summary.monthTotal * 100.0 / budget));
        progressBudget.setProgressCompat(pct, true);

        if (summary.previousMonthTotal > 0) {
            double diffPct = ((summary.monthTotal - summary.previousMonthTotal) / summary.previousMonthTotal) * 100.0;
            String sign = diffPct >= 0 ? "+" : "";
            tvPrevCompare.setText(String.format(Locale.ENGLISH, "%s%.0f%% vs prev mo", sign, diffPct));
        } else {
            tvPrevCompare.setText("No prior mo data");
        }

        String highestInfo = summary.highestDayIso.isEmpty() ? "—"
                : DateUtils.formatShortDate(summary.highestDayIso) + " (" + DateUtils.formatCurrency(summary.highestDayAmount, currency) + ")";
        tvStatsRow.setText(String.format(Locale.ENGLISH,
                "Today: %s • Week: %s\nAvg/day: %s • Peak day: %s",
                DateUtils.formatCurrency(summary.todayTotal, currency),
                DateUtils.formatCurrency(summary.weekTotal, currency),
                DateUtils.formatCurrency(summary.avgDaily, currency),
                highestInfo));

        StringBuilder catSb = new StringBuilder();
        for (Map.Entry<String, Double> e : summary.categoryTotals.entrySet()) {
            if (catSb.length() > 0) catSb.append("  •  ");
            catSb.append(e.getKey()).append(": ").append(DateUtils.formatCurrency(e.getValue(), currency));
        }
        tvCatBreakdown.setText(catSb.length() == 0 ? "Category breakdown will appear here." : catSb.toString());

        renderChart(summary, zone);

        // Filtered transaction list
        String query = etSearch.getText() == null ? "" : etSearch.getText().toString().trim().toLowerCase(Locale.ENGLISH);
        List<ExpenseEntity> filtered = new ArrayList<>();
        for (ExpenseEntity e : allExpenses) {
            if (!selectedMonthKey.equals(DateUtils.monthKeyFromIsoDate(e.dateIso, zone))) continue;
            if (!"All Categories".equals(selectedCategory) && !selectedCategory.equals(e.category)) continue;
            if (!selectedDateFilter.isEmpty() && !selectedDateFilter.equals(e.dateIso)) continue;
            if (!query.isEmpty()) {
                String hay = ((e.description == null ? "" : e.description) + " "
                        + (e.category == null ? "" : e.category)).toLowerCase(Locale.ENGLISH);
                if (!hay.contains(query)) continue;
            }
            filtered.add(e);
        }
        adapter.submitList(filtered);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void renderChart(ExpenseCalculator.MonthSummary summary, ZoneId zone) {
        int primary = ContextCompat.getColor(requireContext(), R.color.md_theme_primary);
        List<BarChartView.BarEntry> entries = new ArrayList<>();
        if (showSixMonthChart) {
            List<String> months = DateUtils.lastNMonthKeys(selectedMonthKey, 6);
            for (String m : months) {
                double sum = 0.0;
                for (ExpenseEntity e : allExpenses) {
                    if (m.equals(DateUtils.monthKeyFromIsoDate(e.dateIso, zone))) sum += e.amount;
                }
                entries.add(new BarChartView.BarEntry(DateUtils.formatMonthShort(m), sum, primary));
            }
            barChart.setEntries(entries, true);
        } else {
            int days = DateUtils.daysInMonth(selectedMonthKey);
            for (int d = 1; d <= days; d++) {
                double val = summary.dailyTotals.getOrDefault(d, 0.0);
                entries.add(new BarChartView.BarEntry(String.valueOf(d), val, primary));
            }
            barChart.setEntries(entries, false);
        }
    }

    private void exportCsv() {
        try {
            File dir = new File(requireContext().getCacheDir(), "backups");
            if (!dir.exists()) dir.mkdirs();
            File csv = new File(dir, "campusdesk_expenses_" + selectedMonthKey + ".csv");
            StringBuilder sb = new StringBuilder("Date,Time,Category,Description,Amount,Currency\n");
            String currency = prefs.getCurrencyCode();
            for (ExpenseEntity e : allExpenses) {
                String desc = e.description == null ? "" : e.description.replace("\"", "\"\"");
                sb.append(e.dateIso).append(",")
                        .append(DateUtils.formatTimeMinutes(e.timeMinutes)).append(",")
                        .append(e.category).append(",\"")
                        .append(desc).append("\",")
                        .append(String.format(Locale.ENGLISH, "%.2f", e.amount)).append(",")
                        .append(currency).append("\n");
            }
            try (FileOutputStream fos = new FileOutputStream(csv)) {
                fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".fileprovider", csv);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/csv");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Export Expenses CSV"));
        } catch (Exception e) {
            Toast.makeText(requireContext(), "CSV export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onExpenseClick(ExpenseEntity expense) {
        CampusDialogs.showExpenseDialog(requireContext(), viewModel.getRepository(), expense, null);
    }

    @Override
    public void onDeleteExpense(ExpenseEntity expense) {
        viewModel.getRepository().deleteExpense(expense);
        View root = getView();
        if (root != null) {
            Snackbar.make(root, "Expense deleted", Snackbar.LENGTH_LONG)
                    .setAction(R.string.undo, v -> {
                        ExpenseEntity copy = new ExpenseEntity();
                        copy.amount = expense.amount;
                        copy.category = expense.category;
                        copy.description = expense.description;
                        copy.dateIso = expense.dateIso;
                        copy.timeMinutes = expense.timeMinutes;
                        copy.createdAt = expense.createdAt;
                        viewModel.getRepository().saveExpense(copy);
                    })
                    .show();
        }
    }
}
