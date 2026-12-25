package com.zorvex.zorvexclip.ui.player;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import com.bumptech.glide.Glide;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.LinkHistoryItem;
import com.zorvex.zorvexclip.data.model.VideoModel;
import com.zorvex.zorvexclip.data.repository.TikTokRepository;
import com.zorvex.zorvexclip.databinding.DialogVideoPreviewBinding;
import com.zorvex.zorvexclip.player.MusicPlayerManager;
import com.zorvex.zorvexclip.utils.LanguageManager;

/**
 * In-app modal dialog embedding AndroidX Media3 ExoPlayer to instantly preview
 * TikTok videos from Link History without leaving the Home or History screen.
 */
public final class VideoPreviewDialog {

    private VideoPreviewDialog() {
    }

    public static void show(@NonNull FragmentActivity activity, @NonNull LinkHistoryItem item) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        TikTokRepository repository = TikTokRepository.getInstance(activity);
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        DialogVideoPreviewBinding binding = DialogVideoPreviewBinding.inflate(activity.getLayoutInflater());
        dialog.setContentView(binding.getRoot());

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.94f);
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        binding.tvPreviewTitle.setText(item.getTitle());
        String author = item.getAuthor();
        String label = item.isSlideshow()
                ? activity.getString(R.string.badge_slideshow)
                : activity.getString(R.string.preview_label_instant);
        binding.tvPreviewSubtitle.setText(
                (author != null && !author.isEmpty()) ? author + " • " + label : label);

        // Mutable holder for lifecycle-safe player & resolved stream reference
        final ExoPlayer[] playerRef = new ExoPlayer[1];
        final String[] resolvedVideoUrl = new String[]{item.getVideoUrl()};
        final String[] resolvedThumbUrl = new String[]{item.getThumbnailUrl()};
        final VideoModel[] resolvedModel = new VideoModel[1];
        final boolean[] dismissed = new boolean[]{false};

        binding.btnPreviewClose.setOnClickListener(v -> dialog.dismiss());

        boolean hasThumb = item.getThumbnailUrl() != null && !item.getThumbnailUrl().trim().isEmpty();
        binding.btnPreviewSaveThumb.setVisibility(hasThumb ? View.VISIBLE : View.GONE);
        binding.btnPreviewSaveThumb.setOnClickListener(v -> {
            String thumb = resolvedThumbUrl[0];
            if (thumb != null && !thumb.trim().isEmpty()) {
                repository.downloadThumbnail(thumb, item.getTitle(), item.getAuthor());
                Toast.makeText(activity, R.string.toast_thumb_download_started, Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnPreviewDownload.setOnClickListener(v -> {
            if (resolvedModel[0] != null) {
                if (resolvedModel[0].isSlideshow()) {
                    repository.downloadImages(resolvedModel[0]);
                } else {
                    repository.downloadVideo(resolvedModel[0], LanguageManager.isPreferHd(activity));
                }
                Toast.makeText(activity, R.string.toast_download_started, Toast.LENGTH_SHORT).show();
            } else if (resolvedVideoUrl[0] != null && !resolvedVideoUrl[0].trim().isEmpty()) {
                repository.downloadDirectVideo(
                        resolvedVideoUrl[0], item.getTitle(), item.getAuthor(), resolvedThumbUrl[0]);
                Toast.makeText(activity, R.string.toast_download_started, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(activity, R.string.player_error_missing_url, Toast.LENGTH_SHORT).show();
            }
        });

        // Clean up player when host activity pauses or stops
        DefaultLifecycleObserver lifecycleObserver = new DefaultLifecycleObserver() {
            @Override
            public void onStop(@NonNull LifecycleOwner owner) {
                if (playerRef[0] != null) {
                    playerRef[0].pause();
                }
            }

            @Override
            public void onDestroy(@NonNull LifecycleOwner owner) {
                if (dialog.isShowing()) {
                    dialog.dismiss();
                }
            }
        };
        activity.getLifecycle().addObserver(lifecycleObserver);

        dialog.setOnDismissListener(d -> {
            dismissed[0] = true;
            activity.getLifecycle().removeObserver(lifecycleObserver);
            if (playerRef[0] != null) {
                binding.previewPlayerView.setPlayer(null);
                playerRef[0].release();
                playerRef[0] = null;
            }
        });

        // Slideshow entries show the cover image preview directly
        if (item.isSlideshow()) {
            binding.previewPlayerView.setVisibility(View.GONE);
            binding.ivPreviewFallback.setVisibility(View.VISIBLE);
            binding.btnPreviewDownload.setText(R.string.action_save_thumb);
            Glide.with(activity)
                    .load(item.getThumbnailUrl())
                    .placeholder(R.drawable.img_music_vinyl)
                    .error(R.drawable.img_music_vinyl)
                    .fitCenter()
                    .into(binding.ivPreviewFallback);
            dialog.show();
            return;
        }

        // Start playback immediately if stream URL is already cached
        if (resolvedVideoUrl[0] != null && !resolvedVideoUrl[0].trim().isEmpty()) {
            dialog.show();
            startPlayback(activity, binding, playerRef, resolvedVideoUrl[0]);
        } else {
            // Gracefully resolve stream URL for older history entries without cached videoUrl
            binding.progressPreview.setVisibility(View.VISIBLE);
            binding.btnPreviewDownload.setEnabled(false);
            if (hasThumb) {
                binding.ivPreviewFallback.setVisibility(View.VISIBLE);
                Glide.with(activity)
                        .load(item.getThumbnailUrl())
                        .fitCenter()
                        .into(binding.ivPreviewFallback);
            }
            dialog.show();

            repository.fetchVideo(item.getUrl(), new TikTokRepository.FetchCallback() {
                @Override
                public void onSuccess(VideoModel video) {
                    if (dismissed[0] || activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    resolvedModel[0] = video;
                    resolvedThumbUrl[0] = video.getOriginCoverUrl() != null && !video.getOriginCoverUrl().isEmpty()
                            ? video.getOriginCoverUrl() : video.getCoverUrl();
                    binding.btnPreviewDownload.setEnabled(true);
                    binding.btnPreviewSaveThumb.setVisibility(
                            resolvedThumbUrl[0] != null && !resolvedThumbUrl[0].isEmpty()
                                    ? View.VISIBLE : View.GONE);

                    if (video.isSlideshow()) {
                        binding.progressPreview.setVisibility(View.GONE);
                        binding.previewPlayerView.setVisibility(View.GONE);
                        binding.ivPreviewFallback.setVisibility(View.VISIBLE);
                        binding.btnPreviewDownload.setText(
                                activity.getString(R.string.action_download_images, video.getImages().size()));
                        Glide.with(activity)
                                .load(resolvedThumbUrl[0])
                                .fitCenter()
                                .into(binding.ivPreviewFallback);
                        return;
                    }

                    String freshUrl = video.getBestVideoUrl(LanguageManager.isPreferHd(activity));
                    resolvedVideoUrl[0] = freshUrl;
                    binding.ivPreviewFallback.setVisibility(View.GONE);
                    startPlayback(activity, binding, playerRef, freshUrl);
                }

                @Override
                public void onError(String message) {
                    if (dismissed[0] || activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    binding.progressPreview.setVisibility(View.GONE);
                    binding.tvPreviewError.setText(
                            message != null ? message : activity.getString(R.string.player_error_missing_url));
                    binding.tvPreviewError.setVisibility(View.VISIBLE);
                }
            });
        }
    }

    private static void startPlayback(FragmentActivity activity,
                                      DialogVideoPreviewBinding binding,
                                      ExoPlayer[] playerRef,
                                      String url) {
        if (url == null || url.trim().isEmpty()) {
            binding.progressPreview.setVisibility(View.GONE);
            binding.tvPreviewError.setText(R.string.player_error_missing_url);
            binding.tvPreviewError.setVisibility(View.VISIBLE);
            return;
        }

        // Pause background music so preview audio plays cleanly
        ExoPlayer musicPlayer = MusicPlayerManager.getInstance(activity).getExoPlayer();
        if (musicPlayer.isPlaying()) {
            musicPlayer.pause();
        }

        ExoPlayer player = new ExoPlayer.Builder(activity).build();
        playerRef[0] = player;
        binding.previewPlayerView.setPlayer(player);
        binding.previewPlayerView.setVisibility(View.VISIBLE);
        binding.progressPreview.setVisibility(View.VISIBLE);
        binding.tvPreviewError.setVisibility(View.GONE);

        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                binding.progressPreview.setVisibility(
                        playbackState == Player.STATE_BUFFERING ? View.VISIBLE : View.GONE);
                if (playbackState == Player.STATE_READY) {
                    binding.tvPreviewError.setVisibility(View.GONE);
                    binding.ivPreviewFallback.setVisibility(View.GONE);
                }
            }

            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                binding.progressPreview.setVisibility(View.GONE);
                binding.tvPreviewError.setText(
                        activity.getString(R.string.player_error_playback, error.getErrorCodeName()));
                binding.tvPreviewError.setVisibility(View.VISIBLE);
            }
        });

        player.setMediaItem(MediaItem.fromUri(Uri.parse(url.trim())));
        player.prepare();
        player.play();
    }
}
