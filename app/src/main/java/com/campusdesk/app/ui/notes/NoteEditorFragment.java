package com.campusdesk.app.ui.notes;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.campusdesk.app.R;
import com.campusdesk.app.data.CampusDatabase;
import com.campusdesk.app.data.entity.FolderEntity;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.data.entity.NoteVersionEntity;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.data.entity.SubjectEntity;
import com.campusdesk.app.shield.NotificationHelper;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * Full-featured Rich Text Note Editor with HTML persistence, Undo/Redo, word/char count,
 * debounced autosave, reading mode, version history recovery, export (TXT/MD/PDF),
 * reminders, and CampusDesk cross-feature actions.
 */
public class NoteEditorFragment extends Fragment {

    private static final String ARG_NOTE_ID = "note_id";
    private static final String ARG_NOTE_TYPE = "note_type";
    private static final String ARG_FOLDER_ID = "folder_id";

    private static final List<String> NOTE_TYPES = Arrays.asList(
            NoteEntity.TYPE_QUICK, NoteEntity.TYPE_STUDY, NoteEntity.TYPE_JOURNAL,
            NoteEntity.TYPE_PROJECT, NoteEntity.TYPE_LECTURE, NoteEntity.TYPE_BOOK,
            NoteEntity.TYPE_CODE, NoteEntity.TYPE_LOG, NoteEntity.TYPE_CHECKLIST
    );

    private CampusViewModel viewModel;
    private NoteEntity currentNote;
    private long noteId = -1L;
    private String initialType = NoteEntity.TYPE_QUICK;
    private long initialFolderId = 0L;

    private EditText etTitle, etTags, etBody;
    private TextView tvSaveStatus, tvCounts, tvReadView;
    private Spinner spType, spFolder;
    private MaterialButton btnReadMode;
    private View toolbarScroll;

    private List<FolderEntity> folders = new ArrayList<>();
    private List<SubjectEntity> subjects = new ArrayList<>();
    private boolean isLoaded = false;
    private boolean isReadMode = false;
    private boolean suppressTextHistory = false;
    private int numberCounter = 1;

    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();
    private String lastSnapshotHtml = "";

    private final Handler autosaveHandler = new Handler(Looper.getMainLooper());
    private final Runnable autosaveRunnable = () -> saveCurrentNote(false);

    public static NoteEditorFragment newInstance(long noteId, String noteType, long folderId) {
        NoteEditorFragment f = new NoteEditorFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_NOTE_ID, noteId);
        b.putString(ARG_NOTE_TYPE, noteType);
        b.putLong(ARG_FOLDER_ID, folderId);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            noteId = getArguments().getLong(ARG_NOTE_ID, -1L);
            initialType = getArguments().getString(ARG_NOTE_TYPE, NoteEntity.TYPE_QUICK);
            initialFolderId = getArguments().getLong(ARG_FOLDER_ID, 0L);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_note_editor, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(CampusViewModel.class);

        etTitle = view.findViewById(R.id.et_note_title);
        etTags = view.findViewById(R.id.et_note_tags);
        etBody = view.findViewById(R.id.et_note_body);
        tvSaveStatus = view.findViewById(R.id.tv_note_save_status);
        tvCounts = view.findViewById(R.id.tv_note_counts);
        tvReadView = view.findViewById(R.id.tv_note_read_view);
        spType = view.findViewById(R.id.spinner_note_type);
        spFolder = view.findViewById(R.id.spinner_note_folder);
        btnReadMode = view.findViewById(R.id.btn_note_read_mode);
        toolbarScroll = view.findViewById(R.id.scroll_note_toolbar);

