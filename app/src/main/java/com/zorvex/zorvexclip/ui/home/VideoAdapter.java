package com.zorvex.zorvexclip.ui.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.VideoModel;
import com.zorvex.zorvexclip.databinding.ItemVideoBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter displaying fetched TikTok videos and photo slideshows.
 */
public class VideoAdapter extends RecyclerView.Adapter<VideoAdapter.VideoViewHolder> {

    public interface OnVideoActionListener {
        void onDownloadPrimary(VideoModel video);
        void onWatchVideo(VideoModel video);
        void onViewThumbnail(VideoModel video);
        void onDownloadThumbnail(VideoModel video);
        void onDownloadMusic(VideoModel video);
        void onPlayAudio(VideoModel video);
        void onRemove(VideoModel video);
    }

    private final List<VideoModel> items = new ArrayList<>();
    private final OnVideoActionListener listener;

    public VideoAdapter(OnVideoActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<VideoModel> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemVideoBinding binding = ItemVideoBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new VideoViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull VideoViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class VideoViewHolder extends RecyclerView.ViewHolder {
        private final ItemVideoBinding binding;

        VideoViewHolder(ItemVideoBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(VideoModel video) {
            binding.tvAuthorName.setText(video.getAuthorHandle());
            binding.tvVideoTitle.setText(video.getTitle());
            binding.tvStatViews.setText(VideoModel.formatCompactCount(video.getPlayCount()));
            binding.tvStatLikes.setText(VideoModel.formatCompactCount(video.getLikeCount()));

            if (video.isSlideshow()) {
                int count = video.getImages().size();
                binding.tvVideoBadge.setText(R.string.badge_slideshow);
                binding.tvVideoDuration.setText(count + " IMG");
                binding.btnDownloadPrimary.setText(
                        itemView.getContext().getString(R.string.action_download_images, count));
                binding.btnDownloadPrimary.setIconResource(R.drawable.ic_image);
            } else {
                binding.tvVideoBadge.setText(video.hasHdQuality()
                        ? R.string.badge_hd : R.string.badge_no_watermark);
                binding.tvVideoDuration.setText(video.getFormattedDuration());
                binding.btnDownloadPrimary.setText(video.hasHdQuality()
                        ? R.string.action_download_hd : R.string.action_download_video);
                binding.btnDownloadPrimary.setIconResource(R.drawable.ic_downloads);
            }

            boolean isSlideshow = video.isSlideshow();
            binding.ivPlayOverlay.setVisibility(isSlideshow ? View.GONE : View.VISIBLE);
            binding.btnWatchVideo.setVisibility(isSlideshow ? View.GONE : View.VISIBLE);

            boolean hasThumb = (video.getCoverUrl() != null && !video.getCoverUrl().isEmpty())
                    || (video.getOriginCoverUrl() != null && !video.getOriginCoverUrl().isEmpty());
            binding.btnViewThumb.setVisibility(hasThumb ? View.VISIBLE : View.GONE);
            binding.btnDownloadThumb.setVisibility(hasThumb ? View.VISIBLE : View.GONE);

            boolean hasAudio = video.getMusicUrl() != null && !video.getMusicUrl().isEmpty();
            binding.btnDownloadMp3.setVisibility(hasAudio ? View.VISIBLE : View.GONE);
            binding.btnPlayAudio.setVisibility(hasAudio ? View.VISIBLE : View.GONE);

            Glide.with(itemView.getContext())
                    .load(video.getCoverUrl())
                    .placeholder(R.drawable.img_music_vinyl)
                    .error(R.drawable.img_music_vinyl)
                    .centerCrop()
                    .into(binding.ivVideoCover);

            Glide.with(itemView.getContext())
                    .load(video.getAuthorAvatarUrl())
                    .placeholder(R.drawable.zorvex_icon_fg)
                    .error(R.drawable.zorvex_icon_fg)
                    .circleCrop()
                    .into(binding.ivAuthorAvatar);

            binding.frameThumbnail.setOnClickListener(v -> {
                if (!isSlideshow) {
                    listener.onWatchVideo(video);
                } else if (hasThumb) {
                    listener.onViewThumbnail(video);
                }
            });
            binding.btnDownloadPrimary.setOnClickListener(v -> listener.onDownloadPrimary(video));
            binding.btnWatchVideo.setOnClickListener(v -> listener.onWatchVideo(video));
            binding.btnViewThumb.setOnClickListener(v -> listener.onViewThumbnail(video));
            binding.btnDownloadThumb.setOnClickListener(v -> listener.onDownloadThumbnail(video));
            binding.btnDownloadMp3.setOnClickListener(v -> listener.onDownloadMusic(video));
            binding.btnPlayAudio.setOnClickListener(v -> listener.onPlayAudio(video));
            binding.btnRemoveVideo.setOnClickListener(v -> listener.onRemove(video));
        }
    }
}
