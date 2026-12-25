package com.zorvex.zorvexclip.ui.music;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.MusicModel;
import com.zorvex.zorvexclip.databinding.ItemMusicBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for the audio track queue in MusicFragment.
 */
public class MusicAdapter extends RecyclerView.Adapter<MusicAdapter.MusicViewHolder> {

    public interface OnMusicActionListener {
        void onTrackClicked(List<MusicModel> queue, int position);
        void onDownloadTrack(MusicModel track);
        void onDeleteTrack(MusicModel track);
    }

    private final List<MusicModel> tracks = new ArrayList<>();
    private final OnMusicActionListener listener;
    private String activeTrackId;

    public MusicAdapter(OnMusicActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<MusicModel> newTracks) {
        tracks.clear();
        if (newTracks != null) {
            tracks.addAll(newTracks);
        }
        notifyDataSetChanged();
    }

    public void setActiveTrackId(String trackId) {
        this.activeTrackId = trackId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MusicViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMusicBinding binding = ItemMusicBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new MusicViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull MusicViewHolder holder, int position) {
        holder.bind(tracks.get(position), position);
    }

    @Override
    public int getItemCount() {
        return tracks.size();
    }

    class MusicViewHolder extends RecyclerView.ViewHolder {
        private final ItemMusicBinding binding;

        MusicViewHolder(ItemMusicBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(MusicModel track, int position) {
            Context ctx = itemView.getContext();
            boolean isActive = activeTrackId != null && activeTrackId.equals(track.getId());

            binding.tvMusicTitle.setText(track.getTitle());
            binding.tvMusicTitle.setTextColor(ContextCompat.getColor(
                    ctx, isActive ? R.color.zorvex_cyan : R.color.text_primary));
            binding.tvMusicAuthor.setText(track.getAuthor());
            binding.tvMusicDuration.setText(track.getFormattedDuration());

            binding.cardMusicItem.setStrokeColor(ContextCompat.getColor(
                    ctx, isActive ? R.color.zorvex_cyan : R.color.stroke_subtle));

            if (track.isLocal()) {
                binding.tvMusicSourceBadge.setText(R.string.music_badge_offline);
                binding.tvMusicSourceBadge.setBackgroundResource(R.drawable.bg_badge_cyan);
                binding.tvMusicSourceBadge.setTextColor(ContextCompat.getColor(ctx, R.color.zorvex_cyan));
                binding.btnMusicDownload.setVisibility(View.GONE);
            } else {
                binding.tvMusicSourceBadge.setText(R.string.music_badge_stream);
                binding.tvMusicSourceBadge.setBackgroundResource(R.drawable.bg_badge_coral);
                binding.tvMusicSourceBadge.setTextColor(ContextCompat.getColor(ctx, R.color.zorvex_coral));
                binding.btnMusicDownload.setVisibility(View.VISIBLE);
            }

            Glide.with(ctx)
                    .load(track.getCoverUrl())
                    .placeholder(R.drawable.img_music_vinyl)
                    .error(R.drawable.img_music_vinyl)
                    .centerCrop()
                    .into(binding.ivMusicCover);

            binding.cardMusicItem.setOnClickListener(v -> listener.onTrackClicked(tracks, position));
            binding.btnMusicDownload.setOnClickListener(v -> listener.onDownloadTrack(track));
            binding.btnMusicDelete.setOnClickListener(v -> listener.onDeleteTrack(track));
        }
    }
}
