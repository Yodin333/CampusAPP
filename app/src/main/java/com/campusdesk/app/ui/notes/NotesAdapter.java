package com.campusdesk.app.ui.notes;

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
import com.campusdesk.app.data.entity.FolderEntity;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.util.DateUtils;

import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class NotesAdapter extends ListAdapter<NoteEntity, NotesAdapter.Holder> {

    public interface NoteListener {
        void onNoteClick(NoteEntity note);
        void onNoteLongClick(NoteEntity note);
        void onTogglePin(NoteEntity note);
        void onToggleFav(NoteEntity note);
    }

    private final NoteListener listener;
    private final Map<Long, String> folderNames = new HashMap<>();
    private ZoneId zone;

    public NotesAdapter(NoteListener listener, ZoneId zone) {
        super(DIFF);
        this.listener = listener;
        this.zone = zone;
    }

    public void setFolders(List<FolderEntity> folders) {
        folderNames.clear();
        if (folders != null) {
            for (FolderEntity f : folders) folderNames.put(f.id, f.name);
        }
        notifyDataSetChanged();
    }

    public void setZone(ZoneId zone) {
        this.zone = zone;
    }

    private static final DiffUtil.ItemCallback<NoteEntity> DIFF = new DiffUtil.ItemCallback<NoteEntity>() {
        @Override
        public boolean areItemsTheSame(@NonNull NoteEntity a, @NonNull NoteEntity b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull NoteEntity a, @NonNull NoteEntity b) {
            return a.updatedAt == b.updatedAt
                    && a.isPinned == b.isPinned
                    && a.isFavorite == b.isFavorite
                    && a.isArchived == b.isArchived
                    && a.isTrashed == b.isTrashed
                    && a.folderId == b.folderId
                    && Objects.equals(a.title, b.title)
                    && Objects.equals(a.plainText, b.plainText)
                    && Objects.equals(a.tagsCsv, b.tagsCsv);
        }
    };

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_note, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        NoteEntity n = getItem(position);
        h.tvTitle.setText(n.title == null || n.title.trim().isEmpty() ? "Untitled Note" : n.title);
        h.tvPreview.setText(n.plainText == null || n.plainText.trim().isEmpty() ? "Empty note" : n.plainText.trim());

        StringBuilder meta = new StringBuilder();
        meta.append(n.noteType == null ? "QUICK" : n.noteType);
        String fname = folderNames.get(n.folderId);
        if (fname != null) meta.append(" • ").append(fname);
        if (n.tagsCsv != null && !n.tagsCsv.trim().isEmpty()) meta.append(" • #").append(n.tagsCsv.trim());
        meta.append(" • ").append(DateUtils.formatMillisRelative(n.updatedAt, zone));
        h.tvMeta.setText(meta.toString());

        int primary = ContextCompat.getColor(h.itemView.getContext(), R.color.md_theme_primary);
        int muted = ContextCompat.getColor(h.itemView.getContext(), R.color.md_theme_onSurfaceVariant);
        h.btnPin.setColorFilter(n.isPinned ? primary : muted);
        h.btnFav.setColorFilter(n.isFavorite ? primary : muted);

        h.btnPin.setOnClickListener(v -> listener.onTogglePin(n));
        h.btnFav.setOnClickListener(v -> listener.onToggleFav(n));
        h.itemView.setOnClickListener(v -> listener.onNoteClick(n));
        h.itemView.setOnLongClickListener(v -> {
            listener.onNoteLongClick(n);
            return true;
        });
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView tvTitle, tvPreview, tvMeta;
        final ImageButton btnPin, btnFav;

        Holder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_note_title);
            tvPreview = itemView.findViewById(R.id.tv_note_preview);
            tvMeta = itemView.findViewById(R.id.tv_note_meta);
            btnPin = itemView.findViewById(R.id.btn_note_pin);
            btnFav = itemView.findViewById(R.id.btn_note_fav);
        }
    }
}
