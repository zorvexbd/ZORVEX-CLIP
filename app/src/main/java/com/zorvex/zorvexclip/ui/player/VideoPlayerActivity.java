package com.zorvex.zorvexclip.ui.player;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.data.model.VideoModel;
import com.zorvex.zorvexclip.data.repository.TikTokRepository;
import com.zorvex.zorvexclip.databinding.ActivityVideoPlayerBinding;
import com.zorvex.zorvexclip.player.MusicPlayerManager;
import com.zorvex.zorvexclip.utils.LanguageManager;
import com.zorvex.zorvexclip.utils.StorageUtils;

/**
 * Full-screen in-app video player powered by AndroidX Media3 ExoPlayer.
 * Supports online streaming (with one-tap video & thumbnail download) and local playback.
 */
public class VideoPlayerActivity extends AppCompatActivity {

    public static final String EXTRA_VIDEO_URL = "extra_video_url";
    public static final String EXTRA_VIDEO_TITLE = "extra_video_title";
    public static final String EXTRA_VIDEO_AUTHOR = "extra_video_author";
    public static final String EXTRA_THUMB_URL = "extra_thumb_url";
    public static final String EXTRA_IS_LOCAL = "extra_is_local";
    public static final String EXTRA_VIDEO_MODEL = "extra_video_model";
    public static final String EXTRA_MIME_TYPE = "extra_mime_type";

    private ActivityVideoPlayerBinding binding;
    private ExoPlayer exoPlayer;
    private TikTokRepository repository;

    private String videoUrl;
    private String videoTitle;
    private String videoAuthor;
    private String thumbUrl;
    private String mimeType;
    private boolean isLocal;
    private VideoModel videoModel;

    public static Intent createOnlineIntent(Context context, VideoModel video) {
        Intent intent = new Intent(context, VideoPlayerActivity.class);
        boolean preferHd = LanguageManager.isPreferHd(context);
        intent.putExtra(EXTRA_VIDEO_URL, video.getBestVideoUrl(preferHd));
        intent.putExtra(EXTRA_VIDEO_TITLE, video.getTitle());
        intent.putExtra(EXTRA_VIDEO_AUTHOR, video.getAuthorHandle());
        intent.putExtra(EXTRA_THUMB_URL, video.getOriginCoverUrl() != null && !video.getOriginCoverUrl().isEmpty()
                ? video.getOriginCoverUrl() : video.getCoverUrl());
        intent.putExtra(EXTRA_IS_LOCAL, false);
        intent.putExtra(EXTRA_VIDEO_MODEL, video);
        intent.putExtra(EXTRA_MIME_TYPE, "video/mp4");
        return intent;
    }

    public static Intent createLocalIntent(Context context, DownloadItem item) {
        Intent intent = new Intent(context, VideoPlayerActivity.class);
        intent.putExtra(EXTRA_VIDEO_URL, item.getLocalUri());
        intent.putExtra(EXTRA_VIDEO_TITLE, item.getTitle());
        intent.putExtra(EXTRA_VIDEO_AUTHOR, item.getAuthor());
        intent.putExtra(EXTRA_THUMB_URL, item.getThumbnailUrl());
        intent.putExtra(EXTRA_IS_LOCAL, true);
        intent.putExtra(EXTRA_MIME_TYPE, item.getMimeType());
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityVideoPlayerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        repository = TikTokRepository.getInstance(this);
        readExtras();
        configureDarkSystemBars();
        applyWindowInsets();
        setupUi();
        initializePlayer();
    }

    private void readExtras() {
        Intent intent = getIntent();
        if (intent == null) {
            return;
        }
        videoUrl = intent.getStringExtra(EXTRA_VIDEO_URL);
        videoTitle = intent.getStringExtra(EXTRA_VIDEO_TITLE);
        videoAuthor = intent.getStringExtra(EXTRA_VIDEO_AUTHOR);
        thumbUrl = intent.getStringExtra(EXTRA_THUMB_URL);
        mimeType = intent.getStringExtra(EXTRA_MIME_TYPE);
        isLocal = intent.getBooleanExtra(EXTRA_IS_LOCAL, false);

        Object serializable = intent.getSerializableExtra(EXTRA_VIDEO_MODEL);
        if (serializable instanceof VideoModel) {
            videoModel = (VideoModel) serializable;
        }
    }

