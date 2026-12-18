package com.campusdesk.app.ui.notes;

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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.campusdesk.app.R;
import com.campusdesk.app.data.entity.FolderEntity;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.ui.MainActivity;
import com.campusdesk.app.util.DateUtils;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Notes Workspace: nested folders, tags, templates, search, pin/favorite/archive/trash,
 * recent sorting, and rich-text editing.
 */
public class NotesFragment extends Fragment implements NotesAdapter.NoteListener {

    private static final String ARG_OPEN_NOTE_ID = "open_note_id";

    private CampusViewModel viewModel;
    private NotesAdapter adapter;
    private EditText etSearch;
    private ChipGroup cgScope;
    private Spinner spFolder, spSort;
    private TextView tvEmpty;

    private List<NoteEntity> allNotes = new ArrayList<>();
    private List<FolderEntity> allFolders = new ArrayList<>();
    private final List<Long> folderIdsInSpinner = new ArrayList<>();
    private long selectedFolderId = -1L; // -1 = All Folders
    private int sortMode = 0;
    private long pendingOpenNoteId = -1L;

    public static NotesFragment newInstance(long openNoteId) {
        NotesFragment f = new NotesFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_OPEN_NOTE_ID, openNoteId);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            pendingOpenNoteId = getArguments().getLong(ARG_OPEN_NOTE_ID, -1L);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_notes, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(CampusViewModel.class);

        etSearch = view.findViewById(R.id.et_notes_search);
        cgScope = view.findViewById(R.id.cg_notes_scope);
        spFolder = view.findViewById(R.id.spinner_notes_folder);
        spSort = view.findViewById(R.id.spinner_notes_sort);
        tvEmpty = view.findViewById(R.id.tv_notes_empty);
        RecyclerView rv = view.findViewById(R.id.rv_notes);