        spType.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, NOTE_TYPES));

        viewModel.observeFolders().observe(getViewLifecycleOwner(), list -> {
            folders = list != null ? list : new ArrayList<>();
            refreshFolderSpinner();
        });
        viewModel.observeSubjects().observe(getViewLifecycleOwner(), list ->
                subjects = list != null ? list : new ArrayList<>());

        setupListeners(view);
        loadOrInitNote();
    }

    private void loadOrInitNote() {
        if (noteId > 0) {
            CampusDatabase.IO_EXECUTOR.execute(() -> {
                NoteEntity found = CampusDatabase.getInstance(requireContext()).campusDao().getNoteByIdSync(noteId);
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> {
                        if (found != null) {
                            currentNote = found;
                            viewModel.getRepository().markNoteOpened(found);
                        } else {
                            createNewBlankNote();
                        }
                        bindNoteToUi();
                    });
                }
            });
        } else {
            createNewBlankNote();
            bindNoteToUi();
        }
    }

    private void createNewBlankNote() {
        currentNote = new NoteEntity();
        currentNote.title = "";
        currentNote.noteType = initialType != null ? initialType : NoteEntity.TYPE_QUICK;
        currentNote.folderId = initialFolderId;
        currentNote.contentHtml = RichTextHelper.getTemplateHtml(currentNote.noteType);
        currentNote.plainText = RichTextHelper.toPlainText(currentNote.contentHtml);
        currentNote.createdAt = System.currentTimeMillis();
        currentNote.updatedAt = currentNote.createdAt;
    }

    private void bindNoteToUi() {
        if (currentNote == null || !isAdded()) return;
        suppressTextHistory = true;
        etTitle.setText(currentNote.title);
        etTags.setText(currentNote.tagsCsv);
        etBody.setText(RichTextHelper.fromHtml(currentNote.contentHtml));
        int typeIdx = NOTE_TYPES.indexOf(currentNote.noteType);
        if (typeIdx >= 0) spType.setSelection(typeIdx);
        refreshFolderSpinner();

        lastSnapshotHtml = RichTextHelper.toHtml(etBody.getText());
        updateCounts();
        tvSaveStatus.setText(currentNote.id > 0 ? "Saved" : "New note");
        suppressTextHistory = false;
        isLoaded = true;
    }

    private void refreshFolderSpinner() {
        List<String> names = new ArrayList<>();
        names.add("No Folder");
        int sel = 0;
        for (int i = 0; i < folders.size(); i++) {
            FolderEntity f = folders.get(i);
            names.add(f.name);
            if (currentNote != null && currentNote.folderId == f.id) sel = i + 1;
        }
        spFolder.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, names));
        spFolder.setSelection(sel);
    }

    private void setupListeners(View root) {
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (!isLoaded || suppressTextHistory) return;
                String nowHtml = RichTextHelper.toHtml(etBody.getText());
                if (!nowHtml.equals(lastSnapshotHtml)) {
                    undoStack.push(lastSnapshotHtml);
                    if (undoStack.size() > 30) undoStack.removeLast();
                    redoStack.clear();
                    lastSnapshotHtml = nowHtml;
                }
                updateCounts();
                scheduleAutosave();
            }
        };
        etBody.addTextChangedListener(watcher);
        etTitle.addTextChangedListener(new SimpleSaveWatcher());
        etTags.addTextChangedListener(new SimpleSaveWatcher());

        spType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (!isLoaded || currentNote == null) return;
                currentNote.noteType = NOTE_TYPES.get(pos);
                scheduleAutosave();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        spFolder.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (!isLoaded || currentNote == null) return;
                currentNote.folderId = pos == 0 ? 0L : folders.get(pos - 1).id;
                scheduleAutosave();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        btnReadMode.setOnClickListener(v -> toggleReadingMode());
        root.findViewById(R.id.btn_note_more).setOnClickListener(this::showMoreMenu);

        // Rich text toolbar actions
        root.findViewById(R.id.tb_undo).setOnClickListener(v -> performUndo());
        root.findViewById(R.id.tb_redo).setOnClickListener(v -> performRedo());
        root.findViewById(R.id.tb_h1).setOnClickListener(v -> applyRangeAction(() ->
                RichTextHelper.applyHeading(etBody.getText(), selStart(), selEnd(), 1.35f)));
        root.findViewById(R.id.tb_bold).setOnClickListener(v -> applyRangeAction(() ->
                RichTextHelper.toggleBold(etBody.getText(), selStart(), selEnd())));
        root.findViewById(R.id.tb_italic).setOnClickListener(v -> applyRangeAction(() ->
                RichTextHelper.toggleItalic(etBody.getText(), selStart(), selEnd())));
        root.findViewById(R.id.tb_underline).setOnClickListener(v -> applyRangeAction(() ->
                RichTextHelper.toggleUnderline(etBody.getText(), selStart(), selEnd())));
        root.findViewById(R.id.tb_strike).setOnClickListener(v -> applyRangeAction(() ->
                RichTextHelper.toggleStrike(etBody.getText(), selStart(), selEnd())));
        root.findViewById(R.id.tb_highlight).setOnClickListener(v -> applyRangeAction(() ->
                RichTextHelper.toggleHighlight(etBody.getText(), selStart(), selEnd(),
                        ContextCompat.getColor(requireContext(), R.color.highlight_yellow))));
        root.findViewById(R.id.tb_code).setOnClickListener(v -> applyRangeAction(() ->
                RichTextHelper.applyCodeBlock(etBody.getText(), selStart(), selEnd())));
        root.findViewById(R.id.tb_bullet).setOnClickListener(v -> {
            RichTextHelper.insertLinePrefix(etBody.getText(), etBody.getSelectionStart(), "• ");
            scheduleAutosave();
        });
        root.findViewById(R.id.tb_numbered).setOnClickListener(v -> {
            RichTextHelper.insertLinePrefix(etBody.getText(), etBody.getSelectionStart(), (numberCounter++) + ". ");
            scheduleAutosave();
        });
        root.findViewById(R.id.tb_checklist).setOnClickListener(v -> {
            RichTextHelper.insertLinePrefix(etBody.getText(), etBody.getSelectionStart(), "☐ ");
            scheduleAutosave();
        });
        root.findViewById(R.id.tb_table).setOnClickListener(v -> {
            int pos = Math.max(0, etBody.getSelectionStart());
            etBody.getText().insert(pos, "\n| Column 1 | Column 2 |\n| --- | --- |\n| Value 1 | Value 2 |\n");
            scheduleAutosave();
        });
        root.findViewById(R.id.tb_link).setOnClickListener(v -> showInsertLinkDialog());
    }

    private void applyRangeAction(Runnable spanOp) {
        if (selStart() == selEnd()) {
            Toast.makeText(requireContext(), "Select text first to apply formatting.", Toast.LENGTH_SHORT).show();
            return;
        }
        spanOp.run();
        scheduleAutosave();
    }

    private int selStart() {
        return Math.max(0, Math.min(etBody.getSelectionStart(), etBody.getSelectionEnd()));
    }

    private int selEnd() {
        return Math.max(0, Math.max(etBody.getSelectionStart(), etBody.getSelectionEnd()));
    }

    private void performUndo() {
        if (undoStack.isEmpty()) return;
        suppressTextHistory = true;
        redoStack.push(RichTextHelper.toHtml(etBody.getText()));
        String prev = undoStack.pop();
        lastSnapshotHtml = prev;
        etBody.setText(RichTextHelper.fromHtml(prev));
        etBody.setSelection(etBody.getText().length());
        suppressTextHistory = false;
        updateCounts();
        scheduleAutosave();
    }

    private void performRedo() {
        if (redoStack.isEmpty()) return;
        suppressTextHistory = true;
        undoStack.push(RichTextHelper.toHtml(etBody.getText()));
        String next = redoStack.pop();
        lastSnapshotHtml = next;
        etBody.setText(RichTextHelper.fromHtml(next));
        etBody.setSelection(etBody.getText().length());
        suppressTextHistory = false;
        updateCounts();
        scheduleAutosave();
    }

    private void showInsertLinkDialog() {
        int s = selStart();
        int e = selEnd();
        EditText et = new EditText(requireContext());
        et.setHint("https://...");
        et.setPadding(48, 24, 48, 16);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Add Web Link")
                .setView(et)
                .setPositiveButton("Apply", (d, w) -> {
                    String url = et.getText().toString().trim();
                    if (url.isEmpty()) return;
                    if (s == e) {
                        etBody.getText().insert(s, url);
                        RichTextHelper.applyLink(etBody.getText(), s, s + url.length(), url);
                    } else {
                        RichTextHelper.applyLink(etBody.getText(), s, e, url);
                    }
                    scheduleAutosave();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void toggleReadingMode() {
        isReadMode = !isReadMode;
        if (isReadMode) {
            saveCurrentNote(true);
            tvReadView.setText(RichTextHelper.fromHtml(RichTextHelper.toHtml(etBody.getText())));
            tvReadView.setMovementMethod(LinkMovementMethod.getInstance());
            etBody.setVisibility(View.GONE);
            toolbarScroll.setVisibility(View.GONE);
            tvReadView.setVisibility(View.VISIBLE);
            btnReadMode.setText("Edit");
        } else {
            tvReadView.setVisibility(View.GONE);
            etBody.setVisibility(View.VISIBLE);
            toolbarScroll.setVisibility(View.VISIBLE);
            btnReadMode.setText("Read");
        }
    }

    private void showMoreMenu(View anchor) {
        saveCurrentNote(true);
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, "Pin to Dashboard");
        menu.getMenu().add(0, 2, 1, "Connect to Subject");
        menu.getMenu().add(0, 3, 2, "Set Note Reminder");
        menu.getMenu().add(0, 4, 3, "Turn into StudyBoard Task");
        menu.getMenu().add(0, 5, 4, "Save to Future Self Letters");
        menu.getMenu().add(0, 6, 5, "Version History & Recovery");
        menu.getMenu().add(0, 7, 6, "Export TXT");
        menu.getMenu().add(0, 8, 7, "Export Markdown (.md)");
        menu.getMenu().add(0, 9, 8, "Export PDF");
        menu.getMenu().add(0, 10, 9, currentNote.isArchived ? "Unarchive Note" : "Archive Note");
        menu.getMenu().add(0, 11, 10, "Move to Trash");

        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    if (currentNote.id > 0) {
                        PrefsManager.getInstance(requireContext()).setPinnedNoteId(currentNote.id);
                        currentNote.isPinned = true;
                        saveCurrentNote(false);
                        Toast.makeText(requireContext(), "Pinned to Dashboard", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                case 2:
                    pickSubjectForNote();
                    return true;
                case 3:
                    pickReminderForNote();
                    return true;
                case 4:
                    viewModel.getRepository().convertNoteToTask(currentNote, id ->
                            Toast.makeText(requireContext(), "Created StudyBoard task!", Toast.LENGTH_SHORT).show());
                    return true;
                case 5:
                    saveAsFutureSelfLetter();
                    return true;
                case 6:
                    showVersionHistoryDialog();
                    return true;
                case 7:
                    exportNote("TXT");
                    return true;
                case 8:
                    exportNote("MD");
                    return true;
                case 9:
                    exportNote("PDF");
                    return true;
                case 10:
                    currentNote.isArchived = !currentNote.isArchived;
                    saveCurrentNote(false);
                    Toast.makeText(requireContext(), currentNote.isArchived ? "Archived" : "Restored", Toast.LENGTH_SHORT).show();
                    return true;
                case 11:
                    viewModel.getRepository().trashNote(currentNote);
                    requireActivity().getOnBackPressedDispatcher().onBackPressed();
                    return true;
            }
            return false;
        });
        menu.show();
    }

    private void pickSubjectForNote() {
        List<String> names = new ArrayList<>();
        names.add("None");
        for (SubjectEntity s : subjects) names.add(s.name);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Connect Subject")
                .setItems(names.toArray(new String[0]), (d, w) -> {
                    currentNote.subjectName = w == 0 ? "" : names.get(w);
                    saveCurrentNote(false);
                    Toast.makeText(requireContext(), "Linked subject: " + names.get(w), Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void pickReminderForNote() {
        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        LocalDate today = DateUtils.today(zone);
        new DatePickerDialog(requireContext(), (dp, y, m, d) -> {
            Calendar cal = Calendar.getInstance();
            new TimePickerDialog(requireContext(), (tp, h, min) -> {
                String iso = LocalDate.of(y, m + 1, d).toString();
                currentNote.reminderAtMillis = DateUtils.toEpochMillis(iso, h * 60 + min, zone);
                saveCurrentNote(false);
                boolean ok = NotificationHelper.scheduleNoteReminder(requireContext(), currentNote);
                Toast.makeText(requireContext(),
                        ok ? "Note reminder scheduled" : "Choose a future time for reminder",
                        Toast.LENGTH_SHORT).show();
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show();
        }, today.getYear(), today.getMonthValue() - 1, today.getDayOfMonth()).show();
    }

    private void saveAsFutureSelfLetter() {
        RealityMessageEntity letter = new RealityMessageEntity();
        letter.title = currentNote.title == null || currentNote.title.isEmpty() ? "Letter from Notes" : currentNote.title;
        letter.body = currentNote.plainText == null ? "" : currentNote.plainText;
        letter.category = "Future Self";
        letter.tone = RealityMessageEntity.TONE_GENTLE;
        letter.triggerType = RealityMessageEntity.TRIGGER_FUTURE_SELF;
        letter.recordKind = RealityMessageEntity.KIND_LETTER;
        letter.useInFocusShield = true;
        viewModel.getRepository().saveRealityMessage(letter);
        Toast.makeText(requireContext(), "Saved to Future Self Letters", Toast.LENGTH_SHORT).show();
    }

    private void showVersionHistoryDialog() {
        if (currentNote.id <= 0) {
            Toast.makeText(requireContext(), "No saved versions yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        viewModel.getRepository().getNoteVersions(currentNote.id, versions -> {
            if (!isAdded() || versions.isEmpty()) {
                Toast.makeText(requireContext(), "No version snapshots yet.", Toast.LENGTH_SHORT).show();
                return;
            }
            ZoneId zone = DateUtils.getEffectiveZone(requireContext());
            String[] labels = new String[versions.size()];
            for (int i = 0; i < versions.size(); i++) {
                NoteVersionEntity v = versions.get(i);
                labels[i] = DateUtils.formatMillisRelative(v.savedAt, zone) + " — "
                        + (v.title == null || v.title.isEmpty() ? "Untitled" : v.title);
            }
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Recover Previous Version")
                    .setItems(labels, (d, which) -> {
                        NoteVersionEntity picked = versions.get(which);
                        suppressTextHistory = true;
                        etTitle.setText(picked.title);
                        etBody.setText(RichTextHelper.fromHtml(picked.contentHtml));
                        suppressTextHistory = false;
                        updateCounts();
                        saveCurrentNote(false);
                        Toast.makeText(requireContext(), "Version restored!", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton(R.string.close, null)
                    .show();
        });
    }

    private void exportNote(String format) {
        try {
            RichTextHelper.shareExportedNote(requireContext(), currentNote, format);
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void updateCounts() {
        String plain = etBody.getText() == null ? "" : etBody.getText().toString();
        tvCounts.setText(String.format(Locale.ENGLISH, "%d words • %d chars",
                RichTextHelper.countWords(plain), RichTextHelper.countChars(plain)));
    }

    private void scheduleAutosave() {
        tvSaveStatus.setText("Saving...");
        autosaveHandler.removeCallbacks(autosaveRunnable);
        autosaveHandler.postDelayed(autosaveRunnable, 850L);
    }

    private void saveCurrentNote(boolean createVersionSnapshot) {
        if (currentNote == null || !isAdded()) return;
        String title = etTitle.getText() == null ? "" : etTitle.getText().toString().trim();
        String tags = etTags.getText() == null ? "" : etTags.getText().toString().trim();
        String html = RichTextHelper.toHtml(etBody.getText());
        String plain = etBody.getText() == null ? "" : etBody.getText().toString().trim();

        if (currentNote.id == 0 && title.isEmpty() && plain.isEmpty()) {
            tvSaveStatus.setText("Empty draft");
            return;
        }
        currentNote.title = title;
        currentNote.tagsCsv = tags;
        currentNote.contentHtml = html;
        currentNote.plainText = plain;
        viewModel.getRepository().saveNote(currentNote, createVersionSnapshot, id -> {
            if (isAdded()) {
                tvSaveStatus.setText("Saved");
            }
        });
    }

    @Override
    public void onPause() {
        super.onPause();
        autosaveHandler.removeCallbacks(autosaveRunnable);
        saveCurrentNote(true);
    }

    private class SimpleSaveWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        @Override public void afterTextChanged(Editable s) {
            if (isLoaded && !suppressTextHistory) scheduleAutosave();
        }
    }
}
