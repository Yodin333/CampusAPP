package com.campusdesk.app.ui.future;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.QuoteEntity;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Unified personal commitment space:
 * 1) MY REALITY MESSAGES (for Focus Shield & Reality Checks)
 * 2) FUTURE SELF (Letters, Long-term Goals, Commitments, Reflections)
 * 3) QUOTES (Offline personal collection with Dashboard rotation)
 */
public class FutureSelfFragment extends Fragment {

    private static final List<String> MSG_CATEGORIES = Arrays.asList(
            "Personal Goals", "Future Ambitions", "Consequences of Postponing",
            "Personal Commitments", "Encouragement", "Honest Self-Reflection"
    );
    private static final List<String> TONES = Arrays.asList(
            RealityMessageEntity.TONE_GENTLE, RealityMessageEntity.TONE_DIRECT, RealityMessageEntity.TONE_SERIOUS
    );
    private static final List<String> TRIGGERS = Arrays.asList(
            RealityMessageEntity.TRIGGER_ALL, RealityMessageEntity.TRIGGER_DOOMSCROLL,
            RealityMessageEntity.TRIGGER_REALITY_CHECK, RealityMessageEntity.TRIGGER_FUTURE_SELF
    );
    private static final List<String> FUTURE_KINDS = Arrays.asList(
            RealityMessageEntity.KIND_LETTER, RealityMessageEntity.KIND_GOAL,
            RealityMessageEntity.KIND_COMMITMENT, RealityMessageEntity.KIND_REFLECTION
    );

    private CampusViewModel viewModel;
    private PrefsManager prefs;
    private ChipGroup cgTabs;
    private View quoteControls;
    private TextView tvSubtitle;
    private RecyclerView rv;

    private List<RealityMessageEntity> allMessages = new ArrayList<>();
    private List<QuoteEntity> allQuotes = new ArrayList<>();
    private final RecordAdapter adapter = new RecordAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_future_self, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        prefs = PrefsManager.getInstance(requireContext());
        viewModel = new ViewModelProvider(requireActivity()).get(CampusViewModel.class);

        cgTabs = view.findViewById(R.id.cg_future_tabs);
        quoteControls = view.findViewById(R.id.card_quote_controls);
        tvSubtitle = view.findViewById(R.id.tv_future_subtitle);
        rv = view.findViewById(R.id.rv_future_records);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        MaterialSwitch swRotate = view.findViewById(R.id.switch_quote_auto_rotate);
        Spinner spQuoteMode = view.findViewById(R.id.spinner_quote_mode);
        swRotate.setChecked(prefs.isQuoteAutoRotate());
        swRotate.setOnCheckedChangeListener((b, c) -> prefs.setQuoteAutoRotate(c));

