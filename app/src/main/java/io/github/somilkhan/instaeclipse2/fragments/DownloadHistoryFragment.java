package io.github.somilkhan.instaeclipse2.fragments;

import android.content.Context;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.github.somilkhan.instaeclipse2.R;
import io.github.somilkhan.instaeclipse2.mods.media.DownloadHistoryHook;
import io.github.somilkhan.instaeclipse2.ui.glass.GlassDialogs;
import io.github.somilkhan.instaeclipse2.utils.download.DownloadHistory;
import io.github.somilkhan.instaeclipse2.utils.toast.IeToast;

/**
 * Companion page for Download history: what the downloader saved, newest first (how many, when,
 * what and where), with Clear behind a confirmation.
 *
 * <p>It reads and clears only; recording happens where a download is published, through
 * {@link DownloadHistoryHook#record}. The file read and the clear run on this page's own worker
 * thread, never the main one. Self-contained: the navigation entry that opens it is wiring for
 * another task.
 */
public class DownloadHistoryFragment extends Fragment {

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final HistoryAdapter adapter = new HistoryAdapter();

    private RecyclerView list;
    private View empty;
    private TextView count;
    private MaterialButton clear;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_download_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        list = view.findViewById(R.id.download_history_list);
        empty = view.findViewById(R.id.download_history_empty);
        count = view.findViewById(R.id.download_history_count);
        clear = view.findViewById(R.id.download_history_clear);

        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        list.setItemAnimator(null);
        clear.setOnClickListener(v -> confirmClear());
        reload();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        list = null;
        empty = null;
        count = null;
        clear = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        worker.shutdownNow();
    }

    // ---------------------------------------------------------------- loading

    private void reload() {
        Context ctx = getContext();
        View anchor = getView();
        if (ctx == null || anchor == null) return;
        final Context app = ctx.getApplicationContext();
        worker.execute(() -> {
            final List<DownloadHistory.Entry> entries = DownloadHistoryHook.entries(app);
            anchor.post(() -> {
                if (isAdded()) show(entries);
            });
        });
    }

    private void show(List<DownloadHistory.Entry> entries) {
        if (count == null || empty == null || list == null || clear == null) return;
        boolean none = entries.isEmpty();
        count.setText(none ? "" : getResources().getQuantityString(
                R.plurals.download_history_count, entries.size(), entries.size()));
        empty.setVisibility(none ? View.VISIBLE : View.GONE);
        list.setVisibility(none ? View.GONE : View.VISIBLE);
        clear.setEnabled(!none);
        adapter.setItems(entries);
    }

    // ---------------------------------------------------------------- clearing

    private void confirmClear() {
        Context ctx = getContext();
        if (ctx == null) return;
        GlassDialogs.builder(ctx)
                .setTitle(R.string.download_history_clear_confirm_title)
                .setMessage(R.string.download_history_clear_confirm_body)
                .setNegativeButton(R.string.ig_dialog_cancel, null)
                .setPositiveButton(R.string.download_history_clear_confirm_action,
                        (dialog, which) -> clearAll())
                .show();
    }

    private void clearAll() {
        Context ctx = getContext();
        View anchor = getView();
        if (ctx == null || anchor == null) return;
        final Context app = ctx.getApplicationContext();
        worker.execute(() -> {
            final boolean cleared = DownloadHistoryHook.clear(app);
            anchor.post(() -> {
                if (!isAdded()) return;
                IeToast.makeText(requireContext(), cleared
                        ? R.string.download_history_cleared : R.string.download_history_clear_failed,
                        Toast.LENGTH_SHORT).show();
                if (cleared) reload();
            });
        });
    }

    // ---------------------------------------------------------------- adapter

    private final class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.VH> {
        private List<DownloadHistory.Entry> items = new ArrayList<>();
        private final DateFormat timeFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);

        @SuppressWarnings("NotifyDataSetChanged")
        void setItems(List<DownloadHistory.Entry> entries) {
            items = entries;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_download_history, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            DownloadHistory.Entry entry = items.get(position);
            Context ctx = holder.itemView.getContext();
            holder.title.setText(entry.filename.isEmpty() ? entry.key : entry.filename);

            List<String> parts = new ArrayList<>(3);
            parts.add(ctx.getString(kindLabel(entry.kind)));
            if (entry.bytes > 0) parts.add(Formatter.formatShortFileSize(ctx, entry.bytes));
            if (entry.savedAt > 0) parts.add(timeFormat.format(new Date(entry.savedAt)));
            holder.meta.setText(String.join(" · ", parts));

            String where = entry.owner;
            if (!entry.location.isEmpty()) where = where.isEmpty() ? entry.location : where + " · " + entry.location;
            holder.where.setText(where);
            holder.where.setVisibility(where.isEmpty() ? View.GONE : View.VISIBLE);

            holder.icon.setImageResource(kindIcon(entry.kind));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        final class VH extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView title;
            final TextView meta;
            final TextView where;

            VH(View row) {
                super(row);
                icon = row.findViewById(R.id.download_history_row_icon);
                title = row.findViewById(R.id.download_history_row_title);
                meta = row.findViewById(R.id.download_history_row_meta);
                where = row.findViewById(R.id.download_history_row_where);
            }
        }
    }

    private static int kindLabel(DownloadHistory.Kind kind) {
        switch (kind) {
            case PHOTO: return R.string.download_history_kind_photo;
            case VIDEO: return R.string.download_history_kind_video;
            case AUDIO: return R.string.download_history_kind_audio;
            default: return R.string.download_history_kind_other;
        }
    }

    private static int kindIcon(DownloadHistory.Kind kind) {
        switch (kind) {
            case PHOTO: return R.drawable.ic_ui_gallery;
            case VIDEO: return R.drawable.ic_ui_movie;
            case AUDIO: return R.drawable.ic_ui_download;
            default: return R.drawable.ic_ui_folder;
        }
    }
}