        ZoneId zone = DateUtils.getEffectiveZone(requireContext());
        adapter = new NotesAdapter(this, zone);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        spSort.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("Sort: Updated", "Sort: Recently Opened", "Sort: Title A-Z")));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilters(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        cgScope.setOnCheckedStateChangeListener((g, ids) -> applyFilters());

        spFolder.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (pos >= 0 && pos < folderIdsInSpinner.size()) {
                    selectedFolderId = folderIdsInSpinner.get(pos);
                    applyFilters();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        spSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                sortMode = pos;
                applyFilters();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        view.findViewById(R.id.btn_add_folder).setOnClickListener(v -> showFolderDialog());
        view.findViewById(R.id.fab_add_note).setOnClickListener(v -> showNewNoteTemplateDialog());

        viewModel.observeFolders().observe(getViewLifecycleOwner(), list -> {
            allFolders = list != null ? list : new ArrayList<>();
            adapter.setFolders(allFolders);
            refreshFolderSpinner();
        });
        viewModel.observeNotes().observe(getViewLifecycleOwner(), list -> {
            allNotes = list != null ? list : new ArrayList<>();
            applyFilters();
        });

        if (pendingOpenNoteId == -2L) {
            pendingOpenNoteId = -1L;
            openEditor(-1L, NoteEntity.TYPE_QUICK);
        } else if (pendingOpenNoteId > 0) {
            long idToOpen = pendingOpenNoteId;
            pendingOpenNoteId = -1L;
            openEditor(idToOpen, NoteEntity.TYPE_QUICK);
        }
    }

    private void refreshFolderSpinner() {
        List<String> labels = new ArrayList<>();
        folderIdsInSpinner.clear();
        labels.add("All Folders");
        folderIdsInSpinner.add(-1L);
        buildNestedFolderLabels(0L, 0, labels);
        spFolder.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels));
        int idx = folderIdsInSpinner.indexOf(selectedFolderId);
        if (idx >= 0) spFolder.setSelection(idx);
    }

    private void buildNestedFolderLabels(long parentId, int depth, List<String> labels) {
        String prefix = depth == 0 ? "" : (depth == 1 ? "  ↳ " : "    ↳ ");
        for (FolderEntity f : allFolders) {
            if (f.parentFolderId == parentId) {
                labels.add(prefix + f.name);
                folderIdsInSpinner.add(f.id);
                if (depth < 4) buildNestedFolderLabels(f.id, depth + 1, labels);
            }
        }
    }

    private void applyFilters() {
        if (!isAdded()) return;
        adapter.setZone(DateUtils.getEffectiveZone(requireContext()));
        String q = etSearch.getText() == null ? "" : etSearch.getText().toString().trim().toLowerCase(Locale.ENGLISH);
        int scope = cgScope.getCheckedChipId();

        List<NoteEntity> out = new ArrayList<>();
        for (NoteEntity n : allNotes) {
            if (scope == R.id.chip_notes_trash) {
                if (!n.isTrashed) continue;
            } else if (scope == R.id.chip_notes_archive) {
                if (n.isTrashed || !n.isArchived) continue;
            } else {
                if (n.isTrashed || n.isArchived) continue;
                if (scope == R.id.chip_notes_pinned && !n.isPinned) continue;
                if (scope == R.id.chip_notes_fav && !n.isFavorite) continue;
            }

            if (selectedFolderId >= 0 && n.folderId != selectedFolderId) continue;

            if (!q.isEmpty()) {
                String hay = ((n.title == null ? "" : n.title) + " "
                        + (n.plainText == null ? "" : n.plainText) + " "
                        + (n.tagsCsv == null ? "" : n.tagsCsv)).toLowerCase(Locale.ENGLISH);
                if (!hay.contains(q)) continue;
            }
            out.add(n);
        }

        if (scope == R.id.chip_notes_recent || sortMode == 1) {
            out.sort((a, b) -> Long.compare(b.lastOpenedAt, a.lastOpenedAt));
        } else if (sortMode == 2) {
            out.sort((a, b) -> (a.title == null ? "" : a.title).compareToIgnoreCase(b.title == null ? "" : b.title));
        }

        adapter.submitList(out);
        tvEmpty.setVisibility(out.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showNewNoteTemplateDialog() {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_note, null);
        Spinner sp = view.findViewById(R.id.spinner_new_note_template);
        List<String> labels = Arrays.asList(
                "Quick Note", "Study Note", "Daily Journal", "Project Note",
                "Lecture Note", "Book Summary", "Code Snippet", "Daily Log", "Checklist"
        );
        List<String> types = Arrays.asList(
                NoteEntity.TYPE_QUICK, NoteEntity.TYPE_STUDY, NoteEntity.TYPE_JOURNAL,
                NoteEntity.TYPE_PROJECT, NoteEntity.TYPE_LECTURE, NoteEntity.TYPE_BOOK,
                NoteEntity.TYPE_CODE, NoteEntity.TYPE_LOG, NoteEntity.TYPE_CHECKLIST
        );
        sp.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Create Note")
                .setView(view)
                .setPositiveButton("Open Editor", (d, w) ->
                        openEditor(-1L, types.get(sp.getSelectedItemPosition())))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showFolderDialog() {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_folder, null);
        EditText etName = view.findViewById(R.id.et_folder_name);
        Spinner spParent = view.findViewById(R.id.spinner_parent_folder);

        List<String> parentLabels = new ArrayList<>();
        List<Long> parentIds = new ArrayList<>();
        parentLabels.add("Top Level");
        parentIds.add(0L);
        for (FolderEntity f : allFolders) {
            parentLabels.add(f.name);
            parentIds.add(f.id);
        }
        spParent.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, parentLabels));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("New Folder")
                .setView(view)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = etName.getText().toString().trim();
                    if (!name.isEmpty()) {
                        long pid = parentIds.get(spParent.getSelectedItemPosition());
                        viewModel.getRepository().saveFolder(
                                new FolderEntity(name, pid, "#0F766E", System.currentTimeMillis()));
                    }
                })
                .setNeutralButton("Manage Folders", (d, w) -> showManageFoldersDialog())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showManageFoldersDialog() {
        if (allFolders.isEmpty()) return;
        String[] names = new String[allFolders.size()];
        for (int i = 0; i < allFolders.size(); i++) names[i] = allFolders.get(i).name;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Tap Folder to Delete")
                .setItems(names, (d, which) -> viewModel.getRepository().deleteFolder(allFolders.get(which)))
                .setNegativeButton(R.string.close, null)
                .show();
    }

    private void openEditor(long noteId, String noteType) {
        if (getActivity() instanceof MainActivity) {
            long folder = selectedFolderId > 0 ? selectedFolderId : 0L;
            ((MainActivity) getActivity()).openSecondaryFragment(
                    NoteEditorFragment.newInstance(noteId, noteType, folder),
                    noteId > 0 ? "Edit Note" : "New Note"
            );
        }
    }

    @Override
    public void onNoteClick(NoteEntity note) {
        if (note.isTrashed) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(note.title == null || note.title.isEmpty() ? "Trashed Note" : note.title)
                    .setMessage("Restore this note or delete it permanently?")
                    .setPositiveButton(R.string.restore, (d, w) -> viewModel.getRepository().restoreNote(note))
                    .setNeutralButton("Delete Forever", (d, w) -> viewModel.getRepository().deleteNotePermanently(note))
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        } else {
            openEditor(note.id, note.noteType);
        }
    }

    @Override
    public void onNoteLongClick(NoteEntity note) {
        if (note.isTrashed) {
            onNoteClick(note);
            return;
        }
        String[] opts = {
                note.isArchived ? "Unarchive" : "Archive",
                "Move to Trash"
        };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(note.title == null || note.title.isEmpty() ? "Note Options" : note.title)
                .setItems(opts, (d, which) -> {
                    if (which == 0) {
                        note.isArchived = !note.isArchived;
                        viewModel.getRepository().saveNote(note, false, null);
                    } else {
                        viewModel.getRepository().trashNote(note);
                    }
                })
                .show();
    }

    @Override
    public void onTogglePin(NoteEntity note) {
        note.isPinned = !note.isPinned;
        viewModel.getRepository().saveNote(note, false, null);
    }

    @Override
    public void onToggleFav(NoteEntity note) {
        note.isFavorite = !note.isFavorite;
        viewModel.getRepository().saveNote(note, false, null);
    }
}
