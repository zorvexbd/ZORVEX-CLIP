package com.zorvex.zorvexclip.ui.downloads;

import android.content.Context;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.databinding.ItemDownloadBinding;
import com.zorvex.zorvexclip.utils.StorageUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * RecyclerView adapter displaying download progress, status badges, and in-app open/play/view actions.
 */
public class DownloadAdapter extends RecyclerView.Adapter<DownloadAdapter.DownloadViewHolder> {

    public interface OnDownloadActionListener {
        void onOpen(DownloadItem item);
        void onShare(DownloadItem item);
        void onRetry(DownloadItem item);
        void onDelete(DownloadItem item);
    }

    private final List<DownloadItem> items = new ArrayList<>();
    private final Set<String> activeInSessionIds = new HashSet<>();
    private final Set<String> animatedCompleteIds = new HashSet<>();
    private final OnDownloadActionListener listener;

    public DownloadAdapter(OnDownloadActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<DownloadItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DownloadViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDownloadBinding binding = ItemDownloadBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new DownloadViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull DownloadViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class DownloadViewHolder extends RecyclerView.ViewHolder {
        private final ItemDownloadBinding binding;

        DownloadViewHolder(ItemDownloadBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(DownloadItem item) {
            Context ctx = itemView.getContext();
            binding.tvDownloadTitle.setText(item.getTitle());
            binding.tvDownloadType.setText(item.getMediaType());

            if (DownloadItem.TYPE_MUSIC.equals(item.getMediaType())) {
                binding.tvDownloadType.setBackgroundResource(R.drawable.bg_badge_coral);
                binding.tvDownloadType.setTextColor(ContextCompat.getColor(ctx, R.color.zorvex_coral));
            } else {
                binding.tvDownloadType.setBackgroundResource(R.drawable.bg_badge_cyan);
                binding.tvDownloadType.setTextColor(ContextCompat.getColor(ctx, R.color.zorvex_cyan));
            }

            if (item.getFileSizeBytes() > 0) {
                binding.tvDownloadSize.setVisibility(View.VISIBLE);
                binding.tvDownloadSize.setText(StorageUtils.formatFileSize(item.getFileSizeBytes()));
            } else {
                binding.tvDownloadSize.setVisibility(View.GONE);
            }

            String status = item.getStatus();
            String itemId = item.getId() != null ? item.getId() : item.getTitle();
            boolean isCompleted = DownloadItem.STATUS_COMPLETED.equals(status);
            if (isCompleted) {
                binding.tvDownloadStatus.setText(R.string.status_completed);
                binding.tvDownloadStatus.setTextColor(ContextCompat.getColor(ctx, R.color.zorvex_emerald));
                binding.ivDownloadCheckAnim.setVisibility(View.VISIBLE);
                if (activeInSessionIds.contains(itemId) && !animatedCompleteIds.contains(itemId)) {
                    animatedCompleteIds.add(itemId);
                    activeInSessionIds.remove(itemId);
                    binding.ivDownloadCheckAnim.playAnimation();
                } else {
                    binding.ivDownloadCheckAnim.setCompletedImmediate();
                }
                binding.progressDownload.setVisibility(View.GONE);
                binding.btnDownloadOpen.setVisibility(View.VISIBLE);
                if (DownloadItem.TYPE_IMAGE.equals(item.getMediaType())) {
                    binding.btnDownloadOpen.setText(R.string.action_view);
                    binding.btnDownloadOpen.setIconResource(R.drawable.ic_visibility);
                } else {
                    binding.btnDownloadOpen.setText(R.string.action_play);
                    binding.btnDownloadOpen.setIconResource(R.drawable.ic_play);
                }
                binding.btnDownloadShare.setVisibility(View.VISIBLE);
                binding.btnDownloadRetry.setVisibility(View.GONE);
            } else if (DownloadItem.STATUS_FAILED.equals(status)) {
                activeInSessionIds.remove(itemId);
                binding.ivDownloadCheckAnim.setVisibility(View.GONE);
                binding.tvDownloadStatus.setText(R.string.status_failed);
                binding.tvDownloadStatus.setTextColor(ContextCompat.getColor(ctx, R.color.zorvex_error));
                binding.progressDownload.setVisibility(View.GONE);
                binding.btnDownloadOpen.setVisibility(View.GONE);
                binding.btnDownloadShare.setVisibility(View.GONE);
                binding.btnDownloadRetry.setVisibility(View.VISIBLE);
            } else if (DownloadItem.STATUS_DOWNLOADING.equals(status)) {
                activeInSessionIds.add(itemId);
                animatedCompleteIds.remove(itemId);
                binding.ivDownloadCheckAnim.setVisibility(View.GONE);
                binding.tvDownloadStatus.setTextColor(ContextCompat.getColor(ctx, R.color.zorvex_cyan));
                binding.progressDownload.setVisibility(View.VISIBLE);
                if (item.getProgress() > 0) {
                    binding.progressDownload.setIndeterminate(false);
                    binding.progressDownload.setProgress(item.getProgress());
                    binding.tvDownloadStatus.setText(ctx.getString(R.string.status_downloading, item.getProgress()));
                } else {
                    binding.progressDownload.setIndeterminate(true);
                    binding.tvDownloadStatus.setText(R.string.status_downloading_unknown);
                }
                binding.btnDownloadOpen.setVisibility(View.GONE);
                binding.btnDownloadShare.setVisibility(View.GONE);
                binding.btnDownloadRetry.setVisibility(View.GONE);
            } else {
                activeInSessionIds.add(itemId);
                animatedCompleteIds.remove(itemId);
                binding.ivDownloadCheckAnim.setVisibility(View.GONE);
                binding.tvDownloadStatus.setText(R.string.status_queued);
                binding.tvDownloadStatus.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
                binding.progressDownload.setVisibility(View.VISIBLE);
                binding.progressDownload.setIndeterminate(true);
                binding.btnDownloadOpen.setVisibility(View.GONE);
                binding.btnDownloadShare.setVisibility(View.GONE);
                binding.btnDownloadRetry.setVisibility(View.GONE);
            }

            Object thumbSource = item.getThumbnailUrl();
            if (isCompleted
                    && DownloadItem.TYPE_IMAGE.equals(item.getMediaType())
                    && item.getLocalUri() != null
                    && !item.getLocalUri().trim().isEmpty()) {
                thumbSource = Uri.parse(item.getLocalUri().trim());
            }

            Glide.with(ctx)
                    .load(thumbSource)
                    .placeholder(R.drawable.img_music_vinyl)
                    .error(R.drawable.img_music_vinyl)
                    .centerCrop()
                    .into(binding.ivDownloadThumb);

            if (isCompleted) {
                View.OnClickListener openClick = v -> listener.onOpen(item);
                itemView.setOnClickListener(openClick);
                itemView.setClickable(true);
                binding.ivDownloadThumb.setOnClickListener(openClick);
            } else {
                itemView.setOnClickListener(null);
                itemView.setClickable(false);
                binding.ivDownloadThumb.setOnClickListener(null);
                binding.ivDownloadThumb.setClickable(false);
            }

            binding.btnDownloadOpen.setOnClickListener(v -> listener.onOpen(item));
            binding.btnDownloadShare.setOnClickListener(v -> listener.onShare(item));
            binding.btnDownloadRetry.setOnClickListener(v -> listener.onRetry(item));
            binding.btnDownloadDelete.setOnClickListener(v -> listener.onDelete(item));
        }
    }
}