        List<String> modes = Arrays.asList(PrefsManager.QUOTE_MODE_DAILY, PrefsManager.QUOTE_MODE_RANDOM, PrefsManager.QUOTE_MODE_FIXED);
        spQuoteMode.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("Mode: Daily Quote", "Mode: Random Quote", "Mode: Pinned Specific Quote")));
        int mIdx = modes.indexOf(prefs.getQuoteMode());
        if (mIdx >= 0) spQuoteMode.setSelection(mIdx);
        spQuoteMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                prefs.setQuoteMode(modes.get(pos));
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        cgTabs.setOnCheckedStateChangeListener((g, ids) -> refreshList());
        view.findViewById(R.id.fab_add_future_record).setOnClickListener(v -> {
            if (cgTabs.getCheckedChipId() == R.id.chip_tab_quotes) {
                showQuoteDialog(null);
            } else {
                showRealityOrFutureDialog(null, cgTabs.getCheckedChipId() == R.id.chip_tab_future_self);
            }
        });

        viewModel.observeRealityMessages().observe(getViewLifecycleOwner(), list -> {
            allMessages = list != null ? list : new ArrayList<>();
            refreshList();
        });
        viewModel.observeQuotes().observe(getViewLifecycleOwner(), list -> {
            allQuotes = list != null ? list : new ArrayList<>();
            refreshList();
        });
    }

    private void refreshList() {
        int tab = cgTabs.getCheckedChipId();
        if (tab == R.id.chip_tab_quotes) {
            quoteControls.setVisibility(View.VISIBLE);
            tvSubtitle.setText("Offline personal quotes — tap star to favorite, or tap a quote to edit / pin to Dashboard.");
            adapter.setMode(2);
        } else if (tab == R.id.chip_tab_future_self) {
            quoteControls.setVisibility(View.GONE);
            tvSubtitle.setText("Letters to your future self, long-term goals, personal commitments, and reflections.");
            adapter.setMode(1);
        } else {
            quoteControls.setVisibility(View.GONE);
            tvSubtitle.setText("MY REALITY MESSAGES — shown during Focus Shield interventions & Reality Checks.");
            adapter.setMode(0);
        }
        adapter.notifyDataSetChanged();
    }

    private void showRealityOrFutureDialog(@Nullable RealityMessageEntity existing, boolean futureSelfDefault) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);

        EditText etTitle = new EditText(requireContext());
        etTitle.setHint("Title (e.g., Remember why you started)");
        EditText etBody = new EditText(requireContext());
        etBody.setHint("Write an honest, supportive message to yourself...");
        etBody.setMinLines(3);

        Spinner spCat = new Spinner(requireContext());
        spCat.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, MSG_CATEGORIES));
        Spinner spTone = new Spinner(requireContext());
        spTone.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, TONES));
        Spinner spTrigger = new Spinner(requireContext());
        spTrigger.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, TRIGGERS));
        Spinner spKind = new Spinner(requireContext());
        List<String> kinds = new ArrayList<>();
        kinds.add(RealityMessageEntity.KIND_REALITY_MSG);
        kinds.addAll(FUTURE_KINDS);
        spKind.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, kinds));

        MaterialSwitch swUseInShield = new MaterialSwitch(requireContext());
        swUseInShield.setText("Allow Focus Shield to show this message");
        swUseInShield.setChecked(existing == null || existing.useInFocusShield);

        if (existing != null) {
            etTitle.setText(existing.title);
            etBody.setText(existing.body);
            int cIdx = MSG_CATEGORIES.indexOf(existing.category);
            if (cIdx >= 0) spCat.setSelection(cIdx);
            int tIdx = TONES.indexOf(existing.tone);
            if (tIdx >= 0) spTone.setSelection(tIdx);
            int trIdx = TRIGGERS.indexOf(existing.triggerType);
            if (trIdx >= 0) spTrigger.setSelection(trIdx);
            int kIdx = kinds.indexOf(existing.recordKind);
            if (kIdx >= 0) spKind.setSelection(kIdx);
        } else if (futureSelfDefault) {
            spKind.setSelection(1);
            spTrigger.setSelection(TRIGGERS.indexOf(RealityMessageEntity.TRIGGER_FUTURE_SELF));
        }

        layout.addView(etTitle);
        layout.addView(etBody);
        layout.addView(spKind);
        layout.addView(spCat);
        layout.addView(spTone);
        layout.addView(spTrigger);
        layout.addView(swUseInShield);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? "New Personal Message" : "Edit Message")
                .setView(layout)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String body = etBody.getText().toString().trim();
                    if (body.isEmpty()) return;
                    RealityMessageEntity msg = existing != null ? existing : new RealityMessageEntity();
                    msg.title = etTitle.getText().toString().trim();
                    if (msg.title.isEmpty()) msg.title = "Personal Reminder";
                    msg.body = body;
                    msg.recordKind = kinds.get(spKind.getSelectedItemPosition());
                    msg.category = MSG_CATEGORIES.get(spCat.getSelectedItemPosition());
                    msg.tone = TONES.get(spTone.getSelectedItemPosition());
                    msg.triggerType = TRIGGERS.get(spTrigger.getSelectedItemPosition());
                    msg.useInFocusShield = swUseInShield.isChecked();
                    viewModel.getRepository().saveRealityMessage(msg);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showQuoteDialog(@Nullable QuoteEntity existing) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);

        EditText etText = new EditText(requireContext());
        etText.setHint("Quote text");
        etText.setMinLines(2);
        EditText etAuthor = new EditText(requireContext());
        etAuthor.setHint("Author (optional)");
        EditText etCat = new EditText(requireContext());
        etCat.setHint("Category (e.g., Focus, Study, Resilience)");

        if (existing != null) {
            etText.setText(existing.text);
            etAuthor.setText(existing.author);
            etCat.setText(existing.category);
        }
        layout.addView(etText);
        layout.addView(etAuthor);
        layout.addView(etCat);

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? "Add Personal Quote" : "Edit Quote")
                .setView(layout)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String text = etText.getText().toString().trim();
                    if (text.isEmpty()) return;
                    QuoteEntity q = existing != null ? existing : new QuoteEntity();
                    q.text = text;
                    q.author = etAuthor.getText().toString().trim();
                    q.category = etCat.getText().toString().trim();
                    if (q.category.isEmpty()) q.category = "Personal";
                    viewModel.getRepository().saveQuote(q);
                })
                .setNegativeButton(R.string.cancel, null);

        if (existing != null) {
            builder.setNeutralButton("Show on Dashboard", (d, w) -> {
                prefs.setQuoteMode(PrefsManager.QUOTE_MODE_FIXED);
                viewModel.getRepository().selectDefaultQuote(existing);
                Toast.makeText(requireContext(), "Selected for Dashboard!", Toast.LENGTH_SHORT).show();
            });
        }
        builder.show();
    }

    private class RecordAdapter extends RecyclerView.Adapter<RecordAdapter.Holder> {
        // 0 = Reality Messages, 1 = Future Self, 2 = Quotes
        private int mode = 0;

        void setMode(int mode) { this.mode = mode; }

        private List<RealityMessageEntity> filteredMessages() {
            List<RealityMessageEntity> list = new ArrayList<>();
            for (RealityMessageEntity m : allMessages) {
                boolean isFuture = !RealityMessageEntity.KIND_REALITY_MSG.equals(m.recordKind);
                if (mode == 1 && isFuture) list.add(m);
                else if (mode == 0 && !isFuture) list.add(m);
            }
            return list;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_future_record, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            int primary = ContextCompat.getColor(h.itemView.getContext(), R.color.md_theme_primary);
            int muted = ContextCompat.getColor(h.itemView.getContext(), R.color.md_theme_onSurfaceVariant);

            if (mode == 2) {
                QuoteEntity q = allQuotes.get(position);
                h.tvTitle.setText(q.author == null || q.author.isEmpty() ? "Personal Quote" : q.author);
                h.tvBody.setText("\"" + q.text + "\"");
                h.tvMeta.setText((q.category == null ? "Personal" : q.category)
                        + (q.id == prefs.getSelectedQuoteId() ? " • Selected on Dashboard" : ""));
                h.btnAction.setImageResource(R.drawable.ic_star);
                h.btnAction.setColorFilter(q.isFavorite ? primary : muted);
                h.btnAction.setOnClickListener(v -> {
                    q.isFavorite = !q.isFavorite;
                    viewModel.getRepository().saveQuote(q);
                });
                h.btnDelete.setOnClickListener(v -> viewModel.getRepository().deleteQuote(q));
                h.itemView.setOnClickListener(v -> showQuoteDialog(q));
            } else {
                RealityMessageEntity m = filteredMessages().get(position);
                h.tvTitle.setText(m.title);
                h.tvBody.setText(m.body);
                h.tvMeta.setText(m.recordKind + " • " + m.category + " • " + m.tone
                        + " • Trigger: " + m.triggerType
                        + (m.useInFocusShield ? " • Shield Active" : ""));
                h.btnAction.setImageResource(R.drawable.ic_pin);
                h.btnAction.setColorFilter(m.isPinned ? primary : muted);
                h.btnAction.setOnClickListener(v -> {
                    m.isPinned = !m.isPinned;
                    viewModel.getRepository().saveRealityMessage(m);
                });
                h.btnDelete.setOnClickListener(v -> viewModel.getRepository().deleteRealityMessage(m));
                h.itemView.setOnClickListener(v -> showRealityOrFutureDialog(m, mode == 1));
            }
        }

        @Override
        public int getItemCount() {
            return mode == 2 ? allQuotes.size() : filteredMessages().size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final TextView tvTitle, tvBody, tvMeta;
            final ImageButton btnAction, btnDelete;

            Holder(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tv_record_title);
                tvBody = itemView.findViewById(R.id.tv_record_body);
                tvMeta = itemView.findViewById(R.id.tv_record_meta);
                btnAction = itemView.findViewById(R.id.btn_record_action);
                btnDelete = itemView.findViewById(R.id.btn_record_delete);
            }
        }
    }
}
