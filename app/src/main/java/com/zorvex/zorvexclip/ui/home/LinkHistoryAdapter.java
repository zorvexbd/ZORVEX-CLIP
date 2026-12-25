package com.zorvex.zorvexclip.ui.home;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import android.view.View;

import com.bumptech.glide.Glide;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.LinkHistoryItem;
import com.zorvex.zorvexclip.databinding.ItemLinkHistoryBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter displaying saved TikTok link history items on the Home and History screens.
 */
public class LinkHistoryAdapter extends RecyclerView.Adapter<LinkHistoryAdapter.HistoryViewHolder> {

    public interface OnHistoryActionListener {
        void onHistoryItemClicked(LinkHistoryItem item);
        void onHistoryThumbnailClicked(LinkHistoryItem item);
        void onHistoryItemDeleted(LinkHistoryItem item);
    }

    private final List<LinkHistoryItem> items = new ArrayList<>();
    private final OnHistoryActionListener listener;

    public LinkHistoryAdapter(OnHistoryActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<LinkHistoryItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemLinkHistoryBinding binding = ItemLinkHistoryBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new HistoryViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class HistoryViewHolder extends RecyclerView.ViewHolder {
        private final ItemLinkHistoryBinding binding;

        HistoryViewHolder(ItemLinkHistoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(LinkHistoryItem item) {
            binding.tvHistoryTitle.setText(item.getTitle());
            binding.tvHistoryUrl.setText(item.getUrl());

            String author = item.getAuthor();
            String meta = (author != null && !author.isEmpty())
                    ? author + " • " + item.getFormattedTime()
                    : item.getFormattedTime();
            binding.tvHistoryMeta.setText(meta);

            binding.ivHistoryPlayBadge.setVisibility(item.isSlideshow() ? View.GONE : View.VISIBLE);

            Glide.with(itemView.getContext())
                    .load(item.getThumbnailUrl())
                    .placeholder(R.drawable.img_music_vinyl)
                    .error(R.drawable.img_music_vinyl)
                    .centerCrop()
                    .into(binding.ivHistoryThumb);

            binding.frameHistoryThumb.setOnClickListener(v -> listener.onHistoryThumbnailClicked(item));
            binding.cardHistoryItem.setOnClickListener(v -> listener.onHistoryItemClicked(item));
            binding.btnHistoryDelete.setOnClickListener(v -> listener.onHistoryItemDeleted(item));
        }
    }
}