    private void configureDarkSystemBars() {
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootVideoPlayer, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.topBar.setPadding(
                    systemBars.left + 8,
                    systemBars.top + 8,
                    systemBars.right + 12,
                    10
            );
            binding.bottomActionBar.setPadding(
                    systemBars.left + 16,
                    12,
                    systemBars.right + 16,
                    systemBars.bottom + 12
            );
            return insets;
        });
    }

    private void setupUi() {
        binding.tvVideoPlayerTitle.setText(
                videoTitle != null && !videoTitle.isEmpty() ? videoTitle : getString(R.string.app_name));

        String subtitle = isLocal
                ? getString(R.string.player_label_offline)
                : getString(R.string.player_label_online);
        if (videoAuthor != null && !videoAuthor.trim().isEmpty()) {
            subtitle = videoAuthor.trim() + " • " + subtitle;
        }
        binding.tvVideoPlayerSubtitle.setText(subtitle);

        binding.btnPlayerBack.setOnClickListener(v -> finish());

        boolean hasThumb = thumbUrl != null && !thumbUrl.trim().isEmpty();
        binding.btnPlayerDownloadThumb.setVisibility(hasThumb ? View.VISIBLE : View.GONE);
        binding.btnPlayerDownloadThumb.setOnClickListener(v -> {
            if (hasThumb) {
                repository.downloadThumbnail(thumbUrl, videoTitle, videoAuthor);
                Toast.makeText(this, R.string.toast_thumb_download_started, Toast.LENGTH_SHORT).show();
            }
        });

        if (isLocal) {
            binding.btnPlayerShare.setVisibility(View.VISIBLE);
            binding.btnPlayerShare.setOnClickListener(v -> {
                Intent share = StorageUtils.buildShareIntent(this, videoUrl, mimeType, videoTitle);
                if (share != null) {
                    startActivity(share);
                }
            });
            binding.btnPlayerDownloadVideo.setVisibility(View.GONE);
            if (!hasThumb) {
                binding.bottomActionBar.setVisibility(View.GONE);
            }
        } else {
            binding.btnPlayerShare.setVisibility(View.GONE);
            boolean canDownload = videoModel != null || (videoUrl != null && !videoUrl.isEmpty());
            binding.btnPlayerDownloadVideo.setVisibility(canDownload ? View.VISIBLE : View.GONE);
            binding.btnPlayerDownloadVideo.setText(
                    videoModel != null && videoModel.hasHdQuality()
                            ? R.string.action_download_hd
                            : R.string.action_download_video
            );
            binding.btnPlayerDownloadVideo.setOnClickListener(v -> {
                if (videoModel != null) {
                    boolean preferHd = LanguageManager.isPreferHd(this);
                    repository.downloadVideo(videoModel, preferHd);
                } else if (videoUrl != null && !videoUrl.isEmpty()) {
                    repository.downloadDirectVideo(videoUrl, videoTitle, videoAuthor, thumbUrl);
                }
                Toast.makeText(this, R.string.toast_download_started, Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void initializePlayer() {
        if (videoUrl == null || videoUrl.trim().isEmpty()) {
            showError(getString(R.string.player_error_missing_url));
            return;
        }

        // Pause background music so video audio plays cleanly.
        ExoPlayer musicPlayer = MusicPlayerManager.getInstance(this).getExoPlayer();
        if (musicPlayer.isPlaying()) {
            musicPlayer.pause();
        }

        exoPlayer = new ExoPlayer.Builder(this).build();
        binding.playerView.setPlayer(exoPlayer);

        exoPlayer.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (binding == null) {
                    return;
                }
                binding.progressBuffering.setVisibility(
                        playbackState == Player.STATE_BUFFERING ? View.VISIBLE : View.GONE);
                if (playbackState == Player.STATE_READY) {
                    binding.tvPlayerError.setVisibility(View.GONE);
                }
            }

            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                if (binding != null) {
                    binding.progressBuffering.setVisibility(View.GONE);
                    showError(getString(R.string.player_error_playback, error.getErrorCodeName()));
                }
            }
        });

        MediaItem mediaItem = MediaItem.fromUri(Uri.parse(videoUrl.trim()));
        exoPlayer.setMediaItem(mediaItem);
        exoPlayer.prepare();
        exoPlayer.play();
    }

    private void showError(String message) {
        binding.tvPlayerError.setText(message);
        binding.tvPlayerError.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (exoPlayer != null) {
            exoPlayer.pause();
        }
    }

    @Override
    protected void onDestroy() {
        if (exoPlayer != null) {
            binding.playerView.setPlayer(null);
            exoPlayer.release();
            exoPlayer = null;
        }
        super.onDestroy();
    }
}
