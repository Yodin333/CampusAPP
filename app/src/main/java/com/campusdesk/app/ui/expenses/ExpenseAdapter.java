package com.campusdesk.app.ui.expenses;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.util.DateUtils;

import java.time.ZoneId;
import java.util.Objects;

public class ExpenseAdapter extends ListAdapter<ExpenseEntity, ExpenseAdapter.Holder> {

    public interface ExpenseListener {
        void onExpenseClick(ExpenseEntity expense);
        void onDeleteExpense(ExpenseEntity expense);
    }

    private final ExpenseListener listener;
    private String currencyCode;
    private ZoneId zone;

    public ExpenseAdapter(ExpenseListener listener, String currencyCode, ZoneId zone) {
        super(DIFF);
        this.listener = listener;
        this.currencyCode = currencyCode;
        this.zone = zone;
    }

    public void updateFormat(String currencyCode, ZoneId zone) {
        this.currencyCode = currencyCode;
        this.zone = zone;
    }

    public static int getCategoryColor(Context ctx, String category) {
        if ("Food".equals(category)) return ContextCompat.getColor(ctx, R.color.cat_food);
        if ("Transport".equals(category)) return ContextCompat.getColor(ctx, R.color.cat_transport);
        if ("Bills".equals(category)) return ContextCompat.getColor(ctx, R.color.cat_bills);
        if ("Books".equals(category)) return ContextCompat.getColor(ctx, R.color.cat_books);
        if ("Fun".equals(category)) return ContextCompat.getColor(ctx, R.color.cat_fun);
        if ("Health".equals(category)) return ContextCompat.getColor(ctx, R.color.cat_health);
        return ContextCompat.getColor(ctx, R.color.cat_other);
    }

    private static final DiffUtil.ItemCallback<ExpenseEntity> DIFF = new DiffUtil.ItemCallback<ExpenseEntity>() {
        @Override
        public boolean areItemsTheSame(@NonNull ExpenseEntity a, @NonNull ExpenseEntity b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull ExpenseEntity a, @NonNull ExpenseEntity b) {
            return Double.compare(a.amount, b.amount) == 0
                    && a.timeMinutes == b.timeMinutes
                    && Objects.equals(a.category, b.category)
                    && Objects.equals(a.description, b.description)
                    && Objects.equals(a.dateIso, b.dateIso);
        }
    };

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_expense, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        ExpenseEntity e = getItem(position);
        h.catDot.setBackgroundColor(getCategoryColor(h.itemView.getContext(), e.category));
        h.tvDesc.setText(e.description == null || e.description.trim().isEmpty() ? e.category : e.description);
        h.tvMeta.setText(e.category + " • " + DateUtils.formatDateDisplay(e.dateIso, zone)
                + " " + DateUtils.formatTimeMinutes(e.timeMinutes));
        h.tvAmount.setText(DateUtils.formatCurrency(e.amount, currencyCode));
        h.itemView.setOnClickListener(v -> listener.onExpenseClick(e));
        h.btnDelete.setOnClickListener(v -> listener.onDeleteExpense(e));
    }

    static class Holder extends RecyclerView.ViewHolder {
        final View catDot;
        final TextView tvDesc, tvMeta, tvAmount;
        final ImageButton btnDelete;

        Holder(@NonNull View itemView) {
            super(itemView);
            catDot = itemView.findViewById(R.id.view_exp_cat_dot);
            tvDesc = itemView.findViewById(R.id.tv_exp_desc);
            tvMeta = itemView.findViewById(R.id.tv_exp_meta);
            tvAmount = itemView.findViewById(R.id.tv_exp_amount);
            btnDelete = itemView.findViewById(R.id.btn_exp_delete);
        }
    }
}
