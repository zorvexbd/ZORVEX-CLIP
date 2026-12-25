package com.zorvex.zorvexclip.ui.music;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.zorvex.zorvexclip.data.model.MusicModel;
import com.zorvex.zorvexclip.data.repository.TikTokRepository;
import com.zorvex.zorvexclip.player.EqualizerManager;
import com.zorvex.zorvexclip.player.MusicPlayerManager;

import java.util.List;

/**
 * ViewModel for MusicFragment bridging TikTokRepository library and Media3 MusicPlayerManager.
 */
public class MusicViewModel extends AndroidViewModel {

    private final TikTokRepository repository;
    private final MusicPlayerManager playerManager;

    public MusicViewModel(@NonNull Application application) {
        super(application);
        this.repository = TikTokRepository.getInstance(application);
        this.playerManager = MusicPlayerManager.getInstance(application);
    }

    public LiveData<List<MusicModel>> getMusicLibrary() {
        return repository.getMusicLibrary();
    }

    public LiveData<MusicModel> getCurrentTrack() {
        return playerManager.getCurrentTrack();
    }

    public LiveData<Boolean> getIsPlaying() {
        return playerManager.getIsPlaying();
    }

    public LiveData<Long> getPositionMs() {
        return playerManager.getPositionMs();
    }

    public LiveData<Long> getDurationMs() {
        return playerManager.getDurationMs();
    }

    public LiveData<Boolean> getShuffleEnabled() {
        return playerManager.getShuffleEnabled();
    }

    public LiveData<Integer> getRepeatMode() {
        return playerManager.getRepeatMode();
    }

    public LiveData<String> getPlaybackError() {
        return playerManager.getPlaybackError();
    }

    public void clearError() {
        playerManager.clearError();
    }

    public EqualizerManager getEqualizerManager() {
        return playerManager.getEqualizerManager();
    }

    public void playFromQueue(List<MusicModel> tracks, int index) {
        playerManager.playQueue(tracks, index);
    }

    public void togglePlayPause() {
        playerManager.togglePlayPause();
    }

    public void skipNext() {
        playerManager.skipNext();
    }

    public void skipPrevious() {
        playerManager.skipPrevious();
    }

    public void seekTo(long positionMs) {
        playerManager.seekTo(positionMs);
    }

    public void toggleShuffle() {
        playerManager.toggleShuffle();
    }

    public void cycleRepeatMode() {
        playerManager.cycleRepeatMode();
    }

    public void downloadTrack(MusicModel track) {
        repository.downloadMusic(track);
    }

    public void deleteTrack(MusicModel track) {
        repository.removeMusicTrack(track);
    }
}
