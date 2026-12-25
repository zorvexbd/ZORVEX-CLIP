package com.zorvex.zorvexclip.ui.home;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.zorvex.zorvexclip.data.model.LinkHistoryItem;
import com.zorvex.zorvexclip.data.model.VideoModel;
import com.zorvex.zorvexclip.data.repository.TikTokRepository;
import com.zorvex.zorvexclip.player.MusicPlayerManager;
import com.zorvex.zorvexclip.utils.LanguageManager;

import java.util.List;

/**
 * ViewModel for HomeFragment managing URL fetching, loading/error states, and media actions.
 */
public class HomeViewModel extends AndroidViewModel {

    private final TikTokRepository repository;
    private final MusicPlayerManager playerManager;

    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>(null);
    private final MutableLiveData<String> pendingSharedUrl = new MutableLiveData<>(null);

    public HomeViewModel(@NonNull Application application) {
        super(application);
        this.repository = TikTokRepository.getInstance(application);
        this.playerManager = MusicPlayerManager.getInstance(application);
    }

    public LiveData<List<VideoModel>> getRecentVideos() {
        return repository.getRecentVideos();
    }

    public LiveData<List<LinkHistoryItem>> getLinkHistory() {
        return repository.getLinkHistory();
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public LiveData<String> getPendingSharedUrl() {
        return pendingSharedUrl;
    }

    public void setSharedUrl(String url) {
        if (url != null && !url.trim().isEmpty()) {
            pendingSharedUrl.setValue(url.trim());
        }
    }

    public void consumeSharedUrl() {
        pendingSharedUrl.setValue(null);
    }

    public void clearError() {
        errorMessage.setValue(null);
    }

    public void fetchVideo(String rawInput) {
        if (Boolean.TRUE.equals(isLoading.getValue())) {
            return;
        }
        errorMessage.setValue(null);
        isLoading.setValue(true);

        repository.fetchVideo(rawInput, new TikTokRepository.FetchCallback() {
            @Override
            public void onSuccess(VideoModel video) {
                isLoading.postValue(false);
            }

            @Override
            public void onError(String message) {
                isLoading.postValue(false);
                errorMessage.postValue(message);
            }
        });
    }

    public void downloadPrimary(VideoModel video) {
        if (video.isSlideshow()) {
            repository.downloadImages(video);
        } else {
            boolean preferHd = LanguageManager.isPreferHd(getApplication());
            repository.downloadVideo(video, preferHd);
        }
    }

    public void downloadMusic(VideoModel video) {
        repository.downloadMusic(video);
    }

    public void downloadThumbnail(VideoModel video) {
        repository.downloadThumbnail(video);
    }

    public void playAudio(VideoModel video) {
        playerManager.playTrack(video.toMusicModel());
    }

    public void removeVideo(VideoModel video) {
        repository.removeRecentVideo(video);
    }

    public void removeLinkHistoryItem(LinkHistoryItem item) {
        repository.removeLinkHistoryItem(item);
    }

    public void clearLinkHistory() {
        repository.clearLinkHistory();
    }
}
