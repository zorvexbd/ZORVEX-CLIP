package com.zorvex.zorvexclip.player;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import com.zorvex.zorvexclip.data.model.MusicModel;
import com.zorvex.zorvexclip.service.MusicPlaybackService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Singleton wrapper around AndroidX Media3 ExoPlayer with LiveData state observation
 * and Handler-based progress updates (pure Java, no Kotlin Coroutines).
 */
public class MusicPlayerManager {

    private static volatile MusicPlayerManager instance;

    private final Context appContext;
    private final ExoPlayer exoPlayer;
    private final EqualizerManager equalizerManager;
    private final Handler progressHandler;

    private final List<MusicModel> playlist = new ArrayList<>();
    private int currentIndex = -1;

    private final MutableLiveData<MusicModel> currentTrackLiveData = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> isPlayingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isBufferingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Long> positionLiveData = new MutableLiveData<>(0L);
    private final MutableLiveData<Long> durationLiveData = new MutableLiveData<>(0L);
    private final MutableLiveData<Boolean> shuffleLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> repeatModeLiveData = new MutableLiveData<>(Player.REPEAT_MODE_OFF);
    private final MutableLiveData<String> errorLiveData = new MutableLiveData<>(null);

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            if (exoPlayer.isPlaying()) {
                positionLiveData.setValue(Math.max(0L, exoPlayer.getCurrentPosition()));
                long dur = exoPlayer.getDuration();
                if (dur > 0 && dur != C.TIME_UNSET) {
                    durationLiveData.setValue(dur);
                }
                progressHandler.postDelayed(this, 350L);
            }
        }
    };

    private MusicPlayerManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.progressHandler = new Handler(Looper.getMainLooper());

        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build();

        this.exoPlayer = new ExoPlayer.Builder(appContext)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .build();

        this.equalizerManager = new EqualizerManager(appContext);
        this.equalizerManager.attachAudioSession(this.exoPlayer.getAudioSessionId());

        this.exoPlayer.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                isPlayingLiveData.setValue(isPlaying);
                if (isPlaying) {
                    startTicker();
                } else {
                    stopTicker();
                    positionLiveData.setValue(Math.max(0L, exoPlayer.getCurrentPosition()));
                }
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                isBufferingLiveData.setValue(playbackState == Player.STATE_BUFFERING);
                if (playbackState == Player.STATE_READY) {
                    long dur = exoPlayer.getDuration();
                    if (dur > 0 && dur != C.TIME_UNSET) {
                        durationLiveData.setValue(dur);
                    }
                }
            }

            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                int idx = exoPlayer.getCurrentMediaItemIndex();
                if (idx >= 0 && idx < playlist.size()) {
                    currentIndex = idx;
                    currentTrackLiveData.setValue(playlist.get(idx));
                }
            }

            @Override
            public void onShuffleModeEnabledChanged(boolean shuffleModeEnabled) {
                shuffleLiveData.setValue(shuffleModeEnabled);
            }

            @Override
            public void onRepeatModeChanged(int repeatMode) {
                repeatModeLiveData.setValue(repeatMode);
            }

            @Override
            public void onAudioSessionIdChanged(int audioSessionId) {
                equalizerManager.attachAudioSession(audioSessionId);
            }

            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                errorLiveData.setValue("Playback error: " + error.getErrorCodeName());
                isPlayingLiveData.setValue(false);
                stopTicker();
            }
        });
    }

    public static MusicPlayerManager getInstance(Context context) {
        if (instance == null) {
            synchronized (MusicPlayerManager.class) {
                if (instance == null) {
                    instance = new MusicPlayerManager(context);
                }
            }
        }
        return instance;
    }

    public ExoPlayer getExoPlayer() {
        return exoPlayer;
    }

    public EqualizerManager getEqualizerManager() {
        return equalizerManager;
    }

    public LiveData<MusicModel> getCurrentTrack() {
        return currentTrackLiveData;
    }

    public LiveData<Boolean> getIsPlaying() {
        return isPlayingLiveData;
    }

    public LiveData<Boolean> getIsBuffering() {
        return isBufferingLiveData;
    }

    public LiveData<Long> getPositionMs() {
        return positionLiveData;
    }

    public LiveData<Long> getDurationMs() {
        return durationLiveData;
    }

    public LiveData<Boolean> getShuffleEnabled() {
        return shuffleLiveData;
    }

    public LiveData<Integer> getRepeatMode() {
        return repeatModeLiveData;
    }

    public LiveData<String> getPlaybackError() {
        return errorLiveData;
    }

    public void clearError() {
        errorLiveData.setValue(null);
    }

    public void playTrack(MusicModel track) {
        if (track == null || track.getPlayableUri() == null || track.getPlayableUri().isEmpty()) {
            errorLiveData.setValue("Audio source is unavailable");
            return;
        }
        List<MusicModel> single = new ArrayList<>();
        single.add(track);
        playQueue(single, 0);
    }

    public void playQueue(List<MusicModel> tracks, int startIndex) {
        if (tracks == null || tracks.isEmpty()) {
            return;
        }
        List<MusicModel> valid = new ArrayList<>();
        List<MediaItem> mediaItems = new ArrayList<>();
        int mappedStart = 0;

        for (int i = 0; i < tracks.size(); i++) {
            MusicModel t = tracks.get(i);
            String uriStr = t.getPlayableUri();
            if (uriStr == null || uriStr.isEmpty()) {
                continue;
            }
            if (i == startIndex) {
                mappedStart = valid.size();
            }
            valid.add(t);
            mediaItems.add(buildMediaItem(t, uriStr));
        }

        if (valid.isEmpty()) {
            errorLiveData.setValue("No playable audio tracks found");
            return;
        }

        playlist.clear();
        playlist.addAll(valid);
        currentIndex = mappedStart;

        ensurePlaybackServiceRunning();

        exoPlayer.setMediaItems(mediaItems, mappedStart, 0L);
        exoPlayer.prepare();
        exoPlayer.play();

        MusicModel active = playlist.get(mappedStart);
        currentTrackLiveData.setValue(active);
        durationLiveData.setValue(Math.max(0L, active.getDurationSeconds() * 1000L));
        positionLiveData.setValue(0L);
    }

    private MediaItem buildMediaItem(MusicModel track, String uriStr) {
        MediaMetadata.Builder metadata = new MediaMetadata.Builder()
                .setTitle(track.getTitle())
                .setArtist(track.getAuthor());
        if (track.getCoverUrl() != null && !track.getCoverUrl().isEmpty()) {
            metadata.setArtworkUri(Uri.parse(track.getCoverUrl()));
        }
        return new MediaItem.Builder()
                .setMediaId(track.getId())
                .setUri(Uri.parse(uriStr))
                .setMediaMetadata(metadata.build())
                .build();
    }

    public void togglePlayPause() {
        if (exoPlayer.getMediaItemCount() == 0) {
            return;
        }
        if (exoPlayer.isPlaying()) {
            exoPlayer.pause();
        } else {
            if (exoPlayer.getPlaybackState() == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L);
            }
            ensurePlaybackServiceRunning();
            exoPlayer.play();
        }
    }

    public void skipNext() {
        if (exoPlayer.hasNextMediaItem()) {
            exoPlayer.seekToNextMediaItem();
            exoPlayer.play();
        } else if (!playlist.isEmpty()) {
            exoPlayer.seekTo(0, 0L);
            exoPlayer.play();
        }
    }

    public void skipPrevious() {
        if (exoPlayer.getCurrentPosition() > 3000L) {
            exoPlayer.seekTo(0L);
        } else if (exoPlayer.hasPreviousMediaItem()) {
            exoPlayer.seekToPreviousMediaItem();
            exoPlayer.play();
        } else if (!playlist.isEmpty()) {
            exoPlayer.seekTo(0L);
        }
    }

    public void seekTo(long positionMs) {
        exoPlayer.seekTo(Math.max(0L, positionMs));
        positionLiveData.setValue(Math.max(0L, positionMs));
    }

    public void toggleShuffle() {
        exoPlayer.setShuffleModeEnabled(!exoPlayer.getShuffleModeEnabled());
    }

    public void cycleRepeatMode() {
        int current = exoPlayer.getRepeatMode();
        int next;
        if (current == Player.REPEAT_MODE_OFF) {
            next = Player.REPEAT_MODE_ALL;
        } else if (current == Player.REPEAT_MODE_ALL) {
            next = Player.REPEAT_MODE_ONE;
        } else {
            next = Player.REPEAT_MODE_OFF;
        }
        exoPlayer.setRepeatMode(next);
    }

    public void stopAndClear() {
        stopTicker();
        exoPlayer.stop();
        exoPlayer.clearMediaItems();
        playlist.clear();
        currentIndex = -1;
        currentTrackLiveData.setValue(null);
        isPlayingLiveData.setValue(false);
        positionLiveData.setValue(0L);
        durationLiveData.setValue(0L);
    }

    private void ensurePlaybackServiceRunning() {
        try {
            Intent intent = new Intent(appContext, MusicPlaybackService.class);
            appContext.startService(intent);
        } catch (Exception ignored) {
        }
    }

    private void startTicker() {
        progressHandler.removeCallbacks(progressTicker);
        progressHandler.post(progressTicker);
    }

    private void stopTicker() {
        progressHandler.removeCallbacks(progressTicker);
    }

    public static String formatTimeMs(long ms) {
        if (ms <= 0L) {
            return "0:00";
        }
        long totalSec = ms / 1000L;
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        return String.format(Locale.US, "%d:%02d", mins, secs);
    }
}
